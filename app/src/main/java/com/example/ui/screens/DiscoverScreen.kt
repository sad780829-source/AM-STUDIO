package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChatConversation
import com.example.model.CreatorUser
import com.example.model.EditingTemplate
import com.example.model.MusicPlaylist
import com.example.model.MusicTrack
import com.example.model.VideoPost
import com.example.ui.components.MonochromeMediaSurface
import com.example.ui.components.StudioAvatar
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist
import com.example.videoeditor.BuiltInStudioTemplates
import com.example.videoeditor.ClipTransitionType
import com.example.videoeditor.EditorToolTab
import com.example.videoeditor.StudioTemplatePreset
import com.example.videoeditor.TemplateStudioCategory
import com.example.videoeditor.TemplatesEffectsStudioScreen
import com.example.videoeditor.TextAnimationPreset
import com.example.videoeditor.TextOverlayStyle
import com.example.videoeditor.VideoAspectRatio
import com.example.videoeditor.VideoFilterPreset
import com.example.viewmodel.MusicPlayerUiState

enum class DiscoverSection {
    EXPLORE,
    MUSIC,
    TEMPLATES,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    initialQuery: String,
    initialSection: DiscoverSection,
    users: List<CreatorUser>,
    posts: List<VideoPost>,
    tracks: List<MusicTrack>,
    templates: List<EditingTemplate>,
    musicPlayer: MusicPlayerUiState,
    musicPlaylists: List<MusicPlaylist>,
    favoriteTrackIds: Set<String>,
    recentlyPlayedTrackIds: List<String>,
    conversations: List<ChatConversation>,
    currentUser: CreatorUser,
    onToggleFollow: (String) -> Unit,
    onMessageUser: (CreatorUser) -> Unit,
    onPlayMusicTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onTogglePlayTrack: (MusicTrack) -> Unit,
    onToggleFavoriteTrack: (String) -> Unit,
    onCreateMusicPlaylist: (String, String) -> String,
    onDeleteMusicPlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, String) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onShareTrackToConversation: (String, MusicTrack) -> Unit,
    onUploadTrack: (String, String, String, String, String, String, String?, String?, String, Boolean, String) -> String?,
    onUpdateTrack: (String, String, String, String, String, String, String, String) -> String?,
    onRemoveTrack: (MusicTrack) -> Unit,
    onExpandFullPlayer: () -> Unit,
    onUseTrackInCreate: (MusicTrack) -> Unit,
    onUseTemplateInCreate: (EditingTemplate) -> Unit,
    onOpenPostFromSearch: () -> Unit,
    onSectionSelected: (DiscoverSection) -> Unit = {},
    onShufflePlayTracks: (List<MusicTrack>) -> Unit = { list -> list.firstOrNull()?.let { onPlayMusicTrack(it, list) } },
    onClearRecentlyPlayed: () -> Unit = {},
    onAddTrackToQueue: ((MusicTrack) -> Unit)? = null,
    studioTemplates: List<StudioTemplatePreset> = BuiltInStudioTemplates.presets,
    favoriteTemplateIds: Set<String> = emptySet(),
    onToggleFavoriteTemplate: (String) -> Unit = {},
    onApplyStudioTemplate: (StudioTemplatePreset) -> Unit = {},
    onApplyStudioTemplateAndExport: (StudioTemplatePreset) -> Unit = {},
    onOpenVideoEditorTab: (EditorToolTab) -> Unit = {},
    onUploadCustomTemplate: (
        String, String, TemplateStudioCategory, VideoAspectRatio, VideoFilterPreset,
        ClipTransitionType, TextOverlayStyle, TextAnimationPreset, String, String,
        Int, Int, String?, String?, Boolean,
    ) -> String? = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> null },
    onDeleteCustomTemplate: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currentUserId = currentUser.id
    var section by remember(initialSection) { mutableStateOf(initialSection) }
    var searchQuery by remember(initialQuery) { mutableStateOf(initialQuery) }
    var searchScope by remember { mutableStateOf("All") }

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            searchQuery = initialQuery
            section = DiscoverSection.EXPLORE
            onSectionSelected(DiscoverSection.EXPLORE)
        }
    }

    val cleanQuery = searchQuery.trim().lowercase()
    val filteredUsers = remember(users, cleanQuery, currentUserId) {
        users.filter {
            it.id != currentUserId && !it.isBlocked && !it.isSuspended &&
                (cleanQuery.isEmpty() ||
                    it.displayName.lowercase().contains(cleanQuery) ||
                    it.handle.lowercase().contains(cleanQuery) ||
                    it.bio.lowercase().contains(cleanQuery))
        }
    }
    val filteredPosts = remember(posts, cleanQuery) {
        posts.filter {
            cleanQuery.isEmpty() ||
                it.caption.lowercase().contains(cleanQuery) ||
                it.authorHandle.lowercase().contains(cleanQuery) ||
                it.tags.any { tag -> tag.lowercase().contains(cleanQuery) }
        }
    }
    val filteredTracks = remember(tracks, cleanQuery) {
        tracks.filter {
            cleanQuery.isEmpty() ||
                it.title.lowercase().contains(cleanQuery) ||
                it.artist.lowercase().contains(cleanQuery) ||
                it.genre.lowercase().contains(cleanQuery)
        }
    }
    val allTags = remember(posts, cleanQuery) {
        posts.flatMap { it.tags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .filter { cleanQuery.isEmpty() || it.key.contains(cleanQuery) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // Header + Search Input
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Discover Studio",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            if (section != DiscoverSection.MUSIC) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (section == DiscoverSection.TEMPLATES) {
                                "Search trending, birthday, gaming, sad, love, transitions..."
                            } else {
                                "Search users, videos, music, #hashtags"
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discover_search_input"),
                )
            }

            // Main Module Tabs: Explore / Music / Templates
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    Triple(DiscoverSection.EXPLORE, "Explore", Icons.Filled.Search),
                    Triple(DiscoverSection.MUSIC, "Music", Icons.Filled.MusicNote),
                    Triple(DiscoverSection.TEMPLATES, "Templates", Icons.Filled.AutoAwesome),
                ).forEach { (tab, label, icon) ->
                    val selected = section == tab
                    val activeContainer = if (tab == DiscoverSection.MUSIC) SignalRed else MaterialTheme.colorScheme.primary
                    val activeContent = if (tab == DiscoverSection.MUSIC) PureWhite else MaterialTheme.colorScheme.onPrimary
                    Surface(
                        color = if (selected) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                section = tab
                                onSectionSelected(tab)
                            }
                            .testTag("discover_tab_${label.lowercase()}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = if (selected) activeContent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) activeContent else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        when (section) {
            DiscoverSection.EXPLORE -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("All", "Users", "Videos", "Music", "Hashtags"), key = { it }) { scope ->
                                FilterChip(
                                    selected = searchScope == scope,
                                    onClick = { searchScope = scope },
                                    label = { Text(scope) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                )
                            }
                        }
                    }

                    if (searchScope == "All" || searchScope == "Hashtags") {
                        item {
                            Text("Trending Hashtags", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                allTags.forEach { (tag, count) ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { searchQuery = tag },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Filled.Tag, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurface)
                                            Spacer(Modifier.width(4.dp))
                                            Text("$tag ($count)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (searchScope == "All" || searchScope == "Users") {
                        item {
                            Text("Creators", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                        items(filteredUsers, key = { it.id }) { user ->
                            CreatorResultRow(
                                user = user,
                                onToggleFollow = { onToggleFollow(user.id) },
                                onMessage = { onMessageUser(user) },
                            )
                        }
                    }

                    if (searchScope == "All" || searchScope == "Music") {
                        item {
                            Text("Sounds & Audio", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                        items(filteredTracks, key = { "exp_${it.id}" }) { track ->
                            MusicTrackRow(
                                track = track.copy(isSaved = track.id in favoriteTrackIds || track.isSaved),
                                isActive = musicPlayer.activeTrack?.id == track.id,
                                isPlaying = musicPlayer.activeTrack?.id == track.id && musicPlayer.isPlaying,
                                onPlayToggle = { onTogglePlayTrack(track) },
                                onSaveToggle = { onToggleFavoriteTrack(track.id) },
                                onUseTrack = { onUseTrackInCreate(track) },
                            )
                        }
                    }

                    if (searchScope == "All" || searchScope == "Videos") {
                        item {
                            Text("Videos & Reels", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                        items(filteredPosts, key = { "vid_${it.id}" }) { post ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                    .clickable { onOpenPostFromSearch() },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MonochromeMediaSurface(
                                        mediaRes = post.mediaRes,
                                        mediaUri = post.mediaUri,
                                        contentDescription = post.caption,
                                        modifier = Modifier
                                            .width(72.dp)
                                            .height(96.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(post.authorHandle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                        Text(
                                            post.caption,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurface)
                                            Spacer(Modifier.width(4.dp))
                                            Text("${formatCompactCount(post.likesCount)} likes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            DiscoverSection.MUSIC -> {
                MusicPlatformScreen(
                    tracks = tracks,
                    playlists = musicPlaylists,
                    favoriteTrackIds = favoriteTrackIds,
                    recentlyPlayedTrackIds = recentlyPlayedTrackIds,
                    users = users,
                    conversations = conversations,
                    currentUser = currentUser,
                    musicPlayer = musicPlayer,
                    showEmbeddedHeader = false,
                    onPlayTrack = onPlayMusicTrack,
                    onToggleFavorite = onToggleFavoriteTrack,
                    onCreatePlaylist = onCreateMusicPlaylist,
                    onDeletePlaylist = onDeleteMusicPlaylist,
                    onAddTrackToPlaylist = onAddTrackToPlaylist,
                    onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                    onShareToConversation = onShareTrackToConversation,
                    onUploadTrack = onUploadTrack,
                    onUpdateTrack = onUpdateTrack,
                    onRemoveTrack = onRemoveTrack,
                    onToggleFollow = onToggleFollow,
                    onUseTrackInCreate = onUseTrackInCreate,
                    onExpandFullPlayer = onExpandFullPlayer,
                    onShufflePlay = onShufflePlayTracks,
                    onClearRecentlyPlayed = onClearRecentlyPlayed,
                    onMessageCreator = { uid ->
                        users.find { it.id == uid }?.let(onMessageUser)
                    },
                    onAddToQueue = onAddTrackToQueue,
                    modifier = Modifier.weight(1f),
                )
            }

            DiscoverSection.TEMPLATES -> {
                TemplatesEffectsStudioScreen(
                    templates = studioTemplates,
                    favoriteTemplateIds = favoriteTemplateIds,
                    searchQuery = searchQuery,
                    availableTracks = tracks,
                    currentUserHandle = currentUser.handle,
                    onToggleFavorite = onToggleFavoriteTemplate,
                    onApplyTemplate = onApplyStudioTemplate,
                    onApplyAndExport = onApplyStudioTemplateAndExport,
                    onOpenProEditorTab = onOpenVideoEditorTab,
                    onUploadCustomTemplate = onUploadCustomTemplate,
                    onDeleteCustomTemplate = onDeleteCustomTemplate,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CreatorResultRow(
    user: CreatorUser,
    onToggleFollow: () -> Unit,
    onMessage: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StudioAvatar(
                displayName = user.displayName,
                avatarRes = user.avatarRes,
                avatarUri = user.avatarUri,
                size = 48.dp,
                isVerified = user.isVerified,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(user.displayName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text("${user.handle} • ${formatCompactCount(user.followersCount)} followers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(
                onClick = onMessage,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text("Chat", style = MaterialTheme.typography.labelMedium)
            }
            Button(
                onClick = onToggleFollow,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (user.isFollowing) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                    contentColor = if (user.isFollowing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(if (user.isFollowing) "Following" else "Follow", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun MusicTrackRow(
    track: MusicTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlayToggle: () -> Unit,
    onSaveToggle: () -> Unit,
    onUseTrack: () -> Unit,
) {
    Surface(
        color = if (isActive) CharcoalElevated else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) PureWhite else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable { onPlayToggle() }
            .testTag("music_track_${track.id}"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) PureWhite else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else if (isActive) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                    contentDescription = "Play ${track.title}",
                    tint = if (isActive) ObsidianBlack else MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${track.artist} • ${track.genre} • ${track.bpm} BPM • ${formatCompactCount(track.usesCount)} reels",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onSaveToggle) {
                Icon(
                    imageVector = if (track.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = "Save sound",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            OutlinedButton(
                onClick = onUseTrack,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text("Use", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun TemplateCard(
    template: EditingTemplate,
    onUseTemplate: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp)),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.82f),
            ) {
                MonochromeMediaSurface(
                    mediaRes = template.previewRes,
                    filterStyle = template.filterPreset,
                    contentDescription = template.title,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.85f))
                            )
                        ),
                )
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = "${template.clipsCount} clips • ${template.durationLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                ) {
                    Text(template.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = SilverMist)
                    Text(template.title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = template.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Button(
                    onClick = onUseTemplate,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_template_${template.id}"),
                ) {
                    Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Use Template", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
