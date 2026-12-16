package com.example.data.supabase

import android.content.Context
import com.example.data.DemoStudioRepository
import com.example.data.PlatformOperationsStore
import com.example.live.LiveStreamingService
import com.example.model.AppealCategory
import com.example.model.CallRecord
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.CommentItem
import com.example.model.CreatorUser
import com.example.model.LiveChatType
import com.example.model.LiveStreamSession
import com.example.model.MessageMediaType
import com.example.model.MonetizationSettings
import com.example.model.MusicPlaylist
import com.example.model.MusicTrack
import com.example.model.PayoutMethodRecord
import com.example.model.PostStatus
import com.example.model.StoryItem
import com.example.model.StoryReaction
import com.example.model.StoryViewer
import com.example.model.TransactionPaymentStatus
import com.example.model.UserRole
import com.example.model.UserSettings
import com.example.model.VideoPost
import com.example.model.VirtualGiftItem
import com.example.model.WithdrawalStatus
import com.example.monetization.MonetizationAndPaymentEngine
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface SupabaseCallRealtimeEvent {
    data class IncomingCallSession(
        val session: SupabaseCallSessionRow,
        val callerName: String,
        val callerHandle: String,
    ) : SupabaseCallRealtimeEvent

    data class CallSessionStateUpdated(val session: SupabaseCallSessionRow) : SupabaseCallRealtimeEvent

    data class RemoteIceCandidateReceived(
        val callId: String,
        val sdpMid: String,
        val sdpMLineIndex: Int,
        val sdp: String,
    ) : SupabaseCallRealtimeEvent

    data class RemoteHangupReceived(val callId: String) : SupabaseCallRealtimeEvent
}

data class IncomingChatNotificationEvent(
    val conversationId: String,
    val senderName: String,
    val preview: String,
    val unreadCount: Int,
    val isMuted: Boolean,
)

class SupabaseStudioSync(
    private val appContext: Context,
    private val repository: DemoStudioRepository,
    private val scope: CoroutineScope,
    private val onToast: (String) -> Unit,
    private val platformStore: PlatformOperationsStore = PlatformOperationsStore(),
) {
    private val client = SupabaseClient()
    private val platformApi = SupabasePlatformApi(client)
    private val liveStreamingService = LiveStreamingService(client.httpClient)
    private val sessionStore = SupabaseSessionStore(appContext)
    private val realtimeClient = SupabaseRealtimeClient(client.httpClient, scope)

    private var activeSession: SupabaseSession? = null
    private var pendingRecoverySession: SupabaseSession? = null
    private var pendingSignUpAvatarUri: String? = null
    private val pendingConvAliases = mutableMapOf<String, String>()
    private val pendingConvJobs = mutableMapOf<String, Deferred<String?>>()
    private val pendingMessageAliases = mutableMapOf<String, String>()
    private val pendingPlaylistAliases = mutableMapOf<String, String>()
    private val pendingPlaylistJobs = mutableMapOf<String, Deferred<String?>>()
    private var latestPresenceIds: Set<String> = emptySet()

    @Volatile
    var activeViewingConversationId: String? = null

    private val _realtimeConnected = MutableStateFlow(false)
    val realtimeConnected: StateFlow<Boolean> = _realtimeConnected.asStateFlow()

    private val _rememberSessionEnabled = MutableStateFlow(true)
    val rememberSessionEnabled: StateFlow<Boolean> = _rememberSessionEnabled.asStateFlow()

    private val _authEmail = MutableStateFlow<String?>(null)
    val authEmail: StateFlow<String?> = _authEmail.asStateFlow()

    private val _isEmailVerified = MutableStateFlow(false)
    val isEmailVerified: StateFlow<Boolean> = _isEmailVerified.asStateFlow()

    private val _callEvents = MutableSharedFlow<SupabaseCallRealtimeEvent>(extraBufferCapacity = 32)
    val callEvents: SharedFlow<SupabaseCallRealtimeEvent> = _callEvents.asSharedFlow()

    private val _typingEvents = MutableSharedFlow<Triple<String, String, Boolean>>(extraBufferCapacity = 32)
    val typingEvents: SharedFlow<Triple<String, String, Boolean>> = _typingEvents.asSharedFlow()

    private val _incomingChatNotifications = MutableSharedFlow<IncomingChatNotificationEvent>(extraBufferCapacity = 16)
    val incomingChatNotifications: SharedFlow<IncomingChatNotificationEvent> = _incomingChatNotifications.asSharedFlow()

    private val _syncedSettings = MutableStateFlow<UserSettings?>(null)
    val syncedSettings: StateFlow<UserSettings?> = _syncedSettings.asStateFlow()

    val isLiveSession: Boolean
        get() = activeSession != null && SupabaseConfig.isConfigured

    val currentSessionUserId: String?
        get() = activeSession?.userId

    val hasPendingRecoverySession: Boolean
        get() = pendingRecoverySession != null

    init {
        scope.launch {
            _rememberSessionEnabled.value = runCatching { sessionStore.isRememberSessionEnabled() }.getOrDefault(true)
        }
        scope.launch {
            realtimeClient.events.collect { event ->
                when (event) {
                    is SupabaseRealtimeEvent.ConnectionChanged -> {
                        _realtimeConnected.value = event.connected
                    }
                    is SupabaseRealtimeEvent.PresenceUpdated -> {
                        latestPresenceIds = event.onlineUserIds
                        repository.updateOnlinePresence(event.onlineUserIds)
                    }
                    is SupabaseRealtimeEvent.MessageInserted -> {
                        val row = SupabaseParsers.parseMessage(event.record)
                        val session = activeSession ?: return@collect
                        val myId = session.userId
                        if (row.senderId == myId) return@collect
                        val senderName = repository.users.value
                            .find { it.id == row.senderId }?.displayName ?: "Studio Creator"
                        val resolvedMedia = client.resolveChatMediaUrl(session.accessToken, row.mediaUrl)
                        val msgType = when (row.mediaType) {
                            "voice" -> MessageMediaType.VOICE
                            "video" -> MessageMediaType.VIDEO
                            "image" -> MessageMediaType.IMAGE
                            else -> if (row.isVoice) MessageMediaType.VOICE else MessageMediaType.TEXT
                        }
                        val msg = ChatMessage(
                            id = row.id,
                            senderId = row.senderId,
                            senderName = senderName,
                            text = row.body,
                            isVoiceMessage = row.isVoice || msgType == MessageMediaType.VOICE,
                            voiceDurationSec = row.voiceDurationSec,
                            mediaUri = resolvedMedia,
                            mediaType = msgType,
                            isFromMe = false,
                            timestamp = SupabaseParsers.formatClockTime(row.createdAtIso),
                            createdAtMillis = SupabaseParsers.parseIsoMillis(row.createdAtIso) ?: System.currentTimeMillis(),
                            storagePath = row.mediaUrl?.takeIf { it.startsWith("am-chat-media/") },
                        )
                        val isCurrentlyViewing = row.conversationId == activeViewingConversationId ||
                            pendingConvAliases[activeViewingConversationId] == row.conversationId
                        val existingConvo = repository.conversations.value.find { it.id == row.conversationId }
                        if (existingConvo != null) {
                            repository.appendIncomingMessage(
                                conversationId = row.conversationId,
                                message = msg,
                                markAsUnread = !isCurrentlyViewing,
                            )
                            _typingEvents.tryEmit(Triple(row.conversationId, senderName, false))
                            if (isCurrentlyViewing) {
                                scope.launch {
                                    client.markConversationRead(session.accessToken, row.conversationId, myId)
                                }
                            } else {
                                val updatedConvo = repository.conversations.value.find { it.id == row.conversationId }
                                val preview = when (msgType) {
                                    MessageMediaType.VOICE -> "Voice note (0:${row.voiceDurationSec.toString().padStart(2, '0')})"
                                    MessageMediaType.VIDEO -> if (row.body.isNotBlank() && row.body != "Shared a video") "Video: ${row.body}" else "Shared a video"
                                    MessageMediaType.IMAGE -> if (row.body.isNotBlank() && row.body != "Shared an image") "Photo: ${row.body}" else "Shared a photo"
                                    MessageMediaType.TEXT -> row.body
                                }
                                _incomingChatNotifications.tryEmit(
                                    IncomingChatNotificationEvent(
                                        conversationId = row.conversationId,
                                        senderName = senderName,
                                        preview = preview,
                                        unreadCount = updatedConvo?.unreadCount ?: 1,
                                        isMuted = existingConvo.isMuted,
                                    )
                                )
                            }
                        } else {
                            refreshAll()
                        }
                    }
                    is SupabaseRealtimeEvent.MessageDeleted -> {
                        repository.removeMessageById(event.messageId, event.conversationId)
                    }
                    is SupabaseRealtimeEvent.ParticipantReadUpdated -> {
                        val myId = activeSession?.userId
                        if (myId != null && event.userId != myId) {
                            val millis = SupabaseParsers.parseIsoMillis(event.lastReadAtIso) ?: 0L
                            repository.updatePeerReadReceipt(event.conversationId, event.userId, millis)
                        }
                    }
                    is SupabaseRealtimeEvent.TypingStatusReceived -> {
                        val myId = activeSession?.userId
                        if (myId != null && event.userId != myId) {
                            val typistName = repository.users.value
                                .find { it.id == event.userId }?.displayName ?: "Creator"
                            _typingEvents.tryEmit(Triple(event.conversationId, typistName, event.isTyping))
                        }
                    }
                    is SupabaseRealtimeEvent.PostInserted -> {
                        val row = SupabaseParsers.parsePost(event.record)
                        if (row.authorId != activeSession?.userId) {
                            val author = repository.users.value.find { it.id == row.authorId }
                            repository.upsertRealtimePost(mapPostRow(row, author, emptyList(), emptyList(), activeSession?.userId.orEmpty()))
                        }
                    }
                    is SupabaseRealtimeEvent.StoryInserted -> {
                        val row = SupabaseParsers.parseStory(event.record)
                        if (row.userId != activeSession?.userId) {
                            val author = repository.users.value.find { it.id == row.userId }
                            repository.upsertRealtimeStory(mapStoryRow(row, author, activeSession?.userId.orEmpty()))
                        }
                    }
                    is SupabaseRealtimeEvent.StoryViewInserted -> {
                        val row = SupabaseParsers.parseStoryView(event.record)
                        val myId = activeSession?.userId
                        if (row.viewerId != myId) {
                            val viewerUser = repository.users.value.find { it.id == row.viewerId }
                            repository.appendRealtimeStoryViewer(
                                storyId = row.storyId,
                                viewer = StoryViewer(
                                    userId = row.viewerId,
                                    displayName = viewerUser?.displayName ?: "Studio Creator",
                                    handle = viewerUser?.handle ?: "@creator",
                                    avatarUri = viewerUser?.avatarUri,
                                    viewedAtLabel = SupabaseParsers.formatRelativeTime(row.viewedAtIso),
                                ),
                            )
                        }
                    }
                    is SupabaseRealtimeEvent.StoryReactionInserted -> {
                        val row = SupabaseParsers.parseStoryReaction(event.record)
                        val myId = activeSession?.userId
                        if (row.userId != myId) {
                            val reactor = repository.users.value.find { it.id == row.userId }
                            repository.appendRealtimeStoryReaction(
                                storyId = row.storyId,
                                reaction = StoryReaction(
                                    id = row.id,
                                    userId = row.userId,
                                    displayName = reactor?.displayName ?: "Studio Creator",
                                    handle = reactor?.handle ?: "@creator",
                                    emoji = row.emoji,
                                    timestampLabel = SupabaseParsers.formatRelativeTime(row.createdAtIso),
                                ),
                            )
                        }
                    }
                    is SupabaseRealtimeEvent.CallSessionInserted -> {
                        val row = SupabaseParsers.parseCallSession(event.record)
                        val myId = activeSession?.userId ?: return@collect
                        if (row.calleeId == myId && row.status == "RINGING") {
                            val caller = repository.users.value.find { it.id == row.callerId }
                            _callEvents.tryEmit(
                                SupabaseCallRealtimeEvent.IncomingCallSession(
                                    session = row,
                                    callerName = caller?.displayName ?: "Studio Creator",
                                    callerHandle = caller?.handle ?: "@creator",
                                )
                            )
                        }
                    }
                    is SupabaseRealtimeEvent.CallSessionUpdated -> {
                        val row = SupabaseParsers.parseCallSession(event.record)
                        val myId = activeSession?.userId ?: return@collect
                        if (row.callerId == myId || row.calleeId == myId) {
                            _callEvents.tryEmit(SupabaseCallRealtimeEvent.CallSessionStateUpdated(row))
                        }
                    }
                    is SupabaseRealtimeEvent.CallSignalInserted -> {
                        val row = SupabaseParsers.parseCallSignal(event.record)
                        val myId = activeSession?.userId ?: return@collect
                        if (row.recipientId == myId) {
                            when (row.signalType) {
                                "ICE_CANDIDATE" -> {
                                    val candidateSdp = row.payload.optString("candidate")
                                    if (candidateSdp.isNotBlank()) {
                                        _callEvents.tryEmit(
                                            SupabaseCallRealtimeEvent.RemoteIceCandidateReceived(
                                                callId = row.callId,
                                                sdpMid = row.payload.optString("sdpMid", "0"),
                                                sdpMLineIndex = row.payload.optInt("sdpMLineIndex", 0),
                                                sdp = candidateSdp,
                                            )
                                        )
                                    }
                                    }
                                    "HANGUP" -> {
                                        _callEvents.tryEmit(SupabaseCallRealtimeEvent.RemoteHangupReceived(row.callId))
                                    }
                                }
                            }
                        }
                    is SupabaseRealtimeEvent.MusicTrackUpserted -> {
                        val row = SupabaseParsers.parseMusicTrack(event.record)
                        if (row.audioUrl.isNotBlank() && row.isRightsConfirmed) {
                            repository.upsertRealtimeMusicTrack(mapMusicTrackRow(row))
                        }
                    }
                    is SupabaseRealtimeEvent.MusicTrackDeleted -> {
                        repository.removeUploadedMusicTrack(event.id)
                    }
                    is SupabaseRealtimeEvent.LiveStreamUpserted -> {
                        val usersById = repository.users.value.associateBy { it.id }
                        platformStore.upsertLiveStream(SupabasePlatformParsers.parseLiveStream(event.record, usersById))
                    }
                    is SupabaseRealtimeEvent.LiveChatInserted -> {
                        val usersById = repository.users.value.associateBy { it.id }
                        platformStore.appendLiveChatMessage(SupabasePlatformParsers.parseLiveChat(event.record, usersById))
                    }
                    is SupabaseRealtimeEvent.GiftTransactionUpserted -> {
                        val usersById = repository.users.value.associateBy { it.id }
                        platformStore.addOrUpdateGiftTransaction(SupabasePlatformParsers.parseGiftTransaction(event.record, usersById))
                    }
                    is SupabaseRealtimeEvent.WithdrawalUpserted -> {
                        val usersById = repository.users.value.associateBy { it.id }
                        val methodsById = platformStore.payoutMethods.value.associateBy { it.id }
                        platformStore.addOrUpdateWithdrawal(
                            SupabasePlatformParsers.parseWithdrawalRequest(event.record, usersById, methodsById)
                        )
                    }
                }
            }
        }
    }

    suspend fun testConnection(): SupabaseConnectionTestResult {
        return client.testConnection(activeSession?.accessToken)
    }

    suspend fun setRememberSession(remember: Boolean) {
        _rememberSessionEnabled.value = remember
        sessionStore.setRememberSession(remember)
        val current = activeSession
        if (remember && current != null) {
            sessionStore.saveSession(current, remember = true)
        }
    }

    suspend fun restoreSavedSession(): Boolean {
        if (!SupabaseConfig.isConfigured) return false
        val remember = runCatching { sessionStore.isRememberSessionEnabled() }.getOrDefault(true)
        _rememberSessionEnabled.value = remember
        if (!remember) {
            sessionStore.clear(preserveRememberChoice = true)
            return false
        }
        val saved = sessionStore.readSession() ?: return false
        val session = if (saved.refreshToken.isNotBlank()) {
            client.refreshSession(saved.refreshToken).getOrElse { saved }
        } else {
            saved
        }
        val authUser = client.fetchCurrentAuthUser(session.accessToken).getOrNull()
        val enrichedSession = if (authUser != null) {
            session.copy(
                email = authUser.email.ifBlank { session.email },
                emailConfirmedAt = authUser.emailConfirmedAt ?: session.emailConfirmedAt,
            )
        } else {
            session
        }
        sessionStore.saveSession(enrichedSession, remember = true)
        activeSession = enrichedSession
        _authEmail.value = enrichedSession.email.takeIf { it.isNotBlank() }
        _isEmailVerified.value = enrichedSession.isEmailVerified
        client.touchLastSeen(enrichedSession.accessToken, enrichedSession.userId)
        val loaded = refreshAll()
        if (loaded.isSuccess) {
            realtimeClient.connect(enrichedSession.accessToken, enrichedSession.userId)
            return true
        } else {
            sessionStore.clear(preserveRememberChoice = true)
            activeSession = null
            _authEmail.value = null
            _isEmailVerified.value = false
            return false
        }
    }

    suspend fun signIn(
        email: String,
        password: String,
        rememberSession: Boolean = _rememberSessionEnabled.value,
    ): Result<SupabaseSession> {
        if (!SupabaseConfig.isConfigured) {
            return Result.failure(IllegalStateException("Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets first."))
        }
        _rememberSessionEnabled.value = rememberSession
        return client.signIn(email, password).mapCatching { authRes ->
            val session = authRes.session ?: error("Missing Supabase session")
            activateLiveSession(session, rememberSession)
            session
        }
    }

    suspend fun signUp(
        email: String,
        password: String,
        displayName: String,
        handle: String,
        bio: String,
        avatarUri: String?,
        rememberSession: Boolean = _rememberSessionEnabled.value,
    ): Result<SupabaseAuthResult> {
        if (!SupabaseConfig.isConfigured) {
            return Result.failure(IllegalStateException("Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets first."))
        }
        _rememberSessionEnabled.value = rememberSession
        return client.signUp(email, password, displayName, handle, bio).mapCatching { authRes ->
            val session = authRes.session
            if (session == null) {
                pendingSignUpAvatarUri = avatarUri
                return@mapCatching authRes
            }
            pendingSignUpAvatarUri = null
            sessionStore.saveSession(session, remember = rememberSession)
            activeSession = session
            _authEmail.value = session.email.takeIf { it.isNotBlank() }
            _isEmailVerified.value = session.isEmailVerified

            if (!avatarUri.isNullOrBlank()) {
                uploadAndApplyAvatar(
                    session = session,
                    displayName = displayName,
                    handle = handle,
                    bio = bio,
                    avatarUri = avatarUri,
                )
            }

            client.touchLastSeen(session.accessToken, session.userId)
            refreshAll().getOrThrow()
            realtimeClient.connect(session.accessToken, session.userId)
            authRes.copy(message = "Welcome to AM Studio")
        }
    }

    suspend fun resendVerificationEmail(email: String): Result<String> {
        if (!SupabaseConfig.isConfigured) {
            return Result.failure(IllegalStateException("Supabase is not configured."))
        }
        return client.resendVerificationEmail(email)
    }

    suspend fun verifyEmailOtp(
        email: String,
        code: String,
        type: String,
        rememberSession: Boolean = _rememberSessionEnabled.value,
    ): Result<SupabaseAuthResult> {
        if (!SupabaseConfig.isConfigured) {
            return Result.failure(IllegalStateException("Supabase is not configured."))
        }
        _rememberSessionEnabled.value = rememberSession
        return client.verifyEmailOtp(email, code, type).mapCatching { authRes ->
            val session = authRes.session
            if (type == "recovery" && session != null) {
                pendingRecoverySession = session
                return@mapCatching authRes
            }
            if (session != null) {
                activateLiveSession(session, rememberSession)
            }
            authRes
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<String> {
        if (!SupabaseConfig.isConfigured) {
            return Result.failure(IllegalStateException("Supabase is not configured."))
        }
        return client.sendPasswordResetEmail(email)
    }

    suspend fun completePasswordReset(
        newPassword: String,
        rememberSession: Boolean = _rememberSessionEnabled.value,
    ): Result<Unit> {
        val targetSession = pendingRecoverySession ?: activeSession
            ?: return Result.failure(IllegalStateException("Verify your recovery code or open the reset link from your email first."))
        return client.updatePassword(targetSession.accessToken, newPassword).mapCatching { authUser ->
            val updated = targetSession.copy(
                email = authUser.email.ifBlank { targetSession.email },
                emailConfirmedAt = authUser.emailConfirmedAt ?: targetSession.emailConfirmedAt,
            )
            pendingRecoverySession = null
            activateLiveSession(updated, rememberSession)
        }
    }

    suspend fun updateSignedInPassword(newPassword: String): Result<Unit> {
        val session = activeSession
            ?: return Result.failure(IllegalStateException("Sign in to update your password."))
        return client.updatePassword(session.accessToken, newPassword).map { Unit }
    }

    suspend fun refreshEmailVerificationStatus(): Result<Boolean> {
        val session = activeSession
            ?: return Result.failure(IllegalStateException("Not signed in."))
        return client.fetchCurrentAuthUser(session.accessToken).map { info ->
            val confirmed = info.isEmailVerified
            val updated = session.copy(
                email = info.email.ifBlank { session.email },
                emailConfirmedAt = info.emailConfirmedAt ?: session.emailConfirmedAt,
            )
            activeSession = updated
            _authEmail.value = updated.email.takeIf { it.isNotBlank() }
            _isEmailVerified.value = confirmed
            sessionStore.saveSession(updated, remember = _rememberSessionEnabled.value)
            confirmed
        }
    }

    suspend fun processAuthDeepLink(
        uriString: String,
        rememberSession: Boolean = _rememberSessionEnabled.value,
    ): Result<String> {
        if (!SupabaseConfig.isConfigured) {
            return Result.failure(IllegalStateException("Supabase is not configured."))
        }
        return runCatching {
            when (val parsed = AuthDeepLinkParser.parse(uriString)) {
                is ParsedAuthDeepLink.Error -> error(AuthValidator.mapFriendlyAuthError(parsed.message))
                is ParsedAuthDeepLink.SessionTokens -> {
                    val user = client.fetchCurrentAuthUser(parsed.accessToken).getOrThrow()
                    val session = SupabaseSession(
                        accessToken = parsed.accessToken,
                        refreshToken = parsed.refreshToken,
                        userId = user.userId,
                        email = user.email,
                        emailConfirmedAt = user.emailConfirmedAt,
                        expiresAtEpochSec = parsed.expiresAtEpochSec,
                    )
                    if (parsed.type == "recovery") {
                        pendingRecoverySession = session
                        "recovery:${session.email}"
                    } else {
                        activateLiveSession(session, rememberSession)
                        "signed_in:${session.email}"
                    }
                }
                is ParsedAuthDeepLink.OtpTokenHash -> {
                    val authRes = client.verifyTokenHash(parsed.tokenHash, parsed.type).getOrThrow()
                    val session = authRes.session
                    if (parsed.type == "recovery" && session != null) {
                        pendingRecoverySession = session
                        "recovery:${session.email}"
                    } else if (session != null) {
                        activateLiveSession(session, rememberSession)
                        "signed_in:${session.email}"
                    } else {
                        "verified"
                    }
                }
                ParsedAuthDeepLink.None -> "ignored"
            }
        }
    }

    fun clearPendingRecovery() {
        pendingRecoverySession = null
    }

    private suspend fun activateLiveSession(session: SupabaseSession, rememberSession: Boolean) {
        val enriched = client.fetchCurrentAuthUser(session.accessToken).getOrNull()?.let { info ->
            session.copy(
                email = info.email.ifBlank { session.email },
                emailConfirmedAt = info.emailConfirmedAt ?: session.emailConfirmedAt,
            )
        } ?: session
        sessionStore.saveSession(enriched, remember = rememberSession)
        activeSession = enriched
        _authEmail.value = enriched.email.takeIf { it.isNotBlank() }
        _isEmailVerified.value = enriched.isEmailVerified

        val deferredAvatar = pendingSignUpAvatarUri
        pendingSignUpAvatarUri = null
        if (!deferredAvatar.isNullOrBlank()) {
            val current = repository.currentUser.value
            uploadAndApplyAvatar(
                session = enriched,
                displayName = current.displayName,
                handle = current.handle,
                bio = current.bio,
                avatarUri = deferredAvatar,
            )
        }

        client.touchLastSeen(enriched.accessToken, enriched.userId)
        refreshAll().getOrThrow()
        realtimeClient.connect(enriched.accessToken, enriched.userId)
    }

    private suspend fun uploadAndApplyAvatar(
        session: SupabaseSession,
        displayName: String,
        handle: String,
        bio: String,
        avatarUri: String,
    ) {
        val uploadedUrl = client.uploadMediaFromUri(
            context = appContext,
            accessToken = session.accessToken,
            userId = session.userId,
            bucket = "am-avatars",
            uriString = avatarUri,
            isVideoHint = false,
        ).getOrNull()
        if (uploadedUrl != null) {
            client.upsertProfile(
                accessToken = session.accessToken,
                userId = session.userId,
                displayName = displayName,
                handle = handle,
                bio = bio,
                isPrivate = false,
                avatarUrl = uploadedUrl,
            )
        }
    }

    fun signOut() {
        val token = activeSession?.accessToken
        activeSession = null
        pendingRecoverySession = null
        pendingSignUpAvatarUri = null
        _authEmail.value = null
        _isEmailVerified.value = false
        activeViewingConversationId = null
        latestPresenceIds = emptySet()
        pendingConvAliases.clear()
        pendingConvJobs.clear()
        pendingPlaylistAliases.clear()
        pendingPlaylistJobs.clear()
        realtimeClient.disconnect()
        platformStore.clearOnSignOut()
        scope.launch {
            if (!token.isNullOrBlank()) client.signOut(token)
            sessionStore.clear(preserveRememberChoice = true)
        }
    }

    suspend fun refreshAll(): Result<Unit> = runCatching {
        val session = activeSession ?: error("No active Supabase session")
        val myId = session.userId

        coroutineScope {
            val profilesDef = async { client.fetchProfiles(session.accessToken).getOrThrow() }
            val followsDef = async { client.fetchFollows(session.accessToken).getOrDefault(emptyList()) }
            val blockedDef = async { client.fetchBlockedIds(session.accessToken, myId).getOrDefault(emptySet()) }
            val postsDef = async { client.fetchPosts(session.accessToken).getOrDefault(emptyList()) }
            val likesDef = async { client.fetchPostLikes(session.accessToken).getOrDefault(emptyList()) }
            val commentsDef = async { client.fetchPostComments(session.accessToken).getOrDefault(emptyList()) }
            val storiesDef = async { client.fetchActiveStories(session.accessToken).getOrDefault(emptyList()) }
            val storyViewsDef = async { client.fetchStoryViews(session.accessToken).getOrDefault(emptyList()) }
            val storyReactionsDef = async { client.fetchStoryReactions(session.accessToken).getOrDefault(emptyList()) }
            val convosDef = async { client.fetchConversationsAndMessages(session.accessToken, myId).getOrDefault(emptyList()) }
            val callsDef = async { client.fetchCallSessions(session.accessToken).getOrDefault(emptyList()) }
            val musicTracksDef = async { client.fetchMusicTracks(session.accessToken).getOrDefault(emptyList()) }
            val musicFavsDef = async { client.fetchMusicFavorites(session.accessToken, myId).getOrDefault(emptySet()) }
            val musicRecentDef = async { client.fetchRecentlyPlayed(session.accessToken, myId).getOrDefault(emptyList()) }
            val musicPlaylistsDef = async { client.fetchMusicPlaylists(session.accessToken).getOrDefault(emptyList()) }
            val settingsDef = async { client.fetchUserSettings(session.accessToken, myId).getOrNull() }

            val profileRows = profilesDef.await()
            val follows = followsDef.await()
            val blockedIds = blockedDef.await()
            val postRows = postsDef.await()
            val likes = likesDef.await()
            val commentRows = commentsDef.await()
            val storyRows = storiesDef.await()
            val storyViewRows = storyViewsDef.await()
            val storyReactionRows = storyReactionsDef.await()
            val convoBundles = convosDef.await()
            val callSessionRows = callsDef.await()
            val musicTrackRows = musicTracksDef.await()
            val favoriteTrackIds = musicFavsDef.await()
            val recentlyPlayedTrackIds = musicRecentDef.await()
            val musicPlaylistRows = musicPlaylistsDef.await()
            settingsDef.await()?.let { s ->
                _syncedSettings.value = UserSettings(
                    darkTheme = s.darkTheme,
                    defaultPlaybackSpeed = s.defaultPlaybackSpeed,
                    autoplayNext = s.autoplayNext,
                    highQualityAudio = s.highQualityAudio,
                    saveListeningHistory = s.saveListeningHistory,
                    showOnlineStatus = s.showOnlineStatus,
                    notifyLikesComments = s.notifyLikesComments,
                    notifyFollowers = s.notifyFollowers,
                    notifyMessagesCalls = s.notifyMessagesCalls,
                )
            }

            val myFollowingIds = follows.filter { it.first == myId }.map { it.second }.toSet()
            val followersCountMap = follows.groupingBy { it.second }.eachCount()
            val followingCountMap = follows.groupingBy { it.first }.eachCount()
            val postsCountMap = postRows.groupingBy { it.authorId }.eachCount()

            val mappedUsers = profileRows.map { row ->
                val presenceOnline = row.id == myId || row.id in latestPresenceIds
                val recentlyActive = SupabaseParsers.isRecentlyActive(row.lastSeenAtIso)
                val isOnline = presenceOnline || recentlyActive
                CreatorUser(
                    id = row.id,
                    handle = row.handle,
                    displayName = row.displayName,
                    bio = row.bio,
                    avatarUri = row.avatarUrl,
                    followersCount = followersCountMap[row.id] ?: 0,
                    followingCount = followingCountMap[row.id] ?: 0,
                    postsCount = postsCountMap[row.id] ?: 0,
                    isVerified = row.isVerified,
                    isFollowing = row.id in myFollowingIds,
                    isBlocked = row.id in blockedIds,
                    isSuspended = row.isSuspended,
                    isPrivateAccount = row.isPrivate,
                    isOnline = isOnline,
                    lastSeenLabel = SupabaseParsers.formatLastSeenLabel(row.lastSeenAtIso, presenceOnline),
                    role = runCatching { UserRole.valueOf(row.role) }.getOrDefault(UserRole.CREATOR),
                )
            }

            val existingMe = mappedUsers.find { it.id == myId }
            val meUser = if (existingMe != null) {
                existingMe
            } else {
                val fallbackName = session.email.substringBefore("@").ifBlank { "Studio Creator" }
                val fallbackHandle = "@${fallbackName.lowercase().replace(Regex("[^a-z0-9._]"), ".")}"
                val ensured = client.upsertProfile(
                    accessToken = session.accessToken,
                    userId = myId,
                    displayName = fallbackName,
                    handle = fallbackHandle,
                    bio = "AM Studio Creator",
                    isPrivate = false,
                    avatarUrl = null,
                ).getOrNull()
                CreatorUser(
                    id = myId,
                    handle = ensured?.handle ?: fallbackHandle,
                    displayName = ensured?.displayName ?: fallbackName,
                    bio = ensured?.bio ?: "AM Studio Creator",
                    avatarUri = ensured?.avatarUrl,
                    followersCount = 0,
                    followingCount = 0,
                    postsCount = postsCountMap[myId] ?: 0,
                    isVerified = ensured?.isVerified ?: false,
                )
            }

            val usersById = mappedUsers.associateBy { it.id } + (myId to meUser)
            val commentsByPost = commentRows.groupBy { it.postId }.mapValues { (_, list) ->
                list.map { c ->
                    val author = usersById[c.userId]
                    CommentItem(
                        id = c.id,
                        authorName = author?.displayName ?: "Creator",
                        authorHandle = author?.handle ?: "@creator",
                        text = c.body,
                        timestamp = SupabaseParsers.formatRelativeTime(c.createdAtIso),
                        likesCount = 0,
                        parentCommentId = c.parentCommentId,
                    )
                }
            }

            val likesByPost = likes.groupBy { it.first }.mapValues { (_, pairs) -> pairs.map { it.second } }

            val mappedPosts = postRows.map { row ->
                mapPostRow(
                    row = row,
                    author = usersById[row.authorId],
                    postLikerIds = likesByPost[row.id].orEmpty(),
                    comments = commentsByPost[row.id].orEmpty(),
                    myId = myId,
                )
            }

            val viewsByStory = storyViewRows.groupBy { it.storyId }.mapValues { (_, list) ->
                list.map { v ->
                    val viewerUser = usersById[v.viewerId]
                    StoryViewer(
                        userId = v.viewerId,
                        displayName = viewerUser?.displayName ?: "Studio Creator",
                        handle = viewerUser?.handle ?: "@creator",
                        avatarUri = viewerUser?.avatarUri,
                        viewedAtLabel = SupabaseParsers.formatRelativeTime(v.viewedAtIso),
                    )
                }
            }

            val reactionsByStory = storyReactionRows.groupBy { it.storyId }.mapValues { (_, list) ->
                list.map { r ->
                    val reactor = usersById[r.userId]
                    StoryReaction(
                        id = r.id,
                        userId = r.userId,
                        displayName = reactor?.displayName ?: "Studio Creator",
                        handle = reactor?.handle ?: "@creator",
                        emoji = r.emoji,
                        timestampLabel = SupabaseParsers.formatRelativeTime(r.createdAtIso),
                    )
                }
            }

            val mappedStories = storyRows.map { row ->
                mapStoryRow(
                    row = row,
                    author = usersById[row.userId],
                    myId = myId,
                    viewers = viewsByStory[row.id].orEmpty().filter { it.userId != row.userId },
                    reactions = reactionsByStory[row.id].orEmpty(),
                )
            }

            val mappedConvos = convoBundles.map { bundle ->
                val peerId = if (bundle.isGroup) null else bundle.participantIds.firstOrNull { it != myId }
                val peerUser = peerId?.let { usersById[it] }
                val peerLastReadMs = SupabaseParsers.computePeerLastReadAtMillis(bundle.participantLastReadAtIso, myId)
                val msgs = bundle.messages.map { m ->
                    val sender = usersById[m.senderId]
                    val msgType = when (m.mediaType) {
                        "voice" -> MessageMediaType.VOICE
                        "video" -> MessageMediaType.VIDEO
                        "image" -> MessageMediaType.IMAGE
                        else -> if (m.isVoice) MessageMediaType.VOICE else MessageMediaType.TEXT
                    }
                    ChatMessage(
                        id = m.id,
                        senderId = m.senderId,
                        senderName = sender?.displayName ?: "Creator",
                        text = m.body,
                        isVoiceMessage = m.isVoice || msgType == MessageMediaType.VOICE,
                        voiceDurationSec = m.voiceDurationSec,
                        mediaUri = m.mediaUrl,
                        mediaType = msgType,
                        isFromMe = m.senderId == myId,
                        timestamp = SupabaseParsers.formatClockTime(m.createdAtIso),
                        createdAtMillis = SupabaseParsers.parseIsoMillis(m.createdAtIso) ?: System.currentTimeMillis(),
                        storagePath = m.storagePath,
                    )
                }
                val last = msgs.lastOrNull()
                val onlineCount = bundle.participantIds.count { it != myId && (usersById[it]?.isOnline == true) }
                val isPeerOnline = if (bundle.isGroup) onlineCount > 0 else (peerUser?.isOnline == true)
                val subtitle = if (bundle.isGroup) {
                    "Group • ${bundle.participantIds.size.coerceAtLeast(2)} creators • ${if (onlineCount > 0) "$onlineCount online" else "RLS Protected"}"
                } else {
                    "${peerUser?.handle ?: "@creator"} • ${peerUser?.lastSeenLabel ?: "Offline"}"
                }
                val preview = last?.let {
                    when {
                        it.isVoiceMessage -> "Voice note (0:${it.voiceDurationSec.toString().padStart(2, '0')})"
                        it.mediaType == MessageMediaType.VIDEO -> if (it.text.isNotBlank() && it.text != "Shared a video") "Video: ${it.text}" else "Shared a video"
                        it.mediaType == MessageMediaType.IMAGE -> if (it.text.isNotBlank() && it.text != "Shared an image") "Photo: ${it.text}" else "Shared a photo"
                        else -> it.text
                    }
                } ?: "Private RLS-secured chat ready"
                val unread = if (bundle.id == activeViewingConversationId) 0 else bundle.unreadCount
                ChatConversation(
                    id = bundle.id,
                    peerUserId = peerId,
                    title = peerUser?.displayName ?: bundle.title,
                    handleOrSubtitle = subtitle,
                    isGroup = bundle.isGroup,
                    participantCount = bundle.participantIds.size.coerceAtLeast(2),
                    participantIds = bundle.participantIds,
                    avatarUri = peerUser?.avatarUri,
                    lastMessage = preview,
                    lastTimestamp = last?.timestamp ?: "Now",
                    unreadCount = unread,
                    isPeerOnline = isPeerOnline,
                    isEncrypted = true,
                    peerLastReadAtMillis = peerLastReadMs,
                    messages = msgs,
                )
            }

            val mappedCalls = callSessionRows
                .filter { it.callerId == myId || it.calleeId == myId }
                .map { row ->
                    val isOutgoing = row.callerId == myId
                    val peerId = if (isOutgoing) row.calleeId else row.callerId
                    val peer = usersById[peerId]
                    val mins = row.durationSec / 60
                    val secs = row.durationSec % 60
                    val formattedDuration = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
                    val isMissed = row.status in setOf("MISSED", "REJECTED")
                    val durationLabel = when (row.status) {
                        "MISSED" -> "Missed"
                        "REJECTED" -> "Declined"
                        "RINGING" -> "Ringing"
                        "ACCEPTED" -> if (row.durationSec > 0) formattedDuration else "Active"
                        else -> if (row.durationSec > 0) formattedDuration else "Ended"
                    }
                    val statusLabel = when (row.status) {
                        "MISSED" -> "Missed"
                        "REJECTED" -> "Declined"
                        "RINGING" -> "Ringing"
                        "ACCEPTED" -> "Connected"
                        else -> "Completed"
                    }
                    CallRecord(
                        id = row.id,
                        peerName = peer?.displayName ?: "Studio Creator",
                        peerHandle = peer?.handle ?: "@creator",
                        isVideo = row.isVideo,
                        isOutgoing = isOutgoing,
                        isMissed = isMissed,
                        durationLabel = durationLabel,
                        timestamp = SupabaseParsers.formatRelativeTime(row.createdAtIso),
                        peerUserId = peerId,
                        statusLabel = statusLabel,
                    )
                }

            val mappedMusicTracks = musicTrackRows
                .filter { it.audioUrl.isNotBlank() && it.isRightsConfirmed }
                .map { mapMusicTrackRow(it, isFavorite = it.id in favoriteTrackIds) }

            val mappedPlaylists = musicPlaylistRows.map { row ->
                MusicPlaylist(
                    id = row.id,
                    ownerId = row.ownerId,
                    title = row.title,
                    description = row.description,
                    trackIds = row.trackIds,
                    artworkUrl = row.artworkUrl,
                    isPublic = row.isPublic,
                    createdAtLabel = SupabaseParsers.formatRelativeTime(row.createdAtIso),
                )
            }

            repository.applySupabaseSnapshot(
                me = meUser.copy(isOnline = true, lastSeenLabel = "Online"),
                users = usersById.values.toList(),
                posts = mappedPosts,
                stories = mappedStories,
                conversations = mappedConvos,
                callHistory = mappedCalls,
                uploadedTracks = mappedMusicTracks,
                playlists = mappedPlaylists,
                favoriteTrackIds = favoriteTrackIds,
                recentlyPlayedTrackIds = recentlyPlayedTrackIds,
            )

            // Sync Live Streams, Monetization Settings, Gifts, Payouts, Audit Logs & Appeals
            val streamsDef = async { platformApi.fetchLiveStreams(session.accessToken, usersById).getOrDefault(emptyList()) }
            val platSettingsDef = async { platformApi.fetchPlatformSettings(session.accessToken).getOrDefault(MonetizationSettings()) }
            val appsDef = async { platformApi.fetchMonetizationApplications(session.accessToken, usersById).getOrDefault(emptyList()) }
            val giftsDef = async { platformApi.fetchGiftTransactions(session.accessToken, usersById).getOrDefault(emptyList()) }
            val methodsDef = async { platformApi.fetchPayoutMethods(session.accessToken).getOrDefault(emptyList()) }
            val logsDef = async { platformApi.fetchAuditLogs(session.accessToken, usersById).getOrDefault(emptyList()) }
            val appealsDef = async { platformApi.fetchAppeals(session.accessToken, usersById).getOrDefault(emptyList()) }

            val remoteMethods = methodsDef.await()
            val methodsById = remoteMethods.associateBy { it.id }
            val withdrawals = platformApi.fetchWithdrawals(session.accessToken, usersById, methodsById).getOrDefault(emptyList())

            platformStore.applyRemoteSnapshot(
                streams = streamsDef.await(),
                settings = platSettingsDef.await(),
                applications = appsDef.await(),
                gifts = giftsDef.await(),
                methods = remoteMethods,
                withdrawals = withdrawals,
                logs = logsDef.await(),
                appeals = appealsDef.await(),
            )

            val now = System.currentTimeMillis()
            val activeIncoming = callSessionRows.firstOrNull { row ->
                row.calleeId == myId &&
                    row.status == "RINGING" &&
                    !row.offerSdp.isNullOrBlank() &&
                    (now - (SupabaseParsers.parseIsoMillis(row.createdAtIso) ?: 0L)) in 0L..45_000L
            }
            if (activeIncoming != null) {
                val caller = usersById[activeIncoming.callerId]
                _callEvents.tryEmit(
                    SupabaseCallRealtimeEvent.IncomingCallSession(
                        session = activeIncoming,
                        callerName = caller?.displayName ?: "Studio Creator",
                        callerHandle = caller?.handle ?: "@creator",
                    )
                )
            }
        }
    }

    fun syncProfileUpdate(
        displayName: String,
        bio: String,
        isPrivate: Boolean,
        avatarUri: String?,
        handle: String? = null,
    ) {
        val session = activeSession ?: return
        val current = repository.currentUser.value
        val targetHandle = if (!handle.isNullOrBlank()) {
            AuthValidator.normalizeHandle(handle, displayName)
        } else {
            current.handle
        }
        scope.launch {
            val uploadedAvatarUrl = if (!avatarUri.isNullOrBlank() && !avatarUri.startsWith("https://")) {
                client.uploadMediaFromUri(
                    context = appContext,
                    accessToken = session.accessToken,
                    userId = session.userId,
                    bucket = "am-avatars",
                    uriString = avatarUri,
                    isVideoHint = false,
                ).onFailure { onToast("Avatar upload failed: ${it.message}") }.getOrNull()
            } else {
                avatarUri ?: current.avatarUri
            }

            client.upsertProfile(
                accessToken = session.accessToken,
                userId = session.userId,
                displayName = displayName,
                handle = targetHandle,
                bio = bio,
                isPrivate = isPrivate,
                avatarUrl = uploadedAvatarUrl,
            ).onSuccess { row ->
                repository.updateProfile(
                    displayName = row.displayName,
                    bio = row.bio,
                    isPrivate = row.isPrivate,
                    avatarUri = row.avatarUrl,
                    handle = row.handle,
                )
            }.onFailure {
                onToast("Profile sync error: ${it.message}")
            }
        }
    }

    fun syncPublishPost(
        tempPostId: String,
        caption: String,
        tags: List<String>,
        mediaUri: String?,
        isVideo: Boolean,
        musicTrackId: String,
        musicTitle: String,
        templateName: String?,
        filterStyle: String,
    ) {
        val session = activeSession ?: return
        scope.launch {
            val remoteMediaUrl = if (!mediaUri.isNullOrBlank()) {
                client.uploadMediaFromUri(
                    context = appContext,
                    accessToken = session.accessToken,
                    userId = session.userId,
                    bucket = "am-media",
                    uriString = mediaUri,
                    isVideoHint = isVideo,
                ).onFailure { onToast("Media upload failed: ${it.message}") }.getOrNull()
            } else {
                null
            }

            client.createPost(
                accessToken = session.accessToken,
                authorId = session.userId,
                caption = caption,
                tags = tags,
                mediaUrl = remoteMediaUrl,
                isVideo = isVideo,
                musicTrackId = musicTrackId,
                musicTitle = musicTitle,
                templateName = templateName,
                filterStyle = filterStyle,
            ).onSuccess { row ->
                repository.replacePostIdAndMedia(tempPostId, row.id, row.mediaUrl)
            }.onFailure {
                onToast("Post sync failed: ${it.message}")
            }
        }
    }

    fun syncPublishStory(tempStoryId: String, caption: String, mediaUri: String?, isVideo: Boolean) {
        val session = activeSession ?: return
        scope.launch {
            val remoteMediaUrl = if (!mediaUri.isNullOrBlank()) {
                client.uploadMediaFromUri(
                    context = appContext,
                    accessToken = session.accessToken,
                    userId = session.userId,
                    bucket = "am-stories",
                    uriString = mediaUri,
                    isVideoHint = isVideo,
                ).onFailure { onToast("Story media upload failed: ${it.message}") }.getOrNull()
            } else {
                null
            }

            client.createStory(
                accessToken = session.accessToken,
                userId = session.userId,
                caption = caption,
                mediaUrl = remoteMediaUrl,
                isVideo = isVideo,
            ).onSuccess { row ->
                repository.replaceStoryIdAndMedia(tempStoryId, row.id, row.mediaUrl)
            }.onFailure {
                onToast("Story sync failed: ${it.message}")
            }
        }
    }

    fun syncToggleLike(postId: String, nowLiked: Boolean) {
        val session = activeSession ?: return
        scope.launch {
            client.setPostLike(session.accessToken, postId, session.userId, nowLiked)
                .onFailure { onToast("Like sync error: ${it.message}") }
        }
    }

    fun syncAddComment(postId: String, text: String, parentCommentId: String? = null) {
        val session = activeSession ?: return
        scope.launch {
            if (parentCommentId.isNullOrBlank()) {
                client.addComment(session.accessToken, postId, session.userId, text)
                    .onFailure { onToast("Comment sync error: ${it.message}") }
            } else {
                platformApi.addCommentReply(session.accessToken, postId, session.userId, text, parentCommentId)
                    .onFailure { onToast("Reply sync error: ${it.message}") }
            }
        }
    }

    fun syncSharePost(postId: String) {
        val session = activeSession ?: return
        if (postId.startsWith("post_")) return
        scope.launch {
            client.incrementPostShare(session.accessToken, postId)
                .onFailure { onToast("Share sync error: ${it.message}") }
        }
    }

    fun syncMarkStoryViewed(storyId: String) {
        val session = activeSession ?: return
        if (storyId.startsWith("story_")) return
        val story = repository.stories.value.find { it.id == storyId }
        if (story?.isOwnStory == true) return
        scope.launch {
            client.recordStoryView(session.accessToken, storyId, session.userId)
        }
    }

    fun syncReactToStory(storyId: String, emoji: String, add: Boolean) {
        val session = activeSession ?: return
        if (storyId.startsWith("story_")) return
        scope.launch {
            client.setStoryReaction(session.accessToken, storyId, session.userId, emoji, add)
                .onFailure { onToast("Story reaction sync error: ${it.message}") }
        }
    }

    fun syncToggleFollow(targetUserId: String, nowFollowing: Boolean) {
        val session = activeSession ?: return
        scope.launch {
            client.setFollow(session.accessToken, session.userId, targetUserId, nowFollowing)
                .onFailure { onToast("Follow sync error: ${it.message}") }
        }
    }

    fun syncBlock(targetUserId: String, block: Boolean) {
        val session = activeSession ?: return
        scope.launch {
            client.setBlock(session.accessToken, session.userId, targetUserId, block)
                .onFailure { onToast("Block sync error: ${it.message}") }
        }
    }

    fun syncReport(targetType: String, targetId: String, targetLabel: String, reason: String) {
        val session = activeSession ?: return
        scope.launch {
            client.submitReport(session.accessToken, session.userId, targetType, targetId, targetLabel, reason)
                .onFailure { onToast("Report sync error: ${it.message}") }
        }
    }

    fun syncCreateConversation(
        tempId: String,
        title: String,
        peerUserId: String?,
        isGroup: Boolean,
        memberIds: List<String> = emptyList(),
    ) {
        val session = activeSession ?: return
        val deferred = scope.async {
            val result = if (!isGroup && peerUserId != null) {
                client.createDirectConversation(session.accessToken, peerUserId, title)
            } else {
                val resolvedMembers = memberIds.ifEmpty {
                    repository.users.value
                        .filter { it.id != session.userId && !it.isBlocked && !it.isSuspended }
                        .take(4)
                        .map { it.id }
                }
                client.createGroupConversation(session.accessToken, session.userId, title, resolvedMembers)
            }
            result.onSuccess { realId ->
                pendingConvAliases[tempId] = realId
                if (activeViewingConversationId == tempId) {
                    activeViewingConversationId = realId
                }
                repository.replaceConversationId(tempId, realId)
            }.onFailure {
                onToast("Chat creation error: ${it.message}")
            }.getOrNull()
        }
        pendingConvJobs[tempId] = deferred
    }

    private suspend fun ensureRealConversationId(conversationId: String): String {
        pendingConvAliases[conversationId]?.let { return it }
        pendingConvJobs[conversationId]?.let { job ->
            val resolved = job.await()
            if (!resolved.isNullOrBlank()) return resolved
        }
        return pendingConvAliases[conversationId] ?: conversationId
    }

    fun syncSendMessage(
        conversationId: String,
        tempMsgId: String?,
        text: String,
        isVoice: Boolean,
        voiceDurationSec: Int,
        localMediaUri: String? = null,
        isVideo: Boolean = false,
    ) {
        val session = activeSession ?: return
        scope.launch {
            val resolvedId = ensureRealConversationId(conversationId)
            val uploadResult = if (!localMediaUri.isNullOrBlank()) {
                client.uploadChatMedia(
                    context = appContext,
                    accessToken = session.accessToken,
                    conversationId = resolvedId,
                    userId = session.userId,
                    uriString = localMediaUri,
                    isVoice = isVoice,
                    isVideoHint = isVideo,
                ).onFailure {
                    onToast("Chat media upload failed: ${it.message}")
                }.getOrNull()
            } else {
                null
            }

            val mediaType = when {
                isVoice -> "voice"
                !localMediaUri.isNullOrBlank() && isVideo -> "video"
                !localMediaUri.isNullOrBlank() -> "image"
                else -> "text"
            }
            val bodyToSave = when (mediaType) {
                "voice" -> "Voice note (${voiceDurationSec}s)"
                "video" -> text.trim().ifEmpty { "Shared a video" }
                "image" -> text.trim().ifEmpty { "Shared an image" }
                else -> text.trim()
            }

            client.sendMessage(
                accessToken = session.accessToken,
                conversationId = resolvedId,
                senderId = session.userId,
                body = bodyToSave,
                isVoice = isVoice,
                voiceDurationSec = voiceDurationSec,
                mediaUrl = uploadResult?.storageRef,
                mediaType = mediaType,
            ).onSuccess { row ->
                if (tempMsgId != null) {
                    pendingMessageAliases[tempMsgId] = row.id
                    repository.replaceMessageIdAndMedia(
                        conversationId = resolvedId,
                        tempMsgId = tempMsgId,
                        realId = row.id,
                        realMediaUrl = uploadResult?.signedUrl,
                        formattedTimestamp = SupabaseParsers.formatClockTime(row.createdAtIso),
                        storagePath = uploadResult?.storageRef,
                        createdAtMillis = SupabaseParsers.parseIsoMillis(row.createdAtIso),
                    )
                }
                client.markConversationRead(session.accessToken, resolvedId, session.userId)
            }.onFailure {
                onToast("Message send failed: ${it.message}")
            }
        }
    }

    fun syncDeleteMessage(
        conversationId: String,
        messageId: String,
        storagePath: String?,
    ) {
        val session = activeSession ?: return
        scope.launch {
            val resolvedId = pendingMessageAliases[messageId] ?: messageId
            if (resolvedId.startsWith("msg_")) return@launch
            client.deleteMessage(session.accessToken, resolvedId)
                .onFailure { onToast("Delete sync error: ${it.message}") }
            if (!storagePath.isNullOrBlank() && storagePath.startsWith("am-chat-media/")) {
                client.deleteChatMediaObject(session.accessToken, storagePath)
            }
        }
    }

    fun sendTypingIndicator(conversationId: String, isTyping: Boolean) {
        val session = activeSession ?: return
        val resolvedId = pendingConvAliases[conversationId] ?: conversationId
        if (resolvedId.startsWith("chat_")) return
        realtimeClient.sendTypingIndicator(resolvedId, session.userId, isTyping)
    }

    fun syncMarkConversationRead(conversationId: String) {
        val session = activeSession ?: return
        scope.launch {
            val resolvedId = ensureRealConversationId(conversationId)
            if (resolvedId.startsWith("chat_")) return@launch
            client.markConversationRead(session.accessToken, resolvedId, session.userId)
        }
    }

    suspend fun createSupabaseCallSession(
        calleeId: String,
        isVideo: Boolean,
        offerSdp: String,
    ): Result<SupabaseCallSessionRow> {
        val session = activeSession ?: return Result.failure(IllegalStateException("Not signed in to Supabase"))
        return client.createCallSession(
            accessToken = session.accessToken,
            callerId = session.userId,
            calleeId = calleeId,
            isVideo = isVideo,
            offerSdp = offerSdp,
        )
    }

    suspend fun acceptSupabaseCallSession(
        callId: String,
        answerSdp: String,
    ): Result<SupabaseCallSessionRow> {
        val session = activeSession ?: return Result.failure(IllegalStateException("Not signed in to Supabase"))
        return client.updateCallSession(
            accessToken = session.accessToken,
            callId = callId,
            status = "ACCEPTED",
            answerSdp = answerSdp,
            markStarted = true,
        )
    }

    fun updateSupabaseCallStatus(
        callId: String,
        status: String,
        answerSdp: String? = null,
        durationSec: Int? = null,
        markStarted: Boolean = false,
        markEnded: Boolean = false,
    ) {
        val session = activeSession ?: return
        if (callId.startsWith("call_")) return
        scope.launch {
            client.updateCallSession(
                accessToken = session.accessToken,
                callId = callId,
                status = status,
                answerSdp = answerSdp,
                durationSec = durationSec,
                markStarted = markStarted,
                markEnded = markEnded,
            )
        }
    }

    fun sendIceCandidateSignal(
        callId: String,
        recipientId: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidateSdp: String,
    ) {
        val session = activeSession ?: return
        if (callId.startsWith("call_")) return
        scope.launch {
            val payload = JSONObject()
                .put("sdpMid", sdpMid)
                .put("sdpMLineIndex", sdpMLineIndex)
                .put("candidate", candidateSdp)
            client.sendCallSignal(
                accessToken = session.accessToken,
                callId = callId,
                senderId = session.userId,
                recipientId = recipientId,
                signalType = "ICE_CANDIDATE",
                payload = payload,
            )
        }
    }

    fun sendHangupSignal(callId: String, recipientId: String) {
        val session = activeSession ?: return
        if (callId.startsWith("call_")) return
        scope.launch {
            client.sendCallSignal(
                accessToken = session.accessToken,
                callId = callId,
                senderId = session.userId,
                recipientId = recipientId,
                signalType = "HANGUP",
                payload = JSONObject().put("reason", "hangup"),
            )
        }
    }

    suspend fun fetchExistingIceCandidates(callId: String): List<SupabaseCallSignalRow> {
        val session = activeSession ?: return emptyList()
        val myId = session.userId
        return client.fetchCallSignals(session.accessToken, callId)
            .getOrDefault(emptyList())
            .filter { it.recipientId == myId && it.signalType == "ICE_CANDIDATE" }
    }

    private fun mapPostRow(
        row: SupabasePostRow,
        author: CreatorUser?,
        postLikerIds: List<String>,
        comments: List<CommentItem>,
        myId: String,
    ): VideoPost = VideoPost(
        id = row.id,
        authorId = row.authorId,
        authorName = author?.displayName ?: "Studio Creator",
        authorHandle = author?.handle ?: "@creator",
        authorVerified = author?.isVerified ?: false,
        authorAvatarUri = author?.avatarUri,
        caption = row.caption,
        tags = row.tags,
        mediaUri = row.mediaUrl,
        isVideo = row.isVideo,
        durationSec = row.durationSec,
        musicTrackId = row.musicTrackId,
        musicTitle = row.musicTitle,
        templateName = row.templateName,
        filterStyle = row.filterStyle,
        likesCount = postLikerIds.size,
        commentsCount = comments.size,
        sharesCount = row.sharesCount,
        viewsCount = row.viewsCount,
        isLiked = myId in postLikerIds,
        comments = comments,
        createdAtLabel = SupabaseParsers.formatRelativeTime(row.createdAtIso),
        status = runCatching { PostStatus.valueOf(row.status) }.getOrDefault(PostStatus.PUBLISHED),
    )

    fun inspectContentFile(uriString: String): ContentFileMetadata =
        client.inspectContentFile(appContext, uriString)

    fun syncUploadMusicTrack(
        tempTrackId: String,
        title: String,
        artistName: String,
        albumName: String,
        category: String,
        description: String,
        bpm: Int,
        durationSec: Int,
        audioUri: String,
        artworkUri: String?,
        licenseType: String,
        isRightsConfirmed: Boolean,
        lyrics: String = "",
    ) {
        val session = activeSession ?: return
        scope.launch {
            val audioUpload = client.uploadMusicAsset(
                context = appContext,
                accessToken = session.accessToken,
                userId = session.userId,
                bucket = "am-music-audio",
                uriString = audioUri,
                isAudio = true,
            ).getOrElse { err ->
                repository.removeUploadedMusicTrack(tempTrackId)
                onToast("Audio upload failed: ${err.message}")
                return@launch
            }

            val artworkUpload = if (!artworkUri.isNullOrBlank()) {
                client.uploadMusicAsset(
                    context = appContext,
                    accessToken = session.accessToken,
                    userId = session.userId,
                    bucket = "am-music-art",
                    uriString = artworkUri,
                    isAudio = false,
                ).onFailure {
                    onToast("Artwork skipped: ${it.message}")
                }.getOrNull()
            } else {
                null
            }

            client.createMusicTrack(
                accessToken = session.accessToken,
                uploaderId = session.userId,
                title = title,
                artistName = artistName,
                albumName = albumName,
                category = category,
                description = description,
                bpm = bpm,
                durationSec = durationSec,
                audioUrl = audioUpload.publicUrl,
                artworkUrl = artworkUpload?.publicUrl,
                audioStoragePath = audioUpload.storagePath.ifBlank { null },
                artworkStoragePath = artworkUpload?.storagePath?.ifBlank { null },
                licenseType = licenseType,
                isRightsConfirmed = isRightsConfirmed,
                lyrics = lyrics,
            ).onSuccess { row ->
                repository.replaceMusicTrackIdAndUrls(
                    tempId = tempTrackId,
                    realId = row.id,
                    audioUrl = row.audioUrl,
                    artworkUrl = row.artworkUrl,
                    audioStoragePath = row.audioStoragePath,
                    artworkStoragePath = row.artworkStoragePath,
                )
                onToast("\"${row.title}\" published to AM Music")
            }.onFailure { err ->
                repository.removeUploadedMusicTrack(tempTrackId)
                onToast("Music publish failed: ${err.message}")
            }
        }
    }

    fun syncUpdateMusicTrack(
        trackId: String,
        title: String,
        artistName: String,
        albumName: String,
        category: String,
        description: String,
        bpm: Int,
        lyrics: String = "",
    ) {
        val session = activeSession ?: return
        if (trackId.startsWith("trk_") || trackId.startsWith("local_trk_")) return
        scope.launch {
            client.updateMusicTrack(
                accessToken = session.accessToken,
                trackId = trackId,
                title = title,
                artistName = artistName,
                albumName = albumName,
                category = category,
                description = description,
                bpm = bpm,
                lyrics = lyrics,
            ).onFailure { onToast("Update failed: ${it.message}") }
        }
    }

    fun syncDeleteMusicTrack(track: MusicTrack) {
        val session = activeSession ?: return
        if (track.id.startsWith("trk_") || track.id.startsWith("local_trk_")) return
        scope.launch {
            client.deleteMusicTrack(session.accessToken, track.id)
                .onSuccess {
                    track.audioStoragePath?.let { path ->
                        client.deleteStorageObject(session.accessToken, "am-music-audio", path)
                    }
                    track.artworkStoragePath?.let { path ->
                        client.deleteStorageObject(session.accessToken, "am-music-art", path)
                    }
                }
                .onFailure { onToast("Delete failed: ${it.message}") }
        }
    }

    fun syncToggleFavoriteTrack(trackId: String, nowFavorite: Boolean) {
        val session = activeSession ?: return
        scope.launch {
            client.setMusicFavorite(session.accessToken, session.userId, trackId, nowFavorite)
                .onFailure { onToast("Favorite sync error: ${it.message}") }
        }
    }

    fun syncRecordMusicPlay(trackId: String, saveHistory: Boolean = true) {
        val session = activeSession ?: return
        if (trackId.startsWith("local_trk_")) return
        scope.launch {
            if (saveHistory) {
                client.recordRecentlyPlayed(session.accessToken, session.userId, trackId)
            }
            if (!trackId.startsWith("trk_")) {
                client.incrementMusicPlay(session.accessToken, trackId)
            }
        }
    }

    fun syncClearRecentlyPlayed() {
        val session = activeSession ?: return
        scope.launch {
            client.clearRecentlyPlayed(session.accessToken, session.userId)
                .onFailure { onToast("Failed to clear Supabase history: ${it.message}") }
        }
    }

    fun syncUserSettings(settings: UserSettings) {
        val session = activeSession ?: return
        scope.launch {
            client.upsertUserSettings(
                accessToken = session.accessToken,
                userId = session.userId,
                darkTheme = settings.darkTheme,
                defaultPlaybackSpeed = settings.defaultPlaybackSpeed,
                autoplayNext = settings.autoplayNext,
                highQualityAudio = settings.highQualityAudio,
                saveListeningHistory = settings.saveListeningHistory,
                showOnlineStatus = settings.showOnlineStatus,
                notifyLikesComments = settings.notifyLikesComments,
                notifyFollowers = settings.notifyFollowers,
                notifyMessagesCalls = settings.notifyMessagesCalls,
            ).onFailure { onToast("Settings sync notice: ${it.message}") }
        }
    }

    fun syncCreateMusicPlaylist(tempId: String, title: String, description: String) {
        val session = activeSession ?: return
        val deferred = scope.async {
            client.createMusicPlaylist(session.accessToken, session.userId, title, description)
                .onSuccess { row ->
                    pendingPlaylistAliases[tempId] = row.id
                    repository.replacePlaylistId(tempId, row.id)
                }
                .onFailure { onToast("Playlist sync failed: ${it.message}") }
                .getOrNull()?.id
        }
        pendingPlaylistJobs[tempId] = deferred
    }

    private suspend fun ensureRealPlaylistId(playlistId: String): String {
        pendingPlaylistAliases[playlistId]?.let { return it }
        pendingPlaylistJobs[playlistId]?.let { job ->
            val resolved = job.await()
            if (!resolved.isNullOrBlank()) return resolved
        }
        return pendingPlaylistAliases[playlistId] ?: playlistId
    }

    fun syncDeleteMusicPlaylist(playlistId: String) {
        val session = activeSession ?: return
        scope.launch {
            val realId = ensureRealPlaylistId(playlistId)
            if (realId.startsWith("pl_")) return@launch
            client.deleteMusicPlaylist(session.accessToken, realId)
                .onFailure { onToast("Playlist delete error: ${it.message}") }
        }
    }

    fun syncPlaylistTrack(playlistId: String, trackId: String, add: Boolean) {
        val session = activeSession ?: return
        scope.launch {
            val realId = ensureRealPlaylistId(playlistId)
            if (realId.startsWith("pl_")) return@launch
            client.setPlaylistTrack(session.accessToken, realId, trackId, add)
                .onFailure { onToast("Playlist update error: ${it.message}") }
        }
    }

    private fun mapMusicTrackRow(
        row: SupabaseMusicTrackRow,
        isFavorite: Boolean = false,
    ): MusicTrack {
        val createdMs = SupabaseParsers.parseIsoMillis(row.createdAtIso) ?: System.currentTimeMillis()
        val ageMs = (System.currentTimeMillis() - createdMs).coerceAtLeast(0L)
        return MusicTrack(
            id = row.id,
            title = row.title,
            artist = row.artistName,
            genre = row.category,
            bpm = row.bpm,
            durationSec = row.durationSec,
            usesCount = row.playsCount,
            isSaved = isFavorite,
            waveformSeed = abs(row.id.hashCode() % 97) + 3,
            uploaderId = row.uploaderId,
            albumName = row.albumName,
            description = row.description,
            audioUrl = row.audioUrl,
            artworkUrl = row.artworkUrl,
            audioStoragePath = row.audioStoragePath,
            artworkStoragePath = row.artworkStoragePath,
            licenseType = row.licenseType,
            isRightsConfirmed = row.isRightsConfirmed,
            playsCount = row.playsCount,
            releaseYear = row.releaseYear,
            isNewRelease = ageMs <= 14L * 24L * 3600L * 1000L,
            isTrending = row.playsCount >= 5,
            createdAtMillis = createdMs,
            lyrics = row.lyrics,
        )
    }

    private fun mapStoryRow(
        row: SupabaseStoryRow,
        author: CreatorUser?,
        myId: String,
        viewers: List<StoryViewer> = emptyList(),
        reactions: List<StoryReaction> = emptyList(),
    ): StoryItem = StoryItem(
        id = row.id,
        userId = row.userId,
        handle = author?.handle ?: "@creator",
        displayName = if (row.userId == myId) "Your Story" else (author?.displayName ?: "Creator"),
        avatarUri = author?.avatarUri,
        mediaUri = row.mediaUrl,
        isVideo = row.isVideo,
        caption = row.caption,
        createdAtMillis = row.createdAtMillis,
        expiresAtMillis = row.expiresAtMillis,
        isViewed = row.userId == myId || viewers.any { it.userId == myId },
        isOwnStory = row.userId == myId,
        viewers = viewers,
        reactions = reactions,
    )

    // -------------------------------------------------------------------------
    // LIVE STREAMING, WATCH TIME, MONETIZATION, GIFTS & GLOBAL PAYOUTS
    // -------------------------------------------------------------------------
    fun syncIncrementPostView(postId: String) {
        val session = activeSession ?: return
        if (postId.startsWith("post_")) return
        scope.launch {
            platformApi.incrementPostView(session.accessToken, postId)
        }
    }

    fun syncRecordWatchTime(postId: String, watchedSeconds: Int) {
        val session = activeSession ?: return
        if (postId.startsWith("post_") || watchedSeconds <= 0) return
        scope.launch {
            platformApi.recordWatchTime(session.accessToken, postId, session.userId, watchedSeconds)
        }
    }

    fun syncStartLiveStream(
        tempId: String,
        title: String,
        category: String,
        roomName: String,
        recordingPermitted: Boolean,
    ) {
        val session = activeSession ?: return
        val usersById = repository.users.value.associateBy { it.id }
        scope.launch {
            platformApi.createLiveStream(
                accessToken = session.accessToken,
                hostId = session.userId,
                title = title,
                category = category,
                roomName = roomName,
                recordingPermitted = recordingPermitted,
                usersById = usersById,
            ).onSuccess { created ->
                val tok = liveStreamingService.requestStreamAccessToken(
                    accessToken = session.accessToken,
                    streamId = created.id,
                    roomName = created.roomName,
                )
                val updated = created.copy(
                    livekitUrl = tok.livekitUrl,
                    hasServerToken = tok.hasValidToken,
                    tokenStatusMessage = tok.statusDetail,
                )
                platformStore.replaceLiveStreamId(tempId, updated)
            }.onFailure { err ->
                onToast("Live stream creation failed: ${err.message}")
            }
        }
    }

    fun syncJoinLiveStream(stream: LiveStreamSession) {
        val session = activeSession ?: return
        val usersById = repository.users.value.associateBy { it.id }
        scope.launch {
            platformApi.fetchLiveChat(session.accessToken, stream.id, usersById)
                .onSuccess { msgs -> platformStore.setLiveChatMessages(stream.id, msgs) }

            val tok = liveStreamingService.requestStreamAccessToken(
                accessToken = session.accessToken,
                streamId = stream.id,
                roomName = stream.roomName,
            )
            platformStore.upsertLiveStream(
                stream.copy(
                    livekitUrl = tok.livekitUrl,
                    hasServerToken = tok.hasValidToken,
                    tokenStatusMessage = tok.statusDetail,
                )
            )
        }
    }

    fun syncEndLiveStream(streamId: String, terminated: Boolean = false) {
        val session = activeSession ?: return
        if (streamId.startsWith("live_")) return
        scope.launch {
            platformApi.endLiveStream(session.accessToken, streamId, terminated)
                .onFailure { onToast("Unable to update live stream status: ${it.message}") }
        }
    }

    fun syncSendLiveChat(streamId: String, body: String, type: LiveChatType) {
        val session = activeSession ?: return
        if (streamId.startsWith("live_")) return
        val usersById = repository.users.value.associateBy { it.id }
        scope.launch {
            platformApi.sendLiveChatMessage(session.accessToken, streamId, session.userId, body, type, usersById)
                .onSuccess { msg -> platformStore.appendLiveChatMessage(msg) }
                .onFailure { onToast("Live chat error: ${it.message}") }
        }
    }

    fun syncBanOrMuteLiveViewer(streamId: String, targetUserId: String, isMutedOnly: Boolean, reason: String) {
        val session = activeSession ?: return
        if (streamId.startsWith("live_")) return
        scope.launch {
            platformApi.banOrMuteLiveViewer(
                accessToken = session.accessToken,
                streamId = streamId,
                targetUserId = targetUserId,
                bannedBy = session.userId,
                isMutedOnly = isMutedOnly,
                reason = reason,
            ).onFailure { onToast("Moderation sync error: ${it.message}") }
        }
    }

    fun syncSubmitMonetizationApplication(countryCode: String, followers: Int, likes: Int, watchMinutes: Int) {
        val session = activeSession ?: return
        val usersById = repository.users.value.associateBy { it.id }
        scope.launch {
            platformApi.submitMonetizationApplication(
                accessToken = session.accessToken,
                userId = session.userId,
                countryCode = countryCode,
                followers = followers,
                likes = likes,
                watchMinutes = watchMinutes,
                usersById = usersById,
            ).onSuccess { app ->
                platformStore.upsertApplication(app)
            }.onFailure { onToast("Application error: ${it.message}") }
        }
    }

    fun syncReviewMonetizationApplication(applicationId: String, approved: Boolean, note: String) {
        val session = activeSession ?: return
        scope.launch {
            platformApi.reviewMonetizationApplication(session.accessToken, applicationId, session.userId, approved, note)
                .onSuccess {
                    platformApi.insertAuditLog(
                        accessToken = session.accessToken,
                        adminId = session.userId,
                        actionType = if (approved) "APPROVE_MONETIZATION" else "REJECT_MONETIZATION",
                        targetType = "monetization_applications",
                        targetId = applicationId,
                        details = note.ifBlank { "Reviewed in Admin Console" },
                    )
                }
                .onFailure { onToast("Review sync failed: ${it.message}") }
        }
    }

    fun syncUpdatePlatformSettings(settings: MonetizationSettings) {
        val session = activeSession ?: return
        scope.launch {
            platformApi.updatePlatformSettings(session.accessToken, settings)
                .onSuccess {
                    platformApi.insertAuditLog(
                        accessToken = session.accessToken,
                        adminId = session.userId,
                        actionType = "UPDATE_PLATFORM_SETTINGS",
                        targetType = "platform_settings",
                        targetId = "1",
                        details = "MinFollowers=${settings.minFollowers}, MinLikes=${settings.minLikes}, Commission=${settings.platformCommissionPercent}%",
                    )
                }
                .onFailure { onToast("Settings update error: ${it.message}") }
        }
    }

    fun syncSendVirtualGift(
        creatorId: String,
        streamId: String?,
        postId: String?,
        gift: VirtualGiftItem,
        provider: String,
    ) {
        val session = activeSession ?: return
        val usersById = repository.users.value.associateBy { it.id }
        val settings = platformStore.platformSettings.value
        val split = MonetizationAndPaymentEngine.splitGiftCommission(gift.priceUsd, settings.platformCommissionPercent)
        scope.launch {
            platformApi.createPendingGiftTransaction(
                accessToken = session.accessToken,
                senderId = session.userId,
                creatorId = creatorId,
                streamId = streamId,
                postId = postId,
                giftCode = gift.code,
                giftName = gift.name,
                grossUsd = split.grossUsd,
                feeUsd = split.platformFeeUsd,
                netUsd = split.creatorNetUsd,
                provider = provider,
                usersById = usersById,
            ).onSuccess { tx ->
                platformStore.addOrUpdateGiftTransaction(tx)
            }.onFailure { onToast("Gift payment log failed: ${it.message}") }
        }
    }

    fun syncAddPayoutMethod(method: PayoutMethodRecord) {
        val session = activeSession ?: return
        scope.launch {
            platformApi.addPayoutMethod(session.accessToken, method.copy(userId = session.userId))
                .onSuccess { saved -> platformStore.addPayoutMethod(saved) }
                .onFailure { onToast("Payout method error: ${it.message}") }
        }
    }

    fun syncSubmitWithdrawal(method: PayoutMethodRecord, amountUsd: Double) {
        val session = activeSession ?: return
        val usersById = repository.users.value.associateBy { it.id }
        scope.launch {
            platformApi.submitWithdrawalRequest(session.accessToken, session.userId, method, amountUsd, usersById)
                .onSuccess { req -> platformStore.addOrUpdateWithdrawal(req) }
                .onFailure { onToast("Withdrawal sync error: ${it.message}") }
        }
    }

    fun syncProcessWithdrawalViaEdge(withdrawalId: String) {
        val session = activeSession ?: return
        scope.launch {
            platformApi.processWithdrawalViaEdge(session.accessToken, withdrawalId)
                .onSuccess { (ok, msg) ->
                    if (ok) {
                        platformStore.updateWithdrawalStatus(withdrawalId, WithdrawalStatus.PAID, gatewayReference = msg)
                        platformApi.insertAuditLog(
                            accessToken = session.accessToken,
                            adminId = session.userId,
                            actionType = "DISBURSE_WITHDRAWAL",
                            targetType = "withdrawal_requests",
                            targetId = withdrawalId,
                            details = msg,
                        )
                    } else {
                        platformStore.updateWithdrawalStatus(withdrawalId, WithdrawalStatus.FAILED, failureReason = msg)
                    }
                    onToast(msg)
                }
                .onFailure { err ->
                    onToast("Payment Processor Edge Function: ${err.message}")
                }
        }
    }

    fun syncRefundGiftAdmin(transactionId: String) {
        val session = activeSession ?: return
        scope.launch {
            platformApi.updateGiftStatusAdmin(session.accessToken, transactionId, TransactionPaymentStatus.REFUNDED)
                .onSuccess {
                    platformApi.insertAuditLog(
                        accessToken = session.accessToken,
                        adminId = session.userId,
                        actionType = "REFUND_GIFT",
                        targetType = "gift_transactions",
                        targetId = transactionId,
                        details = "Marked gift transaction REFUNDED by admin",
                    )
                }
                .onFailure { onToast("Refund sync failed: ${it.message}") }
        }
    }

    fun syncAuditLog(actionType: String, targetType: String, targetId: String, details: String) {
        val session = activeSession ?: return
        scope.launch {
            platformApi.insertAuditLog(session.accessToken, session.userId, actionType, targetType, targetId, details)
        }
    }

    fun syncSubmitAppeal(category: AppealCategory, referenceId: String, statement: String) {
        val session = activeSession ?: return
        val usersById = repository.users.value.associateBy { it.id }
        scope.launch {
            platformApi.submitAppeal(session.accessToken, session.userId, category, referenceId, statement, usersById)
                .onSuccess { appeal -> platformStore.addAppeal(appeal) }
                .onFailure { onToast("Appeal submission error: ${it.message}") }
        }
    }

    fun syncResolveAppeal(appealId: String, approved: Boolean) {
        val session = activeSession ?: return
        if (!isUuid(appealId)) return
        scope.launch {
            platformApi.resolveAppeal(session.accessToken, appealId, approved)
                .onFailure { onToast("Appeal resolution sync failed: ${it.message}") }
        }
    }

    fun syncResolveReport(reportId: String, removeContent: Boolean, targetType: String?, targetId: String?) {
        val session = activeSession ?: return
        scope.launch {
            if (isUuid(reportId)) {
                platformApi.updateReportStatusAdmin(session.accessToken, reportId, "RESOLVED")
                    .onFailure { onToast("Report sync failed: ${it.message}") }
            }
            if (removeContent && targetId != null && isUuid(targetId)) {
                when (targetType) {
                    "POST" -> platformApi.updatePostStatusAdmin(session.accessToken, targetId, "REMOVED")
                    "USER" -> platformApi.updateProfileModerationAdmin(session.accessToken, targetId, isSuspended = true)
                }
            }
        }
    }

    fun syncDismissReport(reportId: String, targetType: String?, targetId: String?) {
        val session = activeSession ?: return
        scope.launch {
            if (isUuid(reportId)) {
                platformApi.updateReportStatusAdmin(session.accessToken, reportId, "DISMISSED")
                    .onFailure { onToast("Report dismiss sync failed: ${it.message}") }
            }
            if (targetType == "POST" && targetId != null && isUuid(targetId)) {
                platformApi.updatePostStatusAdmin(session.accessToken, targetId, "PUBLISHED")
            }
        }
    }

    fun syncUpdateProfileModeration(userId: String, isSuspended: Boolean? = null, isVerified: Boolean? = null) {
        val session = activeSession ?: return
        if (!isUuid(userId)) return
        scope.launch {
            platformApi.updateProfileModerationAdmin(
                accessToken = session.accessToken,
                userId = userId,
                isSuspended = isSuspended,
                isVerified = isVerified,
            ).onFailure { onToast("Profile moderation sync failed: ${it.message}") }
        }
    }

    private fun isUuid(value: String): Boolean =
        value.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))
}
