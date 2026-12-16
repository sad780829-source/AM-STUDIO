package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ChatConversation
import com.example.model.MusicAlbum
import com.example.model.MusicArtistProfile
import com.example.model.MusicPlaylist
import com.example.model.MusicTrack
import com.example.music.MusicCatalogHelper
import com.example.music.MusicUploadValidator
import com.example.ui.components.StudioAvatar
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist

@Composable
fun AlbumDetailDialog(
    album: MusicAlbum,
    activeTrackId: String?,
    isPlaying: Boolean,
    favoriteTrackIds: Set<String>,
    onDismiss: () -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (MusicTrack) -> Unit,
    onShareTrack: (MusicTrack) -> Unit,
    onShuffleAlbum: (List<MusicTrack>) -> Unit = { list -> list.firstOrNull()?.let { onPlayTrack(it, list) } },
    onOpenArtist: (String) -> Unit = {},
    onUseInCreate: (MusicTrack) -> Unit = {},
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack.copy(alpha = 0.92f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = CarbonSurface,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .heightIn(max = 760.dp)
                    .border(1.dp, GraphiticBorder, RoundedCornerShape(24.dp)),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF2D090C), CarbonSurface)
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MusicTagBadge(label = "ALBUM • ${album.releaseYear}", isRed = true)
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(48.dp).testTag("album_page_close"),
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close album page", tint = PureWhite)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MusicArtworkThumb(
                                    artworkUrl = album.artworkUrl,
                                    artworkRes = album.artworkRes,
                                    title = album.title,
                                    size = 104.dp,
                                    cornerRadius = 16.dp,
                                    isPlaying = album.tracks.any { it.id == activeTrackId } && isPlaying,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = album.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = album.artist,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SignalRed,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                onDismiss()
                                                onOpenArtist(album.artist)
                                            }
                                            .padding(vertical = 2.dp)
                                            .testTag("album_artist_link"),
                                    )
                                    Text(
                                        text = "${album.genre} • ${album.tracks.size} tracks • ${MusicCatalogHelper.formatTotalDuration(album.totalDurationSec)} • ${formatCompactCount(album.totalPlays)} plays",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMist,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = {
                                        album.tracks.firstOrNull()?.let { first ->
                                            onPlayTrack(first, album.tracks)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("album_play_all"),
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play Album")
                                }
                                OutlinedButton(
                                    onClick = { onShuffleAlbum(album.tracks) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("album_shuffle"),
                                ) {
                                    Icon(Icons.Filled.Shuffle, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle", color = PureWhite)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = GraphiticBorder)

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(album.tracks, key = { _, t -> t.id }) { index, track ->
                            val active = activeTrackId == track.id
                            val trackPlaying = active && isPlaying
                            val isFav = track.id in favoriteTrackIds
                            Surface(
                                color = if (active) CharcoalElevated else ObsidianBlack,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, if (active) SignalRed else GraphiticBorder, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onPlayTrack(track, album.tracks) },
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.width(24.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (trackPlaying) {
                                                Icon(Icons.Filled.GraphicEq, contentDescription = "Playing", tint = SignalRed, modifier = Modifier.size(18.dp))
                                            } else {
                                                Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = if (active) SignalRed else MutedAsh, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(track.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${track.bpm} BPM • ${formatMusicDuration(track.durationSec)} • ${formatCompactCount(track.playsCount)} plays",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SilverMist,
                                            )
                                        }
                                        IconButton(onClick = { onToggleFavorite(track.id) }, modifier = Modifier.size(48.dp)) {
                                            Icon(
                                                if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                contentDescription = "Favorite ${track.title}",
                                                tint = if (isFav) SignalRed else SilverMist,
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        IconButton(onClick = { onAddToPlaylist(track) }, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist", tint = SilverMist, modifier = Modifier.size(20.dp))
                                        }
                                        IconButton(onClick = { onShareTrack(track) }, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Filled.Share, contentDescription = "Share track", tint = SilverMist, modifier = Modifier.size(20.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                onDismiss()
                                                onUseInCreate(track)
                                            },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(Icons.Filled.MovieCreation, contentDescription = "Use track in reel", tint = PureWhite, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistProfileDialog(
    artist: MusicArtistProfile,
    activeTrackId: String?,
    isPlaying: Boolean,
    favoriteTrackIds: Set<String>,
    onDismiss: () -> Unit,
    onToggleFollow: ((String) -> Unit)?,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onShareTrack: (MusicTrack) -> Unit,
    albums: List<MusicAlbum> = emptyList(),
    onShuffleArtist: (List<MusicTrack>) -> Unit = { list -> list.firstOrNull()?.let { onPlayTrack(it, list) } },
    onOpenAlbum: (MusicAlbum) -> Unit = {},
    onMessageArtist: ((String) -> Unit)? = null,
    onAddToPlaylist: (MusicTrack) -> Unit = {},
    onUseInCreate: (MusicTrack) -> Unit = {},
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack.copy(alpha = 0.92f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = CarbonSurface,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .heightIn(max = 780.dp)
                    .border(1.dp, GraphiticBorder, RoundedCornerShape(24.dp)),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF2D090C), CarbonSurface)
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    MusicTagBadge(label = "ARTIST STUDIO", isRed = true)
                                    IconButton(
                                        onClick = onDismiss,
                                        modifier = Modifier.size(48.dp).testTag("artist_page_close"),
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close artist profile", tint = PureWhite)
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    StudioAvatar(
                                        displayName = artist.name,
                                        avatarRes = artist.avatarRes,
                                        avatarUri = artist.avatarUrl,
                                        size = 74.dp,
                                        isVerified = artist.isVerified,
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = artist.name,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = PureWhite,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (artist.isVerified) {
                                                Icon(Icons.Filled.Verified, contentDescription = "Verified artist", tint = SignalRed, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Text(artist.handle, style = MaterialTheme.typography.labelMedium, color = SignalRed)
                                        Text(artist.bio, style = MaterialTheme.typography.bodySmall, color = SilverMist, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                // Artist Metrics Strip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ObsidianBlack.copy(alpha = 0.65f))
                                        .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp))
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                ) {
                                    ArtistMetricItem(formatCompactCount(artist.followersCount), "Followers")
                                    ArtistMetricItem(formatCompactCount(artist.totalPlays), "Plays")
                                    ArtistMetricItem("${artist.tracks.size}", "Tracks")
                                    ArtistMetricItem("${albums.size}", "Albums")
                                }

                                // Action Row: Play All + Shuffle
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            artist.tracks.firstOrNull()?.let { onPlayTrack(it, artist.tracks) }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("artist_play_all"),
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Play All")
                                    }
                                    OutlinedButton(
                                        onClick = { onShuffleArtist(artist.tracks) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("artist_shuffle"),
                                    ) {
                                        Icon(Icons.Filled.Shuffle, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Shuffle", color = PureWhite)
                                    }
                                }

                                val linkedId = artist.linkedUserId
                                if (linkedId != null && (onToggleFollow != null || onMessageArtist != null)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        if (onToggleFollow != null) {
                                            Button(
                                                onClick = { onToggleFollow(linkedId) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (artist.isFollowing) CharcoalElevated else PureWhite,
                                                    contentColor = if (artist.isFollowing) PureWhite else ObsidianBlack,
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("artist_follow_button"),
                                            ) {
                                                Text(if (artist.isFollowing) "Following" else "Follow Creator")
                                            }
                                        }
                                        if (onMessageArtist != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    onDismiss()
                                                    onMessageArtist(linkedId)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("artist_message_button"),
                                            ) {
                                                Icon(Icons.Filled.Message, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Message", color = PureWhite)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (albums.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Albums & Singles", style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(albums, key = { it.id }) { album ->
                                        Surface(
                                            color = ObsidianBlack,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .width(138.dp)
                                                .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp))
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    onDismiss()
                                                    onOpenAlbum(album)
                                                },
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                MusicArtworkThumb(album.artworkUrl, album.artworkRes, album.title, size = 122.dp, cornerRadius = 10.dp)
                                                Text(album.title, style = MaterialTheme.typography.labelLarge, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${album.releaseYear} • ${album.tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Top Tracks",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }

                    itemsIndexed(artist.tracks, key = { _, t -> t.id }) { idx, track ->
                        val active = activeTrackId == track.id
                        val trackPlaying = active && isPlaying
                        val isFav = track.id in favoriteTrackIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) CharcoalElevated else ObsidianBlack)
                                .border(1.dp, if (active) SignalRed else GraphiticBorder, RoundedCornerShape(14.dp))
                                .clickable { onPlayTrack(track, artist.tracks) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "#${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) SignalRed else MutedAsh,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(24.dp),
                            )
                            Icon(
                                if (trackPlaying) Icons.Filled.Pause else if (active) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                                contentDescription = "Play ${track.title}",
                                tint = if (active) SignalRed else PureWhite,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${track.albumName} • ${formatCompactCount(track.playsCount)} plays",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(track.id) }, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = "Favorite ${track.title}",
                                    tint = if (isFav) SignalRed else SilverMist,
                                )
                            }
                            IconButton(onClick = { onAddToPlaylist(track) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist", tint = SilverMist, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { onShareTrack(track) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.Share, contentDescription = "Share track", tint = SilverMist, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistMetricItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = SilverMist)
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, description: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = PureWhite,
        textContentColor = SilverMist,
        title = { Text("Create Playlist", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Playlist Name") },
                    placeholder = { Text("Night Studio Rotation") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("playlist_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onCreate(title, description)
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                modifier = Modifier.testTag("confirm_create_playlist"),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SilverMist) }
        },
    )
}

@Composable
fun PlaylistDetailDialog(
    playlist: MusicPlaylist,
    allTracks: List<MusicTrack>,
    currentUserId: String,
    activeTrackId: String?,
    onDismiss: () -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onRemoveTrack: (playlistId: String, trackId: String) -> Unit,
    onDeletePlaylist: (playlistId: String) -> Unit,
) {
    val playlistTracks = remember(playlist.trackIds, allTracks) {
        val byId = allTracks.associateBy { it.id }
        playlist.trackIds.mapNotNull { byId[it] }
    }
    val canManage = playlist.ownerId == currentUserId || playlist.ownerId == "user_me"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = PureWhite,
        textContentColor = SilverMist,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.LibraryMusic, contentDescription = null, tint = SignalRed)
                Column(modifier = Modifier.weight(1f)) {
                    Text(playlist.title, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                    Text("${playlistTracks.size} tracks", style = MaterialTheme.typography.labelMedium, color = SilverMist)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (playlist.description.isNotBlank()) {
                    Text(playlist.description, style = MaterialTheme.typography.bodySmall, color = SilverMist)
                }
                if (playlistTracks.isNotEmpty()) {
                    Button(
                        onClick = { onPlayTrack(playlistTracks.first(), playlistTracks) },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Play Playlist")
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (playlistTracks.isEmpty()) {
                        item {
                            Text("No tracks yet. Tap + Playlist on any song to add it here.", style = MaterialTheme.typography.bodySmall, color = MutedAsh)
                        }
                    } else {
                        items(playlistTracks, key = { it.id }) { track ->
                            val active = activeTrackId == track.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) CharcoalElevated else ObsidianBlack)
                                    .border(1.dp, if (active) SignalRed else GraphiticBorder, RoundedCornerShape(12.dp))
                                    .clickable { onPlayTrack(track, playlistTracks) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MusicArtworkThumb(track.artworkUrl, track.artworkRes, track.title, size = 38.dp, cornerRadius = 8.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, style = MaterialTheme.typography.labelSmall, color = SilverMist)
                                }
                                if (canManage) {
                                    IconButton(
                                        onClick = { onRemoveTrack(playlist.id, track.id) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove from playlist", tint = SignalRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                if (canManage) {
                    OutlinedButton(
                        onClick = {
                            onDeletePlaylist(playlist.id)
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Playlist")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = PureWhite) }
        },
    )
}

@Composable
fun AddTrackToPlaylistDialog(
    track: MusicTrack,
    playlists: List<MusicPlaylist>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onAddToPlaylist: (playlistId: String, trackId: String) -> Unit,
    onCreateAndAdd: (title: String, trackId: String) -> Unit,
) {
    var quickPlaylistTitle by remember { mutableStateOf("") }
    val ownPlaylists = remember(playlists, currentUserId) {
        playlists.filter { it.ownerId == currentUserId || it.ownerId == "user_me" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = PureWhite,
        textContentColor = SilverMist,
        title = { Text("Add \"${track.title}\" to Playlist", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = quickPlaylistTitle,
                        onValueChange = { quickPlaylistTitle = it },
                        placeholder = { Text("New playlist name...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (quickPlaylistTitle.isNotBlank()) {
                                onCreateAndAdd(quickPlaylistTitle.trim(), track.id)
                                onDismiss()
                            }
                        },
                        enabled = quickPlaylistTitle.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Create and add")
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(ownPlaylists, key = { it.id }) { pl ->
                        val contains = track.id in pl.trackIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianBlack)
                                .border(1.dp, if (contains) SignalRed else GraphiticBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    onAddToPlaylist(pl.id, track.id)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.title, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                Text("${pl.trackIds.size} tracks", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                            }
                            if (contains) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Already added", tint = SignalRed)
                            } else {
                                Icon(Icons.Filled.Add, contentDescription = "Add", tint = PureWhite)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SilverMist) }
        },
    )
}

@Composable
fun ShareTrackSheetDialog(
    track: MusicTrack,
    conversations: List<ChatConversation>,
    onDismiss: () -> Unit,
    onShareToConversation: (conversationId: String, MusicTrack) -> Unit,
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = PureWhite,
        textContentColor = SilverMist,
        title = { Text("Share Song with Friends", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBlack)
                        .border(1.dp, GraphiticBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                ) {
                    MusicArtworkThumb(track.artworkUrl, track.artworkRes, track.title, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${track.artist} • ${track.genre}", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                    }
                }

                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "${track.title} — ${track.artist} on AM Music")
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Listen to \"${track.title}\" by ${track.artist} (${track.genre} • ${track.bpm} BPM) on AM STUDIO Music.",
                            )
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Song"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("share_song_system_sheet"),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share via System Apps")
                }

                Text("Send directly in AM Studio Chat:", style = MaterialTheme.typography.labelMedium, color = PureWhite)

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(conversations, key = { it.id }) { convo ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianBlack)
                                .border(1.dp, GraphiticBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    onShareToConversation(convo.id, track)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StudioAvatar(displayName = convo.title, avatarRes = convo.avatarRes, avatarUri = convo.avatarUri, size = 36.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(convo.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(convo.handleOrSubtitle, style = MaterialTheme.typography.labelSmall, color = MutedAsh, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = SignalRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = SilverMist) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadOrEditTrackDialog(
    editingTrack: MusicTrack? = null,
    defaultArtistName: String,
    onDismiss: () -> Unit,
    onUploadTrack: (
        title: String,
        artistName: String,
        albumName: String,
        category: String,
        description: String,
        bpmText: String,
        audioUri: String?,
        artworkUri: String?,
        licenseType: String,
        isRightsConfirmed: Boolean,
        lyrics: String,
    ) -> String?,
    onUpdateTrack: (
        trackId: String,
        title: String,
        artistName: String,
        albumName: String,
        category: String,
        description: String,
        bpmText: String,
        lyrics: String,
    ) -> String?,
) {
    val isEditing = editingTrack != null
    var title by remember(editingTrack) { mutableStateOf(editingTrack?.title ?: "") }
    var artistName by remember(editingTrack) { mutableStateOf(editingTrack?.artist ?: defaultArtistName) }
    var albumName by remember(editingTrack) { mutableStateOf(editingTrack?.albumName ?: "Singles") }
    var category by remember(editingTrack) { mutableStateOf(editingTrack?.genre ?: MusicUploadValidator.SUPPORTED_CATEGORIES.first()) }
    var description by remember(editingTrack) { mutableStateOf(editingTrack?.description ?: "") }
    var lyrics by remember(editingTrack) { mutableStateOf(editingTrack?.lyrics ?: "") }
    var bpmText by remember(editingTrack) { mutableStateOf((editingTrack?.bpm ?: 118).toString()) }
    var audioUri by remember(editingTrack) { mutableStateOf<String?>(editingTrack?.audioUrl) }
    var artworkUri by remember(editingTrack) { mutableStateOf<String?>(editingTrack?.artworkUrl) }
    var licenseType by remember(editingTrack) { mutableStateOf(editingTrack?.licenseType ?: "ORIGINAL") }
    var isRightsConfirmed by remember(editingTrack) { mutableStateOf(editingTrack?.isRightsConfirmed ?: false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            audioUri = uri.toString()
            validationError = null
        }
    }
    val artworkPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            artworkUri = uri.toString()
            validationError = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = PureWhite,
        textContentColor = SilverMist,
        title = {
            Text(
                text = if (isEditing) "Edit Song Metadata" else "Upload Original Music",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isEditing) {
                    Surface(
                        color = SignalRed.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    ) {
                        Text(
                            text = "Creator Rights Policy: Upload only original compositions, public-domain recordings, or audio you are explicitly licensed to distribute.",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(10.dp),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("pick_audio_button"),
                        ) {
                            Icon(Icons.Filled.AudioFile, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (audioUri != null) "Audio Ready" else "Select Audio", color = PureWhite, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { artworkPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("pick_artwork_button"),
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (artworkUri != null) "Cover Ready" else "Artwork", color = PureWhite, maxLines = 1)
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Song Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("upload_song_title_input"),
                )
                OutlinedTextField(
                    value = artistName,
                    onValueChange = { artistName = it; validationError = null },
                    label = { Text("Artist Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("upload_song_artist_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = albumName,
                        onValueChange = { albumName = it },
                        label = { Text("Album") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f),
                    )
                    OutlinedTextField(
                        value = bpmText,
                        onValueChange = { bpmText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("BPM") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f),
                    )
                }

                Text("Category", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MusicUploadValidator.SUPPORTED_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalRed,
                                selectedLabelColor = PureWhite,
                            ),
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Music Description") },
                    placeholder = { Text("Instruments, mood, credits, or licensing notes...") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = lyrics,
                    onValueChange = { lyrics = it; validationError = null },
                    label = { Text("Authorized Lyrics (optional, [mm:ss] synced supported)") },
                    placeholder = { Text("[00:00] First line...\n[00:04] Second line...") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("upload_song_lyrics_input"),
                )

                if (!isEditing) {
                    Text("Rights & License Declaration", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MusicUploadValidator.SUPPORTED_LICENSES.forEach { (code, label) ->
                            FilterChip(
                                selected = licenseType == code,
                                onClick = { licenseType = code },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PureWhite,
                                    selectedLabelColor = ObsidianBlack,
                                ),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { isRightsConfirmed = !isRightsConfirmed; validationError = null }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = isRightsConfirmed,
                            onCheckedChange = { isRightsConfirmed = it; validationError = null },
                            colors = CheckboxDefaults.colors(checkedColor = SignalRed, checkmarkColor = PureWhite),
                            modifier = Modifier.testTag("upload_rights_checkbox"),
                        )
                        Text(
                            text = "I confirm I own or hold valid rights/public-domain authorization to publish this music.",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalRed,
                        modifier = Modifier.testTag("upload_validation_error"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = if (isEditing && editingTrack != null) {
                        onUpdateTrack(editingTrack.id, title, artistName, albumName, category, description, bpmText, lyrics)
                    } else {
                        onUploadTrack(
                            title,
                            artistName,
                            albumName,
                            category,
                            description,
                            bpmText,
                            audioUri,
                            artworkUri,
                            licenseType,
                            isRightsConfirmed,
                            lyrics,
                        )
                    }
                    if (err != null) {
                        validationError = err
                    } else {
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                modifier = Modifier.testTag("submit_music_upload_button"),
            ) {
                Text(if (isEditing) "Save Changes" else "Publish Song")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SilverMist) }
        },
    )
}
