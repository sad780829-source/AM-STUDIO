package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calls.CallNotificationAction
import com.example.calls.CallNotificationBus
import com.example.calls.CallNotificationHelper
import com.example.calls.WebRtcCallEngine
import com.example.calls.WebRtcConnectionStage
import com.example.data.DemoStudioRepository
import com.example.data.PlatformOperationsStore
import com.example.data.UserSettingsStore
import com.example.data.supabase.AuthDeepLinkBus
import com.example.data.supabase.AuthValidator
import com.example.data.supabase.IncomingChatNotificationEvent
import com.example.data.supabase.SupabaseCallRealtimeEvent
import com.example.data.supabase.SupabaseCallSessionRow
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.SupabaseConnectionTestResult
import com.example.data.supabase.SupabaseStudioSync
import com.example.media.ChatNotificationBus
import com.example.media.ChatNotificationHelper
import com.example.media.VoiceAudioManager
import com.example.model.ActiveCallState
import com.example.model.AdminAuditLogEntry
import com.example.model.AppealCategory
import com.example.model.CallRecord
import com.example.model.CallStatus
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.CreatorAnalyticsSummary
import com.example.model.CreatorUser
import com.example.model.EditingTemplate
import com.example.model.GiftTransaction
import com.example.model.LiveChatType
import com.example.model.LiveStreamBan
import com.example.model.LiveStreamChatMessage
import com.example.model.LiveStreamSession
import com.example.model.LiveStreamStatus
import com.example.model.ModerationAppeal
import com.example.model.ModerationReport
import com.example.model.MonetizationApplication
import com.example.model.MonetizationApplicationStatus
import com.example.model.MonetizationSettings
import com.example.model.MusicPlaylist
import com.example.model.MusicRepeatMode
import com.example.model.MusicTrack
import com.example.model.NotificationItem
import com.example.model.PayoutMethodRecord
import com.example.model.PayoutRailType
import com.example.model.PostStatus
import com.example.model.ReportStatus
import com.example.model.ReportTargetType
import com.example.model.StoryItem
import com.example.model.TransactionPaymentStatus
import com.example.model.UserRole
import com.example.model.UserSettings
import com.example.model.VideoPost
import com.example.model.VirtualGiftItem
import com.example.model.WalletSummary
import com.example.model.WithdrawalRequestRecord
import com.example.model.WithdrawalStatus
import com.example.monetization.MonetizationAndPaymentEngine
import com.example.music.MusicPlaybackController
import com.example.music.MusicPlaybackSnapshot
import com.example.music.MusicUploadValidationInput
import com.example.music.MusicUploadValidationResult
import com.example.music.MusicUploadValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.VideoTrack
import java.util.UUID
import kotlin.math.abs

data class MusicPlayerUiState(
    val activeTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1f,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val autoplayNext: Boolean = true,
    val errorMessage: String? = null,
) {
    val positionSec: Int get() = (positionMs / 1000L).toInt()
    val durationSec: Int get() = (durationMs / 1000L).toInt().coerceAtLeast(activeTrack?.durationSec ?: 1)
}

data class StudioUiState(
    val isSignedIn: Boolean = false,
    val isSupabaseConfigured: Boolean = SupabaseConfig.isConfigured,
    val isLiveSupabaseSession: Boolean = false,
    val isRealtimeConnected: Boolean = false,
    val isAuthLoading: Boolean = false,
    val authError: String? = null,
    val authInfo: String? = null,
    val rememberSession: Boolean = true,
    val pendingVerificationEmail: String? = null,
    val isPasswordRecoveryMode: Boolean = false,
    val passwordRecoveryEmail: String? = null,
    val authEmail: String? = null,
    val isEmailVerified: Boolean = false,
    val isTestingConnection: Boolean = false,
    val connectionTestResult: SupabaseConnectionTestResult? = null,
    val currentUser: CreatorUser,
    val allUsers: List<CreatorUser>,
    val visiblePosts: List<VideoPost>,
    val allPosts: List<VideoPost>,
    val visibleStories: List<StoryItem>,
    val musicTracks: List<MusicTrack>,
    val musicPlaylists: List<MusicPlaylist> = emptyList(),
    val favoriteTrackIds: Set<String> = emptySet(),
    val recentlyPlayedTrackIds: List<String> = emptyList(),
    val templates: List<EditingTemplate>,
    val visibleConversations: List<ChatConversation>,
    val typingConversationId: String? = null,
    val typingPeersByConversation: Map<String, String> = emptyMap(),
    val unreadChatBanner: IncomingChatNotificationEvent? = null,
    val pendingOpenConversationId: String? = null,
    val playingVoiceMessageId: String? = null,
    val callHistory: List<CallRecord>,
    val notifications: List<NotificationItem>,
    val unreadNotificationCount: Int,
    val unreadMessagesCount: Int,
    val walletSummary: WalletSummary,
    val reports: List<ModerationReport>,
    val musicPlayer: MusicPlayerUiState,
    val activeCall: ActiveCallState? = null,
    val preselectedTemplate: EditingTemplate? = null,
    val preselectedTrackId: String? = null,
    val isDarkTheme: Boolean = true,
    val userSettings: UserSettings = UserSettings(),
    val liveStreams: List<LiveStreamSession> = emptyList(),
    val activeStreamId: String? = null,
    val liveChatByStream: Map<String, List<LiveStreamChatMessage>> = emptyMap(),
    val liveBansByStream: Map<String, List<LiveStreamBan>> = emptyMap(),
    val platformSettings: MonetizationSettings = MonetizationSettings(),
    val monetizationApplications: List<MonetizationApplication> = emptyList(),
    val giftTransactions: List<GiftTransaction> = emptyList(),
    val payoutMethods: List<PayoutMethodRecord> = emptyList(),
    val withdrawalRequests: List<WithdrawalRequestRecord> = emptyList(),
    val auditLogs: List<AdminAuditLogEntry> = emptyList(),
    val appeals: List<ModerationAppeal> = emptyList(),
    val watchSecondsByPost: Map<String, Int> = emptyMap(),
    val creatorAnalytics: CreatorAnalyticsSummary = CreatorAnalyticsSummary(
        followersCount = 0,
        totalLikesCount = 0,
        totalViewsCount = 0,
        totalWatchMinutes = 0,
        engagementRatePercent = 0.0,
        uploadedVideosCount = 0,
        uploadedTracksCount = 0,
        musicTotalPlays = 0,
        liveStreamsCount = 0,
        confirmedGiftEarningsUsd = 0.0,
        pendingGiftVolumeUsd = 0.0,
        refundedVolumeUsd = 0.0,
        withdrawnPaidUsd = 0.0,
        pendingWithdrawalUsd = 0.0,
        availableCreatorBalanceUsd = 0.0,
        monthlyReports = emptyList(),
    ),
    val toastMessage: String? = null,
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DemoStudioRepository()
    private val platformStore = PlatformOperationsStore()
    private val _toastMessage = MutableStateFlow<String?>(null)
    private val voiceAudioManager = VoiceAudioManager(viewModelScope)

    private val supabaseSync = SupabaseStudioSync(
        appContext = application.applicationContext,
        repository = repository,
        scope = viewModelScope,
        onToast = { msg -> _toastMessage.value = msg },
        platformStore = platformStore,
    )

    private val callNotifications = CallNotificationHelper(application.applicationContext)
    private val chatNotifications = ChatNotificationHelper(application.applicationContext)

    private val musicPlaybackController = MusicPlaybackController(
        appContext = application.applicationContext,
        scope = viewModelScope,
        onTrackStarted = { track -> recordMusicPlayInternal(track.id) },
        onPlaybackError = { msg -> _toastMessage.value = msg },
    )

    private val _activeCall = MutableStateFlow<ActiveCallState?>(null)
    private val _localCallVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localCallVideoTrack: StateFlow<VideoTrack?> = _localCallVideoTrack.asStateFlow()
    private val _remoteCallVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteCallVideoTrack: StateFlow<VideoTrack?> = _remoteCallVideoTrack.asStateFlow()

    private val settingsStore = UserSettingsStore(application.applicationContext)
    private val _userSettings = MutableStateFlow(UserSettings())
    private val _preselectedTemplate = MutableStateFlow<EditingTemplate?>(null)
    private val _preselectedTrackId = MutableStateFlow<String?>(null)
    private val _isDarkTheme = MutableStateFlow(true)
    private val _typingConversationId = MutableStateFlow<String?>(null)
    private val _typingPeersByConversation = MutableStateFlow<Map<String, String>>(emptyMap())
    private val _unreadChatBanner = MutableStateFlow<IncomingChatNotificationEvent?>(null)
    private val _pendingOpenConversationId = MutableStateFlow<String?>(null)
    private val _playingVoiceMessageId = MutableStateFlow<String?>(null)
    private val typingExpiryJobs = mutableMapOf<String, Job>()
    private var lastTypingSentAtMs = 0L
    private var lastTypingConvId: String? = null
    private val _isAuthLoading = MutableStateFlow(false)
    private val _authError = MutableStateFlow<String?>(null)
    private val _authInfo = MutableStateFlow<String?>(null)
    private val _pendingVerificationEmail = MutableStateFlow<String?>(null)
    private val _isPasswordRecoveryMode = MutableStateFlow(false)
    private val _passwordRecoveryEmail = MutableStateFlow<String?>(null)
    private val _isTestingConnection = MutableStateFlow(false)
    private val _connectionTestResult = MutableStateFlow<SupabaseConnectionTestResult?>(null)

    private var callTickerJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private var callSignalingJob: Job? = null
    private var localVideoCollectJob: Job? = null
    private var remoteVideoCollectJob: Job? = null

    private var webRtcEngine: WebRtcCallEngine? = null
    private var pendingIncomingCallSession: SupabaseCallSessionRow? = null
    private var activeSupabaseCallId: String? = null
    private val bufferedLocalIceCandidates = mutableListOf<IceCandidate>()

    init {
        viewModelScope.launch {
            val saved = runCatching { settingsStore.readSettings() }.getOrDefault(UserSettings())
            _userSettings.value = saved
            _isDarkTheme.value = saved.darkTheme
            musicPlaybackController.setPlaybackSpeed(saved.defaultPlaybackSpeed)
            musicPlaybackController.setAutoplayNext(saved.autoplayNext)
        }
        viewModelScope.launch {
            supabaseSync.syncedSettings.collect { remote ->
                if (remote != null) {
                    _userSettings.value = remote
                    _isDarkTheme.value = remote.darkTheme
                    musicPlaybackController.setPlaybackSpeed(remote.defaultPlaybackSpeed)
                    musicPlaybackController.setAutoplayNext(remote.autoplayNext)
                    runCatching { settingsStore.saveSettings(remote) }
                }
            }
        }
        if (SupabaseConfig.isConfigured) {
            viewModelScope.launch {
                _isAuthLoading.value = true
                supabaseSync.restoreSavedSession()
                _isAuthLoading.value = false
            }
        }
        viewModelScope.launch {
            AuthDeepLinkBus.links.collect { uri ->
                handleAuthDeepLink(uri)
            }
        }
        viewModelScope.launch {
            repository.musicTracks.collect { tracks ->
                musicPlaybackController.syncCatalogUpdates(tracks)
            }
        }
        viewModelScope.launch {
            supabaseSync.callEvents.collect { event ->
                handleSupabaseCallEvent(event)
            }
        }
        viewModelScope.launch {
            supabaseSync.typingEvents.collect { (convId, senderName, isTyping) ->
                typingExpiryJobs[convId]?.cancel()
                if (isTyping) {
                    _typingPeersByConversation.update { it + (convId to senderName) }
                    typingExpiryJobs[convId] = viewModelScope.launch {
                        delay(4_500L)
                        _typingPeersByConversation.update { it - convId }
                    }
                } else {
                    _typingPeersByConversation.update { it - convId }
                }
            }
        }
        viewModelScope.launch {
            supabaseSync.incomingChatNotifications.collect { notif ->
                if (!notif.isMuted && _userSettings.value.notifyMessagesCalls) {
                    _unreadChatBanner.value = notif
                    chatNotifications.showUnreadMessageNotification(
                        conversationId = notif.conversationId,
                        senderName = notif.senderName,
                        messagePreview = notif.preview,
                        unreadCount = notif.unreadCount,
                    )
                }
            }
        }
        viewModelScope.launch {
            ChatNotificationBus.openConversationIds.collect { convId ->
                _pendingOpenConversationId.value = convId
            }
        }
        viewModelScope.launch {
            CallNotificationBus.actions.collect { action ->
                when (action) {
                    is CallNotificationAction.AcceptCall -> {
                        if (_activeCall.value?.callId == action.callId &&
                            _activeCall.value?.status == CallStatus.INCOMING_RINGING
                        ) {
                            acceptIncomingCall()
                        }
                    }
                    is CallNotificationAction.RejectCall -> {
                        if (_activeCall.value?.callId == action.callId &&
                            _activeCall.value?.status == CallStatus.INCOMING_RINGING
                        ) {
                            rejectIncomingCall()
                        }
                    }
                    is CallNotificationAction.EndCall -> {
                        if (_activeCall.value?.callId == action.callId) {
                            endActiveCall()
                        }
                    }
                    is CallNotificationAction.OpenCall -> Unit
                }
            }
        }
    }

    private data class CoreCollections(
        val currentUser: CreatorUser,
        val users: List<CreatorUser>,
        val posts: List<VideoPost>,
        val stories: List<StoryItem>,
        val tracks: List<MusicTrack>,
        val playlists: List<MusicPlaylist>,
        val favorites: Set<String>,
        val recentlyPlayed: List<String>,
        val templates: List<EditingTemplate>,
    )

    private data class SocialAndAdmin(
        val conversations: List<ChatConversation>,
        val calls: List<CallRecord>,
        val notifications: List<NotificationItem>,
        val wallet: WalletSummary,
        val reports: List<ModerationReport>,
    )

    private data class UiMeta(
        val isSignedIn: Boolean,
        val musicPlayer: MusicPlayerUiState,
        val activeCall: ActiveCallState?,
        val preselectedTemplate: EditingTemplate?,
        val preselectedTrackId: String?,
        val isDarkTheme: Boolean,
        val toastMessage: String?,
        val typingConversationId: String?,
        val typingPeersByConversation: Map<String, String>,
        val unreadChatBanner: IncomingChatNotificationEvent?,
        val pendingOpenConversationId: String?,
        val playingVoiceMessageId: String?,
    )

    private data class AuthStatusMeta(
        val isAuthLoading: Boolean,
        val authError: String?,
        val authInfo: String?,
        val isRealtimeConnected: Boolean,
        val isTestingConnection: Boolean,
        val connectionTestResult: SupabaseConnectionTestResult?,
        val rememberSession: Boolean,
        val pendingVerificationEmail: String?,
        val isPasswordRecoveryMode: Boolean,
        val passwordRecoveryEmail: String?,
        val authEmail: String?,
        val isEmailVerified: Boolean,
    )

    private data class AuthExtraState(
        val rememberSession: Boolean,
        val pendingVerificationEmail: String?,
        val isPasswordRecoveryMode: Boolean,
        val passwordRecoveryEmail: String?,
        val authEmail: String?,
        val isEmailVerified: Boolean,
    )

    private val authExtraFlow = combine<Any?, AuthExtraState>(
        supabaseSync.rememberSessionEnabled,
        _pendingVerificationEmail,
        _isPasswordRecoveryMode,
        _passwordRecoveryEmail,
        supabaseSync.authEmail,
        supabaseSync.isEmailVerified,
    ) { values ->
        AuthExtraState(
            rememberSession = values[0] as Boolean,
            pendingVerificationEmail = values[1] as String?,
            isPasswordRecoveryMode = values[2] as Boolean,
            passwordRecoveryEmail = values[3] as String?,
            authEmail = values[4] as String?,
            isEmailVerified = values[5] as Boolean,
        )
    }

    private val coreFlow = combine(
        repository.currentUser,
        repository.users,
        repository.posts,
        repository.stories,
        repository.musicTracks,
        repository.musicPlaylists,
        repository.favoriteTrackIds,
        repository.recentlyPlayedTrackIds,
        repository.templates,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        CoreCollections(
            currentUser = values[0] as CreatorUser,
            users = values[1] as List<CreatorUser>,
            posts = values[2] as List<VideoPost>,
            stories = values[3] as List<StoryItem>,
            tracks = values[4] as List<MusicTrack>,
            playlists = values[5] as List<MusicPlaylist>,
            favorites = values[6] as Set<String>,
            recentlyPlayed = values[7] as List<String>,
            templates = values[8] as List<EditingTemplate>,
        )
    }

    private val socialFlow = combine(
        repository.conversations,
        repository.callHistory,
        repository.notifications,
        repository.walletSummary,
        repository.reports,
    ) { conversations, calls, notifications, wallet, reports ->
        SocialAndAdmin(conversations, calls, notifications, wallet, reports)
    }

    private val chatUiExtraFlow = combine(
        _typingPeersByConversation,
        _unreadChatBanner,
        _pendingOpenConversationId,
    ) { typingMap, banner, pendingConvId ->
        Triple(typingMap, banner, pendingConvId)
    }

    private val metaFlow = combine(
        repository.isSignedIn,
        musicPlaybackController.state,
        _activeCall,
        _preselectedTemplate,
        _preselectedTrackId,
        _isDarkTheme,
        _toastMessage,
        _typingConversationId,
        _playingVoiceMessageId,
        chatUiExtraFlow,
    ) { values ->
        val snap = values[1] as MusicPlaybackSnapshot
        @Suppress("UNCHECKED_CAST")
        val chatExtra = values[9] as Triple<Map<String, String>, IncomingChatNotificationEvent?, String?>
        UiMeta(
            isSignedIn = values[0] as Boolean,
            musicPlayer = MusicPlayerUiState(
                activeTrack = snap.activeTrack,
                queue = snap.queue,
                isPlaying = snap.isPlaying,
                isBuffering = snap.isBuffering,
                positionMs = snap.positionMs,
                durationMs = snap.durationMs,
                volume = snap.volume,
                repeatMode = snap.repeatMode,
                shuffleEnabled = snap.shuffleEnabled,
                playbackSpeed = snap.playbackSpeed,
                autoplayNext = snap.autoplayNext,
                errorMessage = snap.errorMessage,
            ),
            activeCall = values[2] as ActiveCallState?,
            preselectedTemplate = values[3] as EditingTemplate?,
            preselectedTrackId = values[4] as String?,
            isDarkTheme = values[5] as Boolean,
            toastMessage = values[6] as String?,
            typingConversationId = values[7] as String?,
            typingPeersByConversation = chatExtra.first,
            unreadChatBanner = chatExtra.second,
            pendingOpenConversationId = chatExtra.third,
            playingVoiceMessageId = values[8] as String?,
        )
    }

    private val authStatusFlow = combine(
        _isAuthLoading,
        _authError,
        _authInfo,
        supabaseSync.realtimeConnected,
        _isTestingConnection,
        _connectionTestResult,
        authExtraFlow,
    ) { values ->
        val extra = values[6] as AuthExtraState
        AuthStatusMeta(
            isAuthLoading = values[0] as Boolean,
            authError = values[1] as String?,
            authInfo = values[2] as String?,
            isRealtimeConnected = values[3] as Boolean,
            isTestingConnection = values[4] as Boolean,
            connectionTestResult = values[5] as SupabaseConnectionTestResult?,
            rememberSession = extra.rememberSession,
            pendingVerificationEmail = extra.pendingVerificationEmail,
            isPasswordRecoveryMode = extra.isPasswordRecoveryMode,
            passwordRecoveryEmail = extra.passwordRecoveryEmail,
            authEmail = extra.authEmail,
            isEmailVerified = extra.isEmailVerified,
        )
    }

    private data class PlatformBundle(
        val liveStreams: List<LiveStreamSession>,
        val activeStreamId: String?,
        val liveChatByStream: Map<String, List<LiveStreamChatMessage>>,
        val liveBansByStream: Map<String, List<LiveStreamBan>>,
        val watchSecondsByPost: Map<String, Int>,
        val platformSettings: MonetizationSettings,
        val monetizationApplications: List<MonetizationApplication>,
        val giftTransactions: List<GiftTransaction>,
        val payoutMethods: List<PayoutMethodRecord>,
        val withdrawalRequests: List<WithdrawalRequestRecord>,
        val auditLogs: List<AdminAuditLogEntry>,
        val appeals: List<ModerationAppeal>,
    )

    private val liveStateFlow = combine(
        platformStore.liveStreams,
        platformStore.activeStreamId,
        platformStore.liveChatByStream,
        platformStore.liveBansByStream,
        platformStore.watchSecondsByPost,
    ) { streams, activeId, chat, bans, watch ->
        listOf(streams, activeId, chat, bans, watch)
    }

    private val economyStateFlow = combine(
        platformStore.platformSettings,
        platformStore.monetizationApplications,
        platformStore.giftTransactions,
        platformStore.payoutMethods,
        platformStore.withdrawalRequests,
        platformStore.auditLogs,
        platformStore.appeals,
    ) { values ->
        values.toList()
    }

    @Suppress("UNCHECKED_CAST")
    private val platformBundleFlow = combine(liveStateFlow, economyStateFlow) { liveList, econList ->
        PlatformBundle(
            liveStreams = liveList[0] as List<LiveStreamSession>,
            activeStreamId = liveList[1] as String?,
            liveChatByStream = liveList[2] as Map<String, List<LiveStreamChatMessage>>,
            liveBansByStream = liveList[3] as Map<String, List<LiveStreamBan>>,
            watchSecondsByPost = liveList[4] as Map<String, Int>,
            platformSettings = econList[0] as MonetizationSettings,
            monetizationApplications = econList[1] as List<MonetizationApplication>,
            giftTransactions = econList[2] as List<GiftTransaction>,
            payoutMethods = econList[3] as List<PayoutMethodRecord>,
            withdrawalRequests = econList[4] as List<WithdrawalRequestRecord>,
            auditLogs = econList[5] as List<AdminAuditLogEntry>,
            appeals = econList[6] as List<ModerationAppeal>,
        )
    }

    private val baseUiFlow = combine(
        coreFlow,
        socialFlow,
        metaFlow,
        authStatusFlow,
        _userSettings,
    ) { core, social, meta, authStatus, settings ->
        listOf(core, social, meta, authStatus, settings)
    }

    val uiState: StateFlow<StudioUiState> = combine(
        baseUiFlow,
        platformBundleFlow,
    ) { base, plat ->
        val core = base[0] as CoreCollections
        val social = base[1] as SocialAndAdmin
        val meta = base[2] as UiMeta
        val authStatus = base[3] as AuthStatusMeta
        val settings = base[4] as UserSettings

        val blockedOrSuspendedIds = core.users
            .filter { it.isBlocked || it.isSuspended }
            .map { it.id }
            .toSet()

        val now = System.currentTimeMillis()
        val visiblePosts = core.posts.filter { post ->
            post.status != PostStatus.REMOVED && post.authorId !in blockedOrSuspendedIds
        }
        val visibleStories = core.stories.filter { story ->
            story.expiresAtMillis > now && story.userId !in blockedOrSuspendedIds
        }
        val visibleConversations = social.conversations.filter { convo ->
            convo.peerUserId == null || convo.peerUserId !in blockedOrSuspendedIds
        }

        val analytics = MonetizationAndPaymentEngine.computeAnalytics(
            user = core.currentUser,
            userPosts = core.posts.filter { it.authorId == core.currentUser.id },
            userTracks = core.tracks.filter {
                it.uploaderId == core.currentUser.id ||
                    it.artist.equals(core.currentUser.displayName, ignoreCase = true)
            },
            userStreams = plat.liveStreams.filter { it.hostId == core.currentUser.id },
            watchSecondsByPost = plat.watchSecondsByPost,
            giftTransactions = plat.giftTransactions.filter { it.creatorId == core.currentUser.id },
            withdrawals = plat.withdrawalRequests.filter { it.creatorId == core.currentUser.id },
        )

        StudioUiState(
            isSignedIn = meta.isSignedIn,
            isSupabaseConfigured = SupabaseConfig.isConfigured,
            isLiveSupabaseSession = supabaseSync.isLiveSession,
            isRealtimeConnected = authStatus.isRealtimeConnected,
            isAuthLoading = authStatus.isAuthLoading,
            authError = authStatus.authError,
            authInfo = authStatus.authInfo,
            rememberSession = authStatus.rememberSession,
            pendingVerificationEmail = authStatus.pendingVerificationEmail,
            isPasswordRecoveryMode = authStatus.isPasswordRecoveryMode,
            passwordRecoveryEmail = authStatus.passwordRecoveryEmail,
            authEmail = authStatus.authEmail,
            isEmailVerified = authStatus.isEmailVerified,
            isTestingConnection = authStatus.isTestingConnection,
            connectionTestResult = authStatus.connectionTestResult,
            currentUser = core.currentUser,
            allUsers = core.users,
            visiblePosts = visiblePosts,
            allPosts = core.posts,
            visibleStories = visibleStories,
            musicTracks = core.tracks,
            musicPlaylists = core.playlists,
            favoriteTrackIds = core.favorites,
            recentlyPlayedTrackIds = core.recentlyPlayed,
            templates = core.templates,
            visibleConversations = visibleConversations,
            typingConversationId = meta.typingConversationId ?: meta.typingPeersByConversation.keys.firstOrNull(),
            typingPeersByConversation = meta.typingPeersByConversation,
            unreadChatBanner = meta.unreadChatBanner,
            pendingOpenConversationId = meta.pendingOpenConversationId,
            playingVoiceMessageId = meta.playingVoiceMessageId,
            callHistory = social.calls,
            notifications = social.notifications,
            unreadNotificationCount = social.notifications.count { !it.isRead },
            unreadMessagesCount = visibleConversations.sumOf { it.unreadCount },
            walletSummary = social.wallet,
            reports = social.reports,
            musicPlayer = meta.musicPlayer,
            activeCall = meta.activeCall,
            preselectedTemplate = meta.preselectedTemplate,
            preselectedTrackId = meta.preselectedTrackId,
            isDarkTheme = settings.darkTheme,
            userSettings = settings,
            liveStreams = plat.liveStreams,
            activeStreamId = plat.activeStreamId,
            liveChatByStream = plat.liveChatByStream,
            liveBansByStream = plat.liveBansByStream,
            platformSettings = plat.platformSettings,
            monetizationApplications = plat.monetizationApplications,
            giftTransactions = plat.giftTransactions,
            payoutMethods = plat.payoutMethods,
            withdrawalRequests = plat.withdrawalRequests,
            auditLogs = plat.auditLogs,
            appeals = plat.appeals,
            watchSecondsByPost = plat.watchSecondsByPost,
            creatorAnalytics = analytics,
            toastMessage = meta.toastMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StudioUiState(
            isSignedIn = repository.isSignedIn.value,
            isSupabaseConfigured = SupabaseConfig.isConfigured,
            isLiveSupabaseSession = supabaseSync.isLiveSession,
            currentUser = repository.currentUser.value,
            allUsers = repository.users.value,
            visiblePosts = repository.posts.value,
            allPosts = repository.posts.value,
            visibleStories = repository.stories.value,
            musicTracks = repository.musicTracks.value,
            musicPlaylists = repository.musicPlaylists.value,
            favoriteTrackIds = repository.favoriteTrackIds.value,
            recentlyPlayedTrackIds = repository.recentlyPlayedTrackIds.value,
            templates = repository.templates.value,
            visibleConversations = repository.conversations.value,
            callHistory = repository.callHistory.value,
            notifications = repository.notifications.value,
            unreadNotificationCount = repository.notifications.value.count { !it.isRead },
            unreadMessagesCount = repository.conversations.value.sumOf { it.unreadCount },
            walletSummary = repository.walletSummary.value,
            reports = repository.reports.value,
            musicPlayer = MusicPlayerUiState(),
        ),
    )

    fun setRememberSession(remember: Boolean) {
        viewModelScope.launch {
            supabaseSync.setRememberSession(remember)
        }
    }

    fun signInWithSupabase(
        email: String,
        password: String,
        rememberSession: Boolean = supabaseSync.rememberSessionEnabled.value,
    ) {
        val cleanEmail = email.trim()
        AuthValidator.validateEmail(cleanEmail)?.let {
            _authError.value = it
            return
        }
        AuthValidator.validatePassword(password)?.let {
            _authError.value = it
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            _authInfo.value = null
            supabaseSync.signIn(cleanEmail, password, rememberSession)
                .onSuccess {
                    _pendingVerificationEmail.value = null
                    _isPasswordRecoveryMode.value = false
                    showToast("Signed in to AM Studio (Supabase Live)")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Unable to sign in"
                    _authError.value = msg
                    if (AuthValidator.isEmailNotConfirmedError(msg)) {
                        _pendingVerificationEmail.value = cleanEmail
                    }
                }
            _isAuthLoading.value = false
        }
    }

    fun signUpWithSupabase(
        email: String,
        password: String,
        confirmPassword: String,
        displayName: String,
        handle: String,
        bio: String,
        avatarUri: String?,
        rememberSession: Boolean = supabaseSync.rememberSessionEnabled.value,
    ) {
        val cleanEmail = email.trim()
        AuthValidator.validateDisplayName(displayName)?.let { _authError.value = it; return }
        if (handle.isNotBlank()) {
            AuthValidator.validateHandle(handle)?.let { _authError.value = it; return }
        }
        AuthValidator.validateBio(bio)?.let { _authError.value = it; return }
        AuthValidator.validateEmail(cleanEmail)?.let { _authError.value = it; return }
        AuthValidator.validatePassword(password, confirmPassword)?.let { _authError.value = it; return }

        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            _authInfo.value = null
            supabaseSync.signUp(
                email = cleanEmail,
                password = password,
                displayName = displayName,
                handle = handle,
                bio = bio,
                avatarUri = avatarUri,
                rememberSession = rememberSession,
            ).onSuccess { res ->
                if (supabaseSync.isLiveSession) {
                    _pendingVerificationEmail.value = null
                    showToast(res.message ?: "Welcome to AM Studio")
                } else {
                    _pendingVerificationEmail.value = res.email.ifBlank { cleanEmail }
                    _authInfo.value = res.message ?: "Check your email to confirm your account."
                }
            }.onFailure { err ->
                _authError.value = err.message ?: "Unable to create account"
            }
            _isAuthLoading.value = false
        }
    }

    fun resendVerificationEmail(email: String) {
        val cleanEmail = email.trim()
        AuthValidator.validateEmail(cleanEmail)?.let { _authError.value = it; return }
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            supabaseSync.resendVerificationEmail(cleanEmail)
                .onSuccess { msg -> _authInfo.value = msg }
                .onFailure { _authError.value = it.message ?: "Unable to resend verification email" }
            _isAuthLoading.value = false
        }
    }

    fun verifySignupOtp(
        email: String,
        code: String,
        rememberSession: Boolean = supabaseSync.rememberSessionEnabled.value,
    ) {
        val cleanEmail = email.trim()
        AuthValidator.validateEmail(cleanEmail)?.let { _authError.value = it; return }
        if (code.trim().length < 6) {
            _authError.value = "Enter the 6-digit verification code sent to $cleanEmail."
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            supabaseSync.verifyEmailOtp(cleanEmail, code, type = "signup", rememberSession = rememberSession)
                .onSuccess { res ->
                    if (res.session != null) {
                        _pendingVerificationEmail.value = null
                        showToast("Email verified • Welcome to AM Studio")
                    } else {
                        _pendingVerificationEmail.value = null
                        _authInfo.value = res.message ?: "Email verified! Sign in with your password."
                    }
                }
                .onFailure { _authError.value = it.message ?: "Verification failed" }
            _isAuthLoading.value = false
        }
    }

    fun dismissPendingVerification() {
        _pendingVerificationEmail.value = null
        clearAuthFeedback()
    }

    fun sendPasswordReset(email: String) {
        val cleanEmail = email.trim()
        AuthValidator.validateEmail(cleanEmail)?.let { _authError.value = it; return }
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            _authInfo.value = null
            supabaseSync.sendPasswordResetEmail(cleanEmail)
                .onSuccess { msg ->
                    _passwordRecoveryEmail.value = cleanEmail
                    _authInfo.value = "$msg Enter the 6-digit reset code from your email or tap the reset link."
                }
                .onFailure { _authError.value = it.message ?: "Failed to send password reset email" }
            _isAuthLoading.value = false
        }
    }

    fun verifyRecoveryCode(
        email: String,
        code: String,
        rememberSession: Boolean = supabaseSync.rememberSessionEnabled.value,
    ) {
        val cleanEmail = email.trim()
        AuthValidator.validateEmail(cleanEmail)?.let { _authError.value = it; return }
        if (code.trim().length < 6) {
            _authError.value = "Enter the 6-digit recovery code sent to $cleanEmail."
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            supabaseSync.verifyEmailOtp(cleanEmail, code, type = "recovery", rememberSession = rememberSession)
                .onSuccess {
                    _passwordRecoveryEmail.value = cleanEmail
                    _isPasswordRecoveryMode.value = true
                    _authInfo.value = "Recovery verified. Set a new password below."
                }
                .onFailure { _authError.value = it.message ?: "Invalid or expired recovery code" }
            _isAuthLoading.value = false
        }
    }

    fun completePasswordReset(
        newPassword: String,
        confirmPassword: String,
        rememberSession: Boolean = supabaseSync.rememberSessionEnabled.value,
    ) {
        AuthValidator.validatePassword(newPassword, confirmPassword)?.let {
            _authError.value = it
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            supabaseSync.completePasswordReset(newPassword, rememberSession)
                .onSuccess {
                    _isPasswordRecoveryMode.value = false
                    _passwordRecoveryEmail.value = null
                    showToast("Password updated & signed in")
                }
                .onFailure { _authError.value = it.message ?: "Unable to update password" }
            _isAuthLoading.value = false
        }
    }

    fun cancelPasswordRecovery() {
        supabaseSync.clearPendingRecovery()
        _isPasswordRecoveryMode.value = false
        _passwordRecoveryEmail.value = null
        clearAuthFeedback()
    }

    fun changeSignedInPassword(newPassword: String, confirmPassword: String) {
        AuthValidator.validatePassword(newPassword, confirmPassword)?.let {
            showToast(it)
            return
        }
        if (!supabaseSync.isLiveSession) {
            showToast("Password updated for this demo session")
            return
        }
        viewModelScope.launch {
            supabaseSync.updateSignedInPassword(newPassword)
                .onSuccess { showToast("Password updated securely in Supabase Auth") }
                .onFailure { showToast("Password update failed: ${it.message}") }
        }
    }

    fun refreshEmailVerificationStatus() {
        if (!supabaseSync.isLiveSession) return
        viewModelScope.launch {
            supabaseSync.refreshEmailVerificationStatus()
                .onSuccess { verified ->
                    showToast(if (verified) "Email verified" else "Email still awaiting verification")
                }
                .onFailure { showToast(it.message ?: "Unable to check verification status") }
        }
    }

    fun handleAuthDeepLink(uriString: String) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            supabaseSync.processAuthDeepLink(uriString)
                .onSuccess { outcome ->
                    when {
                        outcome.startsWith("recovery:") -> {
                            _passwordRecoveryEmail.value = outcome.removePrefix("recovery:").ifBlank { null }
                            _isPasswordRecoveryMode.value = true
                            _authInfo.value = "Reset link verified. Choose your new password."
                        }
                        outcome.startsWith("signed_in:") -> {
                            _pendingVerificationEmail.value = null
                            _isPasswordRecoveryMode.value = false
                            showToast("Email verified • Signed in to AM Studio")
                        }
                        outcome == "verified" -> {
                            _pendingVerificationEmail.value = null
                            _authInfo.value = "Email verified! Sign in with your credentials."
                        }
                    }
                }
                .onFailure { _authError.value = it.message ?: "Unable to verify link" }
            _isAuthLoading.value = false
        }
    }

    fun clearAuthFeedback() {
        _authError.value = null
        _authInfo.value = null
    }

    fun testSupabaseConnection() {
        viewModelScope.launch {
            _isTestingConnection.value = true
            val result = supabaseSync.testConnection()
            _connectionTestResult.value = result
            _isTestingConnection.value = false
            showToast(if (result.isSuccess) "Supabase connection verified (${result.latencyMs}ms)" else result.summary)
        }
    }

    fun signInWithExistingUser(userId: String) {
        supabaseSync.signOut()
        repository.signInWithExistingUser(userId)
        _pendingVerificationEmail.value = null
        _isPasswordRecoveryMode.value = false
        showToast("Signed in to AM Studio (Demo Mode)")
    }

    fun signUpNewProfile(displayName: String, handle: String, bio: String, avatarUri: String?) {
        AuthValidator.validateDisplayName(displayName)?.let { _authError.value = it; return }
        if (handle.isNotBlank()) {
            AuthValidator.validateHandle(handle)?.let { _authError.value = it; return }
        }
        AuthValidator.validateBio(bio)?.let { _authError.value = it; return }
        supabaseSync.signOut()
        repository.signUpNewProfile(displayName, handle, bio, avatarUri)
        _pendingVerificationEmail.value = null
        _isPasswordRecoveryMode.value = false
        showToast("Demo studio profile created")
    }

    fun signOut() {
        musicPlaybackController.stopAndClear()
        cleanupCallResources()
        supabaseSync.signOut()
        repository.signOut()
        _authError.value = null
        _authInfo.value = null
        _pendingVerificationEmail.value = null
        _isPasswordRecoveryMode.value = false
        _passwordRecoveryEmail.value = null
    }

    fun refreshSupabaseData() {
        if (!supabaseSync.isLiveSession) return
        viewModelScope.launch {
            supabaseSync.refreshAll()
                .onSuccess { showToast("Synced with Supabase") }
                .onFailure { showToast("Sync error: ${it.message}") }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun updateUserSettings(transform: (UserSettings) -> UserSettings) {
        val updated = transform(_userSettings.value)
        _userSettings.value = updated
        _isDarkTheme.value = updated.darkTheme
        musicPlaybackController.setPlaybackSpeed(updated.defaultPlaybackSpeed)
        musicPlaybackController.setAutoplayNext(updated.autoplayNext)
        viewModelScope.launch {
            runCatching { settingsStore.saveSettings(updated) }
        }
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncUserSettings(updated)
        }
    }

    fun toggleThemePolarity() {
        updateUserSettings { it.copy(darkTheme = !it.darkTheme) }
    }

    fun toggleLike(postId: String) {
        val wasLiked = repository.posts.value.find { it.id == postId }?.isLiked ?: false
        repository.toggleLike(postId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncToggleLike(postId, !wasLiked)
        }
    }

    fun toggleSave(postId: String) = repository.toggleSave(postId)

    fun addComment(postId: String, text: String, parentCommentId: String? = null) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        repository.addCommentReply(postId, clean, parentCommentId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncAddComment(postId, clean, parentCommentId)
        }
    }

    fun recordPostViewAndWatchTime(postId: String, watchedSeconds: Int) {
        repository.incrementPostView(postId)
        platformStore.recordWatchSeconds(postId, watchedSeconds)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncIncrementPostView(postId)
            if (watchedSeconds > 0) {
                supabaseSync.syncRecordWatchTime(postId, watchedSeconds)
            }
        }
    }

    fun sharePost(postId: String) {
        repository.incrementShare(postId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncSharePost(postId)
        }
        showToast("Link copied & share count updated")
    }

    fun toggleFollow(userId: String) {
        val wasFollowing = repository.users.value.find { it.id == userId }?.isFollowing ?: false
        repository.toggleFollow(userId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncToggleFollow(userId, !wasFollowing)
        }
    }

    fun publishPost(
        caption: String,
        tagsRaw: String,
        mediaUri: String?,
        isVideo: Boolean,
        musicTrackId: String,
        templateName: String?,
        filterStyle: String,
    ) {
        val tags = tagsRaw.split(",", " ", "#")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
        repository.publishPost(caption, tags, mediaUri, isVideo, musicTrackId, templateName, filterStyle)
        if (supabaseSync.isLiveSession) {
            val createdPost = repository.posts.value.firstOrNull()
            if (createdPost != null) {
                supabaseSync.syncPublishPost(
                    tempPostId = createdPost.id,
                    caption = createdPost.caption,
                    tags = createdPost.tags,
                    mediaUri = mediaUri,
                    isVideo = isVideo,
                    musicTrackId = musicTrackId,
                    musicTitle = createdPost.musicTitle,
                    templateName = templateName,
                    filterStyle = filterStyle,
                )
            }
        }
        _preselectedTemplate.value = null
        _preselectedTrackId.value = null
        showToast(if (supabaseSync.isLiveSession) "Uploading & publishing to Supabase..." else "Published to AM Studio feed")
    }

    fun addStory(caption: String, mediaUri: String?, isVideo: Boolean) {
        repository.addStory(caption, mediaUri, isVideo)
        if (supabaseSync.isLiveSession) {
            val createdStory = repository.stories.value.firstOrNull()
            if (createdStory != null) {
                supabaseSync.syncPublishStory(createdStory.id, createdStory.caption, mediaUri, isVideo)
            }
        }
        showToast("Story posted • Expires in 24 hours")
    }

    fun markStoryViewed(storyId: String) {
        val story = repository.stories.value.find { it.id == storyId }
        val myId = repository.currentUser.value.id
        val alreadyRecorded = story?.isOwnStory == true || story?.viewers?.any { it.userId == myId } == true
        repository.markStoryViewed(storyId)
        if (supabaseSync.isLiveSession && !alreadyRecorded) {
            supabaseSync.syncMarkStoryViewed(storyId)
        }
    }

    fun reactToStory(storyId: String, emoji: String) {
        val myId = repository.currentUser.value.id
        val alreadyReacted = repository.stories.value
            .find { it.id == storyId }
            ?.reactions
            ?.any { it.userId == myId && it.emoji == emoji } == true
        repository.reactToStory(storyId, emoji)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncReactToStory(storyId, emoji, add = !alreadyReacted)
        }
    }

    fun setActiveViewingConversation(conversationId: String?) {
        supabaseSync.activeViewingConversationId = conversationId
        if (!conversationId.isNullOrBlank()) {
            markConversationRead(conversationId)
            chatNotifications.dismissConversationNotification(conversationId)
            if (_unreadChatBanner.value?.conversationId == conversationId) {
                _unreadChatBanner.value = null
            }
        } else {
            voiceAudioManager.stopPlayback()
            _playingVoiceMessageId.value = null
        }
    }

    fun dismissUnreadChatBanner() {
        _unreadChatBanner.value = null
    }

    fun consumePendingOpenConversation() {
        _pendingOpenConversationId.value = null
    }

    fun sendTypingIndicator(conversationId: String, isTyping: Boolean) {
        if (!supabaseSync.isLiveSession) return
        val now = System.currentTimeMillis()
        if (isTyping && lastTypingConvId == conversationId && (now - lastTypingSentAtMs) < 1_800L) {
            return
        }
        lastTypingConvId = conversationId
        lastTypingSentAtMs = if (isTyping) now else 0L
        supabaseSync.sendTypingIndicator(conversationId, isTyping)
    }

    fun startVoiceRecording(context: Context): Boolean {
        return voiceAudioManager.startRecording(context)
    }

    fun cancelVoiceRecording() {
        voiceAudioManager.cancelRecording()
    }

    fun stopAndSendVoiceRecording(conversationId: String, fallbackDurationSec: Int) {
        val clip = voiceAudioManager.stopRecording()
        val duration = clip?.durationSec ?: fallbackDurationSec.coerceAtLeast(1)
        sendMessage(
            conversationId = conversationId,
            text = "",
            isVoice = true,
            voiceDurationSec = duration,
            mediaUri = clip?.fileUri,
        )
    }

    fun toggleVoicePlayback(context: Context, message: ChatMessage) {
        voiceAudioManager.togglePlayback(
            context = context,
            messageId = message.id,
            mediaUri = message.mediaUri,
            fallbackDurationSec = message.voiceDurationSec.coerceAtLeast(3),
        ) { playingId ->
            _playingVoiceMessageId.value = playingId
        }
    }

    fun sendMessage(
        conversationId: String,
        text: String,
        isVoice: Boolean = false,
        voiceDurationSec: Int = 0,
        mediaUri: String? = null,
        isVideoHint: Boolean = false,
    ) {
        val resolvedIsVideo = if (!isVoice && !mediaUri.isNullOrBlank()) {
            val mime = runCatching {
                getApplication<Application>().contentResolver.getType(Uri.parse(mediaUri))
            }.getOrNull()
            isVideoHint ||
                (mime?.startsWith("video/", ignoreCase = true) == true) ||
                mediaUri.lowercase().let { it.endsWith(".mp4") || it.endsWith(".mov") || it.endsWith(".webm") }
        } else {
            false
        }
        sendTypingIndicator(conversationId, false)
        repository.sendMessage(
            conversationId = conversationId,
            text = text,
            isVoice = isVoice,
            voiceDurationSec = voiceDurationSec,
            mediaUri = mediaUri,
            isVideo = resolvedIsVideo,
        )
        val sentMsgId = repository.conversations.value
            .find { it.id == conversationId }
            ?.messages
            ?.lastOrNull()
            ?.id
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncSendMessage(
                conversationId = conversationId,
                tempMsgId = sentMsgId,
                text = text,
                isVoice = isVoice,
                voiceDurationSec = voiceDurationSec,
                localMediaUri = mediaUri,
                isVideo = resolvedIsVideo,
            )
            return
        }
        val convo = repository.conversations.value.find { it.id == conversationId } ?: return
        viewModelScope.launch {
            val typist = convo.title
            _typingConversationId.value = conversationId
            _typingPeersByConversation.update { it + (conversationId to typist) }
            delay(1_100L)
            _typingConversationId.value = null
            _typingPeersByConversation.update { it - conversationId }
            val replyText = when {
                isVoice -> "Received your voice note — sounds clean on the monitor."
                resolvedIsVideo -> "Clip looks sharp! Loving the pacing."
                !mediaUri.isNullOrBlank() -> "Nice frame! Crisp lighting and contrast."
                else -> "Got it! Synced on AM Studio."
            }
            repository.receiveSimulatedPeerReply(
                conversationId = conversationId,
                senderName = convo.title,
                text = replyText,
                markAsUnread = false,
            )
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        val deleted = repository.deleteMessage(conversationId, messageId) ?: return
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncDeleteMessage(conversationId, messageId, deleted.storagePath)
        }
        showToast("Message deleted")
    }

    fun createConversation(
        title: String,
        peerUserId: String?,
        isGroup: Boolean,
        memberIds: List<String> = emptyList(),
    ): String {
        val convId = repository.createConversation(title, peerUserId, isGroup, memberIds)
        if (supabaseSync.isLiveSession && convId.startsWith("chat_")) {
            supabaseSync.syncCreateConversation(convId, title, peerUserId, isGroup, memberIds)
        }
        return convId
    }

    fun toggleMuteConversation(conversationId: String) = repository.toggleMuteConversation(conversationId)

    fun markConversationRead(conversationId: String) {
        repository.markConversationRead(conversationId)
        chatNotifications.dismissConversationNotification(conversationId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncMarkConversationRead(conversationId)
        }
    }

    fun playMusicTrack(track: MusicTrack, queue: List<MusicTrack> = repository.musicTracks.value) {
        musicPlaybackController.playTrack(track, queue)
    }

    fun togglePlayTrack(track: MusicTrack) {
        musicPlaybackController.playTrack(track, repository.musicTracks.value)
    }

    fun togglePlayPauseMusic() {
        musicPlaybackController.togglePlayPause(
            fallbackTrack = repository.musicTracks.value.firstOrNull(),
            queue = repository.musicTracks.value,
        )
    }

    fun playNextTrack() = musicPlaybackController.playNext()

    fun playPreviousTrack() = musicPlaybackController.playPrevious()

    fun seekMusicMs(positionMs: Long) = musicPlaybackController.seekToMs(positionMs)

    fun seekMusic(positionSec: Int) = musicPlaybackController.seekToMs(positionSec.toLong() * 1000L)

    fun setMusicVolume(volume: Float) = musicPlaybackController.setVolume(volume)

    fun cycleMusicRepeatMode() {
        musicPlaybackController.cycleRepeatMode()
    }

    fun toggleMusicShuffle() {
        musicPlaybackController.toggleShuffle()
    }

    fun setMusicPlaybackSpeed(speed: Float) {
        musicPlaybackController.setPlaybackSpeed(speed)
        updateUserSettings { it.copy(defaultPlaybackSpeed = speed.coerceIn(0.75f, 1.5f)) }
    }

    fun playMusicQueueIndex(index: Int) {
        musicPlaybackController.skipToQueueIndex(index)
    }

    fun playTrackNextInQueue(track: MusicTrack) {
        if (musicPlaybackController.playNextInQueue(track)) {
            showToast("Playing \"${track.title}\" next")
        }
    }

    fun addTrackToQueue(track: MusicTrack) {
        if (musicPlaybackController.addToQueue(track)) {
            showToast("Added \"${track.title}\" to queue")
        } else {
            showToast("\"${track.title}\" is already in the queue")
        }
    }

    fun removeTrackFromQueue(index: Int) {
        musicPlaybackController.removeFromQueue(index)
    }

    fun moveMusicQueueItem(fromIndex: Int, toIndex: Int) {
        musicPlaybackController.moveQueueItem(fromIndex, toIndex)
    }

    fun clearMusicUpcomingQueue() {
        if (musicPlaybackController.clearUpcomingQueue()) {
            showToast("Cleared upcoming queue")
        }
    }

    fun shuffleAndPlayTracks(tracks: List<MusicTrack>) {
        musicPlaybackController.playShuffled(tracks)
    }

    fun clearRecentlyPlayedHistory() {
        repository.clearRecentlyPlayed()
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncClearRecentlyPlayed()
        }
        showToast("Listening history cleared")
    }

    private fun recordMusicPlayInternal(trackId: String) {
        val saveHistory = _userSettings.value.saveListeningHistory
        if (saveHistory) {
            repository.recordRecentlyPlayed(trackId)
        }
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncRecordMusicPlay(trackId, saveHistory = saveHistory)
        }
    }

    fun toggleFavoriteTrack(trackId: String) {
        val wasFav = trackId in repository.favoriteTrackIds.value
        repository.toggleFavoriteTrack(trackId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncToggleFavoriteTrack(trackId, nowFavorite = !wasFav)
        }
    }

    fun toggleSaveTrack(trackId: String) = toggleFavoriteTrack(trackId)

    fun createMusicPlaylist(title: String, description: String): String {
        val id = repository.createMusicPlaylist(title, description)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncCreateMusicPlaylist(id, title, description)
        }
        showToast("Playlist \"$title\" created")
        return id
    }

    fun deleteMusicPlaylist(playlistId: String) {
        repository.deleteMusicPlaylist(playlistId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncDeleteMusicPlaylist(playlistId)
        }
        showToast("Playlist deleted")
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        val alreadyIn = repository.musicPlaylists.value.find { it.id == playlistId }?.trackIds?.contains(trackId) == true
        if (alreadyIn) {
            showToast("Track is already in this playlist")
            return
        }
        repository.addTrackToPlaylist(playlistId, trackId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncPlaylistTrack(playlistId, trackId, add = true)
        }
        showToast("Added track to playlist")
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        repository.removeTrackFromPlaylist(playlistId, trackId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncPlaylistTrack(playlistId, trackId, add = false)
        }
        showToast("Removed track from playlist")
    }

    fun shareTrackToConversation(conversationId: String, track: MusicTrack) {
        val shareText = "🎵 Sharing track on AM Music: \"${track.title}\" by ${track.artist} (${track.genre} • ${track.bpm} BPM)"
        sendMessage(conversationId = conversationId, text = shareText)
        showToast("Shared \"${track.title}\" in chat")
    }

    fun uploadOriginalTrack(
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
        lyrics: String = "",
    ): String? {
        val ctx = getApplication<Application>().applicationContext
        val bpm = bpmText.trim().toIntOrNull() ?: 0
        val audioMeta = if (!audioUri.isNullOrBlank()) supabaseSync.inspectContentFile(audioUri) else null
        val artworkMeta = if (!artworkUri.isNullOrBlank()) supabaseSync.inspectContentFile(artworkUri) else null

        val validation = MusicUploadValidator.validate(
            MusicUploadValidationInput(
                title = title,
                artistName = artistName,
                albumName = albumName,
                category = category,
                description = description,
                bpm = bpm,
                audioUri = audioUri,
                audioMimeType = audioMeta?.mimeType,
                audioFileName = audioMeta?.fileName,
                audioSizeBytes = audioMeta?.sizeBytes ?: -1L,
                artworkUri = artworkUri,
                artworkMimeType = artworkMeta?.mimeType,
                artworkSizeBytes = artworkMeta?.sizeBytes ?: -1L,
                licenseType = licenseType,
                isRightsConfirmed = isRightsConfirmed,
                lyrics = lyrics,
            )
        )
        if (validation is MusicUploadValidationResult.Invalid) {
            return validation.reason
        }

        val resolvedDurationSec = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(ctx, Uri.parse(audioUri))
                val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 30_000L
                (ms / 1000L).toInt().coerceIn(1, 3600)
            } finally {
                retriever.release()
            }
        }.getOrDefault(30)

        val tempId = "local_trk_${UUID.randomUUID().toString().take(8)}"
        val me = repository.currentUser.value
        val cleanTitle = title.trim()
        val cleanArtist = artistName.trim()
        val cleanAlbum = albumName.trim().ifEmpty { "Singles" }
        val cleanDesc = description.trim()
        val cleanLyrics = lyrics.trim()

        val newTrack = MusicTrack(
            id = tempId,
            title = cleanTitle,
            artist = cleanArtist,
            genre = category.trim(),
            bpm = bpm,
            durationSec = resolvedDurationSec,
            usesCount = 0,
            isSaved = false,
            waveformSeed = abs(tempId.hashCode() % 97) + 5,
            uploaderId = me.id,
            albumName = cleanAlbum,
            description = cleanDesc,
            audioUrl = audioUri,
            artworkUrl = artworkUri,
            licenseType = licenseType,
            isRightsConfirmed = true,
            playsCount = 0,
            releaseYear = 2026,
            isNewRelease = true,
            isTrending = false,
            createdAtMillis = System.currentTimeMillis(),
            lyrics = cleanLyrics,
        )
        repository.addUploadedMusicTrack(newTrack)

        if (supabaseSync.isLiveSession && audioUri != null) {
            supabaseSync.syncUploadMusicTrack(
                tempTrackId = tempId,
                title = cleanTitle,
                artistName = cleanArtist,
                albumName = cleanAlbum,
                category = category.trim(),
                description = cleanDesc,
                bpm = bpm,
                durationSec = resolvedDurationSec,
                audioUri = audioUri,
                artworkUri = artworkUri,
                licenseType = licenseType,
                isRightsConfirmed = true,
                lyrics = cleanLyrics,
            )
            showToast("Uploading \"${cleanTitle}\" to AM Music...")
        } else {
            showToast("Published \"${cleanTitle}\" to your AM Music catalog")
        }
        return null
    }

    fun updateOwnTrack(
        trackId: String,
        title: String,
        artistName: String,
        albumName: String,
        category: String,
        description: String,
        bpmText: String,
        lyrics: String = "",
    ): String? {
        val cleanTitle = title.trim()
        val cleanArtist = artistName.trim()
        val cleanAlbum = albumName.trim().ifEmpty { "Singles" }
        val cleanCategory = category.trim()
        val cleanDesc = description.trim()
        val cleanLyrics = lyrics.trim()
        val bpm = bpmText.trim().toIntOrNull() ?: 0
        if (cleanTitle.length !in 2..100) return "Song title must be 2–100 characters."
        if (cleanArtist.isEmpty() || cleanArtist.length > 80) return "Artist name is required (max 80 chars)."
        if (cleanAlbum.length > 80) return "Album name must be 80 characters or fewer."
        if (cleanLyrics.length > 4000) return "Authorized lyrics must be 4000 characters or fewer."
        if (bpm !in 40..240) return "BPM must be between 40 and 240."

        repository.updateMusicTrackMetadata(
            trackId = trackId,
            title = cleanTitle,
            artist = cleanArtist,
            albumName = cleanAlbum,
            genre = cleanCategory,
            description = cleanDesc,
            bpm = bpm,
            lyrics = cleanLyrics,
        )
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncUpdateMusicTrack(
                trackId = trackId,
                title = cleanTitle,
                artistName = cleanArtist,
                albumName = cleanAlbum,
                category = cleanCategory,
                description = cleanDesc,
                bpm = bpm,
                lyrics = cleanLyrics,
            )
        }
        showToast("Track metadata updated")
        return null
    }

    fun removeOwnTrack(track: MusicTrack) {
        if (musicPlaybackController.state.value.activeTrack?.id == track.id) {
            musicPlaybackController.stopAndClear()
        }
        repository.removeUploadedMusicTrack(track.id)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncDeleteMusicTrack(track)
        }
        showToast("Removed \"${track.title}\"")
    }

    fun useTrackInCreate(track: MusicTrack) {
        _preselectedTrackId.value = track.id
        showToast("Loaded \"${track.title}\" into Studio Create")
    }

    fun useTemplateInCreate(template: EditingTemplate) {
        _preselectedTemplate.value = template
        showToast("Applied \"${template.title}\" template")
    }

    fun clearPreselectedCreation() {
        _preselectedTemplate.value = null
        _preselectedTrackId.value = null
    }

    fun getCallEglContext(): EglBase.Context? = webRtcEngine?.eglContext

    fun hasCallMediaPermissions(isVideo: Boolean): Boolean {
        val ctx = getApplication<Application>().applicationContext
        val micOk = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val camOk = !isVideo || ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        return micOk && camOk
    }

    fun startCall(
        peerUserId: String?,
        peerName: String,
        peerHandle: String,
        isVideo: Boolean,
    ) {
        if (!supabaseSync.isLiveSession) {
            showToast("Sign in with a live Supabase account to place real 1-to-1 calls.")
            return
        }
        val cleanPeerId = peerUserId?.trim().orEmpty()
        if (cleanPeerId.isBlank() || cleanPeerId == repository.currentUser.value.id) {
            showToast("Select a 1-to-1 creator account to place a call.")
            return
        }
        if (_activeCall.value != null) {
            showToast("Finish your current call before starting another.")
            return
        }
        if (!hasCallMediaPermissions(isVideo)) {
            showToast(if (isVideo) "Microphone & camera permissions are required for video calls." else "Microphone permission is required for voice calls.")
            return
        }

        cleanupCallResources()
        val tempCallId = "pending_${UUID.randomUUID().toString().take(8)}"
        _activeCall.value = ActiveCallState(
            callId = tempCallId,
            peerUserId = cleanPeerId,
            peerName = peerName,
            peerHandle = peerHandle,
            isVideo = isVideo,
            isIncoming = false,
            status = CallStatus.RINGING,
            isSpeakerOn = isVideo,
            isCameraEnabled = isVideo,
            iceStateLabel = "Initializing encrypted WebRTC session...",
        )

        val engine = createAndAttachWebRtcEngine(peerUserId = cleanPeerId)
        callSignalingJob = viewModelScope.launch(Dispatchers.IO) {
            val initResult = engine.initialize(isVideo)
            if (initResult.isFailure) {
                failActiveCall(initResult.exceptionOrNull()?.message ?: "Unable to initialize WebRTC media")
                return@launch
            }
            val offerResult = engine.createOfferSdp(isVideo)
            val offerSdp = offerResult.getOrElse { err ->
                failActiveCall(err.message ?: "Failed to create WebRTC SDP offer")
                return@launch
            }

            val sessionResult = supabaseSync.createSupabaseCallSession(
                calleeId = cleanPeerId,
                isVideo = isVideo,
                offerSdp = offerSdp,
            )
            val createdSession = sessionResult.getOrElse { err ->
                failActiveCall(err.message ?: "Supabase call signaling failed")
                return@launch
            }

            val candidatesToFlush: List<IceCandidate>
            synchronized(bufferedLocalIceCandidates) {
                activeSupabaseCallId = createdSession.id
                candidatesToFlush = bufferedLocalIceCandidates.toList()
                bufferedLocalIceCandidates.clear()
            }
            candidatesToFlush.forEach { candidate ->
                supabaseSync.sendIceCandidateSignal(
                    callId = createdSession.id,
                    recipientId = cleanPeerId,
                    sdpMid = candidate.sdpMid ?: "0",
                    sdpMLineIndex = candidate.sdpMLineIndex,
                    candidateSdp = candidate.sdp,
                )
            }

            _activeCall.update { cur ->
                cur?.copy(
                    callId = createdSession.id,
                    iceStateLabel = "Ringing $peerName...",
                )
            }
            callNotifications.showOngoingCallNotification(createdSession.id, peerName, isVideo)
            startRingTimeout(createdSession.id, isIncoming = false)
        }
    }

    fun acceptIncomingCall() {
        val current = _activeCall.value ?: return
        val session = pendingIncomingCallSession ?: return
        if (current.status != CallStatus.INCOMING_RINGING) return

        if (!hasCallMediaPermissions(session.isVideo)) {
            val neededMsg = if (session.isVideo) {
                "Grant Microphone & Camera permissions below to answer this video call."
            } else {
                "Grant Microphone permission below to answer this voice call."
            }
            _activeCall.update { it?.copy(errorMessage = neededMsg, iceStateLabel = neededMsg) }
            showToast(neededMsg)
            return
        }

        val offerSdp = session.offerSdp
        if (offerSdp.isNullOrBlank()) {
            failActiveCall("Incoming call is missing a WebRTC SDP offer.")
            return
        }

        ringTimeoutJob?.cancel()
        callNotifications.dismissCallNotification(session.id)
        callNotifications.showOngoingCallNotification(session.id, current.peerName, session.isVideo)

        _activeCall.update {
            it?.copy(
                status = CallStatus.CONNECTING,
                errorMessage = null,
                iceStateLabel = "Accepting call & negotiating DTLS-SRTP...",
            )
        }

        activeSupabaseCallId = session.id
        val engine = createAndAttachWebRtcEngine(peerUserId = session.callerId)
        callSignalingJob = viewModelScope.launch(Dispatchers.IO) {
            val initResult = engine.initialize(session.isVideo)
            if (initResult.isFailure) {
                failActiveCall(initResult.exceptionOrNull()?.message ?: "Unable to start microphone/camera")
                return@launch
            }
            val answerSdp = engine.acceptOfferAndCreateAnswerSdp(offerSdp, session.isVideo).getOrElse { err ->
                failActiveCall(err.message ?: "Failed to create WebRTC SDP answer")
                return@launch
            }
            val acceptResult = supabaseSync.acceptSupabaseCallSession(session.id, answerSdp)
            if (acceptResult.isFailure) {
                failActiveCall(acceptResult.exceptionOrNull()?.message ?: "Failed to send call acceptance")
                return@launch
            }
            val remoteSignals = supabaseSync.fetchExistingIceCandidates(session.id)
            remoteSignals.forEach { sig ->
                val sdp = sig.payload.optString("candidate")
                if (sdp.isNotBlank()) {
                    engine.addRemoteIceCandidate(
                        sdpMid = sig.payload.optString("sdpMid", "0"),
                        sdpMLineIndex = sig.payload.optInt("sdpMLineIndex", 0),
                        sdp = sdp,
                    )
                }
            }
        }
    }

    fun rejectIncomingCall() {
        val current = _activeCall.value ?: return
        val callId = activeSupabaseCallId ?: current.callId
        callNotifications.dismissCallNotification(callId)
        supabaseSync.updateSupabaseCallStatus(
            callId = callId,
            status = "REJECTED",
            markEnded = true,
        )
        supabaseSync.sendHangupSignal(callId, current.peerUserId)
        repository.logCallRecord(
            CallRecord(
                id = callId,
                peerName = current.peerName,
                peerHandle = current.peerHandle,
                isVideo = current.isVideo,
                isOutgoing = false,
                isMissed = true,
                durationLabel = "Declined",
                timestamp = "Just now",
                peerUserId = current.peerUserId,
                statusLabel = "Declined",
            )
        )
        cleanupCallResources()
        _activeCall.value = null
    }

    fun toggleCallMute() {
        val nextMuted = !(_activeCall.value?.isMuted ?: false)
        _activeCall.update { it?.copy(isMuted = nextMuted) }
        webRtcEngine?.setMicMuted(nextMuted)
    }

    fun toggleCallSpeaker() {
        val nextSpeaker = !(_activeCall.value?.isSpeakerOn ?: false)
        _activeCall.update { it?.copy(isSpeakerOn = nextSpeaker) }
        webRtcEngine?.setSpeakerEnabled(nextSpeaker)
    }

    fun toggleCallCamera() {
        val nextEnabled = !(_activeCall.value?.isCameraEnabled ?: true)
        _activeCall.update { it?.copy(isCameraEnabled = nextEnabled) }
        webRtcEngine?.setCameraEnabled(nextEnabled)
    }

    fun flipCallCamera() {
        val nextFront = !(_activeCall.value?.isFrontCamera ?: true)
        _activeCall.update { it?.copy(isFrontCamera = nextFront) }
        webRtcEngine?.switchCamera()
    }

    fun endActiveCall() {
        val call = _activeCall.value
        val realCallId = activeSupabaseCallId ?: call?.callId
        if (call != null) {
            if (realCallId != null) {
                callNotifications.dismissCallNotification(realCallId)
            }
            val wasConnected = call.status == CallStatus.CONNECTED || call.durationSec > 0
            val mins = call.durationSec / 60
            val secs = call.durationSec % 60
            val formatted = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"

            val finalSupabaseStatus = when {
                call.isIncoming && call.status == CallStatus.INCOMING_RINGING -> "REJECTED"
                !call.isIncoming && !wasConnected -> "MISSED"
                else -> "ENDED"
            }
            if (realCallId != null && !realCallId.startsWith("pending_")) {
                supabaseSync.updateSupabaseCallStatus(
                    callId = realCallId,
                    status = finalSupabaseStatus,
                    durationSec = call.durationSec,
                    markEnded = true,
                )
                supabaseSync.sendHangupSignal(realCallId, call.peerUserId)
            }

            val finalLabel = when {
                wasConnected -> formatted
                call.status == CallStatus.FAILED -> "Failed"
                call.isIncoming -> "Declined"
                else -> "Cancelled"
            }
            repository.logCallRecord(
                CallRecord(
                    id = realCallId ?: call.callId,
                    peerName = call.peerName,
                    peerHandle = call.peerHandle,
                    isVideo = call.isVideo,
                    isOutgoing = !call.isIncoming,
                    isMissed = !wasConnected,
                    durationLabel = finalLabel,
                    timestamp = "Just now",
                    peerUserId = call.peerUserId,
                    statusLabel = if (wasConnected) "Completed" else finalLabel,
                )
            )
        }
        cleanupCallResources()
        _activeCall.value = null
    }

    private fun createAndAttachWebRtcEngine(peerUserId: String): WebRtcCallEngine {
        val engine = WebRtcCallEngine(
            appContext = getApplication<Application>().applicationContext,
            onLocalIceCandidate = { candidate ->
                val targetCallId = synchronized(bufferedLocalIceCandidates) {
                    val id = activeSupabaseCallId
                    if (id == null) {
                        bufferedLocalIceCandidates.add(candidate)
                    }
                    id
                }
                if (targetCallId != null) {
                    supabaseSync.sendIceCandidateSignal(
                        callId = targetCallId,
                        recipientId = peerUserId,
                        sdpMid = candidate.sdpMid ?: "0",
                        sdpMLineIndex = candidate.sdpMLineIndex,
                        candidateSdp = candidate.sdp,
                    )
                }
            },
            onStageChanged = { stage, label ->
                handleWebRtcStageChanged(stage, label)
            },
        )
        webRtcEngine = engine

        localVideoCollectJob?.cancel()
        localVideoCollectJob = viewModelScope.launch {
            engine.localVideoTrack.collect { track ->
                _localCallVideoTrack.value = track
                _activeCall.update { it?.copy(hasLocalVideo = track != null) }
            }
        }
        remoteVideoCollectJob?.cancel()
        remoteVideoCollectJob = viewModelScope.launch {
            engine.remoteVideoTrack.collect { track ->
                _remoteCallVideoTrack.value = track
                _activeCall.update { it?.copy(hasRemoteVideo = track != null) }
            }
        }
        return engine
    }

    private fun handleWebRtcStageChanged(stage: WebRtcConnectionStage, label: String) {
        when (stage) {
            WebRtcConnectionStage.CONNECTED -> {
                ringTimeoutJob?.cancel()
                _activeCall.update { cur ->
                    cur?.copy(
                        status = CallStatus.CONNECTED,
                        iceStateLabel = "DTLS-SRTP Connected",
                        errorMessage = null,
                    )
                }
                startConnectedDurationTicker()
            }
            WebRtcConnectionStage.FAILED -> {
                failActiveCall(label)
            }
            WebRtcConnectionStage.DISCONNECTED -> {
                _activeCall.update { cur ->
                    if (cur?.status == CallStatus.CONNECTED) cur.copy(iceStateLabel = label) else cur
                }
            }
            else -> {
                _activeCall.update { cur ->
                    if (cur != null && cur.status != CallStatus.CONNECTED && cur.status != CallStatus.FAILED) {
                        cur.copy(iceStateLabel = label)
                    } else {
                        cur
                    }
                }
            }
        }
    }

    private fun startConnectedDurationTicker() {
        if (callTickerJob?.isActive == true) return
        callTickerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val current = _activeCall.value ?: break
                if (current.status != CallStatus.CONNECTED) break
                _activeCall.update { it?.copy(durationSec = it.durationSec + 1) }
            }
        }
    }

    private fun startRingTimeout(callId: String, isIncoming: Boolean) {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = viewModelScope.launch {
            delay(45_000L)
            val current = _activeCall.value ?: return@launch
            if ((activeSupabaseCallId == callId || current.callId == callId) &&
                (current.status == CallStatus.RINGING || current.status == CallStatus.INCOMING_RINGING)
            ) {
                callNotifications.dismissCallNotification(callId)
                supabaseSync.updateSupabaseCallStatus(callId, status = "MISSED", markEnded = true)
                repository.logCallRecord(
                    CallRecord(
                        id = callId,
                        peerName = current.peerName,
                        peerHandle = current.peerHandle,
                        isVideo = current.isVideo,
                        isOutgoing = !isIncoming,
                        isMissed = true,
                        durationLabel = "Missed",
                        timestamp = "Just now",
                        peerUserId = current.peerUserId,
                        statusLabel = "Missed",
                    )
                )
                cleanupCallResources()
                _activeCall.value = null
                showToast(if (isIncoming) "Missed call from ${current.peerName}" else "No answer from ${current.peerName}")
            }
        }
    }

    private fun handleSupabaseCallEvent(event: SupabaseCallRealtimeEvent) {
        when (event) {
            is SupabaseCallRealtimeEvent.IncomingCallSession -> {
                val session = event.session
                if (session.offerSdp.isNullOrBlank()) return
                val current = _activeCall.value
                if (current != null) {
                    if (current.callId != session.id && activeSupabaseCallId != session.id) {
                        supabaseSync.updateSupabaseCallStatus(session.id, status = "REJECTED", markEnded = true)
                    }
                    return
                }
                pendingIncomingCallSession = session
                activeSupabaseCallId = session.id
                _activeCall.value = ActiveCallState(
                    callId = session.id,
                    peerUserId = session.callerId,
                    peerName = event.callerName,
                    peerHandle = event.callerHandle,
                    isVideo = session.isVideo,
                    isIncoming = true,
                    status = CallStatus.INCOMING_RINGING,
                    isSpeakerOn = session.isVideo,
                    isCameraEnabled = session.isVideo,
                    iceStateLabel = "Incoming ${if (session.isVideo) "video" else "voice"} call...",
                )
                callNotifications.showIncomingCallNotification(
                    callId = session.id,
                    callerName = event.callerName,
                    callerHandle = event.callerHandle,
                    isVideo = session.isVideo,
                )
                startRingTimeout(session.id, isIncoming = true)
            }

            is SupabaseCallRealtimeEvent.CallSessionStateUpdated -> {
                val row = event.session
                val current = _activeCall.value ?: return
                if (row.id != activeSupabaseCallId && row.id != current.callId) return

                when (row.status) {
                    "ACCEPTED" -> {
                        if (!current.isIncoming && !row.answerSdp.isNullOrBlank()) {
                            ringTimeoutJob?.cancel()
                            _activeCall.update {
                                it?.copy(
                                    status = CallStatus.CONNECTING,
                                    iceStateLabel = "Call accepted • Connecting media...",
                                )
                            }
                            viewModelScope.launch(Dispatchers.IO) {
                                webRtcEngine?.applyRemoteAnswerSdp(row.answerSdp)
                                val candidates = supabaseSync.fetchExistingIceCandidates(row.id)
                                candidates.forEach { sig ->
                                    val candidateSdp = sig.payload.optString("candidate")
                                    if (candidateSdp.isNotBlank()) {
                                        webRtcEngine?.addRemoteIceCandidate(
                                            sdpMid = sig.payload.optString("sdpMid", "0"),
                                            sdpMLineIndex = sig.payload.optInt("sdpMLineIndex", 0),
                                            sdp = candidateSdp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "REJECTED", "MISSED", "ENDED" -> {
                        val wasConnected = current.status == CallStatus.CONNECTED || current.durationSec > 0
                        val mins = current.durationSec / 60
                        val secs = current.durationSec % 60
                        val formatted = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
                        val label = when {
                            wasConnected -> formatted
                            row.status == "REJECTED" -> "Declined"
                            row.status == "MISSED" -> "Missed"
                            else -> "Ended"
                        }
                        callNotifications.dismissCallNotification(row.id)
                        repository.logCallRecord(
                            CallRecord(
                                id = row.id,
                                peerName = current.peerName,
                                peerHandle = current.peerHandle,
                                isVideo = current.isVideo,
                                isOutgoing = !current.isIncoming,
                                isMissed = !wasConnected,
                                durationLabel = label,
                                timestamp = "Just now",
                                peerUserId = current.peerUserId,
                                statusLabel = if (wasConnected) "Completed" else label,
                            )
                        )
                        cleanupCallResources()
                        _activeCall.value = null
                        val notice = when (row.status) {
                            "REJECTED" -> "${current.peerName} declined the call"
                            "MISSED" -> "Call missed"
                            else -> "Call ended"
                        }
                        showToast(notice)
                    }
                }
            }

            is SupabaseCallRealtimeEvent.RemoteIceCandidateReceived -> {
                val targetId = activeSupabaseCallId ?: _activeCall.value?.callId
                if (event.callId == targetId) {
                    webRtcEngine?.addRemoteIceCandidate(event.sdpMid, event.sdpMLineIndex, event.sdp)
                }
            }

            is SupabaseCallRealtimeEvent.RemoteHangupReceived -> {
                val current = _activeCall.value ?: return
                val targetId = activeSupabaseCallId ?: current.callId
                if (event.callId == targetId) {
                    callNotifications.dismissCallNotification(targetId)
                    val wasConnected = current.status == CallStatus.CONNECTED || current.durationSec > 0
                    val mins = current.durationSec / 60
                    val secs = current.durationSec % 60
                    val formatted = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
                    repository.logCallRecord(
                        CallRecord(
                            id = targetId,
                            peerName = current.peerName,
                            peerHandle = current.peerHandle,
                            isVideo = current.isVideo,
                            isOutgoing = !current.isIncoming,
                            isMissed = !wasConnected,
                            durationLabel = if (wasConnected) formatted else "Ended",
                            timestamp = "Just now",
                            peerUserId = current.peerUserId,
                            statusLabel = if (wasConnected) "Completed" else "Ended",
                        )
                    )
                    cleanupCallResources()
                    _activeCall.value = null
                    showToast("Call ended by ${current.peerName}")
                }
            }
        }
    }

    private fun failActiveCall(reason: String) {
        ringTimeoutJob?.cancel()
        callTickerJob?.cancel()
        activeSupabaseCallId?.let { id ->
            callNotifications.dismissCallNotification(id)
            supabaseSync.updateSupabaseCallStatus(id, status = "ENDED", markEnded = true)
        }
        _activeCall.update { cur ->
            cur?.copy(
                status = CallStatus.FAILED,
                errorMessage = reason,
                iceStateLabel = reason,
            )
        }
    }

    private fun cleanupCallResources() {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = null
        callTickerJob?.cancel()
        callTickerJob = null
        callSignalingJob?.cancel()
        callSignalingJob = null
        localVideoCollectJob?.cancel()
        localVideoCollectJob = null
        remoteVideoCollectJob?.cancel()
        remoteVideoCollectJob = null
        activeSupabaseCallId?.let { callNotifications.dismissCallNotification(it) }
        activeSupabaseCallId = null
        pendingIncomingCallSession = null
        synchronized(bufferedLocalIceCandidates) {
            bufferedLocalIceCandidates.clear()
        }
        _localCallVideoTrack.value = null
        _remoteCallVideoTrack.value = null
        webRtcEngine?.release()
        webRtcEngine = null
    }

    fun markAllNotificationsRead() = repository.markAllNotificationsRead()

    fun updateProfile(
        displayName: String,
        bio: String,
        isPrivate: Boolean,
        avatarUri: String?,
        handle: String? = null,
    ) {
        AuthValidator.validateDisplayName(displayName)?.let { showToast(it); return }
        if (!handle.isNullOrBlank()) {
            AuthValidator.validateHandle(handle)?.let { showToast(it); return }
        }
        AuthValidator.validateBio(bio)?.let { showToast(it); return }
        repository.updateProfile(displayName, bio, isPrivate, avatarUri, handle)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncProfileUpdate(displayName, bio, isPrivate, avatarUri, handle)
        }
        showToast("Profile updated")
    }

    fun simulateDemoCreatorMilestone() {
        showToast("Real earnings are calculated only from verified confirmed transactions.")
    }

    fun blockUser(userId: String, displayName: String) {
        repository.blockUser(userId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncBlock(userId, block = true)
        }
        showToast("Blocked $displayName. Their content is now hidden.")
    }

    fun unblockUser(userId: String) {
        repository.unblockUser(userId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncBlock(userId, block = false)
        }
        showToast("Account unblocked")
    }

    fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        targetLabel: String,
        reason: String,
    ) {
        repository.submitReport(targetType, targetId, targetLabel, reason)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncReport(targetType.name, targetId, targetLabel, reason)
        }
        showToast("Report submitted to AM Studio Moderation")
    }

    fun resolveReport(reportId: String, removeContent: Boolean) {
        val me = repository.currentUser.value
        if (me.role != UserRole.ADMIN && me.role != UserRole.MODERATOR) {
            showToast("Admin or Moderator privileges required.")
            return
        }
        val targetReport = repository.reports.value.find { it.id == reportId }
        repository.resolveReport(reportId, removeContent)
        platformStore.appendAuditLog(
            admin = me,
            actionType = "RESOLVE_REPORT",
            targetType = "reports",
            targetId = reportId,
            details = if (removeContent) "Removed content and resolved report" else "Resolved report",
        )
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncResolveReport(
                reportId = reportId,
                removeContent = removeContent,
                targetType = targetReport?.targetType?.name,
                targetId = targetReport?.targetId,
            )
            supabaseSync.syncAuditLog("RESOLVE_REPORT", "reports", reportId, "remove=$removeContent")
        }
        showToast(if (removeContent) "Content removed & report resolved" else "Report marked resolved")
    }

    fun dismissReport(reportId: String) {
        val me = repository.currentUser.value
        if (me.role != UserRole.ADMIN && me.role != UserRole.MODERATOR) {
            showToast("Admin or Moderator privileges required.")
            return
        }
        val targetReport = repository.reports.value.find { it.id == reportId }
        repository.dismissReport(reportId)
        platformStore.appendAuditLog(me, "DISMISS_REPORT", "reports", reportId, "Dismissed report")
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncDismissReport(
                reportId = reportId,
                targetType = targetReport?.targetType?.name,
                targetId = targetReport?.targetId,
            )
            supabaseSync.syncAuditLog("DISMISS_REPORT", "reports", reportId, "Dismissed")
        }
        showToast("Report dismissed")
    }

    fun toggleUserSuspension(userId: String) {
        val me = repository.currentUser.value
        if (me.role != UserRole.ADMIN && me.role != UserRole.MODERATOR) {
            showToast("Admin or Moderator privileges required.")
            return
        }
        repository.toggleUserSuspension(userId)
        val updatedUser = repository.users.value.find { it.id == userId }
        platformStore.appendAuditLog(me, "TOGGLE_SUSPENSION", "profiles", userId, "Toggled suspension state")
        if (supabaseSync.isLiveSession) {
            if (updatedUser != null) {
                supabaseSync.syncUpdateProfileModeration(userId = userId, isSuspended = updatedUser.isSuspended)
            }
            supabaseSync.syncAuditLog("TOGGLE_SUSPENSION", "profiles", userId, "Toggled suspension state")
        }
    }

    fun toggleUserVerified(userId: String) {
        val me = repository.currentUser.value
        if (me.role != UserRole.ADMIN) {
            showToast("Administrator privileges required to grant or revoke verification badges.")
            return
        }
        repository.toggleUserVerified(userId)
        val updatedUser = repository.users.value.find { it.id == userId }
        platformStore.appendAuditLog(me, "TOGGLE_VERIFIED", "profiles", userId, "Toggled verified creator badge")
        if (supabaseSync.isLiveSession) {
            if (updatedUser != null) {
                supabaseSync.syncUpdateProfileModeration(userId = userId, isVerified = updatedUser.isVerified)
            }
            supabaseSync.syncAuditLog("TOGGLE_VERIFIED", "profiles", userId, "Toggled verified creator badge")
        }
    }

    // -------------------------------------------------------------------------
    // LIVE STREAMING (LiveKit Token + Supabase Realtime + Moderation)
    // -------------------------------------------------------------------------
    fun startLiveStream(title: String, category: String, recordingPermitted: Boolean) {
        val cleanTitle = title.trim()
        if (cleanTitle.length < 3) {
            showToast("Enter a stream title (at least 3 characters).")
            return
        }
        val me = repository.currentUser.value
        val tempId = "live_${UUID.randomUUID().toString().take(8)}"
        val roomName = "am_live_${me.id.take(8)}_${System.currentTimeMillis() / 1000L}"
        val session = LiveStreamSession(
            id = tempId,
            hostId = me.id,
            hostName = me.displayName,
            hostHandle = me.handle,
            hostVerified = me.isVerified,
            title = cleanTitle,
            category = category.ifBlank { "Music & Studio" },
            roomName = roomName,
            status = LiveStreamStatus.LIVE,
            viewerCount = 1,
            recordingPermitted = recordingPermitted,
            recordingStatus = if (recordingPermitted) "RECORDING" else "NONE",
            startedAtLabel = "Live now",
            hasServerToken = false,
            tokenStatusMessage = if (supabaseSync.isLiveSession) "Requesting LiveKit SFU token..." else "Sign in with Supabase + LiveKit Edge Function to broadcast",
        )
        platformStore.upsertLiveStream(session)
        platformStore.setActiveStream(tempId)
        platformStore.appendLiveChatMessage(
            LiveStreamChatMessage(
                id = "lmsg_${UUID.randomUUID().toString().take(6)}",
                streamId = tempId,
                senderId = me.id,
                senderName = me.displayName,
                senderHandle = me.handle,
                text = "Stream started${if (recordingPermitted) " (recording enabled with host consent)" else ""}",
                type = LiveChatType.SYSTEM,
                timestamp = "Now",
            )
        )
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncStartLiveStream(tempId, cleanTitle, session.category, roomName, recordingPermitted)
        }
    }

    fun joinLiveStream(streamId: String) {
        val me = repository.currentUser.value
        val ban = platformStore.isUserBannedFromStream(streamId, me.id)
        if (ban != null && !ban.isMutedOnly) {
            showToast("You have been blocked from this live stream by the host.")
            return
        }
        val stream = platformStore.liveStreams.value.find { it.id == streamId } ?: return
        platformStore.setActiveStream(streamId)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncJoinLiveStream(stream)
        }
    }

    fun leaveLiveStream() {
        platformStore.setActiveStream(null)
    }

    fun endLiveStream(streamId: String, forceTerminate: Boolean = false) {
        val me = repository.currentUser.value
        val stream = platformStore.liveStreams.value.find { it.id == streamId } ?: return
        val isAdmin = me.role == UserRole.ADMIN || me.role == UserRole.MODERATOR
        if (stream.hostId != me.id && !isAdmin) {
            showToast("Only the host or an administrator can end this live stream.")
            return
        }
        val nextStatus = if (forceTerminate) LiveStreamStatus.TERMINATED else LiveStreamStatus.ENDED
        platformStore.updateLiveStreamStatus(streamId, nextStatus)
        if (forceTerminate) {
            platformStore.appendAuditLog(me, "TERMINATE_LIVE_STREAM", "live_streams", streamId, "Terminated stream ${stream.title}")
        }
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncEndLiveStream(streamId, terminated = forceTerminate)
            if (forceTerminate) {
                supabaseSync.syncAuditLog("TERMINATE_LIVE_STREAM", "live_streams", streamId, "Terminated ${stream.title}")
            }
        }
        showToast(if (forceTerminate) "Live stream terminated by moderation" else "Live stream ended")
    }

    fun sendLiveChatMessage(streamId: String, text: String, type: LiveChatType = LiveChatType.CHAT) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val me = repository.currentUser.value
        val ban = platformStore.isUserBannedFromStream(streamId, me.id)
        if (ban != null) {
            showToast(if (ban.isMutedOnly) "You are muted in this stream's chat." else "You are blocked from this stream.")
            return
        }
        val msg = LiveStreamChatMessage(
            id = "lmsg_${UUID.randomUUID().toString().take(8)}",
            streamId = streamId,
            senderId = me.id,
            senderName = me.displayName,
            senderHandle = me.handle,
            text = clean,
            type = type,
            timestamp = "Now",
        )
        platformStore.appendLiveChatMessage(msg)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncSendLiveChat(streamId, clean, type)
        }
    }

    fun muteOrBanLiveViewer(streamId: String, targetUserId: String, targetHandle: String, muteOnly: Boolean) {
        val me = repository.currentUser.value
        val stream = platformStore.liveStreams.value.find { it.id == streamId } ?: return
        if (stream.hostId != me.id && me.role != UserRole.ADMIN && me.role != UserRole.MODERATOR) {
            showToast("Host or moderator permission required.")
            return
        }
        platformStore.addLiveBan(
            LiveStreamBan(
                streamId = streamId,
                userId = targetUserId,
                userHandle = targetHandle,
                isMutedOnly = muteOnly,
                reason = if (muteOnly) "Muted by host" else "Blocked from live room",
            )
        )
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncBanOrMuteLiveViewer(streamId, targetUserId, muteOnly, if (muteOnly) "Muted" else "Blocked")
        }
        showToast(if (muteOnly) "Muted $targetHandle in live chat" else "Blocked $targetHandle from stream")
    }

    // -------------------------------------------------------------------------
    // MONETIZATION, VIRTUAL GIFTS & GLOBAL PAYOUTS
    // -------------------------------------------------------------------------
    fun submitMonetizationApplication(countryCode: String) {
        val me = repository.currentUser.value
        val myPosts = repository.posts.value.filter { it.authorId == me.id }
        val hasViolations = repository.reports.value.any {
            it.targetType == ReportTargetType.USER && it.targetId == me.id && it.status == ReportStatus.PENDING
        }
        val eligibility = platformStore.computeEligibilityForUser(me, myPosts, countryCode, hasViolations)
        if (!eligibility.isEligible) {
            showToast("Eligibility targets not yet met: check followers, likes, watch minutes, verification & country.")
            return
        }
        val app = MonetizationApplication(
            id = "mon_${UUID.randomUUID().toString().take(8)}",
            userId = me.id,
            creatorName = me.displayName,
            creatorHandle = me.handle,
            countryCode = countryCode,
            followersAtApply = eligibility.followersCount,
            likesAtApply = eligibility.likesCount,
            watchMinutesAtApply = eligibility.watchMinutes,
            policyAccepted = true,
            age18Confirmed = true,
            status = MonetizationApplicationStatus.PENDING,
            createdAtLabel = "Just now",
        )
        platformStore.upsertApplication(app)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncSubmitMonetizationApplication(
                countryCode = countryCode,
                followers = eligibility.followersCount,
                likes = eligibility.likesCount,
                watchMinutes = eligibility.watchMinutes,
            )
        }
        showToast("Monetization application submitted for admin review")
    }

    fun reviewMonetizationApplication(applicationId: String, approved: Boolean, note: String) {
        val me = repository.currentUser.value
        if (me.role != UserRole.ADMIN) {
            showToast("Administrator privileges required to approve/reject monetization.")
            return
        }
        platformStore.reviewApplication(applicationId, approved, note)
        platformStore.appendAuditLog(
            me,
            if (approved) "APPROVE_MONETIZATION" else "REJECT_MONETIZATION",
            "monetization_applications",
            applicationId,
            note.ifBlank { "Reviewed by ${me.handle}" },
        )
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncReviewMonetizationApplication(applicationId, approved, note)
        }
        showToast(if (approved) "Monetization application approved" else "Monetization application rejected")
    }

    fun updatePlatformSettings(settings: MonetizationSettings) {
        val me = repository.currentUser.value
        if (me.role != UserRole.ADMIN) {
            showToast("Administrator privileges required.")
            return
        }
        platformStore.updateSettings(settings)
        platformStore.appendAuditLog(
            me,
            "UPDATE_PLATFORM_SETTINGS",
            "platform_settings",
            "1",
            "MinFollowers=${settings.minFollowers}, MinLikes=${settings.minLikes}, Commission=${settings.platformCommissionPercent}%",
        )
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncUpdatePlatformSettings(settings)
        }
        showToast("Platform monetization rules updated")
    }

    fun sendVirtualGift(
        creatorId: String,
        gift: VirtualGiftItem,
        paymentProvider: String,
        streamId: String? = null,
        postId: String? = null,
    ): String? {
        val me = repository.currentUser.value
        val recentCount = platformStore.recentGiftVelocityCount(me.id)
        val fraudReason = MonetizationAndPaymentEngine.detectGiftFraud(me.id, creatorId, recentCount)
        if (fraudReason != null) {
            showToast(fraudReason)
            return fraudReason
        }
        val creatorName = repository.users.value.find { it.id == creatorId }?.displayName ?: "Creator"
        val split = MonetizationAndPaymentEngine.splitGiftCommission(
            grossUsd = gift.priceUsd,
            commissionPercent = platformStore.platformSettings.value.platformCommissionPercent,
        )
        val tx = GiftTransaction(
            id = "gift_${UUID.randomUUID().toString().take(8)}",
            senderId = me.id,
            senderName = me.displayName,
            creatorId = creatorId,
            creatorName = creatorName,
            streamId = streamId,
            postId = postId,
            giftCode = gift.code,
            giftName = gift.name,
            grossAmountUsd = split.grossUsd,
            platformFeeUsd = split.platformFeeUsd,
            creatorNetUsd = split.creatorNetUsd,
            paymentProvider = paymentProvider,
            paymentStatus = TransactionPaymentStatus.PENDING,
            timestampLabel = "Just now",
        )
        platformStore.addOrUpdateGiftTransaction(tx)
        if (streamId != null) {
            sendLiveChatMessage(streamId, "Sent ${gift.name} ($${String.format("%.2f", gift.priceUsd)}) • Pending Gateway Verification", LiveChatType.GIFT)
        }
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncSendVirtualGift(creatorId, streamId, postId, gift, paymentProvider)
        }
        showToast("Gift recorded (PENDING gateway webhook verification — never faked as paid).")
        return null
    }

    fun addPayoutMethod(
        countryCode: String,
        rail: PayoutRailType,
        accountHolderName: String,
        destinationInput: String,
        kycAgeConfirmed: Boolean,
    ): String? {
        val me = repository.currentUser.value
        val result = MonetizationAndPaymentEngine.validateAndMaskPayoutMethod(
            userId = me.id,
            countryCode = countryCode,
            rail = rail,
            accountHolderName = accountHolderName,
            destinationInput = destinationInput,
            kycAgeConfirmed = kycAgeConfirmed,
        )
        return result.fold(
            onSuccess = { method ->
                platformStore.addPayoutMethod(method)
                if (supabaseSync.isLiveSession) {
                    supabaseSync.syncAddPayoutMethod(method)
                }
                showToast("Added ${rail.label} (${method.maskedDestination})")
                null
            },
            onFailure = { err ->
                err.message ?: "Invalid payout method details"
            },
        )
    }

    fun requestWithdrawal(payoutMethodId: String, amountUsd: Double): String? {
        val me = repository.currentUser.value
        val myPosts = repository.posts.value.filter { it.authorId == me.id }
        val myTracks = repository.musicTracks.value.filter { it.uploaderId == me.id }
        val myStreams = platformStore.liveStreams.value.filter { it.hostId == me.id }
        val analytics = MonetizationAndPaymentEngine.computeAnalytics(
            user = me,
            userPosts = myPosts,
            userTracks = myTracks,
            userStreams = myStreams,
            watchSecondsByPost = platformStore.watchSecondsByPost.value,
            giftTransactions = platformStore.giftTransactions.value.filter { it.creatorId == me.id },
            withdrawals = platformStore.withdrawalRequests.value.filter { it.creatorId == me.id },
        )
        val method = platformStore.payoutMethods.value.find { it.id == payoutMethodId }
            ?: return "Select a valid payout method."
        val isMonetizationApproved = platformStore.monetizationApplications.value.any {
            it.userId == me.id && it.status == MonetizationApplicationStatus.APPROVED
        }
        val err = MonetizationAndPaymentEngine.validateWithdrawalRequest(
            amountUsd = amountUsd,
            availableBalanceUsd = analytics.availableCreatorBalanceUsd,
            method = method,
            settings = platformStore.platformSettings.value,
            isMonetizationApproved = isMonetizationApproved,
            isSuspended = me.isSuspended,
        )
        if (err != null) return err

        val req = WithdrawalRequestRecord(
            id = "wd_${UUID.randomUUID().toString().take(8)}",
            creatorId = me.id,
            creatorName = me.displayName,
            creatorHandle = me.handle,
            payoutMethodId = method.id,
            railLabel = method.railType.label,
            maskedDestination = method.maskedDestination,
            amountUsd = amountUsd,
            currencyCode = method.currencyCode,
            status = WithdrawalStatus.PENDING_ADMIN,
            timestampLabel = "Just now",
        )
        platformStore.addOrUpdateWithdrawal(req)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncSubmitWithdrawal(method, amountUsd)
        }
        showToast("Withdrawal request submitted for admin & payment processor verification.")
        return null
    }

    fun processWithdrawal(withdrawalId: String) {
        val me = repository.currentUser.value
        if (me.role != UserRole.ADMIN) {
            showToast("Administrator privileges required to disburse payouts.")
            return
        }
        if (!supabaseSync.isLiveSession) {
            platformStore.updateWithdrawalStatus(
                withdrawalId = withdrawalId,
                status = WithdrawalStatus.FAILED,
                failureReason = "Requires live Supabase session + Payment Processor Edge Function secrets.",
            )
            showToast("Payout not processed: live Supabase session and payment gateway secrets required (no fake payouts).")
            return
        }
        platformStore.updateWithdrawalStatus(withdrawalId, WithdrawalStatus.PROCESSING)
        supabaseSync.syncProcessWithdrawalViaEdge(withdrawalId)
    }

    fun refundGiftTransaction(txId: String) {
        val me = repository.currentUser.value
        if (me.role != UserRole.ADMIN) {
            showToast("Administrator privileges required to process refunds.")
            return
        }
        platformStore.updateGiftStatus(txId, TransactionPaymentStatus.REFUNDED)
        platformStore.appendAuditLog(me, "REFUND_GIFT", "gift_transactions", txId, "Marked transaction REFUNDED")
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncRefundGiftAdmin(txId)
        }
        showToast("Transaction marked REFUNDED")
    }

    fun submitModerationAppeal(category: AppealCategory, referenceId: String, statement: String): String? {
        val cleanStmt = statement.trim()
        if (cleanStmt.length < 15) return "Please provide at least 15 characters explaining your appeal or counter-notice."
        val me = repository.currentUser.value
        val appeal = ModerationAppeal(
            id = "app_${UUID.randomUUID().toString().take(8)}",
            appellantHandle = me.handle,
            category = category,
            referenceId = referenceId.trim().ifBlank { "GENERAL" },
            statement = cleanStmt,
            status = "PENDING",
            timestampLabel = "Just now",
        )
        platformStore.addAppeal(appeal)
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncSubmitAppeal(category, appeal.referenceId, cleanStmt)
        }
        showToast("Appeal submitted to AM Studio Trust & Safety")
        return null
    }

    fun resolveAppeal(appealId: String, approved: Boolean) {
        val me = repository.currentUser.value
        if (me.role != UserRole.ADMIN && me.role != UserRole.MODERATOR) {
            showToast("Moderator or Admin role required.")
            return
        }
        platformStore.resolveAppeal(appealId, approved)
        platformStore.appendAuditLog(
            me,
            if (approved) "APPROVE_APPEAL" else "REJECT_APPEAL",
            "moderation_appeals",
            appealId,
            "Resolved appeal (approved=$approved)",
        )
        if (supabaseSync.isLiveSession) {
            supabaseSync.syncResolveAppeal(appealId, approved)
            supabaseSync.syncAuditLog(
                if (approved) "APPROVE_APPEAL" else "REJECT_APPEAL",
                "moderation_appeals",
                appealId,
                "approved=$approved",
            )
        }
        showToast(if (approved) "Appeal approved" else "Appeal rejected")
    }

    override fun onCleared() {
        super.onCleared()
        musicPlaybackController.release()
        cleanupCallResources()
        voiceAudioManager.release()
    }
}
