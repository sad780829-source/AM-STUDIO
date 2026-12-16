package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.LyricLine
import com.example.model.MusicTrack
import com.example.music.MusicCatalogHelper
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SpinningVinylArtwork(
    track: MusicTrack,
    isPlaying: Boolean,
    playbackSpeed: Float,
    discSize: Dp = 224.dp,
    modifier: Modifier = Modifier,
) {
    // Persistent rotation Animatable so pausing holds the exact platter angle smoothly
    val rotation = remember { Animatable(0f) }
    var beatPulse by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(track.id) {
        rotation.snapTo(0f)
        beatPulse = 0f
    }

    LaunchedEffect(isPlaying, track.id, playbackSpeed, track.bpm) {
        if (!isPlaying) {
            beatPulse = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        val degreesPerSecond = 30f * playbackSpeed.coerceIn(0.75f, 1.5f)
        val beatsPerSecond = (track.bpm.coerceIn(40, 240) / 60f) * playbackSpeed
        var elapsedSec = 0f
        while (true) {
            val nextAngle = withFrameNanos { frameNanos ->
                val computed = if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    elapsedSec += dt
                    beatPulse = abs(sin(elapsedSec * beatsPerSecond * Math.PI.toFloat()))
                    (rotation.value + degreesPerSecond * dt) % 360f
                } else {
                    null
                }
                lastNanos = frameNanos
                computed
            }
            if (nextAngle != null) {
                rotation.snapTo(nextAngle)
            }
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 21f else 2f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "tonearm_angle",
    )

    val artworkInnerSize = discSize * 0.66f
    Box(
        modifier = modifier
            .size(discSize)
            .testTag("spinning_vinyl_artwork"),
        contentAlignment = Alignment.Center,
    ) {
        // Outer BPM-synced crimson pulse aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            val auraAlpha = if (isPlaying) 0.18f + (0.28f * beatPulse) else 0.10f
            val auraScale = if (isPlaying) 0.44f + (0.06f * beatPulse) else 0.43f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(SignalRed.copy(alpha = auraAlpha), Color.Transparent)
                ),
                radius = size.minDimension * auraScale * 1.15f,
                center = center,
            )

            // Vinyl platter base & concentric grooves
            val vinylRadius = size.minDimension * 0.44f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF1A1A20), Color(0xFF0A0A0D), Color(0xFF15151A))
                ),
                radius = vinylRadius,
                center = center,
            )
            drawCircle(
                color = if (isPlaying) SignalRed.copy(alpha = 0.55f) else GraphiticBorder,
                radius = vinylRadius,
                center = center,
                style = Stroke(width = 1.6.dp.toPx()),
            )
            for (ring in 1..4) {
                val r = vinylRadius * (0.72f + ring * 0.065f)
                drawCircle(
                    color = PureWhite.copy(alpha = 0.06f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 0.8.dp.toPx()),
                )
            }
        }

        // Rotating artwork disc
        Box(
            modifier = Modifier
                .size(artworkInnerSize)
                .rotate(rotation.value),
            contentAlignment = Alignment.Center,
        ) {
            MusicArtworkThumb(
                artworkUrl = track.artworkUrl,
                artworkRes = track.artworkRes,
                title = track.title,
                size = artworkInnerSize,
                cornerRadius = artworkInnerSize / 2f,
                isPlaying = isPlaying,
            )
            // Center spindle hole + red studio collar
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack)
                    .border(2.dp, if (isPlaying) SignalRed else PureWhite.copy(alpha = 0.7f), CircleShape),
            )
        }

        // Studio Turntable Tonearm overlay (top-right corner)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.87f, size.height * 0.14f)
            val rad = Math.toRadians(tonearmAngle.toDouble())
            val armLen = size.minDimension * 0.36f
            val tip = Offset(
                x = (pivot.x - sin(rad) * armLen).toFloat(),
                y = (pivot.y + cos(rad) * armLen).toFloat(),
            )
            drawLine(
                color = SilverMist,
                start = pivot,
                end = tip,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = CharcoalElevated,
                radius = 7.dp.toPx(),
                center = pivot,
            )
            drawCircle(
                color = if (isPlaying) SignalRed else PureWhite,
                radius = 3.2.dp.toPx(),
                center = pivot,
            )
            drawCircle(
                color = if (isPlaying) SignalRed else SilverMist,
                radius = 4.dp.toPx(),
                center = tip,
            )
        }
    }
}

@Composable
fun AnimatedSpectrumWaveform(
    isPlaying: Boolean,
    bpm: Int,
    seed: Int,
    playbackSpeed: Float,
    progressFraction: Float,
    onSeekFraction: (Float) -> Unit,
    barCount: Int = 42,
    modifier: Modifier = Modifier,
) {
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, bpm, playbackSpeed) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        val radPerSec = (bpm.coerceIn(40, 240) / 60f) * 3.14f * playbackSpeed.coerceIn(0.75f, 1.5f)
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    phase = (phase + radPerSec * dt) % 628.3f
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBlack.copy(alpha = 0.55f))
            .border(1.dp, GraphiticBorder.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
            .pointerInput(onSeekFraction) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekFraction(frac)
                }
            }
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("animated_waveform_visualizer"),
    ) {
        val step = size.width / barCount
        val barWidth = (step * 0.56f).coerceAtLeast(2.dp.toPx())
        val clampedProgress = progressFraction.coerceIn(0f, 1f)

        for (i in 0 until barCount) {
            val normX = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val harmonicA = abs(sin((i + seed * 0.37f) * 0.48f))
            val harmonicB = abs(cos((i * 0.72f) + seed * 0.19f))
            val staticShape = 0.22f + 0.52f * harmonicA + 0.18f * harmonicB
            val dynamicMod = if (isPlaying) {
                0.55f + 0.45f * abs(sin(phase + i * 0.38f)) * (0.75f + 0.25f * cos(phase * 0.5f - i * 0.2f))
            } else {
                0.65f
            }
            val barFraction = (staticShape * dynamicMod).coerceIn(0.14f, 0.96f)
            val barHeight = size.height * barFraction
            val top = (size.height - barHeight) / 2f
            val x = i * step + (step - barWidth) / 2f
            val isPlayed = normX <= clampedProgress
            val barColor = when {
                isPlayed && isPlaying -> SignalRed
                isPlayed -> SignalRed.copy(alpha = 0.78f)
                isPlaying -> PureWhite.copy(alpha = 0.52f)
                else -> MutedAsh.copy(alpha = 0.45f)
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun AuthorizedLyricsPanel(
    track: MusicTrack,
    positionMs: Long,
    durationMs: Long,
    isOwner: Boolean,
    onSeekMs: (Long) -> Unit,
    onEditTrackLyrics: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val lyricLines = remember(track.id, track.lyrics) {
        MusicCatalogHelper.parseAuthorizedLyrics(track.lyrics)
    }
    val activeIdx = remember(lyricLines, positionMs, durationMs) {
        MusicCatalogHelper.findActiveLyricIndex(lyricLines, positionMs, durationMs)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx, track.id) {
        if (activeIdx in lyricLines.indices) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    val licenseLabel = when (track.licenseType) {
        "PUBLIC_DOMAIN" -> "Public Domain Lyrics"
        "CC_LICENSED" -> "Creative Commons Authorized"
        else -> "Creator Original Lyrics"
    }

    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp))
            .testTag("authorized_lyrics_panel"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lyrics,
                        contentDescription = null,
                        tint = SignalRed,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Authorized Lyrics",
                        style = MaterialTheme.typography.titleSmall,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        color = SignalRed.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, SignalRed.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = SignalRed, modifier = Modifier.size(12.dp))
                            Text(licenseLabel, style = MaterialTheme.typography.labelSmall, color = PureWhite)
                        }
                    }
                    if (isOwner && onEditTrackLyrics != null) {
                        IconButton(
                            onClick = onEditTrackLyrics,
                            modifier = Modifier.size(36.dp).testTag("edit_track_lyrics_button"),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit authorized lyrics", tint = SilverMist, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }

            if (lyricLines.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Lyrics, contentDescription = null, tint = MutedAsh, modifier = Modifier.size(30.dp))
                    Text(
                        text = "Instrumental or no authorized lyrics uploaded yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "AM STUDIO displays only creator-owned, public-domain, or explicitly licensed lyrics.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMist,
                        textAlign = TextAlign.Center,
                    )
                    if (isOwner && onEditTrackLyrics != null) {
                        OutlinedButton(
                            onClick = onEditTrackLyrics,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, tint = SignalRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Authorized Lyrics", color = PureWhite)
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(lyricLines) { idx, line ->
                        LyricLineRow(
                            line = line,
                            isActive = idx == activeIdx,
                            isPast = idx < activeIdx,
                            onSeekMs = onSeekMs,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricLineRow(
    line: LyricLine,
    isActive: Boolean,
    isPast: Boolean,
    onSeekMs: (Long) -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) CharcoalElevated else Color.Transparent,
        label = "lyric_bg",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isActive -> PureWhite
            isPast -> MutedAsh
            else -> SilverMist
        },
        label = "lyric_fg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .then(
                if (isActive) Modifier.border(1.dp, SignalRed.copy(alpha = 0.65f), RoundedCornerShape(10.dp)) else Modifier
            )
            .then(
                if (line.timestampMs != null) {
                    Modifier.clickable { onSeekMs(line.timestampMs) }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (line.timestampMs != null) {
            Text(
                text = formatMusicDuration((line.timestampMs / 1000L).toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) SignalRed else MutedAsh,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.width(38.dp),
            )
        }
        Text(
            text = line.text,
            style = if (isActive) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = textColor,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun QueueManagementPanel(
    queue: List<MusicTrack>,
    activeTrackId: String?,
    isPlaying: Boolean,
    onPlayQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearUpcomingQueue: () -> Unit,
    onOpenAddTrackDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp))
            .testTag("queue_management_panel"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Queue (${queue.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenAddTrackDialog,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("queue_add_track_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", style = MaterialTheme.typography.labelSmall, color = PureWhite)
                    }
                    if (queue.size > 1) {
                        OutlinedButton(
                            onClick = onClearUpcomingQueue,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("queue_clear_button"),
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = SignalRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear", style = MaterialTheme.typography.labelSmall, color = PureWhite)
                        }
                    }
                }
            }

            if (queue.isEmpty()) {
                Text(
                    text = "Your playback queue is empty. Tap + Add to line up licensed tracks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMist,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(queue, key = { idx, item -> "${idx}_${item.id}" }) { idx, item ->
                        val isCurrent = item.id == activeTrackId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) CharcoalElevated else ObsidianBlack)
                                .border(
                                    1.dp,
                                    if (isCurrent) SignalRed else GraphiticBorder,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { onPlayQueueIndex(idx) }
                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("player_queue_item_${item.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (isCurrent) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                                    contentDescription = "Now playing",
                                    tint = SignalRed,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedAsh,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(18.dp),
                                )
                            }

                            MusicArtworkThumb(
                                artworkUrl = item.artworkUrl,
                                artworkRes = item.artworkRes,
                                title = item.title,
                                size = 38.dp,
                                cornerRadius = 8.dp,
                                isPlaying = isCurrent && isPlaying,
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${item.artist} • ${formatMusicDuration(item.durationSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            IconButton(
                                onClick = { if (idx > 0) onMoveQueueItem(idx, idx - 1) },
                                enabled = idx > 0,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("queue_move_up_${item.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Move up",
                                    tint = if (idx > 0) PureWhite else MutedAsh.copy(alpha = 0.35f),
                                )
                            }

                            IconButton(
                                onClick = { if (idx < queue.lastIndex) onMoveQueueItem(idx, idx + 1) },
                                enabled = idx < queue.lastIndex,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("queue_move_down_${item.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Move down",
                                    tint = if (idx < queue.lastIndex) PureWhite else MutedAsh.copy(alpha = 0.35f),
                                )
                            }

                            IconButton(
                                onClick = { onRemoveFromQueue(idx) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("queue_remove_${item.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove from queue",
                                    tint = SignalRed,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddTracksToQueueDialog(
    catalogTracks: List<MusicTrack>,
    currentQueueIds: Set<String>,
    onDismiss: () -> Unit,
    onPlayNextInQueue: (MusicTrack) -> Unit,
    onAddToQueue: (MusicTrack) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = PureWhite,
        textContentColor = SilverMist,
        title = { Text("Manage Playback Queue", style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(catalogTracks, key = { _, t -> t.id }) { _, track ->
                    val inQueue = track.id in currentQueueIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianBlack)
                            .border(1.dp, if (inQueue) SignalRed.copy(alpha = 0.6f) else GraphiticBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MusicArtworkThumb(track.artworkUrl, track.artworkRes, track.title, size = 40.dp, cornerRadius = 8.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.bodySmall, color = PureWhite, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist} • ${formatMusicDuration(track.durationSec)}", style = MaterialTheme.typography.labelSmall, color = SilverMist, maxLines = 1)
                        }
                        IconButton(
                            onClick = { onPlayNextInQueue(track) },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Filled.QueuePlayNext, contentDescription = "Play next", tint = SignalRed)
                        }
                        Button(
                            onClick = { onAddToQueue(track) },
                            enabled = !inQueue,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (inQueue) CharcoalElevated else SignalRed,
                                contentColor = PureWhite,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(if (inQueue) "Queued" else "Add", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = PureWhite) }
        },
    )
}
