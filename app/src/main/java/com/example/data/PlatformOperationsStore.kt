package com.example.data

import com.example.model.AdminAuditLogEntry
import com.example.model.AppealCategory
import com.example.model.CreatorUser
import com.example.model.GiftTransaction
import com.example.model.LiveChatType
import com.example.model.LiveStreamBan
import com.example.model.LiveStreamChatMessage
import com.example.model.LiveStreamSession
import com.example.model.LiveStreamStatus
import com.example.model.ModerationAppeal
import com.example.model.MonetizationApplication
import com.example.model.MonetizationApplicationStatus
import com.example.model.MonetizationSettings
import com.example.model.PayoutMethodRecord
import com.example.model.TransactionPaymentStatus
import com.example.model.WithdrawalRequestRecord
import com.example.model.WithdrawalStatus
import com.example.monetization.MonetizationAndPaymentEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Clean state holder for AM STUDIO Live Streaming, Watch Time, Creator Monetization,
 * Virtual Gifts, Global Payout Methods, Withdrawals, Admin Audit Logs & Appeals.
 *
 * Zero fabricated earnings, zero simulated engagement, zero stored payment PINs/OTPs.
 */
class PlatformOperationsStore {

    private val _liveStreams = MutableStateFlow<List<LiveStreamSession>>(emptyList())
    val liveStreams: StateFlow<List<LiveStreamSession>> = _liveStreams.asStateFlow()

    private val _activeStreamId = MutableStateFlow<String?>(null)
    val activeStreamId: StateFlow<String?> = _activeStreamId.asStateFlow()

    private val _liveChatByStream = MutableStateFlow<Map<String, List<LiveStreamChatMessage>>>(emptyMap())
    val liveChatByStream: StateFlow<Map<String, List<LiveStreamChatMessage>>> = _liveChatByStream.asStateFlow()

    private val _liveBansByStream = MutableStateFlow<Map<String, List<LiveStreamBan>>>(emptyMap())
    val liveBansByStream: StateFlow<Map<String, List<LiveStreamBan>>> = _liveBansByStream.asStateFlow()

    private val _watchSecondsByPost = MutableStateFlow<Map<String, Int>>(emptyMap())
    val watchSecondsByPost: StateFlow<Map<String, Int>> = _watchSecondsByPost.asStateFlow()

    private val _platformSettings = MutableStateFlow(MonetizationSettings())
    val platformSettings: StateFlow<MonetizationSettings> = _platformSettings.asStateFlow()

    private val _monetizationApplications = MutableStateFlow<List<MonetizationApplication>>(emptyList())
    val monetizationApplications: StateFlow<List<MonetizationApplication>> = _monetizationApplications.asStateFlow()

    private val _giftTransactions = MutableStateFlow<List<GiftTransaction>>(emptyList())
    val giftTransactions: StateFlow<List<GiftTransaction>> = _giftTransactions.asStateFlow()

    private val _payoutMethods = MutableStateFlow<List<PayoutMethodRecord>>(emptyList())
    val payoutMethods: StateFlow<List<PayoutMethodRecord>> = _payoutMethods.asStateFlow()

    private val _withdrawalRequests = MutableStateFlow<List<WithdrawalRequestRecord>>(emptyList())
    val withdrawalRequests: StateFlow<List<WithdrawalRequestRecord>> = _withdrawalRequests.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AdminAuditLogEntry>>(emptyList())
    val auditLogs: StateFlow<List<AdminAuditLogEntry>> = _auditLogs.asStateFlow()

    private val _appeals = MutableStateFlow<List<ModerationAppeal>>(emptyList())
    val appeals: StateFlow<List<ModerationAppeal>> = _appeals.asStateFlow()

    fun applyRemoteSnapshot(
        streams: List<LiveStreamSession>,
        settings: MonetizationSettings,
        applications: List<MonetizationApplication>,
        gifts: List<GiftTransaction>,
        methods: List<PayoutMethodRecord>,
        withdrawals: List<WithdrawalRequestRecord>,
        logs: List<AdminAuditLogEntry>,
        appeals: List<ModerationAppeal>,
    ) {
        _liveStreams.value = streams
        _platformSettings.value = settings
        _monetizationApplications.value = applications
        _giftTransactions.value = gifts
        _payoutMethods.value = methods
        _withdrawalRequests.value = withdrawals
        _auditLogs.value = logs
        _appeals.value = appeals
    }

    fun clearOnSignOut() {
        _liveStreams.value = emptyList()
        _activeStreamId.value = null
        _liveChatByStream.value = emptyMap()
        _liveBansByStream.value = emptyMap()
        _watchSecondsByPost.value = emptyMap()
        _platformSettings.value = MonetizationSettings()
        _monetizationApplications.value = emptyList()
        _giftTransactions.value = emptyList()
        _payoutMethods.value = emptyList()
        _withdrawalRequests.value = emptyList()
        _auditLogs.value = emptyList()
        _appeals.value = emptyList()
    }

    fun recordWatchSeconds(postId: String, watchedSeconds: Int) {
        if (watchedSeconds <= 0) return
        _watchSecondsByPost.update { map ->
            map + (postId to ((map[postId] ?: 0) + watchedSeconds))
        }
    }

    fun upsertLiveStream(session: LiveStreamSession) {
        _liveStreams.update { list ->
            if (list.any { it.id == session.id }) {
                list.map { if (it.id == session.id) session else it }
            } else {
                listOf(session) + list
            }
        }
    }

    fun replaceLiveStreamId(tempId: String, real: LiveStreamSession) {
        _liveStreams.update { list ->
            list.map { if (it.id == tempId) real else it }
        }
        if (_activeStreamId.value == tempId) {
            _activeStreamId.value = real.id
        }
        _liveChatByStream.update { map ->
            val oldMsgs = map[tempId] ?: return@update map
            (map - tempId) + (real.id to oldMsgs.map { it.copy(streamId = real.id) })
        }
    }

    fun setActiveStream(streamId: String?) {
        _activeStreamId.value = streamId
    }

    fun setLiveChatMessages(streamId: String, messages: List<LiveStreamChatMessage>) {
        _liveChatByStream.update { it + (streamId to messages) }
    }

    fun appendLiveChatMessage(message: LiveStreamChatMessage) {
        _liveChatByStream.update { map ->
            val existing = map[message.streamId].orEmpty()
            if (existing.any { it.id == message.id }) map
            else map + (message.streamId to (existing + message))
        }
    }

    fun addLiveBan(ban: LiveStreamBan) {
        _liveBansByStream.update { map ->
            val current = map[ban.streamId].orEmpty().filterNot { it.userId == ban.userId }
            map + (ban.streamId to (current + ban))
        }
    }

    fun updateLiveStreamStatus(streamId: String, status: LiveStreamStatus) {
        _liveStreams.update { list ->
            list.map { if (it.id == streamId) it.copy(status = status) else it }
        }
        if (status != LiveStreamStatus.LIVE && _activeStreamId.value == streamId) {
            _activeStreamId.value = null
        }
    }

    fun updateSettings(settings: MonetizationSettings) {
        _platformSettings.value = settings
    }

    fun upsertApplication(application: MonetizationApplication) {
        _monetizationApplications.update { list ->
            listOf(application) + list.filterNot { it.id == application.id }
        }
    }

    fun reviewApplication(applicationId: String, approved: Boolean, note: String) {
        _monetizationApplications.update { list ->
            list.map { app ->
                if (app.id == applicationId) {
                    app.copy(
                        status = if (approved) MonetizationApplicationStatus.APPROVED else MonetizationApplicationStatus.REJECTED,
                        reviewerNote = note.trim(),
                    )
                } else {
                    app
                }
            }
        }
    }

    fun addOrUpdateGiftTransaction(tx: GiftTransaction) {
        _giftTransactions.update { list ->
            if (list.any { it.id == tx.id }) {
                list.map { if (it.id == tx.id) tx else it }
            } else {
                listOf(tx) + list
            }
        }
    }

    fun updateGiftStatus(txId: String, status: TransactionPaymentStatus) {
        _giftTransactions.update { list ->
            list.map { if (it.id == txId) it.copy(paymentStatus = status) else it }
        }
    }

    fun addPayoutMethod(method: PayoutMethodRecord) {
        _payoutMethods.update { list ->
            listOf(method) + list.filterNot { it.id == method.id }
        }
    }

    fun addOrUpdateWithdrawal(record: WithdrawalRequestRecord) {
        _withdrawalRequests.update { list ->
            if (list.any { it.id == record.id }) {
                list.map { if (it.id == record.id) record else it }
            } else {
                listOf(record) + list
            }
        }
    }

    fun updateWithdrawalStatus(
        withdrawalId: String,
        status: WithdrawalStatus,
        gatewayReference: String? = null,
        failureReason: String? = null,
    ) {
        _withdrawalRequests.update { list ->
            list.map { req ->
                if (req.id == withdrawalId) {
                    req.copy(
                        status = status,
                        gatewayReference = gatewayReference ?: req.gatewayReference,
                        failureReason = failureReason ?: req.failureReason,
                    )
                } else {
                    req
                }
            }
        }
    }

    fun appendAuditLog(
        admin: CreatorUser,
        actionType: String,
        targetType: String,
        targetId: String,
        details: String,
    ) {
        val entry = AdminAuditLogEntry(
            id = "audit_${UUID.randomUUID().toString().take(8)}",
            adminHandle = admin.handle,
            actionType = actionType,
            targetType = targetType,
            targetId = targetId,
            details = details,
            timestampLabel = "Just now",
        )
        _auditLogs.update { listOf(entry) + it }
    }

    fun addAppeal(appeal: ModerationAppeal) {
        _appeals.update { listOf(appeal) + it.filterNot { a -> a.id == appeal.id } }
    }

    fun resolveAppeal(appealId: String, approved: Boolean) {
        _appeals.update { list ->
            list.map { if (it.id == appealId) it.copy(status = if (approved) "APPROVED" else "REJECTED") else it }
        }
    }

    fun isUserBannedFromStream(streamId: String, userId: String): LiveStreamBan? {
        return _liveBansByStream.value[streamId]?.firstOrNull { it.userId == userId }
    }

    fun recentGiftVelocityCount(senderId: String): Int {
        return _giftTransactions.value.count { it.senderId == senderId && !it.fraudFlag }
    }

    fun computeEligibilityForUser(
        user: CreatorUser,
        userPosts: List<com.example.model.VideoPost>,
        countryCode: String,
        hasUnresolvedViolations: Boolean,
    ) = MonetizationAndPaymentEngine.evaluateEligibility(
        user = user,
        userPosts = userPosts,
        watchSecondsByPost = _watchSecondsByPost.value,
        countryCode = countryCode,
        hasUnresolvedPolicyViolations = hasUnresolvedViolations,
        settings = _platformSettings.value,
    )
}
