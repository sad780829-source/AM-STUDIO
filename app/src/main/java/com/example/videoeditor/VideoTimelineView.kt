package com.example.videoeditor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import kotlin.math.abs

private const val PX_PER_SECOND_DP = 58f

@Composable
fun VideoTimelineView(
    project: VideoProjectDraft,
    playheadMs: Long,
    selectedClipId: String?,
    selectedOverlayId: String?,
    onSeekMs: (Long) -> Unit,
    onSelectClip: (String) -> Unit,
    onSelectTransitionClip: (String) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onOpenImport: () -> Unit,
    onOpenAudioTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalMs = remember(project) { VideoTimelineEngine.totalDurationMs(project).coerceAtLeast(1_000L) }
    val bounds = remember(project) { VideoTimelineEngine.clipTimelineBounds(project) }
    val scrollState = rememberScrollState()
    val trackWidthDp = ((totalMs / 1000f) * PX_PER_SECOND_DP).coerceAtLeast(220f).dp
    val playheadOffsetDp = ((playheadMs / 1000f) * PX_PER_SECOND_DP).dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CarbonSurface)
            .border(1.dp, GraphiticBorder, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Precise Scrubbing Slider synced to Playhead
        Slider(
            value = playheadMs.toFloat().coerceIn(0f, totalMs.toFloat()),
            onValueChange = { onSeekMs(it.toLong()) },
            valueRange = 0f..totalMs.toFloat().coerceAtLeast(500f),
            colors = SliderDefaults.colors(
                thumbColor = SignalRed,
                activeTrackColor = SignalRed,
                inactiveTrackColor = CharcoalElevated,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .testTag("timeline_scrub_slider"),
        )

        // Multi-Track Scrollable Timeline Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
        ) {
            Box(modifier = Modifier.width(trackWidthDp + 90.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Timecode Ruler
                    Row(
                        modifier = Modifier
                            .width(trackWidthDp)
                            .height(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val secMarks = ((totalMs / 1000L).toInt() + 1).coerceAtLeast(2)
                        for (sec in 0..secMarks) {
                            Box(modifier = Modifier.width(PX_PER_SECOND_DP.dp)) {
                                Text(
                                    text = "${sec}s",
                                    fontSize = 9.sp,
                                    color = MutedAsh,
                                )
                            }
                        }
                    }

                    // Track 1: Video / Photo Clips + Transition Diamonds
                    Row(
                        modifier = Modifier.height(54.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        project.clips.forEachIndexed { idx, clip ->
                            val clipWidth = ((clip.effectiveDurationMs / 1000f) * PX_PER_SECOND_DP)
                                .coerceAtLeast(54f).dp
                            val isSelected = clip.id == selectedClipId

                            Box(
                                modifier = Modifier
                                    .width(clipWidth)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CharcoalElevated)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) PureWhite else GraphiticBorder,
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .clickable { onSelectClip(clip.id) }
                                    .testTag("timeline_clip_${clip.id}"),
                            ) {
                                if (!clip.mediaUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = clip.mediaUri,
                                        contentDescription = clip.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else if (clip.mediaResFallback != null) {
                                    Image(
                                        painter = painterResource(clip.mediaResFallback),
                                        contentDescription = clip.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(ObsidianBlack.copy(alpha = 0.42f))
                                        .padding(4.dp),
                                ) {
                                    Text(
                                        text = clip.label,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.align(Alignment.TopStart),
                                    )
                                    Row(
                                        modifier = Modifier.align(Alignment.BottomStart),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "%.1fs".format(clip.effectiveDurationMs / 1000f),
                                            fontSize = 9.sp,
                                            color = PureWhite,
                                        )
                                        if (abs(clip.speed - 1f) > 0.02f) {
                                            Text(
                                                text = "${clip.speed}x",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SignalRed,
                                            )
                                        }
                                    }
                                }
                            }

                            if (idx < project.clips.lastIndex) {
                                val hasTransition = clip.transitionOut != ClipTransitionType.NONE
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(if (hasTransition) SignalRed else CharcoalElevated)
                                        .border(1.dp, PureWhite.copy(alpha = 0.7f), CircleShape)
                                        .clickable { onSelectTransitionClip(clip.id) }
                                        .testTag("timeline_transition_${clip.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.AutoAwesomeMotion,
                                        contentDescription = "Edit transition",
                                        tint = PureWhite,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(6.dp))
                            }
                        }

                        // Append Media CTA Card
                        Surface(
                            color = CharcoalElevated,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .size(width = 52.dp, height = 50.dp)
                                .border(1.dp, PureWhite.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .clickable { onOpenImport() }
                                .testTag("timeline_add_clip_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Add, contentDescription = "Import clip", tint = PureWhite)
                            }
                        }
                    }

                    // Track 2: Timed Text & Captions Track
                    Box(
                        modifier = Modifier
                            .width(trackWidthDp)
                            .height(26.dp),
                    ) {
                        if (project.textOverlays.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ObsidianBlack.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    text = "T  No timed text overlays",
                                    fontSize = 10.sp,
                                    color = MutedAsh,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        } else {
                            project.textOverlays.forEach { ov ->
                                val startDp = ((ov.startMs / 1000f) * PX_PER_SECOND_DP).dp
                                val widthDp = (((ov.endMs - ov.startMs).coerceAtLeast(300L) / 1000f) * PX_PER_SECOND_DP)
                                    .coerceAtLeast(48f).dp
                                val selected = ov.id == selectedOverlayId
                                Surface(
                                    color = if (selected) SignalRed else CharcoalElevated,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .offset(x = startDp)
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) PureWhite else GraphiticBorder,
                                            shape = RoundedCornerShape(6.dp),
                                        )
                                        .clickable { onSelectOverlay(ov.id) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.TextFields,
                                            contentDescription = null,
                                            tint = PureWhite,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = ov.text,
                                            fontSize = 10.sp,
                                            color = PureWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Track 3: Audio / Music Track with Waveform Bars
                    val audio = project.audioTrack
                    Surface(
                        color = if (audio != null) Color(0xFF1F1114) else ObsidianBlack.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .width(trackWidthDp)
                            .height(28.dp)
                            .border(
                                1.dp,
                                if (audio != null) SignalRed.copy(alpha = 0.65f) else GraphiticBorder,
                                RoundedCornerShape(6.dp),
                            )
                            .clickable { onOpenAudioTab() }
                            .testTag("timeline_audio_track"),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (audio != null) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val barCount = (size.width / 8f).toInt().coerceIn(8, 140)
                                    val step = size.width / barCount.toFloat()
                                    for (i in 0 until barCount) {
                                        val hFrac = 0.25f + 0.65f * abs(kotlin.math.sin(i * 0.75f))
                                        val topY = size.height * (1f - hFrac) / 2f
                                        drawLine(
                                            color = SignalRed.copy(alpha = 0.45f),
                                            start = Offset(i * step + 2f, topY),
                                            end = Offset(i * step + 2f, size.height - topY),
                                            strokeWidth = 2.5f,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = PureWhite,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "${audio.title} • ${audio.artist} (${(audio.volume * 100).toInt()}%)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = MutedAsh,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Add AM Studio Music or Device Audio",
                                        fontSize = 10.sp,
                                        color = MutedAsh,
                                    )
                                }
                            }
                        }
                    }
                }

                // Vertical Crimson Playhead Needle
                Box(
                    modifier = Modifier
                        .offset(x = playheadOffsetDp.coerceAtMost(trackWidthDp))
                        .width(2.dp)
                        .height(136.dp)
                        .background(PureWhite),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(SignalRed),
                    )
                }
            }
        }
    }
}
