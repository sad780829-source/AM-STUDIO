package com.example.media

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.components.MonochromeMediaSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.delay

@Composable
fun StudioVideoSurface(
    @DrawableRes mediaRes: Int? = null,
    mediaUri: String? = null,
    isVideo: Boolean,
    isPlaying: Boolean,
    isMuted: Boolean = false,
    filterStyle: String = "35mm Noir",
    contentDescription: String,
    onProgressUpdate: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val shouldPlayRealVideo = isVideo && !mediaUri.isNullOrBlank()
    if (!shouldPlayRealVideo) {
        MonochromeMediaSurface(
            mediaRes = mediaRes,
            mediaUri = mediaUri,
            filterStyle = filterStyle,
            contentDescription = contentDescription,
            modifier = modifier,
        )
        return
    }

    val context = LocalContext.current
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestIsMuted by rememberUpdatedState(isMuted)
    val latestOnProgress by rememberUpdatedState(onProgressUpdate)

    var isPrepared by remember(mediaUri) { mutableStateOf(false) }
    var hasError by remember(mediaUri) { mutableStateOf(false) }
    var videoWidth by remember(mediaUri) { mutableIntStateOf(0) }
    var videoHeight by remember(mediaUri) { mutableIntStateOf(0) }

    var mediaPlayer by remember(mediaUri) { mutableStateOf<MediaPlayer?>(null) }
    var activeSurface by remember(mediaUri) { mutableStateOf<Surface?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    if (hasError) {
        MonochromeMediaSurface(
            mediaRes = mediaRes,
            mediaUri = null,
            filterStyle = filterStyle,
            contentDescription = contentDescription,
            modifier = modifier,
        )
        return
    }

    DisposableEffect(mediaUri) {
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            isLooping = true
        }
        mediaPlayer = player
        isPrepared = false
        hasError = false

        runCatching {
            val uri = Uri.parse(mediaUri)
            if (uri.scheme == "http" || uri.scheme == "https") {
                player.setDataSource(mediaUri)
            } else {
                player.setDataSource(context, uri)
            }
            player.setOnVideoSizeChangedListener { _, w, h ->
                videoWidth = w
                videoHeight = h
                textureViewRef?.let { tv ->
                    applyCenterCropTransform(tv, w, h)
                }
            }
            player.setOnPreparedListener { mp ->
                isPrepared = true
                val vol = if (latestIsMuted) 0f else 1f
                mp.setVolume(vol, vol)
                if (latestIsPlaying) {
                    runCatching { mp.start() }
                }
            }
            player.setOnErrorListener { _, _, _ ->
                hasError = true
                isPrepared = false
                true
            }
            activeSurface?.let { player.setSurface(it) }
            player.prepareAsync()
        }.onFailure {
            hasError = true
        }

        onDispose {
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
            mediaPlayer = null
            activeSurface?.release()
            activeSurface = null
        }
    }

    LaunchedEffect(isPlaying, isPrepared, mediaPlayer) {
        val player = mediaPlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            if (isPlaying) {
                if (!player.isPlaying) player.start()
            } else {
                if (player.isPlaying) player.pause()
            }
        }
    }

    LaunchedEffect(isMuted, isPrepared, mediaPlayer) {
        val player = mediaPlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        val vol = if (isMuted) 0f else 1f
        runCatching { player.setVolume(vol, vol) }
    }

    LaunchedEffect(isPlaying, isPrepared, mediaPlayer) {
        val player = mediaPlayer ?: return@LaunchedEffect
        if (!isPrepared || !isPlaying) return@LaunchedEffect
        while (true) {
            delay(120L)
            val dur = runCatching { player.duration }.getOrDefault(0)
            val pos = runCatching { player.currentPosition }.getOrDefault(0)
            if (dur > 0) {
                latestOnProgress((pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f))
            }
        }
    }

    Box(
        modifier = modifier.background(ObsidianBlack),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    textureViewRef = this
                    val saturation = if (filterStyle == "Raw Concrete" || filterStyle == "35mm Noir" || filterStyle == "Silver Gelatin" || filterStyle == "Obsidian Matte") {
                        0f
                    } else {
                        0.15f
                    }
                    val bwPaint = Paint().apply {
                        colorFilter = ColorMatrixColorFilter(
                            ColorMatrix().apply { setSaturation(saturation) }
                        )
                    }
                    setLayerType(View.LAYER_TYPE_HARDWARE, bwPaint)
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            val surface = Surface(surfaceTexture)
                            activeSurface?.release()
                            activeSurface = surface
                            runCatching { mediaPlayer?.setSurface(surface) }
                            if (videoWidth > 0 && videoHeight > 0) {
                                applyCenterCropTransform(this@apply, videoWidth, videoHeight)
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            if (videoWidth > 0 && videoHeight > 0) {
                                applyCenterCropTransform(this@apply, videoWidth, videoHeight)
                            }
                        }

                        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                            runCatching { mediaPlayer?.setSurface(null) }
                            activeSurface?.release()
                            activeSurface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                    }
                }
            },
            update = { view ->
                textureViewRef = view
                if (videoWidth > 0 && videoHeight > 0) {
                    applyCenterCropTransform(view, videoWidth, videoHeight)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!isPrepared) {
            CircularProgressIndicator(
                color = PureWhite,
                strokeWidth = 2.dp,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

private fun applyCenterCropTransform(
    textureView: TextureView,
    videoWidth: Int,
    videoHeight: Int,
) {
    val viewWidth = textureView.width.toFloat()
    val viewHeight = textureView.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0 || videoHeight <= 0) return

    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val viewRatio = viewWidth / viewHeight

    var scaleX = 1f
    var scaleY = 1f
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
    } else {
        scaleY = viewRatio / videoRatio
    }

    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    textureView.setTransform(matrix)
}
