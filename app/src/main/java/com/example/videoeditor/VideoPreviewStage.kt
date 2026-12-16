package com.example.videoeditor

import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun VideoPreviewStage(
    project: VideoProjectDraft,
    playheadMs: Long,
    isPlaying: Boolean,
    selectedOverlayId: String?,
    onSelectOverlay: (String) -> Unit,
    onMoveOverlay: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activeSlice = remember(project, playheadMs) {
        VideoTimelineEngine.findActiveClipAt(project, playheadMs)
    }
    val nextClip = remember(project, activeSlice) {
        activeSlice?.let { project.clips.getOrNull(it.clipIndex + 1) }
    }
    val activeTexts = remember(project, playheadMs) {
        VideoTimelineEngine.findActiveTextOverlays(project, playheadMs)
    }

    // Synchronized background music ExoPlayer for real audio preview
    val bgAudioPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            bgAudioPlayer.release()
        }
    }

    LaunchedEffect(project.audioTrack?.audioUri, project.audioTrack?.clipStartMs, project.audioTrack?.clipEndMs) {
        val attachment = project.audioTrack
        val uriStr = attachment?.audioUri
        if (attachment != null && !uriStr.isNullOrBlank()) {
            val item = MediaItem.Builder()
                .setUri(Uri.parse(uriStr))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(attachment.clipStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(attachment.clipEndMs.coerceAtLeast(attachment.clipStartMs + 500L))
                        .build()
                )
                .build()
            bgAudioPlayer.setMediaItem(item)
            bgAudioPlayer.prepare()
        } else {
            bgAudioPlayer.stop()
            bgAudioPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(project.audioTrack?.volume, isPlaying, playheadMs) {
        val attachment = project.audioTrack
        if (attachment != null && !attachment.audioUri.isNullOrBlank()) {
            bgAudioPlayer.volume = attachment.volume.coerceIn(0f, 1f)
            if (isPlaying) {
                if (!bgAudioPlayer.isPlaying) {
                    bgAudioPlayer.seekTo((playheadMs % 30_000L).coerceAtLeast(0L))
                    bgAudioPlayer.play()
                }
            } else {
                if (bgAudioPlayer.isPlaying) bgAudioPlayer.pause()
                bgAudioPlayer.seekTo((playheadMs % 30_000L).coerceAtLeast(0L))
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(project.aspectRatio.ratioFloat, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0B0B0E))
                .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp))
                .clipToBounds()
                .testTag("video_preview_canvas"),
            contentAlignment = Alignment.Center,
        ) {
            val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            val clip = activeSlice?.clip
            if (clip == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Movie,
                        contentDescription = "Empty preview canvas",
                        tint = PureWhite.copy(alpha = 0.35f),
                        modifier = Modifier.size(44.dp),
                    )
                }
            } else {
                val colorFilter = remember(
                    clip.filterPreset,
                    clip.brightness,
                    clip.contrast,
                    clip.saturation,
                ) {
                    ColorFilter.colorMatrix(buildClipColorMatrix(clip))
                }

                val transitionFraction = activeSlice.activeTransitionFraction
                val transitionType = activeSlice.activeTransitionType
                val slideShiftX = if (transitionType == ClipTransitionType.SLIDE_LEFT) {
                    -stageW * transitionFraction
                } else 0f
                val zoomPulse = if (transitionType == ClipTransitionType.ZOOM_CUT) {
                    1f + transitionFraction * 0.25f
                } else 1f
                val clipAlpha = when (transitionType) {
                    ClipTransitionType.CROSSFADE -> 1f - transitionFraction
                    else -> 1f
                }

                val cropTargetRatio = clip.cropPreset.ratioOrNull
                val cropModifier = if (cropTargetRatio != null) {
                    Modifier.aspectRatio(cropTargetRatio)
                } else {
                    Modifier.fillMaxSize()
                }

                // Incoming next clip preview underneath during Crossfade or Slide
                if (nextClip != null && transitionFraction > 0f &&
                    (transitionType == ClipTransitionType.CROSSFADE || transitionType == ClipTransitionType.SLIDE_LEFT)
                ) {
                    ClipStillFallbackSurface(
                        clip = nextClip,
                        colorFilter = ColorFilter.colorMatrix(buildClipColorMatrix(nextClip)),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (transitionType == ClipTransitionType.SLIDE_LEFT) {
                                    translationX = stageW * (1f - transitionFraction)
                                } else {
                                    alpha = transitionFraction
                                }
                            },
                    )
                }

                // Primary active clip surface (ExoPlayer video or Compose still)
                Box(
                    modifier = cropModifier
                        .clipToBounds()
                        .graphicsLayer {
                            rotationZ = clip.rotationDegrees
                            scaleX = (if (clip.flipHorizontal) -1f else 1f) * clip.zoomScale * zoomPulse
                            scaleY = clip.zoomScale * zoomPulse
                            translationX = clip.panX * stageW + slideShiftX
                            translationY = clip.panY * stageH
                            alpha = clipAlpha
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (clip.mediaType == TimelineMediaType.VIDEO && !clip.mediaUri.isNullOrBlank()) {
                        TimelineExoVideoClipSurface(
                            clip = clip,
                            sourcePositionMs = activeSlice.sourcePositionMs,
                            isPlaying = isPlaying,
                            colorFilter = colorFilter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        ClipStillFallbackSurface(
                            clip = clip,
                            colorFilter = colorFilter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Dip black / Crimson flash overlay during transitions
                if (transitionFraction > 0f) {
                    val overlayColor = when (transitionType) {
                        ClipTransitionType.DIP_BLACK -> ObsidianBlack.copy(alpha = (transitionFraction * 0.92f).coerceIn(0f, 1f))
                        ClipTransitionType.CRIMSON_FLASH -> SignalRed.copy(alpha = (transitionFraction * 0.78f).coerceIn(0f, 1f))
                        else -> Color.Transparent
                    }
                    if (overlayColor.alpha > 0f) {
                        Box(modifier = Modifier.fillMaxSize().background(overlayColor))
                    }
                }

                // Radial vignette finish
                if (clip.vignette > 0.02f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        ObsidianBlack.copy(alpha = clip.vignette.coerceIn(0f, 0.75f)),
                                    )
                                )
                            )
                    )
                }

                // Timed Text & Caption Overlays (interactive tap + drag on canvas)
                activeTexts.forEach { overlay ->
                    val isSelected = overlay.id == selectedOverlayId
                    val currentOnMove by rememberUpdatedState(onMoveOverlay)
                    val currentOnSelect by rememberUpdatedState(onSelectOverlay)
                    val pxX = (overlay.normalizedX * stageW).roundToInt()
                    val pxY = (overlay.normalizedY * stageH).roundToInt()

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset { IntOffset(pxX, pxY) }
                            .graphicsLayer {
                                translationX = -size.width / 2f
                                translationY = -size.height / 2f
                            }
                            .pointerInput(overlay.id, stageW, stageH) {
                                detectTapGestures {
                                    currentOnSelect(overlay.id)
                                }
                            }
                            .pointerInput(overlay.id, stageW, stageH) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val newX = (overlay.normalizedX + dragAmount.x / stageW).coerceIn(0.12f, 0.88f)
                                    val newY = (overlay.normalizedY + dragAmount.y / stageH).coerceIn(0.10f, 0.90f)
                                    currentOnMove(overlay.id, newX, newY)
                                }
                            }
                            .then(
                                if (isSelected) {
                                    Modifier.border(1.5.dp, SignalRed, RoundedCornerShape(8.dp))
                                } else Modifier
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        StyledPreviewTextOverlay(
                            overlay = overlay,
                            playheadMs = playheadMs,
                        )
                    }
                }

                // Top corner live grade badge
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    Text(
                        text = "${clip.filterPreset.displayName} • ${clip.speed}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineExoVideoClipSurface(
    clip: VideoClipItem,
    sourcePositionMs: Long,
    isPlaying: Boolean,
    colorFilter: ColorFilter,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(clip.id, clip.mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            val uri = clip.mediaUri ?: return@apply
            setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }

    LaunchedEffect(player, clip.isMuted, clip.volume, clip.speed) {
        player.volume = if (clip.isMuted) 0f else clip.volume.coerceIn(0f, 1.5f)
        player.playbackParameters = PlaybackParameters(clip.speed.coerceIn(0.25f, 3f))
    }

    LaunchedEffect(player, isPlaying) {
        if (isPlaying) player.play() else player.pause()
    }

    LaunchedEffect(player, sourcePositionMs, isPlaying) {
        val drift = abs(player.currentPosition - sourcePositionMs)
        if (!isPlaying || drift > 350L) {
            player.seekTo(sourcePositionMs.coerceAtLeast(0L))
        }
    }

    // Visual preview fallback overlay combined with TextureView hardware video output
    val tintAlpha = remember(colorFilter) { 0f }
    Box(modifier = modifier.background(ObsidianBlack)) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var surface: Surface? = null
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            surface?.release()
                            surface = Surface(st)
                            player.setVideoSurface(surface)
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            player.setVideoSurface(null)
                            surface?.release()
                            surface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                }
            },
            update = { view ->
                val cm = buildClipColorMatrix(clip)
                val paint = android.graphics.Paint().apply {
                    setColorFilter(android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(cm.values)))
                }
                view.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, paint)
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (tintAlpha > 0f) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun ClipStillFallbackSurface(
    clip: VideoClipItem,
    colorFilter: ColorFilter,
    modifier: Modifier = Modifier,
) {
    if (!clip.mediaUri.isNullOrBlank()) {
        AsyncImage(
            model = clip.mediaUri,
            contentDescription = clip.label,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = modifier,
        )
    } else if (clip.mediaResFallback != null) {
        Image(
            painter = painterResource(clip.mediaResFallback),
            contentDescription = clip.label,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = modifier,
        )
    } else {
        Box(modifier = modifier.background(Color(0xFF15151A)))
    }
}

@Composable
fun StyledPreviewTextOverlay(
    overlay: TextOverlayItem,
    playheadMs: Long = overlay.startMs + 600L,
) {
    val fontSize = overlay.fontSizeSp.coerceIn(12f, 38f).sp
    val elapsedMs = (playheadMs - overlay.startMs).coerceAtLeast(0L)
    val entryProgress = (elapsedMs / 480f).coerceIn(0f, 1f)

    val displayedText = when (overlay.animationPreset) {
        TextAnimationPreset.TYPEWRITER -> {
            val revealLen = ((elapsedMs / 55L).toInt() + 1).coerceIn(1, overlay.text.length.coerceAtLeast(1))
            overlay.text.take(revealLen)
        }
        else -> overlay.text
    }

    val animAlpha = when (overlay.animationPreset) {
        TextAnimationPreset.FADE_UP,
        TextAnimationPreset.CINEMATIC_TRACKING -> entryProgress
        else -> 1f
    }
    val animTranslateY = if (overlay.animationPreset == TextAnimationPreset.FADE_UP) {
        (1f - entryProgress) * 28f
    } else 0f
    val animTranslateX = if (overlay.animationPreset == TextAnimationPreset.SLIDE_IN_LEFT) {
        -(1f - entryProgress) * 80f
    } else 0f
    val animScale = when (overlay.animationPreset) {
        TextAnimationPreset.BOUNCE_POP -> {
            if (entryProgress < 0.7f) 0.55f + entryProgress * 0.85f
            else 1.15f - (entryProgress - 0.7f) * 0.5f
        }
        TextAnimationPreset.PULSE_GLOW -> {
            1f + 0.07f * kotlin.math.sin(elapsedMs / 140f)
        }
        else -> 1f
    }
    val letterSpacingSp = if (overlay.animationPreset == TextAnimationPreset.CINEMATIC_TRACKING) {
        (1.5f + entryProgress * 3.5f).sp
    } else {
        androidx.compose.ui.unit.TextUnit.Unspecified
    }

    Box(
        modifier = Modifier.graphicsLayer {
            alpha = animAlpha
            translationX = animTranslateX
            translationY = animTranslateY
            scaleX = animScale
            scaleY = animScale
        }
    ) {
        when (overlay.style) {
            TextOverlayStyle.CRIMSON_BANNER -> {
                Surface(color = SignalRed, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = displayedText,
                        color = PureWhite,
                        fontSize = fontSize,
                        letterSpacing = letterSpacingSp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            TextOverlayStyle.NOIR_BOX -> {
                Surface(color = ObsidianBlack.copy(alpha = 0.85f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = displayedText,
                        color = PureWhite,
                        fontSize = fontSize,
                        letterSpacing = letterSpacingSp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            TextOverlayStyle.OUTLINE_BOLD -> {
                Text(
                    text = displayedText,
                    color = PureWhite,
                    fontSize = fontSize,
                    letterSpacing = letterSpacingSp,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.titleMedium.copy(
                        shadow = Shadow(color = SignalRed, blurRadius = 10f)
                    ),
                )
            }
            TextOverlayStyle.CLASSIC_WHITE -> {
                Text(
                    text = displayedText,
                    color = PureWhite,
                    fontSize = fontSize,
                    letterSpacing = letterSpacingSp,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium.copy(
                        shadow = Shadow(color = ObsidianBlack, blurRadius = 8f)
                    ),
                )
            }
        }
    }
}

fun buildClipColorMatrix(clip: VideoClipItem): ColorMatrix {
    val satMatrix = ColorMatrix().apply {
        setToSaturation(clip.saturation.coerceIn(0f, 2f))
    }
    val c = clip.contrast.coerceIn(0.4f, 1.8f)
    val b = clip.brightness.coerceIn(-0.4f, 0.4f) * 255f
    val t = 128f * (1f - c) + b

    val redBoost = if (clip.filterPreset == VideoFilterPreset.CRIMSON_CINEMA) 1.16f
    else if (clip.filterPreset == VideoFilterPreset.VINTAGE_WARM) 1.10f else 1f
    val greenBoost = if (clip.filterPreset == VideoFilterPreset.CRIMSON_CINEMA) 0.92f
    else if (clip.filterPreset == VideoFilterPreset.VINTAGE_WARM) 1.03f else 1f
    val blueBoost = if (clip.filterPreset == VideoFilterPreset.CRIMSON_CINEMA) 0.88f
    else if (clip.filterPreset == VideoFilterPreset.VINTAGE_WARM) 0.84f else 1f

    val gradeMatrix = ColorMatrix(
        floatArrayOf(
            c * redBoost, 0f, 0f, 0f, t,
            0f, c * greenBoost, 0f, 0f, t,
            0f, 0f, c * blueBoost, 0f, t,
            0f, 0f, 0f, 1f, 0f,
        )
    )
    satMatrix.timesAssign(gradeMatrix)
    return satMatrix
}
