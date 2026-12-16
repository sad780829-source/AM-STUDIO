package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.supabase.SupabaseConnectionTestResult
import com.example.model.CreatorUser
import com.example.model.ModerationReport
import com.example.model.MusicTrack
import com.example.model.NotificationItem
import com.example.model.NotificationType
import com.example.model.ReportStatus
import com.example.model.UserSettings
import com.example.model.VideoPost
import com.example.model.WalletSummary
import com.example.ui.components.MonochromeMediaSurface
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
fun ProfileScreen(
    currentUser: CreatorUser,
    allUsers: List<CreatorUser>,
    posts: List<VideoPost>,
    isDarkTheme: Boolean,
    isSupabaseConfigured: Boolean = false,
    isLiveSupabaseSession: Boolean = false,
    isTestingConnection: Boolean = false,
    connectionTestResult: SupabaseConnectionTestResult? = null,
    onTestConnection: () -> Unit = {},
    onToggleTheme: () -> Unit,
    onUpdateProfile: (displayName: String, bio: String, isPrivate: Boolean, avatarUri: String?, handle: String?) -> Unit,
    onOpenWallet: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenPolicies: () -> Unit = {},
    onUnblockUser: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onSignOut: () -> Unit,
    musicTracks: List<MusicTrack> = emptyList(),
    activeTrackId: String? = null,
    isMusicPlaying: Boolean = false,
    userSettings: UserSettings = UserSettings(darkTheme = isDarkTheme),
    onUpdateUserSettings: ((UserSettings) -> UserSettings) -> Unit = { _ -> onToggleTheme() },
    onRefreshSupabase: () -> Unit = {},
    onPlayMusicTrack: (MusicTrack, List<MusicTrack>) -> Unit = { _, _ -> },
    onClearRecentlyPlayed: () -> Unit = {},
    authEmail: String? = null,
    isEmailVerified: Boolean = false,
    rememberSession: Boolean = true,
    onRememberSessionChange: (Boolean) -> Unit = {},
    onChangePassword: (newPassword: String, confirmPassword: String) -> Unit = { _, _ -> },
    onResendVerificationEmail: (email: String) -> Unit = {},
    onRefreshVerificationStatus: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedGridTab by remember { mutableStateOf("Posts") }
    var showEditDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showConnectionsModal by remember { mutableStateOf<String?>(null) }

    val myPosts = remember(posts, currentUser.id) { posts.filter { it.authorId == currentUser.id } }
    val savedPosts = remember(posts) { posts.filter { it.isSaved } }
    val myMusicTracks = remember(musicTracks, currentUser.id, currentUser.displayName) {
        musicTracks.filter {
            it.uploaderId == currentUser.id ||
                it.artist.equals(currentUser.displayName, ignoreCase = true)
        }
    }
    val gridItems = if (selectedGridTab == "Posts") myPosts else savedPosts

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = currentUser.handle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (currentUser.isVerified) {
                        Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = SignalRed, modifier = Modifier.size(18.dp))
                    }
                    if (currentUser.isPrivateAccount) {
                        Icon(Icons.Filled.Lock, contentDescription = "Private Account", tint = MutedAsh, modifier = Modifier.size(16.dp))
                    }
                }

                Row {
                    IconButton(
                        onClick = onOpenWallet,
                        modifier = Modifier.size(48.dp).testTag("open_wallet_button"),
                    ) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Creator Wallet")
                    }
                    IconButton(
                        onClick = onOpenAdminPanel,
                        modifier = Modifier.size(48.dp).testTag("open_admin_button"),
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = "Admin Panel")
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.size(48.dp).testTag("open_settings_button"),
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Privacy and settings")
                    }
                }
            }

            // Profile Identity Card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(SignalRed.copy(alpha = 0.14f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StudioAvatar(
                            displayName = currentUser.displayName,
                            avatarRes = currentUser.avatarRes,
                            avatarUri = currentUser.avatarUri,
                            size = 86.dp,
                            isVerified = currentUser.isVerified,
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = currentUser.displayName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                            )
                            MusicTagBadge(label = currentUser.role.name, isRed = true)
                        }

                        if (userSettings.showOnlineStatus) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isLiveSupabaseSession) Color(0xFF34C759) else SignalRed),
                                )
                                Text(
                                    text = if (isLiveSupabaseSession) "Online • Supabase Cloud Synced" else "Studio Active • Local Session",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text(
                            text = currentUser.bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 380.dp),
                        )

                        // Stats Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            ProfileStatItem(formatCompactCount(myPosts.size), "Reels") { selectedGridTab = "Posts" }
                            ProfileStatItem(formatCompactCount(myMusicTracks.size), "Tracks") { selectedGridTab = "Music" }
                            ProfileStatItem(formatCompactCount(currentUser.followersCount), "Followers") {
                                showConnectionsModal = "Followers"
                            }
                            ProfileStatItem(formatCompactCount(currentUser.followingCount), "Following") {
                                showConnectionsModal = "Following"
                            }
                        }

                        // Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_profile_button"),
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit Profile")
                            }
                            Button(
                                onClick = { showSettingsSheet = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SignalRed,
                                    contentColor = PureWhite,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("profile_settings_cta_button"),
                            ) {
                                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Settings")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Posts / Music / Saved Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    Triple("Posts", "Reels", Icons.Filled.GridOn),
                    Triple("Music", "Music", Icons.Filled.MusicNote),
                    Triple("Saved", "Saved", Icons.Filled.Bookmark),
                ).forEach { (tabKey, label, icon) ->
                    val selected = selectedGridTab == tabKey
                    Surface(
                        color = if (selected) SignalRed else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedGridTab = tabKey }
                            .testTag("profile_tab_${tabKey.lowercase()}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = if (selected) PureWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (selectedGridTab == "Music") {
                if (myMusicTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = SignalRed, modifier = Modifier.size(30.dp))
                            Text("No studio tracks published yet.", style = MaterialTheme.typography.bodyMedium, color = MutedAsh)
                            Text("Upload original audio from Discover -> Music.", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(myMusicTracks, key = { it.id }) { track ->
                            val isActive = activeTrackId == track.id
                            val playing = isActive && isMusicPlaying
                            Surface(
                                color = if (isActive) CharcoalElevated else CarbonSurface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, if (isActive) SignalRed else GraphiticBorder, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onPlayMusicTrack(track, myMusicTracks) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MusicArtworkThumb(
                                        artworkUrl = track.artworkUrl,
                                        artworkRes = track.artworkRes,
                                        title = track.title,
                                        size = 46.dp,
                                        cornerRadius = 10.dp,
                                        isPlaying = playing,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(track.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${track.albumName} • ${track.genre} • ${formatCompactCount(track.playsCount)} plays", style = MaterialTheme.typography.labelSmall, color = SilverMist, maxLines = 1)
                                    }
                                    Icon(
                                        imageVector = if (playing) Icons.Filled.Pause else if (isActive) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                                        contentDescription = if (playing) "Pause ${track.title}" else "Play ${track.title}",
                                        tint = if (isActive) SignalRed else PureWhite,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (gridItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (selectedGridTab == "Posts") "No posts published yet." else "No saved reels yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedAsh,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 120.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(gridItems, key = { it.id }) { post ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(0.76f)
                                .background(ObsidianBlack),
                        ) {
                            MonochromeMediaSurface(
                                mediaRes = post.mediaRes,
                                mediaUri = post.mediaUri,
                                filterStyle = post.filterStyle,
                                contentDescription = post.caption,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PureWhite, modifier = Modifier.size(14.dp))
                                Text(formatCompactCount(post.likesCount), style = MaterialTheme.typography.labelSmall, color = PureWhite)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var nameDraft by remember { mutableStateOf(currentUser.displayName) }
        var handleDraft by remember { mutableStateOf(currentUser.handle) }
        var bioDraft by remember { mutableStateOf(currentUser.bio) }
        var privateDraft by remember { mutableStateOf(currentUser.isPrivateAccount) }
        var avatarUriDraft by remember { mutableStateOf(currentUser.avatarUri) }
        var validationError by remember { mutableStateOf<String?>(null) }

        val avatarPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) avatarUriDraft = uri.toString()
        }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = CharcoalElevated,
            titleContentColor = PureWhite,
            textContentColor = SilverMist,
            title = { Text("Edit Studio Profile") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    StudioAvatar(
                        displayName = nameDraft.ifBlank { currentUser.displayName },
                        avatarRes = currentUser.avatarRes,
                        avatarUri = avatarUriDraft,
                        size = 76.dp,
                        isVerified = currentUser.isVerified,
                    )
                    OutlinedButton(
                        onClick = {
                            avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("edit_profile_avatar_button"),
                    ) {
                        Text("Change Profile Photo", color = PureWhite)
                    }
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = {
                            nameDraft = it
                            validationError = null
                        },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_name_input"),
                    )
                    OutlinedTextField(
                        value = handleDraft,
                        onValueChange = {
                            handleDraft = it
                            validationError = null
                        },
                        label = { Text("Username") },
                        placeholder = { Text("@creator.studio") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_handle_input"),
                    )
                    OutlinedTextField(
                        value = bioDraft,
                        onValueChange = {
                            if (it.length <= 300) {
                                bioDraft = it
                                validationError = null
                            }
                        },
                        label = { Text("Bio (${bioDraft.length}/300)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_bio_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Private Account", style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                        Switch(checked = privateDraft, onCheckedChange = { privateDraft = it })
                    }
                    if (!validationError.isNullOrBlank()) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalRed,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val err = com.example.data.supabase.AuthValidator.validateDisplayName(nameDraft)
                            ?: com.example.data.supabase.AuthValidator.validateHandle(handleDraft)
                            ?: com.example.data.supabase.AuthValidator.validateBio(bioDraft)
                        if (err != null) {
                            validationError = err
                        } else {
                            onUpdateProfile(nameDraft, bioDraft, privateDraft, avatarUriDraft, handleDraft)
                            showEditDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                    modifier = Modifier.testTag("edit_profile_save_button"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = SilverMist)
                }
            },
        )
    }

    if (showSettingsSheet) {
        UserSettingsSheet(
            currentUser = currentUser,
            blockedUsers = allUsers.filter { it.isBlocked },
            userSettings = userSettings,
            isSupabaseConfigured = isSupabaseConfigured,
            isLiveSupabaseSession = isLiveSupabaseSession,
            isTestingConnection = isTestingConnection,
            connectionTestResult = connectionTestResult,
            authEmail = authEmail,
            isEmailVerified = isEmailVerified,
            rememberSession = rememberSession,
            onRememberSessionChange = onRememberSessionChange,
            onChangePassword = onChangePassword,
            onResendVerificationEmail = onResendVerificationEmail,
            onRefreshVerificationStatus = onRefreshVerificationStatus,
            onDismiss = { showSettingsSheet = false },
            onUpdateUserSettings = onUpdateUserSettings,
            onUpdatePrivacy = { checked ->
                onUpdateProfile(currentUser.displayName, currentUser.bio, checked, currentUser.avatarUri, currentUser.handle)
            },
            onClearRecentlyPlayed = onClearRecentlyPlayed,
            onUnblockUser = onUnblockUser,
            onRefreshSupabase = onRefreshSupabase,
            onTestConnection = onTestConnection,
            onOpenWallet = onOpenWallet,
            onOpenAdminPanel = onOpenAdminPanel,
            onOpenPolicies = onOpenPolicies,
            onSignOut = onSignOut,
        )
    }

    showConnectionsModal?.let { modalTitle ->
        val filtered = allUsers.filter { user ->
            user.id != currentUser.id && !user.isBlocked &&
                (if (modalTitle == "Following") user.isFollowing else true)
        }
        AlertDialog(
            onDismissRequest = { showConnectionsModal = null },
            containerColor = CharcoalElevated,
            titleContentColor = PureWhite,
            textContentColor = SilverMist,
            title = { Text(modalTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filtered.forEach { user ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StudioAvatar(displayName = user.displayName, avatarRes = user.avatarRes, avatarUri = user.avatarUri, size = 34.dp)
                                Column {
                                    Text(user.displayName, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                                    Text(user.handle, style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                                }
                            }
                            TextButton(onClick = { onToggleFollow(user.id) }) {
                                Text(if (user.isFollowing) "Following" else "Follow", color = PureWhite)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showConnectionsModal = null }) {
                    Text("Close", color = PureWhite)
                }
            },
        )
    }
}

@Composable
private fun ProfileStatItem(value: String, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<NotificationItem>,
    onMarkAllRead: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    var filter by remember { mutableStateOf("All") }
    val filtered = remember(notifications, filter) {
        when (filter) {
            "Likes" -> notifications.filter { it.type == NotificationType.LIKE }
            "Comments" -> notifications.filter { it.type == NotificationType.COMMENT }
            "Follows" -> notifications.filter { it.type == NotificationType.FOLLOW }
            "Live & Gifts" -> notifications.filter {
                it.type == NotificationType.LIVE_STREAM ||
                    it.type == NotificationType.GIFT ||
                    it.type == NotificationType.MONETIZATION
            }
            "Messages" -> notifications.filter { it.type == NotificationType.MESSAGE || it.type == NotificationType.SYSTEM }
            else -> notifications
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Notifications", style = MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick = onMarkAllRead) {
                Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Mark Read")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("All", "Likes", "Comments", "Follows", "Live & Gifts", "Messages").forEach { item ->
                FilterChip(
                    selected = filter == item,
                    onClick = { filter = item },
                    label = { Text(item, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(filtered, key = { it.id }) { notif ->
                Surface(
                    color = if (notif.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val icon = when (notif.type) {
                            NotificationType.LIKE -> Icons.Filled.Favorite
                            NotificationType.COMMENT -> Icons.AutoMirrored.Filled.Comment
                            NotificationType.FOLLOW -> Icons.Filled.PersonAdd
                            NotificationType.MESSAGE -> Icons.Filled.Message
                            NotificationType.SYSTEM -> Icons.Filled.Shield
                            NotificationType.LIVE_STREAM -> Icons.Filled.LiveTv
                            NotificationType.GIFT -> Icons.Filled.CardGiftcard
                            NotificationType.MONETIZATION -> Icons.Filled.MonetizationOn
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${notif.actorName} ${notif.message}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${notif.actorHandle} • ${notif.timestamp}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedAsh,
                            )
                        }
                        if (!notif.isRead) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreatorWalletScreen(
    wallet: WalletSummary,
    onSimulateMilestone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("wallet_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Creator Wallet", style = MaterialTheme.typography.headlineSmall)
            }

            // Explicit Demo Disclaimer Banner
            Surface(
                color = CharcoalElevated,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, PureWhite.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = PureWhite)
                    Column {
                        Text("DEMO DASHBOARD • SIMULATED METRICS", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                        Text(
                            stringResource(R.string.demo_wallet_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMist,
                        )
                    }
                }
            }

            // Balance Card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SIMULATED CREATOR BALANCE", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                    Text(
                        text = "$${String.format("%.2f", wallet.demoBalanceUsd)} (Demo)",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Est. Monthly (Demo)", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                            Text("$${String.format("%.2f", wallet.estimatedMonthlyDemoUsd)}", style = MaterialTheme.typography.titleMedium)
                        }
                        Column {
                            Text("Qualified Views", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                            Text(formatCompactCount(wallet.qualifiedViews), style = MaterialTheme.typography.titleMedium)
                        }
                        Column {
                            Text("Engagement", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                            Text("${wallet.engagementRatePercent}%", style = MaterialTheme.typography.titleMedium)
                        }
                    }

                    Button(
                        onClick = onSimulateMilestone,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("simulate_demo_milestone_button"),
                    ) {
                        Text("Simulate Demo Milestone (+$45.00)")
                    }
                }
            }

            Text("Simulated Activity Ledger", style = MaterialTheme.typography.titleMedium)
            wallet.entries.forEach { entry ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall)
                            Text("${entry.category} • ${entry.viewsMetric} • ${entry.timestamp}", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                        }
                        Text(
                            "+$${String.format("%.2f", entry.demoAmountUsd)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPanelScreen(
    users: List<CreatorUser>,
    reports: List<ModerationReport>,
    postsCount: Int,
    currentUserId: String,
    onResolveReport: (reportId: String, removeContent: Boolean) -> Unit,
    onDismissReport: (reportId: String) -> Unit,
    onToggleUserSuspended: (userId: String) -> Unit,
    onToggleUserVerified: (userId: String) -> Unit,
    onUnblockUser: (userId: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    var activeTab by remember { mutableStateOf("Moderation") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("Admin & Moderation", style = MaterialTheme.typography.headlineSmall)
                Text("${reports.count { it.status == ReportStatus.PENDING }} pending reports • $postsCount active reels", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("Moderation", "Users").forEach { tab ->
                val selected = activeTab == tab
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { activeTab = tab }
                        .testTag("admin_tab_${tab.lowercase()}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            tab,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (activeTab == "Moderation") {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(reports, key = { it.id }) { report ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(report.targetType.name, style = MaterialTheme.typography.labelMedium, color = PureWhite)
                                Text(
                                    report.status.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (report.status == ReportStatus.PENDING) SignalRed else MutedAsh,
                                )
                            }
                            Text(report.targetLabel, style = MaterialTheme.typography.titleSmall)
                            Text("Reason: ${report.reason}", style = MaterialTheme.typography.bodySmall, color = SilverMist)
                            Text("Reported by ${report.reporterHandle} • ${report.timestamp}", style = MaterialTheme.typography.labelSmall, color = MutedAsh)

                            if (report.status == ReportStatus.PENDING) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onResolveReport(report.id, true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Remove & Enforce", style = MaterialTheme.typography.labelMedium)
                                    }
                                    OutlinedButton(
                                        onClick = { onDismissReport(report.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Dismiss", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(users, key = { it.id }) { user ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StudioAvatar(
                                    displayName = user.displayName,
                                    avatarRes = user.avatarRes,
                                    size = 42.dp,
                                    isVerified = user.isVerified,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${user.displayName} (${user.role.name})", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${user.handle} • ${formatCompactCount(user.followersCount)} followers" +
                                            if (user.isSuspended) " • SUSPENDED" else "" +
                                            if (user.isBlocked) " • BLOCKED BY YOU" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (user.isSuspended) SignalRed else MutedAsh,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onToggleUserVerified(user.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (user.isVerified) "Unverify" else "Verify", style = MaterialTheme.typography.labelMedium)
                                }
                                if (user.id != currentUserId) {
                                    Button(
                                        onClick = { onToggleUserSuspended(user.id) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (user.isSuspended) PureWhite else SignalRed,
                                            contentColor = if (user.isSuspended) ObsidianBlack else PureWhite,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (user.isSuspended) "Restore" else "Suspend", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (user.isBlocked) {
                                    OutlinedButton(
                                        onClick = { onUnblockUser(user.id) },
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Unblock", style = MaterialTheme.typography.labelMedium)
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
