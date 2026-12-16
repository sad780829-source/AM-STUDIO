package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.example.model.EditingTemplate
import com.example.model.MusicTrack
import com.example.videoeditor.AudioTrackAttachment
import com.example.videoeditor.BuiltInStudioTemplates
import com.example.videoeditor.ClipTransitionType
import com.example.videoeditor.CropPreset
import com.example.videoeditor.EditorToolTab
import com.example.videoeditor.LocalTemplatesCatalogStore
import com.example.videoeditor.LocalVideoProjectStore
import com.example.videoeditor.Media3VideoExporter
import com.example.videoeditor.StudioTemplatePreset
import com.example.videoeditor.TemplateStudioCategory
import com.example.videoeditor.TemplateUploadValidator
import com.example.videoeditor.TextAnimationPreset
import com.example.videoeditor.TextOverlayItem
import com.example.videoeditor.TextOverlayStyle
import com.example.videoeditor.TimelineMediaType
import com.example.videoeditor.VideoAspectRatio
import com.example.videoeditor.VideoClipItem
import com.example.videoeditor.VideoExportQuality
import com.example.videoeditor.VideoExportState
import com.example.videoeditor.VideoFilterPreset
import com.example.videoeditor.VideoProjectDraft
import com.example.videoeditor.VideoTimelineEngine
import com.example.videoeditor.measureMediaDurationMs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class VideoEditorUiState(
    val project: VideoProjectDraft = VideoTimelineEngine.createStarterProject(),
    val savedProjects: List<VideoProjectDraft> = emptyList(),
    val studioTemplates: List<StudioTemplatePreset> = BuiltInStudioTemplates.presets,
    val favoriteTemplateIds: Set<String> = emptySet(),
    val selectedClipId: String? = null,
    val selectedOverlayId: String? = null,
    val activeTab: EditorToolTab = EditorToolTab.CLIPS,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val exportQuality: VideoExportQuality = VideoExportQuality.HD_720P,
    val saveExportToGallery: Boolean = true,
    val exportState: VideoExportState = VideoExportState.Idle,
    val showExportSheet: Boolean = false,
    val statusBanner: String? = null,
) {
    val totalDurationMs: Long
        get() = VideoTimelineEngine.totalDurationMs(project)

    val selectedClip: VideoClipItem?
        get() = project.clips.find { it.id == selectedClipId }
            ?: VideoTimelineEngine.findActiveClipAt(project, playheadMs)?.clip
            ?: project.clips.firstOrNull()

    val selectedOverlay: TextOverlayItem?
        get() = project.textOverlays.find { it.id == selectedOverlayId }
}

@UnstableApi
class VideoEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val projectStore = LocalVideoProjectStore(File(appContext.filesDir, "video_projects"))
    private val templatesStore = LocalTemplatesCatalogStore(File(appContext.filesDir, "video_templates"))
    private val exporter = Media3VideoExporter(appContext)
    private var playbackClockJob: Job? = null

    private val _uiState = MutableStateFlow(VideoEditorUiState())
    val uiState: StateFlow<VideoEditorUiState> = _uiState.asStateFlow()

    init {
        refreshSavedProjects()
        refreshTemplatesCatalog()
        _uiState.update { state ->
            state.copy(selectedClipId = state.project.clips.firstOrNull()?.id)
        }
    }

    fun refreshTemplatesCatalog() {
        val custom = templatesStore.loadCustomTemplates()
        val favorites = templatesStore.loadFavoriteIds()
        _uiState.update {
            it.copy(
                studioTemplates = custom + BuiltInStudioTemplates.presets,
                favoriteTemplateIds = favorites,
            )
        }
    }

    fun refreshSavedProjects() {
        val list = projectStore.listProjects()
        _uiState.update { it.copy(savedProjects = list) }
    }

    fun setActiveTab(tab: EditorToolTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun selectClip(clipId: String) {
        val bounds = VideoTimelineEngine.clipTimelineBounds(_uiState.value.project)
        val idx = _uiState.value.project.clips.indexOfFirst { it.id == clipId }
        val startMs = if (idx >= 0) bounds.getOrNull(idx)?.first ?: 0L else _uiState.value.playheadMs
        _uiState.update {
            it.copy(
                selectedClipId = clipId,
                playheadMs = startMs,
                isPlaying = false,
            )
        }
        stopClock()
    }

    fun selectOverlay(overlayId: String?) {
        _uiState.update { it.copy(selectedOverlayId = overlayId) }
    }

    fun setProjectTitle(title: String) {
        _uiState.update {
            it.copy(project = it.project.copy(title = title.take(60), updatedAtMillis = System.currentTimeMillis()))
        }
    }

    fun setProjectAspectRatio(ratio: VideoAspectRatio) {
        _uiState.update {
            it.copy(
                project = it.project.copy(aspectRatio = ratio, updatedAtMillis = System.currentTimeMillis()),
                statusBanner = "Canvas set to ${ratio.label}",
            )
        }
    }

    fun togglePlayPause() {
        val cur = _uiState.value
        val total = cur.totalDurationMs
        if (total <= 0L) return
        if (cur.isPlaying) {
            pausePlayback()
        } else {
            val startAt = if (cur.playheadMs >= total - 80L) 0L else cur.playheadMs
            _uiState.update { it.copy(isPlaying = true, playheadMs = startAt) }
            startClock()
        }
    }

    fun pausePlayback() {
        stopClock()
        _uiState.update { it.copy(isPlaying = false) }
    }

    fun seekToMs(ms: Long) {
        val total = _uiState.value.totalDurationMs
        val clamped = ms.coerceIn(0L, total.coerceAtLeast(0L))
        val slice = VideoTimelineEngine.findActiveClipAt(_uiState.value.project, clamped)
        _uiState.update {
            it.copy(
                playheadMs = clamped,
                selectedClipId = slice?.clip?.id ?: it.selectedClipId,
            )
        }
    }

    fun importMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        pausePlayback()
        viewModelScope.launch {
            val importedClips = uris.mapIndexed { idx, uri ->
                val mime = appContext.contentResolver.getType(uri).orEmpty()
                val isVideo = mime.startsWith("video/", ignoreCase = true) ||
                    uri.toString().contains("video", ignoreCase = true)
                val uriStr = uri.toString()
                val durationMs = measureMediaDurationMs(appContext, uriStr, isVideo)
                val existingCount = _uiState.value.project.clips.size + idx + 1
                VideoClipItem(
                    label = if (isVideo) "Video $existingCount" else "Photo $existingCount",
                    mediaUri = uriStr,
                    mediaResFallback = null,
                    mediaType = if (isVideo) TimelineMediaType.VIDEO else TimelineMediaType.PHOTO,
                    sourceDurationMs = durationMs,
                    trimStartMs = 0L,
                    trimEndMs = durationMs,
                )
            }
            _uiState.update { state ->
                val updated = state.project.copy(
                    clips = state.project.clips + importedClips,
                    updatedAtMillis = System.currentTimeMillis(),
                )
                state.copy(
                    project = updated,
                    selectedClipId = importedClips.firstOrNull()?.id ?: state.selectedClipId,
                    statusBanner = "Imported ${importedClips.size} media clip(s) to timeline.",
                )
            }
        }
    }

    fun addSampleClip(label: String, drawableRes: Int) {
        pausePlayback()
        val sample = VideoClipItem(
            label = label,
            mediaUri = null,
            mediaResFallback = drawableRes,
            mediaType = TimelineMediaType.PHOTO,
            sourceDurationMs = 3_500L,
            trimStartMs = 0L,
            trimEndMs = 3_500L,
        )
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    clips = state.project.clips + sample,
                    updatedAtMillis = System.currentTimeMillis(),
                ),
                selectedClipId = sample.id,
                statusBanner = "Added studio clip \"$label\".",
            )
        }
    }

    fun trimSelectedClip(newTrimStartMs: Long, newTrimEndMs: Long) {
        val target = _uiState.value.selectedClip ?: return
        pausePlayback()
        _uiState.update { state ->
            val updated = VideoTimelineEngine.trimClip(
                project = state.project,
                clipId = target.id,
                newTrimStartMs = newTrimStartMs,
                newTrimEndMs = newTrimEndMs,
            )
            val newTotal = VideoTimelineEngine.totalDurationMs(updated)
            state.copy(
                project = updated,
                playheadMs = state.playheadMs.coerceIn(0L, newTotal.coerceAtLeast(0L)),
            )
        }
    }

    fun setPhotoDuration(clipId: String, durationMs: Long) {
        pausePlayback()
        val safeDur = durationMs.coerceIn(800L, 20_000L)
        _uiState.update { state ->
            val updated = VideoTimelineEngine.updateClip(state.project, clipId) { clip ->
                clip.copy(sourceDurationMs = safeDur, trimStartMs = 0L, trimEndMs = safeDur)
            }
            state.copy(project = updated)
        }
    }

    fun splitAtPlayhead() {
        pausePlayback()
        val cur = _uiState.value
        val (updated, secondId) = VideoTimelineEngine.splitClipAtPlayhead(cur.project, cur.playheadMs)
        if (secondId == null) {
            _uiState.update { it.copy(statusBanner = "Move playhead away from clip edges (at least 0.3s margin) to split.") }
            return
        }
        _uiState.update {
            it.copy(
                project = updated,
                selectedClipId = secondId,
                statusBanner = "Clip split cleanly at ${VideoTimelineEngine.formatTimecode(cur.playheadMs)}.",
            )
        }
    }

    fun moveSelectedClip(delta: Int) {
        val targetId = _uiState.value.selectedClip?.id ?: return
        pausePlayback()
        _uiState.update { state ->
            state.copy(project = VideoTimelineEngine.moveClip(state.project, targetId, delta))
        }
    }

    fun duplicateSelectedClip() {
        val targetId = _uiState.value.selectedClip?.id ?: return
        pausePlayback()
        val (updated, copyId) = VideoTimelineEngine.duplicateClip(_uiState.value.project, targetId)
        _uiState.update {
            it.copy(
                project = updated,
                selectedClipId = copyId ?: it.selectedClipId,
                statusBanner = "Clip duplicated on timeline.",
            )
        }
    }

    fun deleteSelectedClip() {
        val targetId = _uiState.value.selectedClip?.id ?: return
        if (_uiState.value.project.clips.size <= 1) {
            _uiState.update { it.copy(statusBanner = "Keep at least 1 clip or import another first.") }
            return
        }
        pausePlayback()
        _uiState.update { state ->
            val updated = VideoTimelineEngine.removeClip(state.project, targetId)
            val newTotal = VideoTimelineEngine.totalDurationMs(updated)
            state.copy(
                project = updated,
                selectedClipId = updated.clips.firstOrNull()?.id,
                playheadMs = state.playheadMs.coerceIn(0L, newTotal.coerceAtLeast(0L)),
                statusBanner = "Removed clip from timeline.",
            )
        }
    }

    fun attachMusicTrack(track: MusicTrack) {
        val total = _uiState.value.totalDurationMs.coerceAtLeast(4_000L)
        val attachment = AudioTrackAttachment(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            audioUri = track.audioUrl,
            clipStartMs = 0L,
            clipEndMs = total.coerceAtMost(track.durationSec.toLong().coerceAtLeast(10L) * 1000L),
            volume = 0.85f,
        )
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(audioTrack = attachment, updatedAtMillis = System.currentTimeMillis()),
                statusBanner = "Attached audio track \"${track.title}\".",
            )
        }
    }

    fun attachCustomAudioUri(uri: Uri) {
        val uriStr = uri.toString()
        val total = _uiState.value.totalDurationMs.coerceAtLeast(4_000L)
        val attachment = AudioTrackAttachment(
            trackId = "custom_${UUID.randomUUID().toString().take(6)}",
            title = uri.lastPathSegment?.substringAfterLast('/') ?: "Custom Audio",
            artist = "Device Audio",
            audioUri = uriStr,
            clipStartMs = 0L,
            clipEndMs = total,
            volume = 0.85f,
        )
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(audioTrack = attachment, updatedAtMillis = System.currentTimeMillis()),
                statusBanner = "Imported custom audio file.",
            )
        }
    }

    fun removeAttachedAudio() {
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(audioTrack = null, updatedAtMillis = System.currentTimeMillis()),
                statusBanner = "Removed background music track.",
            )
        }
    }

    fun updateAudioVolume(volume: Float) {
        _uiState.update { state ->
            val current = state.project.audioTrack ?: return@update state
            state.copy(
                project = state.project.copy(
                    audioTrack = current.copy(volume = volume.coerceIn(0f, 1.25f)),
                    updatedAtMillis = System.currentTimeMillis(),
                )
            )
        }
    }

    fun updateSelectedClipAudio(volume: Float, muted: Boolean) {
        val targetId = _uiState.value.selectedClip?.id ?: return
        _uiState.update { state ->
            state.copy(
                project = VideoTimelineEngine.updateClip(state.project, targetId) {
                    it.copy(volume = volume.coerceIn(0f, 1.5f), isMuted = muted)
                }
            )
        }
    }

    fun addTextOverlay(
        text: String,
        style: TextOverlayStyle,
        isCaption: Boolean = false,
        animationPreset: TextAnimationPreset = TextAnimationPreset.FADE_UP,
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val total = _uiState.value.totalDurationMs.coerceAtLeast(3_000L)
        val start = _uiState.value.playheadMs.coerceIn(0L, (total - 600L).coerceAtLeast(0L))
        val end = (start + 2_500L).coerceAtMost(total)
        val newOverlay = TextOverlayItem(
            text = clean,
            startMs = start,
            endMs = end.coerceAtLeast(start + 400L),
            normalizedX = 0.5f,
            normalizedY = if (isCaption) 0.84f else 0.72f,
            fontSizeSp = if (isCaption) 18f else 22f,
            style = style,
            isCaption = isCaption,
            animationPreset = animationPreset,
        )
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    textOverlays = state.project.textOverlays + newOverlay,
                    updatedAtMillis = System.currentTimeMillis(),
                ),
                selectedOverlayId = newOverlay.id,
                statusBanner = "Added ${if (isCaption) "caption" else "text overlay"} (${animationPreset.label}). Drag on preview to position.",
            )
        }
    }

    fun updateOverlay(overlayId: String, transform: (TextOverlayItem) -> TextOverlayItem) {
        _uiState.update { state ->
            val updated = state.project.textOverlays.map { if (it.id == overlayId) transform(it) else it }
            state.copy(
                project = state.project.copy(textOverlays = updated, updatedAtMillis = System.currentTimeMillis())
            )
        }
    }

    fun removeOverlay(overlayId: String) {
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    textOverlays = state.project.textOverlays.filterNot { it.id == overlayId },
                    updatedAtMillis = System.currentTimeMillis(),
                ),
                selectedOverlayId = if (state.selectedOverlayId == overlayId) null else state.selectedOverlayId,
            )
        }
    }

    fun applyFilterPreset(preset: VideoFilterPreset, applyToAll: Boolean) {
        val targetId = _uiState.value.selectedClip?.id
        _uiState.update { state ->
            val updatedProject = if (applyToAll || targetId == null) {
                VideoTimelineEngine.applyFilterToAllClips(state.project, preset)
            } else {
                VideoTimelineEngine.updateClip(state.project, targetId) {
                    it.copy(
                        filterPreset = preset,
                        brightness = preset.brightness,
                        contrast = preset.contrast,
                        saturation = preset.saturation,
                    )
                }
            }
            state.copy(project = updatedProject)
        }
    }

    fun updateClipAdjustments(brightness: Float, contrast: Float, saturation: Float, vignette: Float) {
        val targetId = _uiState.value.selectedClip?.id ?: return
        _uiState.update { state ->
            state.copy(
                project = VideoTimelineEngine.updateClip(state.project, targetId) {
                    it.copy(
                        brightness = brightness.coerceIn(-0.4f, 0.4f),
                        contrast = contrast.coerceIn(0.4f, 1.8f),
                        saturation = saturation.coerceIn(0f, 2f),
                        vignette = vignette.coerceIn(0f, 0.75f),
                    )
                }
            )
        }
    }

    fun setClipTransition(transition: ClipTransitionType, durationMs: Long = 500L) {
        val targetId = _uiState.value.selectedClip?.id ?: return
        _uiState.update { state ->
            state.copy(
                project = VideoTimelineEngine.updateClip(state.project, targetId) {
                    it.copy(
                        transitionOut = transition,
                        transitionDurationMs = durationMs.coerceIn(200L, 1_500L),
                    )
                }
            )
        }
    }

    fun setClipSpeed(speed: Float) {
        val targetId = _uiState.value.selectedClip?.id ?: return
        pausePlayback()
        _uiState.update { state ->
            val updated = VideoTimelineEngine.updateClip(state.project, targetId) {
                it.copy(speed = speed.coerceIn(0.25f, 3f))
            }
            val total = VideoTimelineEngine.totalDurationMs(updated)
            state.copy(
                project = updated,
                playheadMs = state.playheadMs.coerceIn(0L, total.coerceAtLeast(0L)),
            )
        }
    }

    fun rotateClip90Degrees() {
        val targetId = _uiState.value.selectedClip?.id ?: return
        _uiState.update { state ->
            state.copy(
                project = VideoTimelineEngine.updateClip(state.project, targetId) {
                    it.copy(rotationDegrees = (it.rotationDegrees + 90f) % 360f)
                }
            )
        }
    }

    fun toggleFlipHorizontal() {
        val targetId = _uiState.value.selectedClip?.id ?: return
        _uiState.update { state ->
            state.copy(
                project = VideoTimelineEngine.updateClip(state.project, targetId) {
                    it.copy(flipHorizontal = !it.flipHorizontal)
                }
            )
        }
    }

    fun setClipCropPreset(cropPreset: CropPreset) {
        val targetId = _uiState.value.selectedClip?.id ?: return
        _uiState.update { state ->
            state.copy(
                project = VideoTimelineEngine.updateClip(state.project, targetId) {
                    it.copy(cropPreset = cropPreset)
                }
            )
        }
    }

    fun setClipZoomAndPan(zoomScale: Float, panX: Float, panY: Float) {
        val targetId = _uiState.value.selectedClip?.id ?: return
        _uiState.update { state ->
            state.copy(
                project = VideoTimelineEngine.updateClip(state.project, targetId) {
                    it.copy(
                        zoomScale = zoomScale.coerceIn(1f, 2.5f),
                        panX = panX.coerceIn(-0.4f, 0.4f),
                        panY = panY.coerceIn(-0.4f, 0.4f),
                    )
                }
            )
        }
    }

    fun applyTemplatePreset(preset: StudioTemplatePreset, availableTracks: List<MusicTrack>) {
        pausePlayback()
        _uiState.update { state ->
            val updated = VideoTimelineEngine.applyTemplate(state.project, preset, availableTracks)
            state.copy(
                project = updated,
                selectedClipId = updated.clips.firstOrNull()?.id,
                selectedOverlayId = updated.textOverlays.firstOrNull()?.id,
                playheadMs = 0L,
                statusBanner = "Applied template \"${preset.title}\" (${preset.bpmSync} BPM • ${preset.textAnimation.label}).",
            )
        }
    }

    fun applyLinkedEditingTemplate(template: EditingTemplate, availableTracks: List<MusicTrack>) {
        val matched = _uiState.value.studioTemplates.find {
            it.linkedTemplateId == template.id || it.title.equals(template.title, ignoreCase = true)
        } ?: _uiState.value.studioTemplates.firstOrNull() ?: BuiltInStudioTemplates.presets.first()
        applyTemplatePreset(matched, availableTracks)
    }

    fun toggleFavoriteTemplate(templateId: String) {
        val updated = templatesStore.toggleFavorite(templateId)
        val savedNow = templateId in updated
        _uiState.update {
            it.copy(
                favoriteTemplateIds = updated,
                statusBanner = if (savedNow) "Saved template to Favorites." else "Removed template from Favorites.",
            )
        }
    }

    fun uploadCustomTemplate(
        title: String,
        description: String,
        categoryGroup: TemplateStudioCategory,
        aspectRatio: VideoAspectRatio,
        filterPreset: VideoFilterPreset,
        transition: ClipTransitionType,
        textStyle: TextOverlayStyle,
        textAnimation: TextAnimationPreset,
        introTitle: String,
        subtitleCaption: String,
        bpmSync: Int,
        clipsCount: Int,
        coverMediaUri: String?,
        preferredTrackId: String?,
        uploaderHandle: String,
        isRightsConfirmed: Boolean,
    ): String? {
        val error = TemplateUploadValidator.validate(
            title = title,
            description = description,
            introTitle = introTitle,
            bpm = bpmSync,
            clipsCount = clipsCount,
            isRightsConfirmed = isRightsConfirmed,
        )
        if (error != null) return error

        val safeClips = clipsCount.coerceIn(1, 8)
        val newTemplate = StudioTemplatePreset(
            id = "tpl_custom_${UUID.randomUUID().toString().take(8)}",
            title = title.trim(),
            category = categoryGroup.label,
            categoryGroup = categoryGroup,
            description = description.trim(),
            aspectRatio = aspectRatio,
            filterPreset = filterPreset,
            transition = transition,
            clipDurationsMs = List(safeClips) { 2_200L },
            clipSpeeds = List(safeClips) { 1f },
            introTitle = introTitle.trim(),
            subtitleCaption = subtitleCaption.trim().ifBlank { "AM STUDIO CUSTOM" },
            textStyle = textStyle,
            textAnimation = textAnimation,
            bpmSync = bpmSync,
            previewRes = R.drawable.img_feed_cinema,
            coverMediaUri = coverMediaUri,
            preferredTrackId = preferredTrackId,
            usesCount = 1,
            uploaderHandle = uploaderHandle.ifBlank { "@creator" },
            isCustomUpload = true,
            isTrending = false,
            isRightsConfirmed = true,
        )
        val customList = templatesStore.saveCustomTemplate(newTemplate)
        _uiState.update {
            it.copy(
                studioTemplates = customList + BuiltInStudioTemplates.presets,
                statusBanner = "Published custom template \"${newTemplate.title}\".",
            )
        }
        return null
    }

    fun deleteCustomTemplate(templateId: String) {
        val customList = templatesStore.deleteCustomTemplate(templateId)
        _uiState.update {
            it.copy(
                studioTemplates = customList + BuiltInStudioTemplates.presets,
                statusBanner = "Removed custom template.",
            )
        }
    }

    fun saveCurrentProject() {
        val saved = projectStore.saveProject(_uiState.value.project)
        val updatedList = projectStore.listProjects()
        _uiState.update {
            it.copy(
                project = saved,
                savedProjects = updatedList,
                statusBanner = "Saved project \"${saved.title}\".",
            )
        }
    }

    fun loadProject(project: VideoProjectDraft) {
        pausePlayback()
        _uiState.update {
            it.copy(
                project = project,
                selectedClipId = project.clips.firstOrNull()?.id,
                selectedOverlayId = project.textOverlays.firstOrNull()?.id,
                playheadMs = 0L,
                statusBanner = "Opened project \"${project.title}\".",
            )
        }
    }

    fun createNewProject() {
        pausePlayback()
        val count = _uiState.value.savedProjects.size + 1
        val starter = VideoTimelineEngine.createStarterProject("AM Studio Cut #$count")
        _uiState.update {
            it.copy(
                project = starter,
                selectedClipId = starter.clips.firstOrNull()?.id,
                selectedOverlayId = starter.textOverlays.firstOrNull()?.id,
                playheadMs = 0L,
                exportState = VideoExportState.Idle,
                statusBanner = "Created new project \"${starter.title}\".",
            )
        }
    }

    fun deleteSavedProject(projectId: String) {
        projectStore.deleteProject(projectId)
        _uiState.update {
            it.copy(
                savedProjects = projectStore.listProjects(),
                statusBanner = "Deleted saved project.",
            )
        }
    }

    fun setExportQuality(quality: VideoExportQuality) {
        _uiState.update { it.copy(exportQuality = quality) }
    }

    fun setSaveToGallery(enabled: Boolean) {
        _uiState.update { it.copy(saveExportToGallery = enabled) }
    }

    fun openExportSheet() {
        pausePlayback()
        _uiState.update { it.copy(showExportSheet = true) }
    }

    fun dismissExportSheet() {
        _uiState.update { it.copy(showExportSheet = false) }
    }

    fun startMp4Export() {
        val cur = _uiState.value
        val savedDraft = projectStore.saveProject(cur.project)
        _uiState.update {
            it.copy(
                project = savedDraft,
                savedProjects = projectStore.listProjects(),
                showExportSheet = true,
            )
        }
        exporter.exportProjectToMp4(
            project = savedDraft,
            quality = cur.exportQuality,
            saveToGallery = cur.saveExportToGallery,
            onProgress = { progressState ->
                _uiState.update { it.copy(exportState = progressState) }
            },
            onComplete = { finalState ->
                _uiState.update { state ->
                    val updatedProject = if (finalState is VideoExportState.Success) {
                        projectStore.saveProject(
                            state.project.copy(lastExportedMp4Path = finalState.filePath)
                        )
                    } else {
                        state.project
                    }
                    state.copy(
                        project = updatedProject,
                        savedProjects = projectStore.listProjects(),
                        exportState = finalState,
                    )
                }
            },
        )
    }

    fun cancelMp4Export() {
        exporter.cancelExport()
        _uiState.update { it.copy(exportState = VideoExportState.Idle) }
    }

    fun getShareableMp4Uri(filePath: String): Uri? = exporter.getShareableContentUri(filePath)

    private fun startClock() {
        playbackClockJob?.cancel()
        playbackClockJob = viewModelScope.launch {
            while (isActive) {
                delay(50L)
                val cur = _uiState.value
                if (!cur.isPlaying) break
                val total = cur.totalDurationMs
                if (total <= 0L) {
                    _uiState.update { it.copy(isPlaying = false) }
                    break
                }
                val nextMs = cur.playheadMs + 50L
                if (nextMs >= total) {
                    _uiState.update { it.copy(playheadMs = 0L) }
                } else {
                    val slice = VideoTimelineEngine.findActiveClipAt(cur.project, nextMs)
                    _uiState.update {
                        it.copy(
                            playheadMs = nextMs,
                            selectedClipId = slice?.clip?.id ?: it.selectedClipId,
                        )
                    }
                }
            }
        }
    }

    private fun stopClock() {
        playbackClockJob?.cancel()
        playbackClockJob = null
    }

    override fun onCleared() {
        stopClock()
        exporter.cancelExport()
        super.onCleared()
    }
}
