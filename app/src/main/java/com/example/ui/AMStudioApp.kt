package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.MusicAlbum
import com.example.model.MusicArtistProfile
import com.example.model.MusicTrack
import com.example.model.UserRole
import com.example.music.MusicCatalogHelper
import com.example.ui.components.AMStudioLaunchSplash
import com.example.ui.components.StoryCreatorSheet
import com.example.ui.components.StoryViewerOverlay
import com.example.ui.screens.ActiveCallOverlay
import com.example.ui.screens.AddTrackToPlaylistDialog
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AlbumDetailDialog
import com.example.ui.screens.ArtistProfileDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateStudioScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.DiscoverSection
import com.example.ui.screens.DockedMiniMusicPlayer
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.LiveStreamsScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.NowPlayingFullPlayerDialog
import com.example.ui.screens.PoliciesAndSafetyScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ShareTrackSheetDialog
import com.example.ui.screens.UploadOrEditTrackDialog
import com.example.ui.theme.AMStudioTheme
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.ChatBlueBorder
import com.example.ui.theme.ChatElectricBlue
import com.example.ui.theme.ChatMidnightSurface
import com.example.ui.theme.ChatSoftBlueText
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.videoeditor.VideoEditorScreen
import com.example.viewmodel.StudioViewModel
import com.example.viewmodel.VideoEditorViewModel
import android.net.Uri
import java.io.File

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    DISCOVER("Discover", Icons.Filled.Explore, Icons.Outlined.Explore),
    CREATE("Create", Icons.Filled.AddBox, Icons.Outlined.AddBox),
    MESSAGES("Messages", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person),
}

enum class SecondaryOverlay {
    NONE,
    NOTIFICATIONS,
    WALLET,
    ADMIN,
    VIDEO_EDITOR,
    LIVE_STREAMS,
    POLICIES,
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun AMStudioApp(
    viewModel: StudioViewModel = viewModel(),
    videoEditorViewModel: VideoEditorViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val videoEditorState by videoEditorViewModel.uiState.collectAsStateWithLifecycle()
    val localCallVideoTrack by viewModel.localCallVideoTrack.collectAsStateWithLifecycle()
    val remoteCallVideoTrack by viewModel.remoteCallVideoTrack.collectAsStateWithLifecycle()
    var showSplash by remember { mutableStateOf(true) }
    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var secondaryOverlay by remember { mutableStateOf(SecondaryOverlay.NONE) }
    var discoverQuery by remember { mutableStateOf("") }
    var discoverSection by remember { mutableStateOf(DiscoverSection.EXPLORE) }
    var selectedConversationId by remember { mutableStateOf<String?>(null) }
    var activeStoryIndex by remember { mutableIntStateOf(-1) }
    var showStoryCreator by remember { mutableStateOf(false) }
    var showFullMusicPlayer by remember { mutableStateOf(false) }
    var fullPlayerAddToPlaylistTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var fullPlayerShareTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var fullPlayerArtistName by remember { mutableStateOf<String?>(null) }
    var fullPlayerAlbumName by remember { mutableStateOf<String?>(null) }
    var fullPlayerEditLyricsTrack by remember { mutableStateOf<MusicTrack?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    LaunchedEffect(currentTab, selectedConversationId, state.isSignedIn) {
        if (state.isSignedIn && currentTab == MainTab.MESSAGES && selectedConversationId != null) {
            viewModel.setActiveViewingConversation(selectedConversationId)
        } else {
            viewModel.setActiveViewingConversation(null)
        }
    }

    LaunchedEffect(state.pendingOpenConversationId, state.isSignedIn) {
        val targetConvo = state.pendingOpenConversationId
        if (state.isSignedIn && !targetConvo.isNullOrBlank()) {
            secondaryOverlay = SecondaryOverlay.NONE
            currentTab = MainTab.MESSAGES
            selectedConversationId = targetConvo
            viewModel.markConversationRead(targetConvo)
            viewModel.consumePendingOpenConversation()
        }
    }

    AMStudioTheme(darkTheme = state.isDarkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
        if (!state.isSignedIn || state.isPasswordRecoveryMode) {
            AuthScreen(
                existingUsers = state.allUsers,
                isSupabaseConfigured = state.isSupabaseConfigured,
                isAuthLoading = state.isAuthLoading,
                isTestingConnection = state.isTestingConnection,
                connectionTestResult = state.connectionTestResult,
                authError = state.authError,
                authInfo = state.authInfo,
                rememberSession = state.rememberSession,
                pendingVerificationEmail = state.pendingVerificationEmail,
                isPasswordRecoveryMode = state.isPasswordRecoveryMode,
                passwordRecoveryEmail = state.passwordRecoveryEmail,
                onRememberSessionChange = viewModel::setRememberSession,
                onClearAuthFeedback = viewModel::clearAuthFeedback,
                onTestConnection = viewModel::testSupabaseConnection,
                onSignInSupabase = viewModel::signInWithSupabase,
                onSignUpSupabase = viewModel::signUpWithSupabase,
                onResendVerification = viewModel::resendVerificationEmail,
                onVerifySignupOtp = viewModel::verifySignupOtp,
                onDismissPendingVerification = viewModel::dismissPendingVerification,
                onSendPasswordReset = viewModel::sendPasswordReset,
                onVerifyRecoveryCode = viewModel::verifyRecoveryCode,
                onCompletePasswordReset = viewModel::completePasswordReset,
                onCancelPasswordRecovery = viewModel::cancelPasswordRecovery,
                onSignInExisting = viewModel::signInWithExistingUser,
                onSignUpNewProfile = viewModel::signUpNewProfile,
            )
        } else {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val isWideScreen = maxWidth >= 840.dp
            val showBottomBar = !isWideScreen &&
                secondaryOverlay == SecondaryOverlay.NONE &&
                selectedConversationId == null

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = CharcoalElevated,
                            contentColor = PureWhite,
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                },
                bottomBar = {
                    if (showBottomBar) {
                        NavigationBar(
                            containerColor = if (currentTab == MainTab.HOME) ObsidianBlack else MaterialTheme.colorScheme.surface,
                            contentColor = PureWhite,
                            tonalElevation = 0.dp,
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val badgeCount = if (tab == MainTab.MESSAGES) state.unreadMessagesCount else 0
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        currentTab = tab
                                        secondaryOverlay = SecondaryOverlay.NONE
                                    },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (badgeCount > 0) {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                    ) {
                                                        Text(badgeCount.toString())
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                                modifier = Modifier.size(if (tab == MainTab.CREATE) 28.dp else 24.dp),
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = if (currentTab == MainTab.HOME) PureWhite else MaterialTheme.colorScheme.onBackground,
                                        selectedTextColor = if (currentTab == MainTab.HOME) PureWhite else MaterialTheme.colorScheme.onBackground,
                                        unselectedIconColor = MutedAsh,
                                        unselectedTextColor = MutedAsh,
                                        indicatorColor = if (currentTab == MainTab.HOME) CharcoalElevated else MaterialTheme.colorScheme.surfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isWideScreen && secondaryOverlay == SecondaryOverlay.NONE) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = if (tab == MainTab.DISCOVER) {
                                    currentTab == MainTab.DISCOVER &&
                                        discoverSection != DiscoverSection.MUSIC &&
                                        discoverSection != DiscoverSection.TEMPLATES
                                } else {
                                    currentTab == tab
                                }
                                val badgeCount = if (tab == MainTab.MESSAGES) state.unreadMessagesCount else 0
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        currentTab = tab
                                        if (tab == MainTab.DISCOVER && discoverSection == DiscoverSection.MUSIC) {
                                            discoverSection = DiscoverSection.EXPLORE
                                        }
                                        selectedConversationId = null
                                    },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (badgeCount > 0) {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                    ) {
                                                        Text(badgeCount.toString())
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                            )
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                                if (tab == MainTab.DISCOVER) {
                                    val musicSelected = currentTab == MainTab.DISCOVER && discoverSection == DiscoverSection.MUSIC
                                    NavigationRailItem(
                                        selected = musicSelected,
                                        onClick = {
                                            currentTab = MainTab.DISCOVER
                                            discoverSection = DiscoverSection.MUSIC
                                            selectedConversationId = null
                                        },
                                        modifier = Modifier.testTag("nav_rail_music"),
                                        icon = {
                                            Icon(
                                                if (musicSelected) Icons.Filled.MusicNote else Icons.Outlined.MusicNote,
                                                contentDescription = "Music",
                                            )
                                        },
                                        label = { Text("Music") },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = PureWhite,
                                            indicatorColor = SignalRed,
                                        ),
                                    )
                                    val templatesSelected = currentTab == MainTab.DISCOVER && discoverSection == DiscoverSection.TEMPLATES
                                    NavigationRailItem(
                                        selected = templatesSelected,
                                        onClick = {
                                            currentTab = MainTab.DISCOVER
                                            discoverSection = DiscoverSection.TEMPLATES
                                            selectedConversationId = null
                                        },
                                        modifier = Modifier.testTag("nav_rail_templates"),
                                        icon = {
                                            Icon(
                                                if (templatesSelected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
                                                contentDescription = "Templates",
                                            )
                                        },
                                        label = { Text("Templates") },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = PureWhite,
                                            indicatorColor = SignalRed,
                                        ),
                                    )
                                    val liveSelected = secondaryOverlay == SecondaryOverlay.LIVE_STREAMS
                                    NavigationRailItem(
                                        selected = liveSelected,
                                        onClick = {
                                            secondaryOverlay = SecondaryOverlay.LIVE_STREAMS
                                            selectedConversationId = null
                                        },
                                        modifier = Modifier.testTag("nav_rail_live"),
                                        icon = {
                                            Icon(
                                                if (liveSelected) Icons.Filled.LiveTv else Icons.Outlined.LiveTv,
                                                contentDescription = "Live Streams",
                                            )
                                        },
                                        label = { Text("Live") },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = PureWhite,
                                            indicatorColor = SignalRed,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (secondaryOverlay) {
                            SecondaryOverlay.NOTIFICATIONS -> {
                                NotificationsScreen(
                                    notifications = state.notifications,
                                    onMarkAllRead = viewModel::markAllNotificationsRead,
                                    onBack = { secondaryOverlay = SecondaryOverlay.NONE },
                                )
                            }
                            SecondaryOverlay.WALLET -> {
                                CreatorStudioScreen(
                                    currentUser = state.currentUser,
                                    allUsers = state.allUsers,
                                    myPosts = state.visiblePosts.filter { it.authorId == state.currentUser.id },
                                    myTracks = state.musicTracks.filter {
                                        it.uploaderId == state.currentUser.id ||
                                            it.artist.equals(state.currentUser.displayName, ignoreCase = true)
                                    },
                                    myStreams = state.liveStreams.filter { it.hostId == state.currentUser.id },
                                    analytics = state.creatorAnalytics,
                                    platformSettings = state.platformSettings,
                                    watchSecondsByPost = state.watchSecondsByPost,
                                    applications = state.monetizationApplications,
                                    giftTransactions = state.giftTransactions,
                                    payoutMethods = state.payoutMethods,
                                    withdrawals = state.withdrawalRequests,
                                    onApplyMonetization = viewModel::submitMonetizationApplication,
                                    onSendGift = { cid, gift, gw ->
                                        viewModel.sendVirtualGift(cid, gift, gw)
                                    },
                                    onAddPayoutMethod = viewModel::addPayoutMethod,
                                    onRequestWithdrawal = viewModel::requestWithdrawal,
                                    onRemoveOwnTrack = viewModel::removeOwnTrack,
                                    onShowMessage = viewModel::showToast,
                                    onBack = { secondaryOverlay = SecondaryOverlay.NONE },
                                )
                            }
                            SecondaryOverlay.ADMIN -> {
                                AdminConsoleScreen(
                                    currentUser = state.currentUser,
                                    users = state.allUsers,
                                    postsCount = state.visiblePosts.size,
                                    reports = state.reports,
                                    appeals = state.appeals,
                                    liveStreams = state.liveStreams,
                                    monetizationApplications = state.monetizationApplications,
                                    giftTransactions = state.giftTransactions,
                                    withdrawals = state.withdrawalRequests,
                                    platformSettings = state.platformSettings,
                                    auditLogs = state.auditLogs,
                                    onResolveReport = viewModel::resolveReport,
                                    onDismissReport = viewModel::dismissReport,
                                    onResolveAppeal = viewModel::resolveAppeal,
                                    onToggleUserSuspended = viewModel::toggleUserSuspension,
                                    onToggleUserVerified = viewModel::toggleUserVerified,
                                    onTerminateLiveStream = { sid -> viewModel.endLiveStream(sid, forceTerminate = true) },
                                    onReviewMonetization = viewModel::reviewMonetizationApplication,
                                    onProcessWithdrawal = viewModel::processWithdrawal,
                                    onRefundGift = viewModel::refundGiftTransaction,
                                    onUpdateSettings = viewModel::updatePlatformSettings,
                                    onBack = { secondaryOverlay = SecondaryOverlay.NONE },
                                )
                            }
                            SecondaryOverlay.LIVE_STREAMS -> {
                                LiveStreamsScreen(
                                    streams = state.liveStreams,
                                    activeStreamId = state.activeStreamId,
                                    liveChatByStream = state.liveChatByStream,
                                    currentUserId = state.currentUser.id,
                                    isAdminOrMod = state.currentUser.role == UserRole.ADMIN ||
                                        state.currentUser.role == UserRole.MODERATOR,
                                    onStartLive = viewModel::startLiveStream,
                                    onJoinLive = viewModel::joinLiveStream,
                                    onLeaveLive = viewModel::leaveLiveStream,
                                    onEndLive = viewModel::endLiveStream,
                                    onSendLiveChat = viewModel::sendLiveChatMessage,
                                    onSendGift = { cid, gift, gw, sid ->
                                        viewModel.sendVirtualGift(cid, gift, gw, streamId = sid)
                                    },
                                    onMuteOrBanViewer = viewModel::muteOrBanLiveViewer,
                                    onReportStream = viewModel::submitReport,
                                    onBack = { secondaryOverlay = SecondaryOverlay.NONE },
                                )
                            }
                            SecondaryOverlay.POLICIES -> {
                                PoliciesAndSafetyScreen(
                                    appeals = state.appeals,
                                    onSubmitAppeal = viewModel::submitModerationAppeal,
                                    onBack = { secondaryOverlay = SecondaryOverlay.NONE },
                                )
                            }
                            SecondaryOverlay.VIDEO_EDITOR -> {
                                VideoEditorScreen(
                                    editorViewModel = videoEditorViewModel,
                                    availableTracks = state.musicTracks,
                                    conversations = state.visibleConversations,
                                    onBack = { secondaryOverlay = SecondaryOverlay.NONE },
                                    onShareToFeedReel = { caption, tags, mp4Path, trackId, tplName, filter ->
                                        val fileUri = Uri.fromFile(File(mp4Path)).toString()
                                        viewModel.publishPost(caption, tags, fileUri, true, trackId, tplName, filter)
                                        videoEditorViewModel.dismissExportSheet()
                                        secondaryOverlay = SecondaryOverlay.NONE
                                        currentTab = MainTab.HOME
                                    },
                                    onShareToStory = { caption, mp4Path ->
                                        val fileUri = Uri.fromFile(File(mp4Path)).toString()
                                        viewModel.addStory(caption, fileUri, true)
                                        videoEditorViewModel.dismissExportSheet()
                                        secondaryOverlay = SecondaryOverlay.NONE
                                        currentTab = MainTab.HOME
                                    },
                                    onShareToConversation = { convoId, caption, mp4Path ->
                                        val fileUri = Uri.fromFile(File(mp4Path)).toString()
                                        viewModel.sendMessage(
                                            conversationId = convoId,
                                            text = "Edited MP4: $caption",
                                            isVoice = false,
                                            voiceDurationSec = 0,
                                            mediaUri = fileUri,
                                            isVideoHint = true,
                                        )
                                        viewModel.showToast("Shared edited video to chat!")
                                    },
                                )
                            }
                            SecondaryOverlay.NONE -> {
                                when (currentTab) {
                                    MainTab.HOME -> {
                                        HomeFeedScreen(
                                            posts = state.visiblePosts,
                                            stories = state.visibleStories,
                                            users = state.allUsers,
                                            currentUserId = state.currentUser.id,
                                            unreadNotificationsCount = state.unreadNotificationCount,
                                            onToggleLike = viewModel::toggleLike,
                                            onToggleSave = viewModel::toggleSave,
                                            onAddComment = viewModel::addComment,
                                            onSharePost = viewModel::sharePost,
                                            onToggleFollow = viewModel::toggleFollow,
                                            onOpenStory = { idx -> activeStoryIndex = idx },
                                            onOpenAddStory = { showStoryCreator = true },
                                            onOpenNotifications = { secondaryOverlay = SecondaryOverlay.NOTIFICATIONS },
                                            onOpenMusicTrack = { trackId ->
                                                val track = state.musicTracks.find { it.id == trackId }
                                                if (track != null) viewModel.playMusicTrack(track, state.musicTracks)
                                                discoverSection = DiscoverSection.MUSIC
                                                currentTab = MainTab.DISCOVER
                                            },
                                            onOpenMusicHub = {
                                                discoverSection = DiscoverSection.MUSIC
                                                currentTab = MainTab.DISCOVER
                                            },
                                            onOpenLiveStreams = {
                                                secondaryOverlay = SecondaryOverlay.LIVE_STREAMS
                                            },
                                            onReelViewed = viewModel::recordPostViewAndWatchTime,
                                            onSendGift = { creatorId, gift, gw, postId ->
                                                viewModel.sendVirtualGift(
                                                    creatorId = creatorId,
                                                    gift = gift,
                                                    paymentProvider = gw,
                                                    postId = postId,
                                                )
                                            },
                                            onHashtagClick = { tag ->
                                                discoverQuery = tag
                                                discoverSection = DiscoverSection.EXPLORE
                                                currentTab = MainTab.DISCOVER
                                            },
                                            onReport = viewModel::submitReport,
                                            onBlockUser = viewModel::blockUser,
                                        )
                                    }

                                    MainTab.DISCOVER -> {
                                        DiscoverScreen(
                                            initialQuery = discoverQuery,
                                            initialSection = discoverSection,
                                            users = state.allUsers,
                                            posts = state.visiblePosts,
                                            tracks = state.musicTracks,
                                            templates = state.templates,
                                            musicPlayer = state.musicPlayer,
                                            musicPlaylists = state.musicPlaylists,
                                            favoriteTrackIds = state.favoriteTrackIds,
                                            recentlyPlayedTrackIds = state.recentlyPlayedTrackIds,
                                            conversations = state.visibleConversations,
                                            currentUser = state.currentUser,
                                            onToggleFollow = viewModel::toggleFollow,
                                            onMessageUser = { user ->
                                                val convoId = viewModel.createConversation(user.displayName, user.id, false)
                                                selectedConversationId = convoId
                                                currentTab = MainTab.MESSAGES
                                            },
                                            onPlayMusicTrack = viewModel::playMusicTrack,
                                            onTogglePlayTrack = viewModel::togglePlayTrack,
                                            onToggleFavoriteTrack = viewModel::toggleFavoriteTrack,
                                            onCreateMusicPlaylist = viewModel::createMusicPlaylist,
                                            onDeleteMusicPlaylist = viewModel::deleteMusicPlaylist,
                                            onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                                            onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                                            onShareTrackToConversation = viewModel::shareTrackToConversation,
                                            onUploadTrack = viewModel::uploadOriginalTrack,
                                            onUpdateTrack = viewModel::updateOwnTrack,
                                            onRemoveTrack = viewModel::removeOwnTrack,
                                            onExpandFullPlayer = { showFullMusicPlayer = true },
                                            onUseTrackInCreate = { track ->
                                                viewModel.useTrackInCreate(track)
                                                currentTab = MainTab.CREATE
                                            },
                                            onUseTemplateInCreate = { template ->
                                                viewModel.useTemplateInCreate(template)
                                                currentTab = MainTab.CREATE
                                            },
                                            onOpenPostFromSearch = { currentTab = MainTab.HOME },
                                            onSectionSelected = { discoverSection = it },
                                            onShufflePlayTracks = viewModel::shuffleAndPlayTracks,
                                            onClearRecentlyPlayed = viewModel::clearRecentlyPlayedHistory,
                                            onAddTrackToQueue = viewModel::addTrackToQueue,
                                            studioTemplates = videoEditorState.studioTemplates,
                                            favoriteTemplateIds = videoEditorState.favoriteTemplateIds,
                                            onToggleFavoriteTemplate = videoEditorViewModel::toggleFavoriteTemplate,
                                            onApplyStudioTemplate = { preset ->
                                                videoEditorViewModel.applyTemplatePreset(preset, state.musicTracks)
                                                secondaryOverlay = SecondaryOverlay.VIDEO_EDITOR
                                            },
                                            onApplyStudioTemplateAndExport = { preset ->
                                                videoEditorViewModel.applyTemplatePreset(preset, state.musicTracks)
                                                videoEditorViewModel.openExportSheet()
                                                secondaryOverlay = SecondaryOverlay.VIDEO_EDITOR
                                            },
                                            onOpenVideoEditorTab = { tab ->
                                                videoEditorViewModel.setActiveTab(tab)
                                                secondaryOverlay = SecondaryOverlay.VIDEO_EDITOR
                                            },
                                            onUploadCustomTemplate = { title, desc, cat, ar, filter, tr, txtStyle, txtAnim, intro, cap, bpm, clipsCount, coverUri, trackId, rights ->
                                                videoEditorViewModel.uploadCustomTemplate(
                                                    title = title,
                                                    description = desc,
                                                    categoryGroup = cat,
                                                    aspectRatio = ar,
                                                    filterPreset = filter,
                                                    transition = tr,
                                                    textStyle = txtStyle,
                                                    textAnimation = txtAnim,
                                                    introTitle = intro,
                                                    subtitleCaption = cap,
                                                    bpmSync = bpm,
                                                    clipsCount = clipsCount,
                                                    coverMediaUri = coverUri,
                                                    preferredTrackId = trackId,
                                                    uploaderHandle = state.currentUser.handle,
                                                    isRightsConfirmed = rights,
                                                )
                                            },
                                            onDeleteCustomTemplate = videoEditorViewModel::deleteCustomTemplate,
                                        )
                                    }

                                    MainTab.CREATE -> {
                                        CreateStudioScreen(
                                            tracks = state.musicTracks,
                                            templates = state.templates,
                                            preselectedTemplate = state.preselectedTemplate,
                                            preselectedTrackId = state.preselectedTrackId,
                                            onClearPreselection = viewModel::clearPreselectedCreation,
                                            onPublishPost = { caption, tags, uri, isVideo, trackId, tplName, filter ->
                                                viewModel.publishPost(caption, tags, uri, isVideo, trackId, tplName, filter)
                                                currentTab = MainTab.HOME
                                            },
                                            onPublishStory = { caption, uri, isVideo ->
                                                viewModel.addStory(caption, uri, isVideo)
                                                currentTab = MainTab.HOME
                                            },
                                            onOpenVideoEditor = {
                                                state.preselectedTemplate?.let { tpl ->
                                                    videoEditorViewModel.applyLinkedEditingTemplate(tpl, state.musicTracks)
                                                }
                                                secondaryOverlay = SecondaryOverlay.VIDEO_EDITOR
                                            },
                                        )
                                    }

                                    MainTab.MESSAGES -> {
                                        MessagesScreen(
                                            conversations = state.visibleConversations,
                                            callHistory = state.callHistory,
                                            users = state.allUsers,
                                            currentUserId = state.currentUser.id,
                                            selectedConversationId = selectedConversationId,
                                            typingConversationId = state.typingConversationId,
                                            typingPeersByConversation = state.typingPeersByConversation,
                                            playingVoiceMessageId = state.playingVoiceMessageId,
                                            onSelectConversation = { selectedConversationId = it },
                                            onSendMessage = { cid, text, isVoice, sec, uri, isVideo ->
                                                viewModel.sendMessage(cid, text, isVoice, sec, uri, isVideo)
                                            },
                                            onDeleteMessage = viewModel::deleteMessage,
                                            onTypingChanged = viewModel::sendTypingIndicator,
                                            onCreateConversation = viewModel::createConversation,
                                            onToggleMuteConversation = viewModel::toggleMuteConversation,
                                            onMarkRead = viewModel::markConversationRead,
                                            onToggleFollow = viewModel::toggleFollow,
                                            onStartVoiceRecording = viewModel::startVoiceRecording,
                                            onStopAndSendVoiceRecording = viewModel::stopAndSendVoiceRecording,
                                            onCancelVoiceRecording = viewModel::cancelVoiceRecording,
                                            onToggleVoicePlayback = viewModel::toggleVoicePlayback,
                                            onStartCall = viewModel::startCall,
                                            onReport = viewModel::submitReport,
                                            onBlockUser = viewModel::blockUser,
                                        )
                                    }

                                    MainTab.PROFILE -> {
                                        ProfileScreen(
                                            currentUser = state.currentUser,
                                            allUsers = state.allUsers,
                                            posts = state.visiblePosts,
                                            isDarkTheme = state.isDarkTheme,
                                            isSupabaseConfigured = state.isSupabaseConfigured,
                                            isLiveSupabaseSession = state.isLiveSupabaseSession,
                                            isTestingConnection = state.isTestingConnection,
                                            connectionTestResult = state.connectionTestResult,
                                            onTestConnection = viewModel::testSupabaseConnection,
                                            onToggleTheme = viewModel::toggleThemePolarity,
                                            onUpdateProfile = viewModel::updateProfile,
                                            onOpenWallet = { secondaryOverlay = SecondaryOverlay.WALLET },
                                            onOpenAdminPanel = {
                                                if (state.currentUser.role == UserRole.ADMIN ||
                                                    state.currentUser.role == UserRole.MODERATOR
                                                ) {
                                                    secondaryOverlay = SecondaryOverlay.ADMIN
                                                } else {
                                                    viewModel.showToast("Admin & Moderator access is protected to authorized studio roles.")
                                                }
                                            },
                                            onOpenPolicies = { secondaryOverlay = SecondaryOverlay.POLICIES },
                                            onUnblockUser = viewModel::unblockUser,
                                            onToggleFollow = viewModel::toggleFollow,
                                            onSignOut = {
                                                secondaryOverlay = SecondaryOverlay.NONE
                                                selectedConversationId = null
                                                showFullMusicPlayer = false
                                                fullPlayerAddToPlaylistTrack = null
                                                fullPlayerShareTrack = null
                                                fullPlayerArtistName = null
                                                fullPlayerAlbumName = null
                                                fullPlayerEditLyricsTrack = null
                                                currentTab = MainTab.HOME
                                                viewModel.signOut()
                                            },
                                            musicTracks = state.musicTracks,
                                            activeTrackId = state.musicPlayer.activeTrack?.id,
                                            isMusicPlaying = state.musicPlayer.isPlaying,
                                            userSettings = state.userSettings,
                                            onUpdateUserSettings = viewModel::updateUserSettings,
                                            onRefreshSupabase = viewModel::refreshSupabaseData,
                                            onPlayMusicTrack = viewModel::playMusicTrack,
                                            onClearRecentlyPlayed = viewModel::clearRecentlyPlayedHistory,
                                            authEmail = state.authEmail,
                                            isEmailVerified = state.isEmailVerified,
                                            rememberSession = state.rememberSession,
                                            onRememberSessionChange = viewModel::setRememberSession,
                                            onChangePassword = viewModel::changeSignedInPassword,
                                            onResendVerificationEmail = viewModel::resendVerificationEmail,
                                            onRefreshVerificationStatus = viewModel::refreshEmailVerificationStatus,
                                        )
                                    }
                                }
                            }
                        }
                        }

                        val activeMusicTrack = state.musicPlayer.activeTrack
                        val showGlobalMiniPlayer = activeMusicTrack != null &&
                            secondaryOverlay == SecondaryOverlay.NONE &&
                            state.activeCall == null &&
                            !(currentTab == MainTab.MESSAGES && selectedConversationId != null)
                        AnimatedVisibility(visible = showGlobalMiniPlayer) {
                            if (activeMusicTrack != null) {
                                DockedMiniMusicPlayer(
                                    playerState = state.musicPlayer,
                                    isFavorite = activeMusicTrack.id in state.favoriteTrackIds,
                                    onExpandPlayer = { showFullMusicPlayer = true },
                                    onTogglePlayPause = viewModel::togglePlayPauseMusic,
                                    onPlayNext = viewModel::playNextTrack,
                                    onToggleFavorite = { viewModel.toggleFavoriteTrack(activeMusicTrack.id) },
                                    onPlayPrevious = viewModel::playPreviousTrack,
                                )
                            }
                        }
                    }
                }
            }

            // 24h Story Full-Screen Viewer
            AnimatedVisibility(
                visible = activeStoryIndex >= 0 && state.visibleStories.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                StoryViewerOverlay(
                    stories = state.visibleStories,
                    initialIndex = activeStoryIndex,
                    currentUserId = state.currentUser.id,
                    onMarkViewed = viewModel::markStoryViewed,
                    onReactToStory = { story, emoji ->
                        viewModel.reactToStory(story.id, emoji)
                    },
                    onReplyStory = { story, text ->
                        val convoId = viewModel.createConversation(story.displayName, story.userId, false)
                        viewModel.sendMessage(convoId, "Replied to story: $text")
                        viewModel.showToast("Reply sent to ${story.displayName}")
                    },
                    onClose = { activeStoryIndex = -1 },
                )
            }

            // Story Creator Sheet
            if (showStoryCreator) {
                StoryCreatorSheet(
                    onDismiss = { showStoryCreator = false },
                    onPublishStory = viewModel::addStory,
                )
            }

            // Full-Screen Voice / Video Call Overlay
            AnimatedVisibility(
                visible = state.activeCall != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                state.activeCall?.let { call ->
                    ActiveCallOverlay(
                        call = call,
                        localVideoTrack = localCallVideoTrack,
                        remoteVideoTrack = remoteCallVideoTrack,
                        eglContext = viewModel.getCallEglContext(),
                        onAcceptCall = viewModel::acceptIncomingCall,
                        onRejectCall = viewModel::rejectIncomingCall,
                        onToggleMute = viewModel::toggleCallMute,
                        onToggleSpeaker = viewModel::toggleCallSpeaker,
                        onToggleCamera = viewModel::toggleCallCamera,
                        onFlipCamera = viewModel::flipCallCamera,
                        onEndCall = viewModel::endActiveCall,
                    )
                }
            }

            if (showFullMusicPlayer && state.musicPlayer.activeTrack != null) {
                val activeTrack = state.musicPlayer.activeTrack!!
                NowPlayingFullPlayerDialog(
                    playerState = state.musicPlayer,
                    isFavorite = activeTrack.id in state.favoriteTrackIds,
                    catalogTracks = state.musicTracks,
                    currentUserId = state.currentUser.id,
                    onDismiss = { showFullMusicPlayer = false },
                    onTogglePlayPause = viewModel::togglePlayPauseMusic,
                    onPlayNext = viewModel::playNextTrack,
                    onPlayPrevious = viewModel::playPreviousTrack,
                    onSeekMs = viewModel::seekMusicMs,
                    onVolumeChange = viewModel::setMusicVolume,
                    onCycleRepeat = viewModel::cycleMusicRepeatMode,
                    onToggleShuffle = viewModel::toggleMusicShuffle,
                    onToggleFavorite = { viewModel.toggleFavoriteTrack(activeTrack.id) },
                    onAddToPlaylist = { fullPlayerAddToPlaylistTrack = it },
                    onShareTrack = { fullPlayerShareTrack = it },
                    onOpenArtist = { fullPlayerArtistName = it },
                    onOpenAlbum = { fullPlayerAlbumName = it },
                    onUseInCreate = { track ->
                        viewModel.useTrackInCreate(track)
                        currentTab = MainTab.CREATE
                    },
                    onSetPlaybackSpeed = viewModel::setMusicPlaybackSpeed,
                    onPlayQueueIndex = viewModel::playMusicQueueIndex,
                    onPlayNextInQueue = viewModel::playTrackNextInQueue,
                    onAddToQueue = viewModel::addTrackToQueue,
                    onMoveQueueItem = viewModel::moveMusicQueueItem,
                    onRemoveFromQueue = viewModel::removeTrackFromQueue,
                    onClearUpcomingQueue = viewModel::clearMusicUpcomingQueue,
                    onEditTrackLyrics = { target -> fullPlayerEditLyricsTrack = target },
                )
            }

            fullPlayerEditLyricsTrack?.let { target ->
                UploadOrEditTrackDialog(
                    editingTrack = target,
                    defaultArtistName = state.currentUser.displayName,
                    onDismiss = { fullPlayerEditLyricsTrack = null },
                    onUploadTrack = viewModel::uploadOriginalTrack,
                    onUpdateTrack = viewModel::updateOwnTrack,
                )
            }

            fullPlayerAddToPlaylistTrack?.let { target ->
                AddTrackToPlaylistDialog(
                    track = target,
                    playlists = state.musicPlaylists,
                    currentUserId = state.currentUser.id,
                    onDismiss = { fullPlayerAddToPlaylistTrack = null },
                    onAddToPlaylist = viewModel::addTrackToPlaylist,
                    onCreateAndAdd = { plTitle, tid ->
                        val newId = viewModel.createMusicPlaylist(plTitle, "")
                        viewModel.addTrackToPlaylist(newId, tid)
                    },
                )
            }

            fullPlayerShareTrack?.let { target ->
                ShareTrackSheetDialog(
                    track = target,
                    conversations = state.visibleConversations,
                    onDismiss = { fullPlayerShareTrack = null },
                    onShareToConversation = viewModel::shareTrackToConversation,
                )
            }

            fullPlayerArtistName?.let { artistName ->
                val allArtists = MusicCatalogHelper.buildArtists(state.musicTracks, state.allUsers, state.currentUser.id)
                val allAlbums = MusicCatalogHelper.buildAlbums(state.musicTracks)
                val artistProfile = MusicCatalogHelper.findArtistByName(allArtists, artistName)
                if (artistProfile != null) {
                    val artistAlbums = allAlbums.filter { it.artist.equals(artistProfile.name, ignoreCase = true) }
                    ArtistProfileDialog(
                        artist = artistProfile,
                        activeTrackId = state.musicPlayer.activeTrack?.id,
                        isPlaying = state.musicPlayer.isPlaying,
                        favoriteTrackIds = state.favoriteTrackIds,
                        onDismiss = { fullPlayerArtistName = null },
                        onToggleFollow = viewModel::toggleFollow,
                        onPlayTrack = viewModel::playMusicTrack,
                        onToggleFavorite = viewModel::toggleFavoriteTrack,
                        onShareTrack = { fullPlayerShareTrack = it },
                        albums = artistAlbums,
                        onShuffleArtist = viewModel::shuffleAndPlayTracks,
                        onOpenAlbum = { album ->
                            fullPlayerArtistName = null
                            fullPlayerAlbumName = album.title
                        },
                        onMessageArtist = { uid ->
                            val targetUser = state.allUsers.find { it.id == uid }
                            if (targetUser != null) {
                                fullPlayerArtistName = null
                                val convoId = viewModel.createConversation(targetUser.displayName, targetUser.id, false)
                                selectedConversationId = convoId
                                currentTab = MainTab.MESSAGES
                            }
                        },
                        onAddToPlaylist = { fullPlayerAddToPlaylistTrack = it },
                        onUseInCreate = { track ->
                            fullPlayerArtistName = null
                            viewModel.useTrackInCreate(track)
                            currentTab = MainTab.CREATE
                        },
                    )
                }
            }

            fullPlayerAlbumName?.let { albumName ->
                val allAlbums = MusicCatalogHelper.buildAlbums(state.musicTracks)
                val album = MusicCatalogHelper.findAlbumByName(allAlbums, albumName)
                if (album != null) {
                    AlbumDetailDialog(
                        album = album,
                        activeTrackId = state.musicPlayer.activeTrack?.id,
                        isPlaying = state.musicPlayer.isPlaying,
                        favoriteTrackIds = state.favoriteTrackIds,
                        onDismiss = { fullPlayerAlbumName = null },
                        onPlayTrack = viewModel::playMusicTrack,
                        onToggleFavorite = viewModel::toggleFavoriteTrack,
                        onAddToPlaylist = { fullPlayerAddToPlaylistTrack = it },
                        onShareTrack = { fullPlayerShareTrack = it },
                        onShuffleAlbum = viewModel::shuffleAndPlayTracks,
                        onOpenArtist = { artistName ->
                            fullPlayerAlbumName = null
                            fullPlayerArtistName = artistName
                        },
                        onUseInCreate = { track ->
                            fullPlayerAlbumName = null
                            viewModel.useTrackInCreate(track)
                            currentTab = MainTab.CREATE
                        },
                    )
                }
            }
            val chatBanner = state.unreadChatBanner
            val showInAppChatBanner = chatBanner != null &&
                state.activeCall == null &&
                !(currentTab == MainTab.MESSAGES && selectedConversationId == chatBanner.conversationId)
            AnimatedVisibility(
                visible = showInAppChatBanner,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (chatBanner != null) {
                    Surface(
                        color = ChatMidnightSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, ChatBlueBorder),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .testTag("in_app_chat_notification_banner")
                            .clickable {
                                secondaryOverlay = SecondaryOverlay.NONE
                                currentTab = MainTab.MESSAGES
                                selectedConversationId = chatBanner.conversationId
                                viewModel.markConversationRead(chatBanner.conversationId)
                                viewModel.dismissUnreadChatBanner()
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(ChatElectricBlue),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = "New message",
                                    tint = PureWhite,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chatBanner.senderName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = chatBanner.preview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChatSoftBlueText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = {
                                    secondaryOverlay = SecondaryOverlay.NONE
                                    currentTab = MainTab.MESSAGES
                                    selectedConversationId = chatBanner.conversationId
                                    viewModel.markConversationRead(chatBanner.conversationId)
                                    viewModel.dismissUnreadChatBanner()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChatElectricBlue,
                                    contentColor = PureWhite,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("chat_banner_open_button"),
                            ) {
                                Text("Open", style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(
                                onClick = viewModel::dismissUnreadChatBanner,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss notification",
                                    tint = MutedAsh,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        }
        if (showSplash) {
            AMStudioLaunchSplash(onFinished = { showSplash = false })
        }
        }
    }
}
