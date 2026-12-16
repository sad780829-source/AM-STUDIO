package com.example.videoeditor

import com.example.R
import com.example.model.MusicTrack
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Pure Kotlin non-destructive video timeline manipulation engine and JSON project repository.
 * Safe to run in headless JVM unit tests with zero Android framework dependencies.
 */
object VideoTimelineEngine {

    fun createStarterProject(title: String = "AM Studio Cut #1"): VideoProjectDraft {
        val sampleClips = listOf(
            VideoClipItem(
                id = "clip_seed_1",
                label = "Scene 01 • Cinema",
                mediaUri = null,
                mediaResFallback = R.drawable.img_feed_cinema,
                mediaType = TimelineMediaType.PHOTO,
                sourceDurationMs = 3_500L,
                trimStartMs = 0L,
                trimEndMs = 3_500L,
                filterPreset = VideoFilterPreset.NOIR_35MM,
                transitionOut = ClipTransitionType.CROSSFADE,
                transitionDurationMs = 500L,
            ),
            VideoClipItem(
                id = "clip_seed_2",
                label = "Scene 02 • Architecture",
                mediaUri = null,
                mediaResFallback = R.drawable.img_feed_architecture,
                mediaType = TimelineMediaType.PHOTO,
                sourceDurationMs = 3_500L,
                trimStartMs = 0L,
                trimEndMs = 3_500L,
                filterPreset = VideoFilterPreset.NOIR_35MM,
                transitionOut = ClipTransitionType.CRIMSON_FLASH,
                transitionDurationMs = 450L,
            ),
        )
        return VideoProjectDraft(
            title = title,
            aspectRatio = VideoAspectRatio.PORTRAIT_9_16,
            clips = sampleClips,
            textOverlays = listOf(
                TextOverlayItem(
                    id = "txt_seed_1",
                    text = "AM STUDIO PRO CUT",
                    startMs = 300L,
                    endMs = 2_800L,
                    normalizedX = 0.5f,
                    normalizedY = 0.78f,
                    fontSizeSp = 22f,
                    style = TextOverlayStyle.CRIMSON_BANNER,
                ),
            ),
        )
    }

    fun totalDurationMs(project: VideoProjectDraft): Long {
        if (project.clips.isEmpty()) return 0L
        return project.clips.sumOf { it.effectiveDurationMs }
    }

    fun clipTimelineBounds(project: VideoProjectDraft): List<Pair<Long, Long>> {
        var cursor = 0L
        return project.clips.map { clip ->
            val start = cursor
            val end = cursor + clip.effectiveDurationMs
            cursor = end
            start to end
        }
    }

    fun findActiveClipAt(project: VideoProjectDraft, playheadMs: Long): ActiveClipSlice? {
        if (project.clips.isEmpty()) return null
        val total = totalDurationMs(project)
        val clampedMs = playheadMs.coerceIn(0L, (total - 1L).coerceAtLeast(0L))
        var cursor = 0L
        project.clips.forEachIndexed { index, clip ->
            val dur = clip.effectiveDurationMs
            val end = cursor + dur
            if (clampedMs < end || index == project.clips.lastIndex) {
                val localOffset = (clampedMs - cursor).coerceIn(0L, dur)
                val sourceDelta = (localOffset.toDouble() * clip.speed.toDouble()).toLong()
                val sourcePos = (clip.trimStartMs + sourceDelta)
                    .coerceIn(clip.trimStartMs, clip.trimEndMs)

                val transDur = clip.transitionDurationMs.coerceIn(150L, (dur / 2L).coerceAtLeast(150L))
                val remaining = (end - clampedMs).coerceAtLeast(0L)
                val transFraction = if (
                    index < project.clips.lastIndex &&
                    clip.transitionOut != ClipTransitionType.NONE &&
                    remaining < transDur
                ) {
                    (1f - (remaining.toFloat() / transDur.toFloat())).coerceIn(0f, 1f)
                } else {
                    0f
                }

                return ActiveClipSlice(
                    clipIndex = index,
                    clip = clip,
                    timelineStartMs = cursor,
                    timelineEndMs = end,
                    localOffsetMs = localOffset,
                    sourcePositionMs = sourcePos,
                    activeTransitionFraction = transFraction,
                    activeTransitionType = clip.transitionOut,
                )
            }
            cursor = end
        }
        return null
    }

    fun findActiveTextOverlays(project: VideoProjectDraft, playheadMs: Long): List<TextOverlayItem> {
        return project.textOverlays.filter { overlay ->
            playheadMs in overlay.startMs..overlay.endMs && overlay.text.isNotBlank()
        }
    }

    fun trimClip(
        project: VideoProjectDraft,
        clipId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long,
    ): VideoProjectDraft {
        val updated = project.clips.map { clip ->
            if (clip.id != clipId) {
                clip
            } else {
                val minLen = 300L
                val safeStart = newTrimStartMs.coerceIn(0L, (clip.sourceDurationMs - minLen).coerceAtLeast(0L))
                val safeEnd = newTrimEndMs.coerceIn(safeStart + minLen, clip.sourceDurationMs.coerceAtLeast(minLen))
                clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
            }
        }
        return project.copy(clips = updated, updatedAtMillis = System.currentTimeMillis())
    }

    fun splitClipAtPlayhead(
        project: VideoProjectDraft,
        playheadMs: Long,
    ): Pair<VideoProjectDraft, String?> {
        val active = findActiveClipAt(project, playheadMs) ?: return project to null
        val clip = active.clip
        val splitSourceMs = active.sourcePositionMs
        val minSegMs = 300L
        if (splitSourceMs - clip.trimStartMs < minSegMs || clip.trimEndMs - splitSourceMs < minSegMs) {
            return project to null
        }

        val firstHalf = clip.copy(
            trimEndMs = splitSourceMs,
        )
        val secondHalfId = "clip_${UUID.randomUUID().toString().take(8)}"
        val secondHalf = clip.copy(
            id = secondHalfId,
            label = "${clip.label.substringBefore(" (Pt")} (Pt 2)",
            trimStartMs = splitSourceMs,
            transitionOut = clip.transitionOut,
        )
        val newClips = buildList {
            project.clips.forEachIndexed { idx, existing ->
                if (idx == active.clipIndex) {
                    add(firstHalf.copy(transitionOut = ClipTransitionType.NONE))
                    add(secondHalf)
                } else {
                    add(existing)
                }
            }
        }
        return project.copy(
            clips = newClips,
            updatedAtMillis = System.currentTimeMillis(),
        ) to secondHalfId
    }

    fun moveClip(project: VideoProjectDraft, clipId: String, delta: Int): VideoProjectDraft {
        val index = project.clips.indexOfFirst { it.id == clipId }
        if (index < 0) return project
        val target = (index + delta).coerceIn(0, project.clips.lastIndex)
        if (target == index) return project
        val mutable = project.clips.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        return project.copy(clips = mutable, updatedAtMillis = System.currentTimeMillis())
    }

    fun duplicateClip(project: VideoProjectDraft, clipId: String): Pair<VideoProjectDraft, String?> {
        val index = project.clips.indexOfFirst { it.id == clipId }
        if (index < 0) return project to null
        val orig = project.clips[index]
        val copyId = "clip_${UUID.randomUUID().toString().take(8)}"
        val copyClip = orig.copy(
            id = copyId,
            label = "${orig.label} Copy",
        )
        val mutable = project.clips.toMutableList()
        mutable.add(index + 1, copyClip)
        return project.copy(clips = mutable, updatedAtMillis = System.currentTimeMillis()) to copyId
    }

    fun removeClip(project: VideoProjectDraft, clipId: String): VideoProjectDraft {
        val updated = project.clips.filterNot { it.id == clipId }
        val newTotal = updated.sumOf { it.effectiveDurationMs }
        val clampedOverlays = if (newTotal == 0L) {
            emptyList()
        } else {
            project.textOverlays.mapNotNull { ov ->
                val s = ov.startMs.coerceIn(0L, (newTotal - 200L).coerceAtLeast(0L))
                val e = ov.endMs.coerceIn(s + 200L, newTotal.coerceAtLeast(s + 200L))
                if (s >= newTotal) null else ov.copy(startMs = s, endMs = e)
            }
        }
        return project.copy(
            clips = updated,
            textOverlays = clampedOverlays,
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    fun updateClip(
        project: VideoProjectDraft,
        clipId: String,
        transform: (VideoClipItem) -> VideoClipItem,
    ): VideoProjectDraft {
        return project.copy(
            clips = project.clips.map { if (it.id == clipId) transform(it) else it },
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    fun applyFilterToAllClips(
        project: VideoProjectDraft,
        preset: VideoFilterPreset,
    ): VideoProjectDraft {
        return project.copy(
            clips = project.clips.map {
                it.copy(
                    filterPreset = preset,
                    brightness = preset.brightness,
                    contrast = preset.contrast,
                    saturation = preset.saturation,
                )
            },
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    fun applyTemplate(
        project: VideoProjectDraft,
        template: StudioTemplatePreset,
        availableTracks: List<MusicTrack>,
    ): VideoProjectDraft {
        val baseClips = if (project.clips.isNotEmpty()) {
            project.clips
        } else {
            createStarterProject(template.title).clips
        }

        val styledClips = baseClips.mapIndexed { idx, clip ->
            val targetDuration = template.clipDurationsMs[idx % template.clipDurationsMs.size]
            val targetSpeed = template.clipSpeeds[idx % template.clipSpeeds.size]
            val desiredSourceSpan = (targetDuration * targetSpeed).toLong().coerceAtLeast(600L)
            val newEnd = (clip.trimStartMs + desiredSourceSpan).coerceAtMost(clip.sourceDurationMs.coerceAtLeast(600L))
            clip.copy(
                trimEndMs = if (clip.mediaType == TimelineMediaType.PHOTO) targetDuration else newEnd,
                sourceDurationMs = if (clip.mediaType == TimelineMediaType.PHOTO) targetDuration.coerceAtLeast(clip.sourceDurationMs) else clip.sourceDurationMs,
                speed = targetSpeed,
                filterPreset = template.filterPreset,
                brightness = template.filterPreset.brightness,
                contrast = template.filterPreset.contrast,
                saturation = template.filterPreset.saturation,
                transitionOut = if (idx < baseClips.lastIndex) template.transition else ClipTransitionType.NONE,
            )
        }

        val updatedProj = project.copy(
            title = template.title,
            aspectRatio = template.aspectRatio,
            clips = styledClips,
            templateId = template.id,
            updatedAtMillis = System.currentTimeMillis(),
        )
        val totalMs = totalDurationMs(updatedProj).coerceAtLeast(2_000L)
        val matchedTrack = template.preferredTrackId?.let { tid ->
            availableTracks.find { it.id == tid }
        } ?: availableTracks.minByOrNull { kotlin.math.abs(it.bpm - template.bpmSync) }
        val audioAttachment = matchedTrack?.let { track ->
            AudioTrackAttachment(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                audioUri = track.audioUrl,
                clipStartMs = 0L,
                clipEndMs = totalMs.coerceAtMost(track.durationSec.toLong().coerceAtLeast(10L) * 1000L),
                volume = 0.85f,
            )
        } ?: project.audioTrack

        val overlays = listOf(
            TextOverlayItem(
                id = "txt_tpl_intro",
                text = template.introTitle,
                startMs = 200L,
                endMs = (totalMs * 0.45f).toLong().coerceAtLeast(1_200L),
                normalizedX = 0.5f,
                normalizedY = 0.72f,
                fontSizeSp = 24f,
                style = template.textStyle,
                animationPreset = template.textAnimation,
            ),
            TextOverlayItem(
                id = "txt_tpl_cap",
                text = template.subtitleCaption,
                startMs = (totalMs * 0.50f).toLong(),
                endMs = (totalMs - 200L).coerceAtLeast((totalMs * 0.50f).toLong() + 800L),
                normalizedX = 0.5f,
                normalizedY = 0.82f,
                fontSizeSp = 17f,
                style = TextOverlayStyle.NOIR_BOX,
                isCaption = true,
                animationPreset = TextAnimationPreset.FADE_UP,
            ),
        )

        return updatedProj.copy(
            textOverlays = overlays,
            audioTrack = audioAttachment,
        )
    }

    fun formatTimecode(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val tenths = (safe % 1000L) / 100L
        return "%02d:%02d.%d".format(minutes, seconds, tenths)
    }
}

object VideoProjectSerializer {

    fun toJson(project: VideoProjectDraft): String {
        val root = JSONObject()
        root.put("id", project.id)
        root.put("title", project.title)
        root.put("aspectRatio", project.aspectRatio.name)
        root.put("templateId", project.templateId ?: JSONObject.NULL)
        root.put("updatedAtMillis", project.updatedAtMillis)
        root.put("lastExportedMp4Path", project.lastExportedMp4Path ?: JSONObject.NULL)

        val clipsArr = JSONArray()
        project.clips.forEach { clip ->
            clipsArr.put(
                JSONObject().apply {
                    put("id", clip.id)
                    put("label", clip.label)
                    put("mediaUri", clip.mediaUri ?: JSONObject.NULL)
                    put("mediaResFallback", clip.mediaResFallback ?: JSONObject.NULL)
                    put("mediaType", clip.mediaType.name)
                    put("sourceDurationMs", clip.sourceDurationMs)
                    put("trimStartMs", clip.trimStartMs)
                    put("trimEndMs", clip.trimEndMs)
                    put("speed", clip.speed.toDouble())
                    put("rotationDegrees", clip.rotationDegrees.toDouble())
                    put("flipHorizontal", clip.flipHorizontal)
                    put("cropPreset", clip.cropPreset.name)
                    put("zoomScale", clip.zoomScale.toDouble())
                    put("panX", clip.panX.toDouble())
                    put("panY", clip.panY.toDouble())
                    put("isMuted", clip.isMuted)
                    put("volume", clip.volume.toDouble())
                    put("filterPreset", clip.filterPreset.name)
                    put("brightness", clip.brightness.toDouble())
                    put("contrast", clip.contrast.toDouble())
                    put("saturation", clip.saturation.toDouble())
                    put("vignette", clip.vignette.toDouble())
                    put("transitionOut", clip.transitionOut.name)
                    put("transitionDurationMs", clip.transitionDurationMs)
                },
            )
        }
        root.put("clips", clipsArr)

        val textArr = JSONArray()
        project.textOverlays.forEach { ov ->
            textArr.put(
                JSONObject().apply {
                    put("id", ov.id)
                    put("text", ov.text)
                    put("startMs", ov.startMs)
                    put("endMs", ov.endMs)
                    put("normalizedX", ov.normalizedX.toDouble())
                    put("normalizedY", ov.normalizedY.toDouble())
                    put("fontSizeSp", ov.fontSizeSp.toDouble())
                    put("style", ov.style.name)
                    put("isCaption", ov.isCaption)
                    put("animationPreset", ov.animationPreset.name)
                },
            )
        }
        root.put("textOverlays", textArr)

        val audioObj = project.audioTrack?.let { audio ->
            JSONObject().apply {
                put("trackId", audio.trackId)
                put("title", audio.title)
                put("artist", audio.artist)
                put("audioUri", audio.audioUri ?: JSONObject.NULL)
                put("startOffsetMs", audio.startOffsetMs)
                put("clipStartMs", audio.clipStartMs)
                put("clipEndMs", audio.clipEndMs)
                put("volume", audio.volume.toDouble())
                put("fadeIn", audio.fadeIn)
                put("fadeOut", audio.fadeOut)
            }
        }
        root.put("audioTrack", audioObj ?: JSONObject.NULL)
        return root.toString()
    }

    fun fromJson(json: String): VideoProjectDraft? {
        return runCatching {
            val root = JSONObject(json)
            val aspectRatio = VideoAspectRatio.entries.find {
                it.name == root.optString("aspectRatio")
            } ?: VideoAspectRatio.PORTRAIT_9_16

            val clips = mutableListOf<VideoClipItem>()
            val clipsArr = root.optJSONArray("clips") ?: JSONArray()
            for (i in 0 until clipsArr.length()) {
                val obj = clipsArr.getJSONObject(i)
                clips += VideoClipItem(
                    id = obj.getString("id"),
                    label = obj.optString("label", "Clip ${i + 1}"),
                    mediaUri = obj.optString("mediaUri").takeIf { !obj.isNull("mediaUri") && it.isNotBlank() },
                    mediaResFallback = if (obj.isNull("mediaResFallback")) null else obj.optInt("mediaResFallback"),
                    mediaType = TimelineMediaType.entries.find { it.name == obj.optString("mediaType") }
                        ?: TimelineMediaType.VIDEO,
                    sourceDurationMs = obj.optLong("sourceDurationMs", 5_000L),
                    trimStartMs = obj.optLong("trimStartMs", 0L),
                    trimEndMs = obj.optLong("trimEndMs", 5_000L),
                    speed = obj.optDouble("speed", 1.0).toFloat(),
                    rotationDegrees = obj.optDouble("rotationDegrees", 0.0).toFloat(),
                    flipHorizontal = obj.optBoolean("flipHorizontal", false),
                    cropPreset = CropPreset.entries.find { it.name == obj.optString("cropPreset") }
                        ?: CropPreset.FREE,
                    zoomScale = obj.optDouble("zoomScale", 1.0).toFloat(),
                    panX = obj.optDouble("panX", 0.0).toFloat(),
                    panY = obj.optDouble("panY", 0.0).toFloat(),
                    isMuted = obj.optBoolean("isMuted", false),
                    volume = obj.optDouble("volume", 1.0).toFloat(),
                    filterPreset = VideoFilterPreset.entries.find { it.name == obj.optString("filterPreset") }
                        ?: VideoFilterPreset.ORIGINAL,
                    brightness = obj.optDouble("brightness", 0.0).toFloat(),
                    contrast = obj.optDouble("contrast", 1.0).toFloat(),
                    saturation = obj.optDouble("saturation", 1.0).toFloat(),
                    vignette = obj.optDouble("vignette", 0.15).toFloat(),
                    transitionOut = ClipTransitionType.entries.find { it.name == obj.optString("transitionOut") }
                        ?: ClipTransitionType.NONE,
                    transitionDurationMs = obj.optLong("transitionDurationMs", 500L),
                )
            }

            val overlays = mutableListOf<TextOverlayItem>()
            val textArr = root.optJSONArray("textOverlays") ?: JSONArray()
            for (i in 0 until textArr.length()) {
                val obj = textArr.getJSONObject(i)
                overlays += TextOverlayItem(
                    id = obj.getString("id"),
                    text = obj.optString("text", ""),
                    startMs = obj.optLong("startMs", 0L),
                    endMs = obj.optLong("endMs", 2_000L),
                    normalizedX = obj.optDouble("normalizedX", 0.5).toFloat(),
                    normalizedY = obj.optDouble("normalizedY", 0.78).toFloat(),
                    fontSizeSp = obj.optDouble("fontSizeSp", 22.0).toFloat(),
                    style = TextOverlayStyle.entries.find { it.name == obj.optString("style") }
                        ?: TextOverlayStyle.CRIMSON_BANNER,
                    isCaption = obj.optBoolean("isCaption", false),
                    animationPreset = TextAnimationPreset.entries.find {
                        it.name == obj.optString("animationPreset")
                    } ?: TextAnimationPreset.FADE_UP,
                )
            }

            val audioObj = if (root.isNull("audioTrack")) null else root.optJSONObject("audioTrack")
            val audioTrack = audioObj?.let { a ->
                AudioTrackAttachment(
                    trackId = a.getString("trackId"),
                    title = a.optString("title", "Studio Audio"),
                    artist = a.optString("artist", "AM Studio"),
                    audioUri = a.optString("audioUri").takeIf { !a.isNull("audioUri") && it.isNotBlank() },
                    startOffsetMs = a.optLong("startOffsetMs", 0L),
                    clipStartMs = a.optLong("clipStartMs", 0L),
                    clipEndMs = a.optLong("clipEndMs", 60_000L),
                    volume = a.optDouble("volume", 0.85).toFloat(),
                    fadeIn = a.optBoolean("fadeIn", true),
                    fadeOut = a.optBoolean("fadeOut", true),
                )
            }

            VideoProjectDraft(
                id = root.getString("id"),
                title = root.optString("title", "Untitled AM Cut"),
                aspectRatio = aspectRatio,
                clips = clips,
                textOverlays = overlays,
                audioTrack = audioTrack,
                templateId = root.optString("templateId").takeIf { !root.isNull("templateId") && it.isNotBlank() },
                updatedAtMillis = root.optLong("updatedAtMillis", System.currentTimeMillis()),
                lastExportedMp4Path = root.optString("lastExportedMp4Path")
                    .takeIf { !root.isNull("lastExportedMp4Path") && it.isNotBlank() },
            )
        }.getOrNull()
    }
}

class LocalVideoProjectStore(private val projectsDir: File) {

    init {
        if (!projectsDir.exists()) {
            projectsDir.mkdirs()
        }
    }

    fun saveProject(project: VideoProjectDraft): VideoProjectDraft {
        val stamped = project.copy(updatedAtMillis = System.currentTimeMillis())
        val file = File(projectsDir, "${stamped.id}.json")
        file.writeText(VideoProjectSerializer.toJson(stamped), Charsets.UTF_8)
        return stamped
    }

    fun listProjects(): List<VideoProjectDraft> {
        val files = projectsDir.listFiles { file -> file.extension.equals("json", ignoreCase = true) }
            ?: return emptyList()
        return files.mapNotNull { file ->
            runCatching { VideoProjectSerializer.fromJson(file.readText(Charsets.UTF_8)) }.getOrNull()
        }.sortedByDescending { it.updatedAtMillis }
    }

    fun deleteProject(projectId: String) {
        val file = File(projectsDir, "$projectId.json")
        if (file.exists()) {
            file.delete()
        }
    }
}
