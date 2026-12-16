package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChatConversation
import com.example.model.CreatorUser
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
import com.example.viewmodel.MusicPlayerUiState

enum class MusicHubTab(val label: String) {
    HOME("Home"),
    TRENDING("Trending"),
    NEW_RELEASES("New"),
    RECENT("Recent"),
    PLAYLISTS("Playlists"),
    FAVORITES("Favorites"),
    STUDIO("My Uploads"),
}

@Composable
fun MusicPlatformScreen(
    tracks: List<MusicTrack>,
    playlists: List<MusicPlaylist>,
    favoriteTrackIds: Set<String>,
    recentlyPlayedTrackIds: List<String>,
    users: List<CreatorUser>,
    conversations: List<ChatConversation>,
    currentUser: CreatorUser,
    musicPlayer: MusicPlayerUiState,
    showEmbeddedHeader: Boolean = true,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCreatePlaylist: (String, String) -> String,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, String) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onShareToConversation: (String, MusicTrack) -> Unit,
    onUploadTrack: (String, String, String, String, String, String, String?, String?, String, Boolean, String) -> String?,
    onUpdateTrack: (String, String, String, String, String, String, String, String) -> String?,
    onRemoveTrack: (MusicTrack) -> Unit,
    onToggleFollow: (String) -> Unit,
    onUseTrackInCreate: (MusicTrack) -> Unit,
    onExpandFullPlayer: () -> Unit,
    onShufflePlay: (List<MusicTrack>) -> Unit = { list -> list.firstOrNull()?.let { onPlayTrack(it, list) } },
    onClearRecentlyPlayed: () -> Unit = {},
    onMessageCreator: (String) -> Unit = {},
    onAddToQueue: ((MusicTrack) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf(MusicHubTab.HOME) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    var selectedAlbum by remember { mutableStateOf<MusicAlbum?>(null) }
    var selectedArtist by remember { mutableStateOf<MusicArtistProfile?>(null) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var shareTrackTarget by remember { mutableStateOf<MusicTrack?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var showUploadDialog by remember { mutableStateOf(false) }
    var editingTrack by remember { mutableStateOf<MusicTrack?>(null) }

    val cleanQuery = searchQuery.trim().lowercase()
    val categoryOptions = remember { listOf("All") + MusicUploadValidator.SUPPORTED_CATEGORIES }

    val trendingTracks = remember(tracks, selectedCategory, cleanQuery) {
        MusicCatalogHelper.rankTrendingTracks(tracks, category = selectedCategory, query = cleanQuery)
    }
    val newReleaseTracks = remember(tracks, selectedCategory, cleanQuery) {
        MusicCatalogHelper.rankNewReleases(tracks, category = selectedCategory, query = cleanQuery)
    }
    val recentlyPlayedTracks = remember(recentlyPlayedTrackIds, tracks) {
        val byId = tracks.associateBy { it.id }
        recentlyPlayedTrackIds.mapNotNull { byId[it] }
    }
    val favoriteTracks = remember(favoriteTrackIds, tracks) {
        tracks.filter { it.id in favoriteTrackIds }
    }
    val myUploadedTracks = remember(tracks, currentUser.id) {
        tracks.filter { it.uploaderId == currentUser.id && !it.id.startsWith("trk_") }
    }

    val albums = remember(tracks) {
        MusicCatalogHelper.buildAlbums(tracks)
    }
    val artists = remember(tracks, users, currentUser.id) {
        MusicCatalogHelper.buildArtists(tracks, users, currentUser.id)
    }

    val openArtistByName: (String) -> Unit = { name ->
        selectedArtist = MusicCatalogHelper.findArtistByName(artists, name) ?: artists.firstOrNull()
    }
    val openAlbumByName: (String) -> Unit = { name ->
        selectedAlbum = MusicCatalogHelper.findAlbumByName(albums, name) ?: albums.firstOrNull()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
    ) {
        val isWide = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (showEmbeddedHeader) Modifier.statusBarsPadding() else Modifier),
        ) {
            // Top Music Branding + Search + Upload CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF1D0708), ObsidianBlack))
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SignalRed),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = PureWhite, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text("AM MUSIC", style = MaterialTheme.typography.titleLarge, color = PureWhite, fontWeight = FontWeight.Bold)
                            Text("Creator-Owned Audio & Lossless Stems", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                        }
                    }

                    Button(
                        onClick = { showUploadDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("music_upload_button"),
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Song", style = MaterialTheme.typography.labelMedium)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search songs, artists, albums, categories...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search songs", tint = SignalRed) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = SilverMist)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SignalRed,
                        unfocusedBorderColor = GraphiticBorder,
                        focusedContainerColor = CarbonSurface,
                        unfocusedContainerColor = CarbonSurface,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("music_search_input"),
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MusicHubTab.entries, key = { it.name }) { tab ->
                        val selected = selectedTab == tab
                        Surface(
                            color = if (selected) SignalRed else CharcoalElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .border(1.dp, if (selected) SignalRed else GraphiticBorder, RoundedCornerShape(12.dp))
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedTab = tab }
                                .testTag("music_hub_tab_${tab.name.lowercase()}"),
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }

            // Main Content
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (selectedTab) {
                    MusicHubTab.HOME -> {
                        // Hero Spotlight
                        trendingTracks.firstOrNull()?.let { hero ->
                            item {
                                HeroMusicSpotlight(
                                    track = hero,
                                    isPlaying = musicPlayer.activeTrack?.id == hero.id && musicPlayer.isPlaying,
                                    onPlay = { onPlayTrack(hero, trendingTracks) },
                                    onExpandPlayer = onExpandFullPlayer,
                                    onAddPlaylist = { addToPlaylistTrack = hero },
                                )
                            }
                        }

                        // Categories Filter
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Categories", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(categoryOptions, key = { "home_cat_$it" }) { cat ->
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = cat },
                                            label = { Text(cat) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = SignalRed,
                                                selectedLabelColor = PureWhite,
                                                containerColor = CharcoalElevated,
                                                labelColor = SilverMist,
                                            ),
                                            modifier = Modifier.testTag("music_category_${cat.lowercase().replace(" ", "_")}"),
                                        )
                                    }
                                }
                            }
                        }

                        // Recently Played
                        if (recentlyPlayedTracks.isNotEmpty() && cleanQuery.isEmpty() && selectedCategory == "All") {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    SectionHeaderRow(title = "Recently Played", icon = Icons.Filled.History)
                                    TextButton(
                                        onClick = { selectedTab = MusicHubTab.RECENT },
                                        modifier = Modifier.testTag("recent_see_all_button"),
                                    ) {
                                        Text("See All", color = SignalRed)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(recentlyPlayedTracks, key = { "rec_${it.id}" }) { track ->
                                        CompactSquareTrackCard(
                                            track = track,
                                            isActive = musicPlayer.activeTrack?.id == track.id,
                                            onClick = { onPlayTrack(track, recentlyPlayedTracks) },
                                        )
                                    }
                                }
                            }
                        }

                        // Trending Top Tracks
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                SectionHeaderRow(title = "Trending Songs", icon = Icons.Filled.TrendingUp)
                                TextButton(onClick = { selectedTab = MusicHubTab.TRENDING }) {
                                    Text("Full Chart", color = SignalRed)
                                }
                            }
                        }
                        itemsIndexed(trendingTracks.take(if (isWide) 6 else 4), key = { _, t -> "tr_${t.id}" }) { idx, track ->
                            MusicCatalogRow(
                                rank = idx + 1,
                                track = track,
                                isActive = musicPlayer.activeTrack?.id == track.id,
                                isPlaying = musicPlayer.activeTrack?.id == track.id && musicPlayer.isPlaying,
                                isFavorite = track.id in favoriteTrackIds,
                                onPlay = { onPlayTrack(track, trendingTracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onAddToPlaylist = { addToPlaylistTrack = track },
                                onShare = { shareTrackTarget = track },
                                onOpenArtist = { openArtistByName(track.artist) },
                                onUseInCreate = { onUseTrackInCreate(track) },
                                onAddToQueue = onAddToQueue?.let { cb -> { cb(track) } },
                            )
                        }

                        // New Releases Shelf
                        if (newReleaseTracks.isNotEmpty()) {
                            item {
                                SectionHeaderRow(title = "New Releases", icon = Icons.Filled.NewReleases)
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(newReleaseTracks, key = { "new_${it.id}" }) { track ->
                                        CompactSquareTrackCard(
                                            track = track,
                                            isActive = musicPlayer.activeTrack?.id == track.id,
                                            badgeText = "NEW",
                                            onClick = { onPlayTrack(track, newReleaseTracks) },
                                        )
                                    }
                                }
                            }
                        }

                        // Artists Shelf
                        item {
                            Text("Featured Artists", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(artists, key = { it.id }) { artist ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(96.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { selectedArtist = artist }
                                            .padding(6.dp)
                                            .testTag("artist_card_${artist.id}"),
                                    ) {
                                        StudioAvatar(
                                            displayName = artist.name,
                                            avatarRes = artist.avatarRes,
                                            avatarUri = artist.avatarUrl,
                                            size = 62.dp,
                                            isVerified = artist.isVerified,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(artist.name, style = MaterialTheme.typography.labelMedium, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = if (artist.followersCount > 0) "${formatCompactCount(artist.followersCount)} fans" else "${artist.tracks.size} tracks",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedAsh,
                                        )
                                    }
                                }
                            }
                        }

                        // Albums Shelf
                        item {
                            Text("Albums & Studio EPs", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(albums, key = { it.id }) { album ->
                                    Surface(
                                        color = CarbonSurface,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .width(158.dp)
                                            .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp))
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { selectedAlbum = album }
                                            .testTag("album_card_${album.id}"),
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MusicArtworkThumb(album.artworkUrl, album.artworkRes, album.title, size = 138.dp, cornerRadius = 10.dp)
                                            Text(album.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${album.artist} • ${album.tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = SilverMist, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MusicHubTab.TRENDING -> {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(categoryOptions, key = { "tr_cat_$it" }) { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SignalRed,
                                            selectedLabelColor = PureWhite,
                                            containerColor = CharcoalElevated,
                                            labelColor = SilverMist,
                                        ),
                                    )
                                }
                            }
                        }

                        item {
                            Surface(
                                color = CharcoalElevated,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SignalRed.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SectionHeaderRow(title = "AM Studio Trending Charts", icon = Icons.Filled.TrendingUp)
                                    Text(
                                        text = "Ranked in real time by stream plays, reel sync uses, and trending boosts (${trendingTracks.size} tracks).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverMist,
                                    )
                                    if (trendingTracks.isNotEmpty()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Button(
                                                onClick = { onPlayTrack(trendingTracks.first(), trendingTracks) },
                                                colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("trending_play_all"),
                                            ) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Play Top Chart")
                                            }
                                            OutlinedButton(
                                                onClick = { onShufflePlay(trendingTracks) },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("trending_shuffle"),
                                            ) {
                                                Icon(Icons.Filled.Shuffle, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Shuffle Chart", color = PureWhite)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        itemsIndexed(trendingTracks, key = { _, t -> "chart_${t.id}" }) { idx, track ->
                            MusicCatalogRow(
                                rank = idx + 1,
                                track = track,
                                isActive = musicPlayer.activeTrack?.id == track.id,
                                isPlaying = musicPlayer.activeTrack?.id == track.id && musicPlayer.isPlaying,
                                isFavorite = track.id in favoriteTrackIds,
                                onPlay = { onPlayTrack(track, trendingTracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onAddToPlaylist = { addToPlaylistTrack = track },
                                onShare = { shareTrackTarget = track },
                                onOpenArtist = { openArtistByName(track.artist) },
                                onUseInCreate = { onUseTrackInCreate(track) },
                                onAddToQueue = onAddToQueue?.let { cb -> { cb(track) } },
                            )
                        }
                    }

                    MusicHubTab.NEW_RELEASES -> {
                        item {
                            SectionHeaderRow(title = "Fresh Studio Drops", icon = Icons.Filled.NewReleases)
                        }
                        items(newReleaseTracks, key = { "fresh_${it.id}" }) { track ->
                            MusicCatalogRow(
                                rank = null,
                                track = track,
                                isActive = musicPlayer.activeTrack?.id == track.id,
                                isPlaying = musicPlayer.activeTrack?.id == track.id && musicPlayer.isPlaying,
                                isFavorite = track.id in favoriteTrackIds,
                                onPlay = { onPlayTrack(track, newReleaseTracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onAddToPlaylist = { addToPlaylistTrack = track },
                                onShare = { shareTrackTarget = track },
                                onOpenArtist = { openArtistByName(track.artist) },
                                onUseInCreate = { onUseTrackInCreate(track) },
                                onAddToQueue = onAddToQueue?.let { cb -> { cb(track) } },
                            )
                        }
                    }

                    MusicHubTab.RECENT -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    SectionHeaderRow(title = "Recently Played (${recentlyPlayedTracks.size})", icon = Icons.Filled.History)
                                    if (recentlyPlayedTracks.isNotEmpty()) {
                                        TextButton(
                                            onClick = onClearRecentlyPlayed,
                                            modifier = Modifier.testTag("clear_recent_history_button"),
                                        ) {
                                            Text("Clear History", color = SignalRed)
                                        }
                                    }
                                }
                                if (recentlyPlayedTracks.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = { onPlayTrack(recentlyPlayedTracks.first(), recentlyPlayedTracks) },
                                            colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("recent_play_all"),
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Play Recent")
                                        }
                                        OutlinedButton(
                                            onClick = { onShufflePlay(recentlyPlayedTracks) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(Icons.Filled.Shuffle, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Shuffle", color = PureWhite)
                                        }
                                    }
                                }
                            }
                        }

                        if (recentlyPlayedTracks.isEmpty()) {
                            item {
                                Surface(
                                    color = CarbonSurface,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp)),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Filled.History, contentDescription = null, tint = SignalRed, modifier = Modifier.size(32.dp))
                                        Text("No Recently Played Tracks", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        Text(
                                            "Any song you stream in AM Music appears here for instant replay and Supabase sync.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedAsh,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(recentlyPlayedTracks, key = { "recent_tab_${it.id}" }) { track ->
                                MusicCatalogRow(
                                    rank = null,
                                    track = track,
                                    isActive = musicPlayer.activeTrack?.id == track.id,
                                    isPlaying = musicPlayer.activeTrack?.id == track.id && musicPlayer.isPlaying,
                                    isFavorite = track.id in favoriteTrackIds,
                                    onPlay = { onPlayTrack(track, recentlyPlayedTracks) },
                                    onToggleFavorite = { onToggleFavorite(track.id) },
                                    onAddToPlaylist = { addToPlaylistTrack = track },
                                    onShare = { shareTrackTarget = track },
                                    onOpenArtist = { openArtistByName(track.artist) },
                                    onUseInCreate = { onUseTrackInCreate(track) },
                                    onAddToQueue = onAddToQueue?.let { cb -> { cb(track) } },
                                )
                            }
                        }
                    }

                    MusicHubTab.PLAYLISTS -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                SectionHeaderRow(title = "Playlists", icon = Icons.Filled.LibraryMusic)
                                Button(
                                    onClick = { showCreatePlaylist = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("create_playlist_button"),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("New Playlist")
                                }
                            }
                        }
                        items(playlists, key = { it.id }) { pl ->
                            Surface(
                                color = CarbonSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedPlaylistId = pl.id }
                                    .testTag("playlist_card_${pl.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SignalRed.copy(alpha = 0.2f))
                                            .border(1.dp, SignalRed.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Filled.LibraryMusic, contentDescription = null, tint = SignalRed)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        Text("${pl.trackIds.size} tracks • ${pl.createdAtLabel}", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                                    }
                                    if (pl.trackIds.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                val plTracks = pl.trackIds.mapNotNull { tid -> tracks.find { it.id == tid } }
                                                plTracks.firstOrNull()?.let { onPlayTrack(it, plTracks) }
                                            },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play playlist", tint = PureWhite)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MusicHubTab.FAVORITES -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                SectionHeaderRow(title = "Favorite Songs (${favoriteTracks.size})", icon = Icons.Filled.Favorite)
                                if (favoriteTracks.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { onPlayTrack(favoriteTracks.first(), favoriteTracks) },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = SignalRed, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Play All", color = PureWhite)
                                    }
                                }
                            }
                        }
                        if (favoriteTracks.isEmpty()) {
                            item {
                                Text("Tap the heart icon on any song to save it to Favorites.", style = MaterialTheme.typography.bodyMedium, color = MutedAsh)
                            }
                        } else {
                            items(favoriteTracks, key = { "fav_${it.id}" }) { track ->
                                MusicCatalogRow(
                                    rank = null,
                                    track = track,
                                    isActive = musicPlayer.activeTrack?.id == track.id,
                                    isPlaying = musicPlayer.activeTrack?.id == track.id && musicPlayer.isPlaying,
                                    isFavorite = true,
                                    onPlay = { onPlayTrack(track, favoriteTracks) },
                                    onToggleFavorite = { onToggleFavorite(track.id) },
                                    onAddToPlaylist = { addToPlaylistTrack = track },
                                    onShare = { shareTrackTarget = track },
                                    onOpenArtist = { openArtistByName(track.artist) },
                                    onUseInCreate = { onUseTrackInCreate(track) },
                                    onAddToQueue = onAddToQueue?.let { cb -> { cb(track) } },
                                )
                            }
                        }
                    }

                    MusicHubTab.STUDIO -> {
                        item {
                            Surface(
                                color = CharcoalElevated,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SignalRed.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Creator Audio Studio", style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Upload original, public-domain, or Creative Commons tracks with album artwork and publish directly to Supabase Storage.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverMist,
                                    )
                                    Button(
                                        onClick = { showUploadDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Upload Original Song")
                                    }
                                }
                            }
                        }

                        if (myUploadedTracks.isEmpty()) {
                            item {
                                Text("You haven't uploaded any original songs yet.", style = MaterialTheme.typography.bodyMedium, color = MutedAsh)
                            }
                        } else {
                            items(myUploadedTracks, key = { "own_${it.id}" }) { track ->
                                Surface(
                                    color = CarbonSurface,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        MusicArtworkThumb(
                                            track.artworkUrl,
                                            track.artworkRes,
                                            track.title,
                                            size = 48.dp,
                                            isPlaying = musicPlayer.activeTrack?.id == track.id && musicPlayer.isPlaying,
                                            modifier = Modifier.clickable { onPlayTrack(track, myUploadedTracks) },
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(track.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${track.artist} • ${track.genre} • ${track.playsCount} plays", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                                        }
                                        IconButton(onClick = { editingTrack = track }, modifier = Modifier.size(48.dp).testTag("edit_upload_${track.id}")) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit song", tint = PureWhite)
                                        }
                                        IconButton(onClick = { onRemoveTrack(track) }, modifier = Modifier.size(48.dp).testTag("delete_upload_${track.id}")) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove song", tint = SignalRed)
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

    // Dialogs & Sheets
    selectedAlbum?.let { album ->
        AlbumDetailDialog(
            album = album,
            activeTrackId = musicPlayer.activeTrack?.id,
            isPlaying = musicPlayer.isPlaying,
            favoriteTrackIds = favoriteTrackIds,
            onDismiss = { selectedAlbum = null },
            onPlayTrack = onPlayTrack,
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = { addToPlaylistTrack = it },
            onShareTrack = { shareTrackTarget = it },
            onShuffleAlbum = onShufflePlay,
            onOpenArtist = { artistName ->
                selectedAlbum = null
                openArtistByName(artistName)
            },
            onUseInCreate = onUseTrackInCreate,
        )
    }

    selectedArtist?.let { artist ->
        val freshArtist = artists.find { it.id == artist.id } ?: artist
        val artistAlbums = albums.filter { alb -> alb.artist.equals(freshArtist.name, ignoreCase = true) }
        ArtistProfileDialog(
            artist = freshArtist,
            activeTrackId = musicPlayer.activeTrack?.id,
            isPlaying = musicPlayer.isPlaying,
            favoriteTrackIds = favoriteTrackIds,
            onDismiss = { selectedArtist = null },
            onToggleFollow = onToggleFollow,
            onPlayTrack = onPlayTrack,
            onToggleFavorite = onToggleFavorite,
            onShareTrack = { shareTrackTarget = it },
            albums = artistAlbums,
            onShuffleArtist = onShufflePlay,
            onOpenAlbum = { album ->
                selectedArtist = null
                selectedAlbum = album
            },
            onMessageArtist = { uid ->
                selectedArtist = null
                onMessageCreator(uid)
            },
            onAddToPlaylist = { addToPlaylistTrack = it },
            onUseInCreate = onUseTrackInCreate,
        )
    }

    selectedPlaylistId?.let { pid ->
        playlists.find { it.id == pid }?.let { pl ->
            PlaylistDetailDialog(
                playlist = pl,
                allTracks = tracks,
                currentUserId = currentUser.id,
                activeTrackId = musicPlayer.activeTrack?.id,
                onDismiss = { selectedPlaylistId = null },
                onPlayTrack = onPlayTrack,
                onRemoveTrack = onRemoveTrackFromPlaylist,
                onDeletePlaylist = onDeletePlaylist,
            )
        }
    }

    addToPlaylistTrack?.let { target ->
        AddTrackToPlaylistDialog(
            track = target,
            playlists = playlists,
            currentUserId = currentUser.id,
            onDismiss = { addToPlaylistTrack = null },
            onAddToPlaylist = onAddTrackToPlaylist,
            onCreateAndAdd = { plTitle, tid ->
                val newId = onCreatePlaylist(plTitle, "")
                onAddTrackToPlaylist(newId, tid)
            },
        )
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onCreate = { t, d -> onCreatePlaylist(t, d) },
        )
    }

    shareTrackTarget?.let { target ->
        ShareTrackSheetDialog(
            track = target,
            conversations = conversations,
            onDismiss = { shareTrackTarget = null },
            onShareToConversation = onShareToConversation,
        )
    }

    if (showUploadDialog || editingTrack != null) {
        UploadOrEditTrackDialog(
            editingTrack = editingTrack,
            defaultArtistName = currentUser.displayName,
            onDismiss = {
                showUploadDialog = false
                editingTrack = null
            },
            onUploadTrack = onUploadTrack,
            onUpdateTrack = onUpdateTrack,
        )
    }
}

@Composable
private fun HeroMusicSpotlight(
    track: MusicTrack,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onExpandPlayer: () -> Unit,
    onAddPlaylist: () -> Unit,
) {
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SignalRed.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable { onExpandPlayer() },
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF310A0C), Color(0xFF101015), ObsidianBlack)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(SignalRed.copy(alpha = 0.25f), Color.Transparent)),
                    radius = size.width * 0.45f,
                    center = Offset(size.width * 0.15f, size.height * 0.3f),
                )
            }
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MusicArtworkThumb(track.artworkUrl, track.artworkRes, track.title, size = 84.dp, cornerRadius = 16.dp, isPlaying = isPlaying)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SPOTLIGHT TRACK", style = MaterialTheme.typography.labelSmall, color = SignalRed, fontWeight = FontWeight.Bold)
                    Text(track.title, style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${track.artist} • ${track.genre} • ${track.bpm} BPM", style = MaterialTheme.typography.labelSmall, color = SilverMist, maxLines = 1)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onPlay,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPlaying) "Pause" else "Play Now", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onAddPlaylist,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CompactSquareTrackCard(
    track: MusicTrack,
    isActive: Boolean,
    badgeText: String? = null,
    onClick: () -> Unit,
) {
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .width(136.dp)
            .border(1.dp, if (isActive) SignalRed else GraphiticBorder, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box {
                MusicArtworkThumb(track.artworkUrl, track.artworkRes, track.title, size = 120.dp, cornerRadius = 10.dp, isPlaying = isActive)
                if (badgeText != null) {
                    Surface(
                        color = SignalRed,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                    ) {
                        Text(badgeText, style = MaterialTheme.typography.labelSmall, color = PureWhite, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            Text(track.title, style = MaterialTheme.typography.labelLarge, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = MaterialTheme.typography.labelSmall, color = SilverMist, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MusicCatalogRow(
    rank: Int?,
    track: MusicTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onOpenArtist: () -> Unit,
    onUseInCreate: () -> Unit,
    onAddToQueue: (() -> Unit)? = null,
) {
    Surface(
        color = if (isActive) CharcoalElevated else CarbonSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) SignalRed else GraphiticBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable { onPlay() }
            .testTag("music_track_${track.id}"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (rank != null) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (rank <= 3) SignalRed else MutedAsh,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(26.dp),
                    )
                }

                Box(contentAlignment = Alignment.Center) {
                    MusicArtworkThumb(
                        artworkUrl = track.artworkUrl,
                        artworkRes = track.artworkRes,
                        title = track.title,
                        size = 48.dp,
                        cornerRadius = 10.dp,
                        isPlaying = isPlaying,
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else if (isActive) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause ${track.title}" else "Play ${track.title}",
                            tint = if (isActive) SignalRed else PureWhite,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${track.artist} • ${track.genre} • ${formatCompactCount(track.playsCount)} plays",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onOpenArtist() },
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(48.dp).testTag("fav_track_${track.id}"),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorite ${track.title}",
                        tint = if (isFavorite) SignalRed else SilverMist,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(
                    onClick = onOpenArtist,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.Person, contentDescription = "Open artist ${track.artist}", tint = SilverMist, modifier = Modifier.size(19.dp))
                }
                if (onAddToQueue != null) {
                    IconButton(
                        onClick = onAddToQueue,
                        modifier = Modifier.size(48.dp).testTag("queue_add_${track.id}"),
                    ) {
                        Icon(Icons.Filled.QueuePlayNext, contentDescription = "Add ${track.title} to queue", tint = SignalRed, modifier = Modifier.size(19.dp))
                    }
                }
                IconButton(
                    onClick = onAddToPlaylist,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist", tint = SilverMist, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = "Share track", tint = SilverMist, modifier = Modifier.size(19.dp))
                }
                IconButton(
                    onClick = onUseInCreate,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.MovieCreation, contentDescription = "Use track in reel", tint = PureWhite, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}
