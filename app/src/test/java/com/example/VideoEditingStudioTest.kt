package com.example

import com.example.model.MusicTrack
import com.example.videoeditor.AudioTrackAttachment
import com.example.videoeditor.BuiltInStudioTemplates
import com.example.videoeditor.ClipTransitionType
import com.example.videoeditor.CropPreset
import com.example.videoeditor.LocalVideoProjectStore
import com.example.videoeditor.TextOverlayItem
import com.example.videoeditor.TextOverlayStyle
import com.example.videoeditor.TimelineMediaType
import com.example.videoeditor.VideoAspectRatio
import com.example.videoeditor.VideoClipItem
import com.example.videoeditor.VideoFilterPreset
import com.example.videoeditor.VideoProjectDraft
import com.example.videoeditor.VideoProjectSerializer
import com.example.videoeditor.VideoTimelineEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class VideoEditingStudioTest {

    @Test
    fun timelineDurationAndTrimRespectSpeedMultiplier() {
        val clip1 = VideoClipItem(
            id = "c1",
            label = "Intro",
            mediaType = TimelineMediaType.VIDEO,
            sourceDurationMs = 10_000L,
            trimStartMs = 2_000L,
            trimEndMs = 8_000L, // 6000ms trimmed
            speed = 2.0f,       // 3000ms effective
        )
        val clip2 = VideoClipItem(
            id = "c2",
            label = "Outro",
            mediaType = TimelineMediaType.PHOTO,
            sourceDurationMs = 2_000L,
            trimStartMs = 0L,
            trimEndMs = 2_000L,
            speed = 0.5f,       // 4000ms effective
        )
        val project = VideoProjectDraft(clips = listOf(clip1, clip2))

        assertEquals(3_000L, clip1.effectiveDurationMs)
        assertEquals(4_000L, clip2.effectiveDurationMs)
        assertEquals(7_000L, VideoTimelineEngine.totalDurationMs(project))

        val trimmed = VideoTimelineEngine.trimClip(project, "c1", 4_000L, 6_000L)
        assertEquals(1_000L, trimmed.clips.first().effectiveDurationMs)
    }

    @Test
    fun splitClipAtPlayheadCreatesTwoIndependentSegments() {
        val clip = VideoClipItem(
            id = "c1",
            label = "Action",
            mediaType = TimelineMediaType.VIDEO,
            sourceDurationMs = 8_000L,
            trimStartMs = 0L,
            trimEndMs = 8_000L,
            transitionOut = ClipTransitionType.CRIMSON_FLASH,
        )
        val project = VideoProjectDraft(clips = listOf(clip))
        val (splitProj, secondId) = VideoTimelineEngine.splitClipAtPlayhead(project, 3_000L)

        assertNotNull(secondId)
        assertEquals(2, splitProj.clips.size)
        assertEquals(0L, splitProj.clips[0].trimStartMs)
        assertEquals(3_000L, splitProj.clips[0].trimEndMs)
        assertEquals(ClipTransitionType.NONE, splitProj.clips[0].transitionOut)
        assertEquals(3_000L, splitProj.clips[1].trimStartMs)
        assertEquals(8_000L, splitProj.clips[1].trimEndMs)
        assertEquals(ClipTransitionType.CRIMSON_FLASH, splitProj.clips[1].transitionOut)
    }

    @Test
    fun mergeReorderDuplicateAndDeletePreserveValidTimeline() {
        val c1 = VideoClipItem(id = "c1", label = "One", sourceDurationMs = 3_000L, trimEndMs = 3_000L)
        val c2 = VideoClipItem(id = "c2", label = "Two", sourceDurationMs = 4_000L, trimEndMs = 4_000L)
        var proj = VideoProjectDraft(
            clips = listOf(c1, c2),
            textOverlays = listOf(TextOverlayItem(id = "t1", text = "Title", startMs = 0L, endMs = 6_000L)),
        )

        proj = VideoTimelineEngine.moveClip(proj, "c1", +1)
        assertEquals(listOf("c2", "c1"), proj.clips.map { it.id })

        val (dupProj, dupId) = VideoTimelineEngine.duplicateClip(proj, "c2")
        assertNotNull(dupId)
        assertEquals(3, dupProj.clips.size)

        val reduced = VideoTimelineEngine.removeClip(dupProj, "c1")
        assertEquals(2, reduced.clips.size)
    }

    @Test
    fun findActiveClipTransitionsAndTextOverlaysAtPlayhead() {
        val c1 = VideoClipItem(
            id = "c1",
            label = "First",
            sourceDurationMs = 2_000L,
            trimEndMs = 2_000L,
            transitionOut = ClipTransitionType.DIP_BLACK,
            transitionDurationMs = 500L,
        )
        val c2 = VideoClipItem(id = "c2", label = "Second", sourceDurationMs = 2_000L, trimEndMs = 2_000L)
        val proj = VideoProjectDraft(
            clips = listOf(c1, c2),
            textOverlays = listOf(
                TextOverlayItem(id = "t1", text = "Hello", startMs = 500L, endMs = 1_800L),
                TextOverlayItem(id = "t2", text = "Late", startMs = 2_500L, endMs = 3_800L),
            ),
        )

        val midTransition = VideoTimelineEngine.findActiveClipAt(proj, 1_750L)
        assertNotNull(midTransition)
        assertEquals("c1", midTransition!!.clip.id)
        assertEquals(ClipTransitionType.DIP_BLACK, midTransition.activeTransitionType)
        assertTrue(midTransition.activeTransitionFraction in 0.4f..0.6f)

        val activeTexts = VideoTimelineEngine.findActiveTextOverlays(proj, 1_000L)
        assertEquals(listOf("t1"), activeTexts.map { it.id })
    }

    @Test
    fun applyTemplateConfiguresFilterTransitionsOverlaysAndAudio() {
        val base = VideoTimelineEngine.createStarterProject()
        val tracks = listOf(
            MusicTrack(
                id = "trk_96",
                title = "Cinema Tape",
                artist = "AM Collective",
                genre = "Ambient",
                bpm = 96,
                durationSec = 30,
                usesCount = 12,
                audioUrl = "file:///tmp/cinema.wav",
            )
        )
        val tpl = BuiltInStudioTemplates.presets.first { it.bpmSync == 96 }
        val applied = VideoTimelineEngine.applyTemplate(base, tpl, tracks)

        assertEquals(tpl.title, applied.title)
        assertEquals(tpl.aspectRatio, applied.aspectRatio)
        assertTrue(applied.clips.all { it.filterPreset == tpl.filterPreset })
        assertTrue(applied.textOverlays.isNotEmpty())
        assertEquals("trk_96", applied.audioTrack?.trackId)
    }

    @Test
    fun jsonSerializationAndLocalStoreRoundtripPreserveAllEdits() {
        val tempDir = Files.createTempDirectory("am_video_proj_test").toFile()
        try {
            val store = LocalVideoProjectStore(tempDir)
            val original = VideoProjectDraft(
                id = "proj_roundtrip",
                title = "Noir Highlight",
                aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
                clips = listOf(
                    VideoClipItem(
                        id = "c1",
                        label = "Clip A",
                        mediaUri = "content://media/video/12",
                        mediaType = TimelineMediaType.VIDEO,
                        sourceDurationMs = 9_000L,
                        trimStartMs = 1_000L,
                        trimEndMs = 7_000L,
                        speed = 1.5f,
                        rotationDegrees = 90f,
                        flipHorizontal = true,
                        cropPreset = CropPreset.CINEMA_16_9,
                        filterPreset = VideoFilterPreset.CRIMSON_CINEMA,
                        transitionOut = ClipTransitionType.CRIMSON_FLASH,
                    )
                ),
                textOverlays = listOf(
                    TextOverlayItem(
                        id = "txt_1",
                        text = "NIGHT CUT",
                        startMs = 200L,
                        endMs = 2_400L,
                        style = TextOverlayStyle.OUTLINE_BOLD,
                    )
                ),
                audioTrack = AudioTrackAttachment(
                    trackId = "trk_1",
                    title = "Velvet Sub",
                    artist = "AM Bass",
                    audioUri = "https://example.com/audio.wav",
                    volume = 0.72f,
                ),
                lastExportedMp4Path = "/tmp/final.mp4",
            )

            store.saveProject(original)
            val loadedList = store.listProjects()
            assertEquals(1, loadedList.size)
            val restored = loadedList.first()

            assertEquals(original.id, restored.id)
            assertEquals(original.title, restored.title)
            assertEquals(VideoAspectRatio.LANDSCAPE_16_9, restored.aspectRatio)
            assertEquals(1, restored.clips.size)
            assertEquals(90f, restored.clips.first().rotationDegrees, 0.01f)
            assertTrue(restored.clips.first().flipHorizontal)
            assertEquals(CropPreset.CINEMA_16_9, restored.clips.first().cropPreset)
            assertEquals(VideoFilterPreset.CRIMSON_CINEMA, restored.clips.first().filterPreset)
            assertEquals("NIGHT CUT", restored.textOverlays.first().text)
            assertEquals(0.72f, restored.audioTrack?.volume ?: 0f, 0.01f)
            assertEquals("/tmp/final.mp4", restored.lastExportedMp4Path)

            store.deleteProject(original.id)
            assertTrue(store.listProjects().isEmpty())
            assertNull(VideoProjectSerializer.fromJson("{bad json"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun manifestUsesZeroBroadStoragePermissionsAndRegistersFileProvider() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        ).firstOrNull { it.exists() }
        assertNotNull("Expected AndroidManifest.xml to exist", manifestFile)
        val xml = manifestFile!!.readText()
        assertFalse(xml.contains("READ_EXTERNAL_STORAGE"))
        assertFalse(xml.contains("READ_MEDIA_VIDEO"))
        assertFalse(xml.contains("READ_MEDIA_IMAGES"))
        assertTrue(xml.contains("androidx.core.content.FileProvider"))
    }
}
