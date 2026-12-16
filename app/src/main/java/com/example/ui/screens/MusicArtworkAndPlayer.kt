package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.model.MusicRepeatMode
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
import com.example.viewmodel.MusicPlayerUiState
import kotlin.math.abs

private enum class FullPlayerPanelTab(val label: String) {
    PLAYER("Player"),
    LYRICS("Lyrics"),
    QUEUE("Queue"),
}

@Composable
fun MusicArtworkThumb(
    artworkUrl: String?,
    artworkRes: Int?,
    title: String,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val borderColor by animateColorAsState(
        targetValue = if (isPlaying) SignalRed else GraphiticBorder,
        label = "artwork_border",
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF28080A), ObsidianBlack, CharcoalElevated)
                )
            )
            .border(if (isPlaying) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            !artworkUrl.isNullOrBlank() -> {
                AsyncImage(
                    model = Uri.parse(artworkUrl),
                    contentDescription = "$title artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            artworkRes != null -> {
                Image(
                    painter = painterResource(id = artworkRes),
                    contentDescription = "$title artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(SignalRed.copy(alpha = 0.45f), Color.Transparent)
                        ),
                        radius = this.size.minDimension * 0.55f,
                        center = Offset(this.size.width * 0.5f, this.size.height * 0.5f),
                    )
                }
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = "$title artwork",
                    tint = PureWhite,
                    modifier = Modifier.size(size * 0.44f),
                )
            }
        }
    }
}

@Composable
fun DockedMiniMusicPlayer(
    playerState: MusicPlayerUiState,
    isFavorite: Boolean,
    onExpandPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayPrevious: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val track = playerState.activeTrack ?: return
    val progress = if (playerState.durationMs > 0L) {
        (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        color = Color(0xFF101014),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .border(
                width = 1.dp,
                color = if (playerState.isPlaying) SignalRed.copy(alpha = 0.75f) else GraphiticBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable { onExpandPlayer() }
            .testTag("mini_music_player"),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MusicArtworkThumb(
                    artworkUrl = track.artworkUrl,
                    artworkRes = track.artworkRes,
                    title = track.title,
                    size = 44.dp,
                    cornerRadius = 10.dp,
                    isPlaying = playerState.isPlaying,
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (playerState.isPlaying) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = SignalRed,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (abs(playerState.playbackSpeed - 1.0f) > 0.01f) {
                            Surface(
                                color = SignalRed.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = "${formatSpeedLabel(playerState.playbackSpeed)}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalRed,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${track.artist} • ${formatMusicDuration(playerState.positionSec)} / ${formatMusicDuration(playerState.durationSec)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_player_favorite"),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add to favorites",
                        tint = if (isFavorite) SignalRed else SilverMist,
                    )
                }

                if (onPlayPrevious != null) {
                    IconButton(
                        onClick = onPlayPrevious,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_previous"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "Previous track",
                            tint = PureWhite,
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(SignalRed)
                        .testTag("mini_player_play_pause"),
                ) {
                    if (playerState.isBuffering) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            tint = PureWhite,
                        )
                    }
                }

                IconButton(
                    onClick = onPlayNext,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_player_next"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next track",
                        tint = PureWhite,
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = SignalRed,
                trackColor = GraphiticBorder,
            )
        }
    }
}

@Composable
fun NowPlayingFullPlayerDialog(
    playerState: MusicPlayerUiState,
    isFavorite: Boolean,
    catalogTracks: List<MusicTrack> = emptyList(),
    currentUserId: String = "",
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrevious: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (MusicTrack) -> Unit,
    onShareTrack: (MusicTrack) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onUseInCreate: (MusicTrack) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit = {},
    onPlayQueueIndex: (Int) -> Unit = {},
    onPlayNextInQueue: (MusicTrack) -> Unit = {},
    onAddToQueue: (MusicTrack) -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveFromQueue: (Int) -> Unit = {},
    onClearUpcomingQueue: () -> Unit = {},
    onEditTrackLyrics: ((MusicTrack) -> Unit)? = null,
) {
    val track = playerState.activeTrack ?: return

    var mobileTab by remember { mutableStateOf(FullPlayerPanelTab.PLAYER) }
    var desktopSecondaryTab by remember { mutableStateOf(FullPlayerPanelTab.LYRICS) }
    var showAddToQueueDialog by remember { mutableStateOf(false) }

    // Smooth scrubbing state prevents snapback jitter while dragging
    val maxDurMs = playerState.durationMs.coerceAtLeast(1000L).toFloat()
    var scrubbingMs by remember(track.id) { mutableStateOf<Float?>(null) }
    val displayedMs = (scrubbingMs ?: playerState.positionMs.toFloat()).coerceIn(0f, maxDurMs)
    val displayedSec = (displayedMs / 1000f).toInt()
    val progressFraction = (displayedMs / maxDurMs).coerceIn(0f, 1f)

    val parsedLyrics = remember(track.id, track.lyrics) {
        MusicCatalogHelper.parseAuthorizedLyrics(track.lyrics)
    }
    val activeLyricIndex = remember(parsedLyrics, displayedMs, maxDurMs) {
        MusicCatalogHelper.findActiveLyricIndex(parsedLyrics, displayedMs.toLong(), maxDurMs.toLong())
    }
    val activeLyricLine = parsedLyrics.getOrNull(activeLyricIndex)?.text
    val isTrackOwner = currentUserId.isNotBlank() && track.uploaderId == currentUserId && !track.id.startsWith("trk_")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF2B080B),
                            ObsidianBlack,
                            ObsidianBlack,
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("full_screen_music_player"),
        ) {
            val isWide = maxWidth >= 740.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isWide) 28.dp else 18.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Header Row
                Row(
                    modifier = Modifier
                        .widthIn(max = if (isWide) 1080.dp else 560.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_collapse"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Minimize player",
                            tint = PureWhite,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onDismiss()
                                onOpenAlbum(track.albumName)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "AM MUSIC • NOW PLAYING",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalRed,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = track.albumName,
                            style = MaterialTheme.typography.labelMedium,
                            color = SilverMist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = { onShareTrack(track) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_share"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share track",
                            tint = PureWhite,
                        )
                    }
                }

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1080.dp)
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        // Left Studio Column: Spinning Vinyl + Waveform + Metadata
                        Column(
                            modifier = Modifier
                                .weight(0.95f)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            SpinningVinylArtwork(
                                track = track,
                                isPlaying = playerState.isPlaying,
                                playbackSpeed = playerState.playbackSpeed,
                                discSize = 248.dp,
                            )

                            AnimatedSpectrumWaveform(
                                isPlaying = playerState.isPlaying,
                                bpm = track.bpm,
                                seed = track.waveformSeed,
                                playbackSpeed = playerState.playbackSpeed,
                                progressFraction = progressFraction,
                                onSeekFraction = { frac ->
                                    onSeekMs((frac * maxDurMs).toLong())
                                },
                                barCount = 46,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                            )

                            PlayerTrackHeader(
                                track = track,
                                isFavorite = isFavorite,
                                onToggleFavorite = onToggleFavorite,
                                onOpenArtist = {
                                    onDismiss()
                                    onOpenArtist(track.artist)
                                },
                            )
                        }

                        // Right Studio Column: Scrubbing + Transport + Volume + Lyrics / Queue
                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PlayerControlsSection(
                                track = track,
                                playerState = playerState,
                                displayedMs = displayedMs,
                                maxDurMs = maxDurMs,
                                displayedSec = displayedSec,
                                onScrubChange = { scrubbingMs = it },
                                onScrubFinished = {
                                    scrubbingMs?.toLong()?.let(onSeekMs)
                                    scrubbingMs = null
                                },
                                onToggleShuffle = onToggleShuffle,
                                onPlayPrevious = onPlayPrevious,
                                onTogglePlayPause = onTogglePlayPause,
                                onPlayNext = onPlayNext,
                                onCycleRepeat = onCycleRepeat,
                                onVolumeChange = onVolumeChange,
                                onSetPlaybackSpeed = onSetPlaybackSpeed,
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onOpenAlbum = {
                                    onDismiss()
                                    onOpenAlbum(track.albumName)
                                },
                                onUseInCreate = {
                                    onDismiss()
                                    onUseInCreate(track)
                                },
                            )

                            // Desktop Lyrics / Queue Switcher
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PlayerModeChip(
                                    label = "Authorized Lyrics",
                                    icon = Icons.Filled.Lyrics,
                                    selected = desktopSecondaryTab == FullPlayerPanelTab.LYRICS,
                                    onClick = { desktopSecondaryTab = FullPlayerPanelTab.LYRICS },
                                    modifier = Modifier.weight(1f).testTag("desktop_tab_lyrics"),
                                )
                                PlayerModeChip(
                                    label = "Queue (${playerState.queue.size})",
                                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                                    selected = desktopSecondaryTab == FullPlayerPanelTab.QUEUE,
                                    onClick = { desktopSecondaryTab = FullPlayerPanelTab.QUEUE },
                                    modifier = Modifier.weight(1f).testTag("desktop_tab_queue"),
                                )
                            }

                            if (desktopSecondaryTab == FullPlayerPanelTab.LYRICS) {
                                AuthorizedLyricsPanel(
                                    track = track,
                                    positionMs = displayedMs.toLong(),
                                    durationMs = maxDurMs.toLong(),
                                    isOwner = isTrackOwner,
                                    onSeekMs = onSeekMs,
                                    onEditTrackLyrics = onEditTrackLyrics?.let { cb -> { cb(track) } },
                                )
                            } else {
                                QueueManagementPanel(
                                    queue = playerState.queue,
                                    activeTrackId = track.id,
                                    isPlaying = playerState.isPlaying,
                                    onPlayQueueIndex = onPlayQueueIndex,
                                    onMoveQueueItem = onMoveQueueItem,
                                    onRemoveFromQueue = onRemoveFromQueue,
                                    onClearUpcomingQueue = onClearUpcomingQueue,
                                    onOpenAddTrackDialog = { showAddToQueueDialog = true },
                                )
                            }
                        }
                    }
                } else {
                    // Mobile Mode Switcher (Player / Lyrics / Queue)
                    Row(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlayerModeChip(
                            label = "Player",
                            icon = Icons.Filled.GraphicEq,
                            selected = mobileTab == FullPlayerPanelTab.PLAYER,
                            onClick = { mobileTab = FullPlayerPanelTab.PLAYER },
                            modifier = Modifier.weight(1f).testTag("mobile_tab_player"),
                        )
                        PlayerModeChip(
                            label = "Lyrics",
                            icon = Icons.Filled.Lyrics,
                            selected = mobileTab == FullPlayerPanelTab.LYRICS,
                            onClick = { mobileTab = FullPlayerPanelTab.LYRICS },
                            modifier = Modifier.weight(1f).testTag("mobile_tab_lyrics"),
                        )
                        PlayerModeChip(
                            label = "Queue (${playerState.queue.size})",
                            icon = Icons.AutoMirrored.Filled.QueueMusic,
                            selected = mobileTab == FullPlayerPanelTab.QUEUE,
                            onClick = { mobileTab = FullPlayerPanelTab.QUEUE },
                            modifier = Modifier.weight(1f).testTag("mobile_tab_queue"),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(top = 6.dp, bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (mobileTab) {
                            FullPlayerPanelTab.PLAYER -> {
                                SpinningVinylArtwork(
                                    track = track,
                                    isPlaying = playerState.isPlaying,
                                    playbackSpeed = playerState.playbackSpeed,
                                    discSize = 216.dp,
                                )

                                AnimatedSpectrumWaveform(
                                    isPlaying = playerState.isPlaying,
                                    bpm = track.bpm,
                                    seed = track.waveformSeed,
                                    playbackSpeed = playerState.playbackSpeed,
                                    progressFraction = progressFraction,
                                    onSeekFraction = { frac ->
                                        onSeekMs((frac * maxDurMs).toLong())
                                    },
                                    barCount = 38,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                )

                                if (!activeLyricLine.isNullOrBlank()) {
                                    Surface(
                                        color = CarbonSurface.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, GraphiticBorder, RoundedCornerShape(12.dp))
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { mobileTab = FullPlayerPanelTab.LYRICS }
                                            .testTag("player_live_lyric_preview"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(Icons.Filled.Lyrics, contentDescription = null, tint = SignalRed, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = activeLyricLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PureWhite,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text("Lyrics", style = MaterialTheme.typography.labelSmall, color = SignalRed)
                                        }
                                    }
                                }

                                PlayerTrackHeader(
                                    track = track,
                                    isFavorite = isFavorite,
                                    onToggleFavorite = onToggleFavorite,
                                    onOpenArtist = {
                                        onDismiss()
                                        onOpenArtist(track.artist)
                                    },
                                )

                                PlayerControlsSection(
                                    track = track,
                                    playerState = playerState,
                                    displayedMs = displayedMs,
                                    maxDurMs = maxDurMs,
                                    displayedSec = displayedSec,
                                    onScrubChange = { scrubbingMs = it },
                                    onScrubFinished = {
                                        scrubbingMs?.toLong()?.let(onSeekMs)
                                        scrubbingMs = null
                                    },
                                    onToggleShuffle = onToggleShuffle,
                                    onPlayPrevious = onPlayPrevious,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onPlayNext = onPlayNext,
                                    onCycleRepeat = onCycleRepeat,
                                    onVolumeChange = onVolumeChange,
                                    onSetPlaybackSpeed = onSetPlaybackSpeed,
                                    onAddToPlaylist = { onAddToPlaylist(track) },
                                    onOpenAlbum = {
                                        onDismiss()
                                        onOpenAlbum(track.albumName)
                                    },
                                    onUseInCreate = {
                                        onDismiss()
                                        onUseInCreate(track)
                                    },
                                )
                            }

                            FullPlayerPanelTab.LYRICS -> {
                                CompactMiniHeaderInSubTab(
                                    track = track,
                                    isPlaying = playerState.isPlaying,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onToggleFavorite = onToggleFavorite,
                                    isFavorite = isFavorite,
                                )
                                AuthorizedLyricsPanel(
                                    track = track,
                                    positionMs = displayedMs.toLong(),
                                    durationMs = maxDurMs.toLong(),
                                    isOwner = isTrackOwner,
                                    onSeekMs = onSeekMs,
                                    onEditTrackLyrics = onEditTrackLyrics?.let { cb -> { cb(track) } },
                                )
                                PlayerSeekBarOnly(
                                    displayedMs = displayedMs,
                                    maxDurMs = maxDurMs,
                                    displayedSec = displayedSec,
                                    durationSec = playerState.durationSec,
                                    onScrubChange = { scrubbingMs = it },
                                    onScrubFinished = {
                                        scrubbingMs?.toLong()?.let(onSeekMs)
                                        scrubbingMs = null
                                    },
                                )
                            }

                            FullPlayerPanelTab.QUEUE -> {
                                CompactMiniHeaderInSubTab(
                                    track = track,
                                    isPlaying = playerState.isPlaying,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onToggleFavorite = onToggleFavorite,
                                    isFavorite = isFavorite,
                                )
                                QueueManagementPanel(
                                    queue = playerState.queue,
                                    activeTrackId = track.id,
                                    isPlaying = playerState.isPlaying,
                                    onPlayQueueIndex = onPlayQueueIndex,
                                    onMoveQueueItem = onMoveQueueItem,
                                    onRemoveFromQueue = onRemoveFromQueue,
                                    onClearUpcomingQueue = onClearUpcomingQueue,
                                    onOpenAddTrackDialog = { showAddToQueueDialog = true },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddToQueueDialog) {
        AddTracksToQueueDialog(
            catalogTracks = catalogTracks.ifEmpty { playerState.queue },
            currentQueueIds = playerState.queue.map { it.id }.toSet(),
            onDismiss = { showAddToQueueDialog = false },
            onPlayNextInQueue = onPlayNextInQueue,
            onAddToQueue = onAddToQueue,
        )
    }
}

@Composable
private fun PlayerModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) SignalRed else CarbonSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, if (selected) SignalRed else GraphiticBorder, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactMiniHeaderInSubTab(
    track: MusicTrack,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onTogglePlayPause: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp)),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MusicArtworkThumb(track.artworkUrl, track.artworkRes, track.title, size = 44.dp, cornerRadius = 10.dp, isPlaying = isPlaying)
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${track.artist} • ${track.bpm} BPM", style = MaterialTheme.typography.labelSmall, color = SilverMist, maxLines = 1)
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) SignalRed else SilverMist,
                )
            }
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SignalRed),
            ) {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = PureWhite,
                )
            }
        }
    }
}

@Composable
private fun PlayerTrackHeader(
    track: MusicTrack,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenArtist: () -> Unit,
) {
    val favScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.18f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "fav_heart_scale",
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.headlineSmall,
                color = PureWhite,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.titleMedium,
                color = SignalRed,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onOpenArtist() }
                    .padding(vertical = 2.dp),
            )
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier
                .size(48.dp)
                .testTag("full_player_favorite"),
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (isFavorite) "Unfavorite song" else "Favorite song",
                tint = if (isFavorite) SignalRed else PureWhite,
                modifier = Modifier
                    .size(28.dp)
                    .scale(favScale),
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MusicTagBadge(label = track.genre, isRed = false)
        MusicTagBadge(label = "${track.bpm} BPM", isRed = false)
        MusicTagBadge(label = "${formatCompactCount(track.playsCount)} plays", isRed = false)
        MusicTagBadge(
            label = when (track.licenseType) {
                "PUBLIC_DOMAIN" -> "Public Domain"
                "CC_LICENSED" -> "Creative Commons"
                else -> "Creator Original"
            },
            isRed = true,
        )
    }

    if (track.description.isNotBlank()) {
        Text(
            text = track.description,
            style = MaterialTheme.typography.bodySmall,
            color = SilverMist,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PlayerSeekBarOnly(
    displayedMs: Float,
    maxDurMs: Float,
    displayedSec: Int,
    durationSec: Int,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = displayedMs,
            onValueChange = onScrubChange,
            onValueChangeFinished = onScrubFinished,
            valueRange = 0f..maxDurMs,
            colors = SliderDefaults.colors(
                thumbColor = PureWhite,
                activeTrackColor = SignalRed,
                inactiveTrackColor = GraphiticBorder,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("full_player_seek_slider"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatMusicDuration(displayedSec), style = MaterialTheme.typography.labelSmall, color = SilverMist)
            Text(formatMusicDuration(durationSec), style = MaterialTheme.typography.labelSmall, color = SilverMist)
        }
    }
}

@Composable
private fun PlayerControlsSection(
    track: MusicTrack,
    playerState: MusicPlayerUiState,
    displayedMs: Float,
    maxDurMs: Float,
    displayedSec: Int,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPlayPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlayNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenAlbum: () -> Unit,
    onUseInCreate: () -> Unit,
) {
    PlayerSeekBarOnly(
        displayedMs = displayedMs,
        maxDurMs = maxDurMs,
        displayedSec = displayedSec,
        durationSec = playerState.durationSec,
        onScrubChange = onScrubChange,
        onScrubFinished = onScrubFinished,
    )

    // Main Transport Controls
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier
                .size(48.dp)
                .testTag("full_player_shuffle"),
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = "Toggle shuffle",
                tint = if (playerState.shuffleEnabled) SignalRed else MutedAsh,
            )
        }

        IconButton(
            onClick = onPlayPrevious,
            modifier = Modifier
                .size(52.dp)
                .testTag("full_player_previous"),
        ) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = "Previous track",
                tint = PureWhite,
                modifier = Modifier.size(34.dp),
            )
        }

        IconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(SignalRed)
                .testTag("full_player_play_pause"),
        ) {
            if (playerState.isBuffering) {
                CircularProgressIndicator(
                    color = PureWhite,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp),
                )
            } else {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                    tint = PureWhite,
                    modifier = Modifier.size(36.dp),
                )
            }
        }

        IconButton(
            onClick = onPlayNext,
            modifier = Modifier
                .size(52.dp)
                .testTag("full_player_next"),
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = "Next track",
                tint = PureWhite,
                modifier = Modifier.size(34.dp),
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier
                .size(48.dp)
                .testTag("full_player_repeat"),
        ) {
            val icon = if (playerState.repeatMode == MusicRepeatMode.ONE) {
                Icons.Filled.RepeatOne
            } else {
                Icons.Filled.Repeat
            }
            Icon(
                imageVector = icon,
                contentDescription = "Cycle repeat mode (${playerState.repeatMode.name})",
                tint = if (playerState.repeatMode == MusicRepeatMode.OFF) MutedAsh else SignalRed,
            )
        }
    }

    // Playback Speed Bar
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Speed",
            style = MaterialTheme.typography.labelMedium,
            color = SilverMist,
            modifier = Modifier.padding(end = 4.dp),
        )
        listOf(0.85f, 1.0f, 1.25f, 1.5f).forEach { speed ->
            val selected = abs(playerState.playbackSpeed - speed) < 0.03f
            Surface(
                color = if (selected) SignalRed else CarbonSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .border(
                        1.dp,
                        if (selected) SignalRed else GraphiticBorder,
                        RoundedCornerShape(10.dp),
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSetPlaybackSpeed(speed) }
                    .testTag("player_speed_${formatSpeedLabel(speed)}"),
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${formatSpeedLabel(speed)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }

    // Volume Slider
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = { onVolumeChange(if (playerState.volume > 0f) 0f else 0.85f) },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = when {
                        playerState.volume <= 0.01f -> Icons.AutoMirrored.Filled.VolumeOff
                        playerState.volume < 0.5f -> Icons.AutoMirrored.Filled.VolumeDown
                        else -> Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = "Toggle mute volume",
                    tint = if (playerState.volume <= 0.01f) SignalRed else PureWhite,
                )
            }
            Slider(
                value = playerState.volume,
                onValueChange = onVolumeChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = PureWhite,
                    activeTrackColor = PureWhite,
                    inactiveTrackColor = GraphiticBorder,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("full_player_volume_slider"),
            )
            Text(
                text = "${(playerState.volume * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMist,
                modifier = Modifier.width(36.dp),
            )
        }
    }

    // Utility Bar
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onAddToPlaylist,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp), tint = PureWhite)
            Spacer(Modifier.width(6.dp))
            Text("Playlist", style = MaterialTheme.typography.labelMedium, color = PureWhite)
        }
        OutlinedButton(
            onClick = onOpenAlbum,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
            Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(18.dp), tint = PureWhite)
            Spacer(Modifier.width(6.dp))
            Text("Album", style = MaterialTheme.typography.labelMedium, color = PureWhite)
        }
        OutlinedButton(
            onClick = onUseInCreate,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
            Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp), tint = SignalRed)
            Spacer(Modifier.width(6.dp))
            Text("Use Reel", style = MaterialTheme.typography.labelMedium, color = PureWhite)
        }
    }
}

@Composable
fun MusicTagBadge(label: String, isRed: Boolean) {
    Surface(
        color = if (isRed) SignalRed.copy(alpha = 0.18f) else CharcoalElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.border(
            1.dp,
            if (isRed) SignalRed.copy(alpha = 0.5f) else GraphiticBorder,
            RoundedCornerShape(10.dp),
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isRed) SignalRed else SilverMist,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

fun formatSpeedLabel(speed: Float): String {
    return if (speed == 1.0f || speed == 1.5f) {
        String.format(java.util.Locale.US, "%.1f", speed)
    } else {
        String.format(java.util.Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
    }
}

fun formatMusicDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return "$m:${s.toString().padStart(2, '0')}"
}
