package com.example.videoeditor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.MatrixTransformation
import androidx.media3.common.OverlaySettings
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

@UnstableApi
class Media3VideoExporter(private val appContext: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressPollingRunnable: Runnable? = null

    fun exportProjectToMp4(
        project: VideoProjectDraft,
        quality: VideoExportQuality,
        saveToGallery: Boolean,
        onProgress: (VideoExportState.Exporting) -> Unit,
        onComplete: (VideoExportState) -> Unit,
    ) {
        if (project.clips.isEmpty()) {
            onComplete(VideoExportState.Error("Add at least one video or photo clip before exporting."))
            return
        }

        cancelExport()
        onProgress(VideoExportState.Exporting(2, "Preparing timeline assets..."))

        val exportsDir = File(appContext.filesDir, "video_exports").apply { mkdirs() }
        val cacheDir = File(appContext.cacheDir, "video_editor_cache").apply { mkdirs() }
        val safeTitle = project.title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "am_studio_cut" }
        val outputFileName = "${safeTitle}_${System.currentTimeMillis()}.mp4"
        val outputFile = File(exportsDir, outputFileName)
        if (outputFile.exists()) outputFile.delete()

        runCatching {
            val (outWidth, outHeight) = computeTargetResolution(project.aspectRatio, quality)
            val editedClips = project.clips.mapIndexed { idx, clip ->
                buildEditedMediaItem(
                    clip = clip,
                    clipIndex = idx,
                    cacheDir = cacheDir,
                    outWidth = outWidth,
                    outHeight = outHeight,
                )
            }

            val videoSequence = EditedMediaItemSequence.withAudioAndVideoFrom(editedClips)

            val sequences = mutableListOf(videoSequence)
            val audioAttachment = project.audioTrack
            if (audioAttachment != null && !audioAttachment.audioUri.isNullOrBlank()) {
                val clipStart = audioAttachment.clipStartMs.coerceAtLeast(0L)
                val clipEnd = audioAttachment.clipEndMs.coerceAtLeast(clipStart + 500L)
                val bgMediaItem = MediaItem.Builder()
                    .setUri(Uri.parse(audioAttachment.audioUri))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clipStart)
                            .setEndPositionMs(clipEnd)
                            .build()
                    )
                    .build()
                val bgAudioProcessors = buildList<AudioProcessor> {
                    if (abs(audioAttachment.volume - 1f) > 0.02f) {
                        add(createGainProcessor(audioAttachment.volume))
                    }
                }
                val bgItem = EditedMediaItem.Builder(bgMediaItem)
                    .setRemoveVideo(true)
                    .setEffects(Effects(bgAudioProcessors, emptyList()))
                    .build()
                val bgSequence = EditedMediaItemSequence.withAudioFrom(listOf(bgItem))
                    .buildUpon()
                    .setIsLooping(true)
                    .build()
                sequences += bgSequence
            }

            val compositionVideoEffects = mutableListOf<Effect>(
                Presentation.createForWidthAndHeight(
                    outWidth,
                    outHeight,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP,
                )
            )
            if (project.textOverlays.isNotEmpty() || project.clips.any { it.transitionOut != ClipTransitionType.NONE }) {
                val overlay = TimelineCompositionOverlay(
                    project = project,
                    width = outWidth,
                    height = outHeight,
                )
                compositionVideoEffects += OverlayEffect(listOf<TextureOverlay>(overlay))
            }

            val composition = Composition.Builder(sequences)
                .setEffects(Effects(emptyList(), compositionVideoEffects))
                .build()

            val encoderFactory = DefaultEncoderFactory.Builder(appContext)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(quality.bitrateBps)
                        .build()
                )
                .build()

            val transformer = Transformer.Builder(appContext)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(
                    object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            stopProgressPolling()
                            activeTransformer = null
                            val galleryUri = if (saveToGallery && outputFile.exists()) {
                                saveMp4ToGallery(outputFile, outputFileName)
                            } else {
                                null
                            }
                            onComplete(
                                VideoExportState.Success(
                                    filePath = outputFile.absolutePath,
                                    fileName = outputFileName,
                                    fileSizeBytes = outputFile.length().coerceAtLeast(exportResult.fileSizeBytes),
                                    durationMs = exportResult.durationMs.takeIf { it > 0 }
                                        ?: VideoTimelineEngine.totalDurationMs(project),
                                    galleryUriString = galleryUri?.toString(),
                                )
                            )
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException,
                        ) {
                            stopProgressPolling()
                            activeTransformer = null
                            val reason = exportException.localizedMessage
                                ?: exportException.errorCodeName
                            onComplete(
                                VideoExportState.Error(
                                    "MP4 export failed ($reason). Emulators or devices without hardware H.264/GL support may limit complex compositions."
                                )
                            )
                        }
                    }
                )
                .build()

            activeTransformer = transformer
            onProgress(VideoExportState.Exporting(5, "Encoding H.264 / AAC MP4..."))
            mainHandler.post {
                runCatching {
                    transformer.start(composition, outputFile.absolutePath)
                    startProgressPolling(transformer, onProgress)
                }.onFailure { err ->
                    stopProgressPolling()
                    activeTransformer = null
                    onComplete(VideoExportState.Error(err.localizedMessage ?: "Failed to start Media3 Transformer."))
                }
            }
        }.onFailure { err ->
            stopProgressPolling()
            activeTransformer = null
            onComplete(VideoExportState.Error(err.localizedMessage ?: "Unable to configure MP4 export pipeline."))
        }
    }

    fun cancelExport() {
        stopProgressPolling()
        mainHandler.post {
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
        }
    }

    fun getShareableContentUri(filePath: String): Uri? {
        val file = File(filePath)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file,
            )
        }.getOrNull()
    }

    private fun startProgressPolling(
        transformer: Transformer,
        onProgress: (VideoExportState.Exporting) -> Unit,
    ) {
        val progressHolder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = runCatching { transformer.getProgress(progressHolder) }
                    .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = progressHolder.progress.coerceIn(5, 99)
                    onProgress(
                        VideoExportState.Exporting(
                            progressPercent = pct,
                            stageLabel = if (pct < 85) "Encoding H.264 video frames ($pct%)..." else "Muxing AAC audio & MP4 container ($pct%)...",
                        )
                    )
                }
                mainHandler.postDelayed(this, 180L)
            }
        }
        progressPollingRunnable = runnable
        mainHandler.postDelayed(runnable, 180L)
    }

    private fun stopProgressPolling() {
        progressPollingRunnable?.let { mainHandler.removeCallbacks(it) }
        progressPollingRunnable = null
    }

    private fun buildEditedMediaItem(
        clip: VideoClipItem,
        clipIndex: Int,
        cacheDir: File,
        outWidth: Int,
        outHeight: Int,
    ): EditedMediaItem {
        val resolvedUri = resolveClipUri(clip, clipIndex, cacheDir)
        val itemBuilder = MediaItem.Builder().setUri(resolvedUri)

        if (clip.mediaType == TimelineMediaType.PHOTO) {
            itemBuilder.setImageDurationMs(clip.trimmedSourceDurationMs.coerceAtLeast(500L))
        } else {
            itemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 300L))
                    .build()
            )
        }

        val videoEffects = mutableListOf<Effect>()

        // Rotation & horizontal flip
        val totalRotation = clip.rotationDegrees % 360f
        if (abs(totalRotation) > 0.5f || clip.flipHorizontal || abs(clip.zoomScale - 1f) > 0.02f) {
            val scaleX = (if (clip.flipHorizontal) -1f else 1f) * clip.zoomScale
            val scaleY = clip.zoomScale
            videoEffects += ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(totalRotation)
                .setScale(scaleX, scaleY)
                .build()
        }

        // Pan / Zoom matrix shift when zoomed in
        if (abs(clip.panX) > 0.01f || abs(clip.panY) > 0.01f) {
            val tx = clip.panX.coerceIn(-0.45f, 0.45f)
            val ty = clip.panY.coerceIn(-0.45f, 0.45f)
            videoEffects += MatrixTransformation {
                Matrix().apply { postTranslate(tx, ty) }
            }
        }

        // Crop ratio preset (normalized NDC bounds [-1f, 1f])
        clip.cropPreset.ratioOrNull?.let { targetRatio ->
            val frameRatio = outWidth.toFloat() / outHeight.toFloat().coerceAtLeast(1f)
            if (abs(targetRatio - frameRatio) > 0.05f) {
                if (targetRatio > frameRatio) {
                    val hFrac = (frameRatio / targetRatio).coerceIn(0.3f, 1f)
                    videoEffects += androidx.media3.effect.Crop(-1f, 1f, -hFrac, hFrac)
                } else {
                    val wFrac = (targetRatio / frameRatio).coerceIn(0.3f, 1f)
                    videoEffects += androidx.media3.effect.Crop(-wFrac, wFrac, -1f, 1f)
                }
            }
        }

        // Color grading & filters
        val sat = clip.saturation.coerceIn(0f, 2f)
        if (sat <= 0.05f) {
            videoEffects += RgbFilter.createGrayscaleFilter()
        } else if (abs(sat - 1f) > 0.04f) {
            val satDelta = ((sat - 1f) * 100f).coerceIn(-100f, 100f)
            videoEffects += HslAdjustment.Builder()
                .adjustSaturation(satDelta)
                .build()
        }

        if (clip.filterPreset == VideoFilterPreset.CRIMSON_CINEMA) {
            videoEffects += RgbAdjustment.Builder()
                .setRedScale(1.18f)
                .setGreenScale(0.92f)
                .setBlueScale(0.90f)
                .build()
        } else if (clip.filterPreset == VideoFilterPreset.VINTAGE_WARM) {
            videoEffects += RgbAdjustment.Builder()
                .setRedScale(1.12f)
                .setGreenScale(1.04f)
                .setBlueScale(0.86f)
                .build()
        }

        val combinedContrast = (clip.contrast - 1f).coerceIn(-0.6f, 0.8f)
        if (abs(combinedContrast) > 0.03f) {
            videoEffects += Contrast(combinedContrast)
        }

        if (abs(clip.brightness) > 0.03f) {
            val scale = (1f + clip.brightness).coerceIn(0.4f, 1.8f)
            videoEffects += RgbAdjustment.Builder()
                .setRedScale(scale)
                .setGreenScale(scale)
                .setBlueScale(scale)
                .build()
        }

        // Speed effect
        val audioProcessors = mutableListOf<AudioProcessor>()
        val clampedSpeed = clip.speed.coerceIn(0.25f, 3f)
        if (abs(clampedSpeed - 1f) > 0.02f) {
            videoEffects += SpeedChangeEffect(clampedSpeed)
            if (clip.mediaType == TimelineMediaType.VIDEO && !clip.isMuted) {
                audioProcessors += SonicAudioProcessor().apply { setSpeed(clampedSpeed) }
            }
        }

        if (clip.mediaType == TimelineMediaType.VIDEO && !clip.isMuted && abs(clip.volume - 1f) > 0.03f) {
            audioProcessors += createGainProcessor(clip.volume)
        }

        val editedBuilder = EditedMediaItem.Builder(itemBuilder.build())
            .setEffects(Effects(audioProcessors, videoEffects))
        if (clip.mediaType == TimelineMediaType.PHOTO) {
            editedBuilder.setFrameRate(30).setRemoveAudio(true)
        } else if (clip.isMuted || clip.volume <= 0.02f) {
            editedBuilder.setRemoveAudio(true)
        }
        return editedBuilder.build()
    }

    private fun resolveClipUri(clip: VideoClipItem, index: Int, cacheDir: File): Uri {
        if (!clip.mediaUri.isNullOrBlank()) {
            return Uri.parse(clip.mediaUri)
        }
        val resId = clip.mediaResFallback ?: R.drawable.img_feed_cinema
        val tempFile = File(cacheDir, "sample_clip_${resId}_$index.png")
        if (!tempFile.exists() || tempFile.length() == 0L) {
            val bmp = BitmapFactory.decodeResource(appContext.resources, resId)
            FileOutputStream(tempFile).use { fos ->
                bmp?.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bmp?.recycle()
        }
        return Uri.fromFile(tempFile)
    }

    private fun createGainProcessor(gain: Float): ChannelMixingAudioProcessor {
        val g = gain.coerceIn(0f, 1.5f)
        val processor = ChannelMixingAudioProcessor()
        processor.putChannelMixingMatrix(
            ChannelMixingMatrix(
                2,
                2,
                floatArrayOf(g, 0f, 0f, g),
            )
        )
        processor.putChannelMixingMatrix(
            ChannelMixingMatrix(
                1,
                1,
                floatArrayOf(g),
            )
        )
        return processor
    }

    private fun computeTargetResolution(
        aspectRatio: VideoAspectRatio,
        quality: VideoExportQuality,
    ): Pair<Int, Int> {
        val scale = if (quality == VideoExportQuality.FHD_1080P) 1.5f else 1f
        val w = (((aspectRatio.exportWidth * scale).toInt()) / 2) * 2
        val h = (((aspectRatio.exportHeight * scale).toInt()) / 2) * 2
        return w to h
    }

    private fun saveMp4ToGallery(sourceFile: File, displayName: String): Uri? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/AMStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                null
            }
        }.getOrNull()
    }
}

/**
 * Dynamic frame overlay rendering timed text captions + transition dip/flash effects across the entire composition.
 */
@UnstableApi
private class TimelineCompositionOverlay(
    private val project: VideoProjectDraft,
    private val width: Int,
    private val height: Int,
) : BitmapOverlay() {

    private val overlayBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(overlayBitmap)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 6f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val overlaySettings: OverlaySettings = StaticOverlaySettings.Builder()
        .setOverlayFrameAnchor(0f, 0f)
        .setBackgroundFrameAnchor(0f, 0f)
        .build()

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val currentMs = presentationTimeUs / 1000L
        canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)

        // Render transition fade / crimson flash at clip cut boundary
        val activeSlice = VideoTimelineEngine.findActiveClipAt(project, currentMs)
        if (activeSlice != null && activeSlice.activeTransitionFraction > 0f) {
            val f = activeSlice.activeTransitionFraction
            when (activeSlice.activeTransitionType) {
                ClipTransitionType.DIP_BLACK, ClipTransitionType.CROSSFADE -> {
                    bgPaint.color = Color.argb((f * 220f).toInt().coerceIn(0, 255), 5, 5, 5)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
                }
                ClipTransitionType.CRIMSON_FLASH -> {
                    bgPaint.color = Color.argb((f * 185f).toInt().coerceIn(0, 255), 255, 59, 48)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
                }
                else -> Unit
            }
        }

        // Render timed text/caption overlays
        val activeTexts = VideoTimelineEngine.findActiveTextOverlays(project, currentMs)
        val densityScale = (width / 360f).coerceIn(1.2f, 3.5f)
        activeTexts.forEach { item ->
            val elapsedMs = (currentMs - item.startMs).coerceAtLeast(0L)
            val entryProgress = (elapsedMs / 480f).coerceIn(0f, 1f)
            val renderedText = if (item.animationPreset == TextAnimationPreset.TYPEWRITER) {
                val len = ((elapsedMs / 55L).toInt() + 1).coerceIn(1, item.text.length.coerceAtLeast(1))
                item.text.take(len)
            } else {
                item.text
            }

            val slideShift = if (item.animationPreset == TextAnimationPreset.SLIDE_IN_LEFT) {
                -(1f - entryProgress) * (width * 0.16f)
            } else 0f
            val liftShift = if (item.animationPreset == TextAnimationPreset.FADE_UP) {
                (1f - entryProgress) * (height * 0.04f)
            } else 0f
            val scaleFactor = when (item.animationPreset) {
                TextAnimationPreset.BOUNCE_POP -> if (entryProgress < 0.7f) 0.55f + entryProgress * 0.85f else 1.15f - (entryProgress - 0.7f) * 0.5f
                TextAnimationPreset.PULSE_GLOW -> 1f + 0.07f * kotlin.math.sin(elapsedMs / 140f)
                else -> 1f
            }
            val alphaMult = when (item.animationPreset) {
                TextAnimationPreset.FADE_UP, TextAnimationPreset.CINEMATIC_TRACKING -> entryProgress
                else -> 1f
            }

            val px = item.normalizedX.coerceIn(0.1f, 0.9f) * width + slideShift
            val py = item.normalizedY.coerceIn(0.1f, 0.9f) * height + liftShift
            val sizePx = item.fontSizeSp * densityScale * scaleFactor
            textPaint.textSize = sizePx
            strokePaint.textSize = sizePx

            val textWidth = textPaint.measureText(renderedText)
            val padX = 24f * densityScale * 0.45f
            val padY = 14f * densityScale * 0.45f
            val metrics = textPaint.fontMetrics
            val box = RectF(
                px - textWidth / 2f - padX,
                py + metrics.ascent - padY,
                px + textWidth / 2f + padX,
                py + metrics.descent + padY,
            )
            val alphaInt = (255f * alphaMult).toInt().coerceIn(0, 255)

            when (item.style) {
                TextOverlayStyle.CRIMSON_BANNER -> {
                    bgPaint.color = Color.argb(alphaInt, 255, 59, 48)
                    canvas.drawRoundRect(box, 16f, 16f, bgPaint)
                    textPaint.color = Color.argb(alphaInt, 255, 255, 255)
                    canvas.drawText(renderedText, px, py, textPaint)
                }
                TextOverlayStyle.NOIR_BOX -> {
                    bgPaint.color = Color.argb((alphaMult * 215f).toInt().coerceIn(0, 255), 10, 10, 12)
                    canvas.drawRoundRect(box, 14f, 14f, bgPaint)
                    textPaint.color = Color.argb(alphaInt, 255, 255, 255)
                    canvas.drawText(renderedText, px, py, textPaint)
                }
                TextOverlayStyle.OUTLINE_BOLD -> {
                    strokePaint.color = Color.argb(alphaInt, 255, 59, 48)
                    canvas.drawText(renderedText, px, py, strokePaint)
                    textPaint.color = Color.argb(alphaInt, 255, 255, 255)
                    canvas.drawText(renderedText, px, py, textPaint)
                }
                TextOverlayStyle.CLASSIC_WHITE -> {
                    strokePaint.color = Color.argb((alphaMult * 180f).toInt().coerceIn(0, 255), 0, 0, 0)
                    canvas.drawText(renderedText, px, py, strokePaint)
                    textPaint.color = Color.argb(alphaInt, 255, 255, 255)
                    canvas.drawText(renderedText, px, py, textPaint)
                }
            }
        }
        return overlayBitmap
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = overlaySettings
}

suspend fun measureMediaDurationMs(context: Context, uriString: String, isVideo: Boolean): Long =
    withContext(Dispatchers.IO) {
        if (!isVideo) return@withContext 3_500L
        runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            retriever.setDataSource(context, Uri.parse(uriString))
            val durStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
            retriever.release()
            durStr?.toLongOrNull()?.coerceIn(800L, 600_000L) ?: 6_000L
        }.getOrDefault(6_000L)
    }
