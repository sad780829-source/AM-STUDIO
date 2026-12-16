package com.example.videoeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.MusicTrack
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.viewmodel.VideoEditorUiState
import com.example.viewmodel.VideoEditorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VideoEditorActiveToolPanel(
    state: VideoEditorUiState,
    editorViewModel: VideoEditorViewModel,
    availableTracks: List<MusicTrack>,
    onPickMedia: () -> Unit,
    onPickAudioFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CarbonSurface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (state.activeTab) {
            EditorToolTab.CLIPS -> ClipsAndTrimPanel(state, editorViewModel, onPickMedia)
            EditorToolTab.AUDIO -> AudioMixerPanel(state, editorViewModel, availableTracks, onPickAudioFile)
            EditorToolTab.TEXT -> TextAndCaptionsPanel(state, editorViewModel)
            EditorToolTab.FILTERS -> FiltersAndColorPanel(state, editorViewModel)
            EditorToolTab.TRANSITIONS -> TransitionsPanel(state, editorViewModel)
            EditorToolTab.SPEED -> SpeedPanel(state, editorViewModel)
            EditorToolTab.CROP_ROTATE -> CropAndRotatePanel(state, editorViewModel)
            EditorToolTab.TEMPLATES -> TemplatesPanel(state, editorViewModel, availableTracks)
            EditorToolTab.PROJECTS -> SavedProjectsPanel(state, editorViewModel)
        }
    }
}

@Composable
private fun ClipsAndTrimPanel(
    state: VideoEditorUiState,
    vm: VideoEditorViewModel,
    onPickMedia: () -> Unit,
) {
    val clip = state.selectedClip
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = onPickMedia,
            colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("editor_import_media_button"),
        ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Import Video / Photo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = { vm.splitAtPlayhead() },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.testTag("editor_split_clip_button"),
        ) {
            Icon(Icons.Filled.ContentCut, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Split", fontSize = 12.sp, color = PureWhite)
        }
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            SmallToolActionPill(
                label = "Move Left",
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = { vm.moveSelectedClip(-1) },
            )
        }
        item {
            SmallToolActionPill(
                label = "Move Right",
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = { vm.moveSelectedClip(1) },
            )
        }
        item {
            SmallToolActionPill(
                label = "Duplicate",
                icon = Icons.Filled.ContentCopy,
                onClick = { vm.duplicateSelectedClip() },
            )
        }
        item {
            SmallToolActionPill(
                label = if (clip?.isMuted == true) "Unmute Clip" else "Mute Clip",
                icon = if (clip?.isMuted == true) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                onClick = {
                    val cur = clip ?: return@SmallToolActionPill
                    vm.updateSelectedClipAudio(cur.volume, !cur.isMuted)
                },
            )
        }
        item {
            SmallToolActionPill(
                label = "Add Sample",
                icon = Icons.Filled.Add,
                onClick = { vm.addSampleClip("Studio Still", R.drawable.img_feed_studio) },
            )
        }
        item {
            SmallToolActionPill(
                label = "Delete",
                icon = Icons.Filled.Delete,
                tint = SignalRed,
                onClick = { vm.deleteSelectedClip() },
            )
        }
    }

    if (clip != null) {
        if (clip.mediaType == TimelineMediaType.PHOTO) {
            Text(
                text = "Photo Duration: ${"%.1f".format(clip.sourceDurationMs / 1000f)}s (${clip.label})",
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite,
            )
            Slider(
                value = clip.sourceDurationMs.toFloat(),
                onValueChange = { vm.setPhotoDuration(clip.id, it.toLong()) },
                valueRange = 800f..15_000f,
                colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = SignalRed),
            )
        } else {
            val maxSrc = clip.sourceDurationMs.coerceAtLeast(1_000L).toFloat()
            Text(
                text = "Trim In/Out: ${VideoTimelineEngine.formatTimecode(clip.trimStartMs)} – ${VideoTimelineEngine.formatTimecode(clip.trimEndMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite,
            )
            RangeSlider(
                value = clip.trimStartMs.toFloat().coerceIn(0f, maxSrc - 300f)..
                    clip.trimEndMs.toFloat().coerceIn(300f, maxSrc),
                onValueChange = { range ->
                    vm.trimSelectedClip(range.start.toLong(), range.endInclusive.toLong())
                },
                valueRange = 0f..maxSrc,
                colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = SignalRed),
            )
        }
    }
}

@Composable
private fun AudioMixerPanel(
    state: VideoEditorUiState,
    vm: VideoEditorViewModel,
    availableTracks: List<MusicTrack>,
    onPickAudioFile: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onPickAudioFile,
            colors = ButtonDefaults.buttonColors(containerColor = CharcoalElevated, contentColor = PureWhite),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.testTag("editor_import_audio_button"),
        ) {
            Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Device Audio", fontSize = 12.sp)
        }
        if (state.project.audioTrack != null) {
            OutlinedButton(
                onClick = { vm.removeAttachedAudio() },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = SignalRed, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Remove", fontSize = 12.sp, color = SignalRed)
            }
        }
    }

    state.project.audioTrack?.let { audio ->
        Text(
            text = "Music Volume (${audio.title}): ${(audio.volume * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = PureWhite,
        )
        Slider(
            value = audio.volume,
            onValueChange = { vm.updateAudioVolume(it) },
            valueRange = 0f..1.2f,
            colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = SignalRed),
        )
    }

    state.selectedClip?.let { clip ->
        Text(
            text = "Original Clip Volume (${clip.label}): ${if (clip.isMuted) "Muted" else "${(clip.volume * 100).toInt()}%"}",
            style = MaterialTheme.typography.labelMedium,
            color = MutedAsh,
        )
        Slider(
            value = if (clip.isMuted) 0f else clip.volume,
            onValueChange = { v -> vm.updateSelectedClipAudio(v, v <= 0.02f) },
            valueRange = 0f..1.3f,
            colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = PureWhite),
        )
    }

    Text("AM Studio Music Catalog", style = MaterialTheme.typography.labelMedium, color = PureWhite)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(availableTracks, key = { it.id }) { track ->
            val selected = state.project.audioTrack?.trackId == track.id
            Surface(
                color = if (selected) SignalRed else CharcoalElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .border(1.dp, if (selected) PureWhite else GraphiticBorder, RoundedCornerShape(10.dp))
                    .clickable { vm.attachMusicTrack(track) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = PureWhite, modifier = Modifier.size(14.dp))
                    Column {
                        Text(track.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                        Text("${track.artist} • ${track.bpm} BPM", fontSize = 10.sp, color = PureWhite.copy(alpha = 0.78f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextAndCaptionsPanel(
    state: VideoEditorUiState,
    vm: VideoEditorViewModel,
) {
    var draftText by remember { mutableStateOf("") }
    var draftStyle by remember { mutableStateOf(TextOverlayStyle.CRIMSON_BANNER) }
    var draftAnim by remember { mutableStateOf(TextAnimationPreset.FADE_UP) }
    var isCaption by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draftText,
            onValueChange = { draftText = it },
            placeholder = { Text(if (isCaption) "Add subtitle caption..." else "Add title text...", fontSize = 13.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("editor_text_input"),
        )
        Button(
            onClick = {
                vm.addTextOverlay(draftText, draftStyle, isCaption, draftAnim)
                draftText = ""
            },
            colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("editor_add_text_button"),
        ) {
            Text("Add")
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            selected = isCaption,
            onClick = { isCaption = !isCaption },
            label = { Text(if (isCaption) "Mode: Caption" else "Mode: Title") },
        )
        TextOverlayStyle.entries.forEach { st ->
            FilterChip(
                selected = draftStyle == st,
                onClick = { draftStyle = st },
                label = { Text(st.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SignalRed,
                    selectedLabelColor = PureWhite,
                ),
            )
        }
    }

    Text("Text Animation Preset", fontSize = 11.sp, color = MutedAsh)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(TextAnimationPreset.entries, key = { it.name }) { anim ->
            val currentAnim = state.selectedOverlay?.animationPreset ?: draftAnim
            FilterChip(
                selected = currentAnim == anim,
                onClick = {
                    draftAnim = anim
                    state.selectedOverlay?.let { sel ->
                        vm.updateOverlay(sel.id) { it.copy(animationPreset = anim) }
                    }
                },
                label = { Text(anim.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PureWhite,
                    selectedLabelColor = ObsidianBlack,
                ),
            )
        }
    }

    state.selectedOverlay?.let { selected ->
        val total = state.totalDurationMs.coerceAtLeast(1_000L).toFloat()
        Surface(
            color = CharcoalElevated,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Editing: \"${selected.text}\" (Drag on preview)",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { vm.removeOverlay(selected.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete text", tint = SignalRed)
                    }
                }
                Text("Size: ${selected.fontSizeSp.toInt()}sp", fontSize = 11.sp, color = MutedAsh)
                Slider(
                    value = selected.fontSizeSp,
                    onValueChange = { sz -> vm.updateOverlay(selected.id) { it.copy(fontSizeSp = sz) } },
                    valueRange = 14f..36f,
                    colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = SignalRed),
                )
                Text(
                    text = "Visible: ${VideoTimelineEngine.formatTimecode(selected.startMs)} – ${VideoTimelineEngine.formatTimecode(selected.endMs)}",
                    fontSize = 11.sp,
                    color = MutedAsh,
                )
                RangeSlider(
                    value = selected.startMs.toFloat().coerceIn(0f, total - 300f)..
                        selected.endMs.toFloat().coerceIn(300f, total),
                    onValueChange = { rng ->
                        vm.updateOverlay(selected.id) {
                            it.copy(startMs = rng.start.toLong(), endMs = rng.endInclusive.toLong().coerceAtLeast(rng.start.toLong() + 300L))
                        }
                    },
                    valueRange = 0f..total,
                    colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = SignalRed),
                )
            }
        }
    }
}

@Composable
private fun FiltersAndColorPanel(
    state: VideoEditorUiState,
    vm: VideoEditorViewModel,
) {
    var applyAll by remember { mutableStateOf(true) }
    val clip = state.selectedClip

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Color Grade & Effects", style = MaterialTheme.typography.labelLarge, color = PureWhite)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Apply All", fontSize = 12.sp, color = MutedAsh)
            Switch(checked = applyAll, onCheckedChange = { applyAll = it })
        }
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(VideoFilterPreset.entries, key = { it.name }) { preset ->
            val selected = clip?.filterPreset == preset
            FilterChip(
                selected = selected,
                onClick = { vm.applyFilterPreset(preset, applyAll) },
                label = { Text(preset.displayName) },
                leadingIcon = if (selected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SignalRed,
                    selectedLabelColor = PureWhite,
                    selectedLeadingIconColor = PureWhite,
                ),
            )
        }
    }

    if (clip != null) {
        AdjustmentSlider("Brightness", clip.brightness, -0.35f..0.35f) {
            vm.updateClipAdjustments(it, clip.contrast, clip.saturation, clip.vignette)
        }
        AdjustmentSlider("Contrast", clip.contrast, 0.5f..1.75f) {
            vm.updateClipAdjustments(clip.brightness, it, clip.saturation, clip.vignette)
        }
        AdjustmentSlider("Saturation", clip.saturation, 0f..1.8f) {
            vm.updateClipAdjustments(clip.brightness, clip.contrast, it, clip.vignette)
        }
        AdjustmentSlider("Vignette", clip.vignette, 0f..0.7f) {
            vm.updateClipAdjustments(clip.brightness, clip.contrast, clip.saturation, it)
        }
    }
}

@Composable
private fun TransitionsPanel(
    state: VideoEditorUiState,
    vm: VideoEditorViewModel,
) {
    val clip = state.selectedClip ?: return
    Text(
        text = "Outgoing Transition from \"${clip.label}\"",
        style = MaterialTheme.typography.labelLarge,
        color = PureWhite,
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ClipTransitionType.entries, key = { it.name }) { type ->
            val selected = clip.transitionOut == type
            FilterChip(
                selected = selected,
                onClick = { vm.setClipTransition(type, clip.transitionDurationMs) },
                label = { Text(type.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SignalRed,
                    selectedLabelColor = PureWhite,
                ),
            )
        }
    }
    Text(
        text = "Transition Duration: ${"%.2f".format(clip.transitionDurationMs / 1000f)}s",
        style = MaterialTheme.typography.labelMedium,
        color = MutedAsh,
    )
    Slider(
        value = clip.transitionDurationMs.toFloat(),
        onValueChange = { vm.setClipTransition(clip.transitionOut, it.toLong()) },
        valueRange = 200f..1_400f,
        colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = SignalRed),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeedPanel(
    state: VideoEditorUiState,
    vm: VideoEditorViewModel,
) {
    val clip = state.selectedClip ?: return
    Text(
        text = "Playback Speed (${clip.label}): ${"%.2f".format(clip.speed)}x",
        style = MaterialTheme.typography.labelLarge,
        color = PureWhite,
    )
    val presets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        presets.forEach { spd ->
            val selected = kotlin.math.abs(clip.speed - spd) < 0.04f
            FilterChip(
                selected = selected,
                onClick = { vm.setClipSpeed(spd) },
                label = { Text("${spd}x") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SignalRed,
                    selectedLabelColor = PureWhite,
                ),
            )
        }
    }
    Slider(
        value = clip.speed,
        onValueChange = { vm.setClipSpeed((it * 20).toInt() / 20f) },
        valueRange = 0.25f..3.0f,
        colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = SignalRed),
    )
}

@Composable
private fun CropAndRotatePanel(
    state: VideoEditorUiState,
    vm: VideoEditorViewModel,
) {
    val clip = state.selectedClip ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { vm.rotateClip90Degrees() },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("editor_rotate_90_button"),
        ) {
            Icon(Icons.Filled.Rotate90DegreesCw, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Rotate ${clip.rotationDegrees.toInt()}°", color = PureWhite, fontSize = 12.sp)
        }
        OutlinedButton(
            onClick = { vm.toggleFlipHorizontal() },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("editor_flip_h_button"),
        ) {
            Icon(Icons.Filled.Flip, contentDescription = null, tint = if (clip.flipHorizontal) SignalRed else PureWhite, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (clip.flipHorizontal) "Flipped" else "Mirror", color = PureWhite, fontSize = 12.sp)
        }
    }

    Text("Clip Crop Frame", style = MaterialTheme.typography.labelMedium, color = PureWhite)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(CropPreset.entries, key = { it.name }) { preset ->
            FilterChip(
                selected = clip.cropPreset == preset,
                onClick = { vm.setClipCropPreset(preset) },
                label = { Text(preset.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SignalRed,
                    selectedLabelColor = PureWhite,
                ),
            )
        }
    }

    AdjustmentSlider("Zoom (${"%.2f".format(clip.zoomScale)}x)", clip.zoomScale, 1f..2.2f) {
        vm.setClipZoomAndPan(it, clip.panX, clip.panY)
    }
    AdjustmentSlider("Pan Horizontal", clip.panX, -0.35f..0.35f) {
        vm.setClipZoomAndPan(clip.zoomScale, it, clip.panY)
    }
    AdjustmentSlider("Pan Vertical", clip.panY, -0.35f..0.35f) {
        vm.setClipZoomAndPan(clip.zoomScale, clip.panX, it)
    }
}

@Composable
private fun TemplatesPanel(
    state: VideoEditorUiState,
    vm: VideoEditorViewModel,
    availableTracks: List<MusicTrack>,
) {
    Text("Ready-Made Video Templates (${state.studioTemplates.size})", style = MaterialTheme.typography.labelLarge, color = PureWhite)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(state.studioTemplates, key = { it.id }) { tpl ->
            Surface(
                color = CharcoalElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(210.dp)
                    .border(1.dp, GraphiticBorder, RoundedCornerShape(12.dp))
                    .clickable { vm.applyTemplatePreset(tpl, availableTracks) }
                    .testTag("apply_studio_template_${tpl.id}"),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SignalRed, modifier = Modifier.size(15.dp))
                        Text(tpl.category.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SignalRed)
                    }
                    Text(tpl.title, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Text(tpl.description, fontSize = 11.sp, color = MutedAsh, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${tpl.aspectRatio.label} • ${tpl.bpmSync} BPM • ${tpl.filterPreset.displayName}", fontSize = 10.sp, color = PureWhite)
                }
            }
        }
    }
}

@Composable
private fun SavedProjectsPanel(
    state: VideoEditorUiState,
    vm: VideoEditorViewModel,
) {
    val formatter = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { vm.saveCurrentProject() },
            colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("editor_save_project_btn"),
        ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text("Save Project", fontSize = 12.sp)
        }
        OutlinedButton(
            onClick = { vm.createNewProject() },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("editor_new_project_btn"),
        ) {
            Icon(Icons.Filled.NoteAdd, contentDescription = null, tint = PureWhite, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text("New Draft", fontSize = 12.sp, color = PureWhite)
        }
    }

    if (state.savedProjects.isEmpty()) {
        Text("No saved projects yet — tap Save Project to keep a draft locally.", fontSize = 12.sp, color = MutedAsh)
    } else {
        state.savedProjects.forEach { proj ->
            val isCurrent = proj.id == state.project.id
            Surface(
                color = if (isCurrent) Color(0xFF231316) else CharcoalElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (isCurrent) SignalRed else GraphiticBorder, RoundedCornerShape(10.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(proj.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                        Text(
                            "${proj.clips.size} clips • ${proj.aspectRatio.label} • ${formatter.format(Date(proj.updatedAtMillis))}",
                            fontSize = 11.sp,
                            color = MutedAsh,
                        )
                    }
                    OutlinedButton(
                        onClick = { vm.loadProject(proj) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text("Load", fontSize = 11.sp, color = PureWhite)
                    }
                    IconButton(onClick = { vm.deleteSavedProject(proj.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete project", tint = SignalRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdjustmentSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, fontSize = 11.sp, color = MutedAsh, modifier = Modifier.width(105.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = SignalRed),
            modifier = Modifier.weight(1f).height(26.dp),
        )
    }
}

@Composable
private fun SmallToolActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color = PureWhite,
    onClick: () -> Unit,
) {
    Surface(
        color = CharcoalElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .border(1.dp, GraphiticBorder, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
            Text(label, fontSize = 11.sp, color = tint, fontWeight = FontWeight.Medium)
        }
    }
}
