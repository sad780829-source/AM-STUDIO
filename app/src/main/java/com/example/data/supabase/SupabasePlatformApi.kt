package com.example.data.supabase

import com.example.live.LiveKitEndpointResolver
import com.example.model.AdminAuditLogEntry
import com.example.model.AppealCategory
import com.example.model.CreatorUser
import com.example.model.GiftTransaction
import com.example.model.LiveChatType
import com.example.model.LiveStreamChatMessage
import com.example.model.LiveStreamSession
import com.example.model.LiveStreamStatus
import com.example.model.ModerationAppeal
import com.example.model.MonetizationApplication
import com.example.model.MonetizationApplicationStatus
import com.example.model.MonetizationSettings
import com.example.model.PayoutMethodRecord
import com.example.model.PayoutRailType
import com.example.model.TransactionPaymentStatus
import com.example.model.WithdrawalRequestRecord
import com.example.model.WithdrawalStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

object SupabasePlatformParsers {

    fun parseLiveStream(obj: JSONObject, usersById: Map<String, CreatorUser>): LiveStreamSession {
        val hostId = obj.optString("host_id")
        val host = usersById[hostId]
        val status = runCatching { LiveStreamStatus.valueOf(obj.optString("status", "LIVE").uppercase()) }
            .getOrDefault(LiveStreamStatus.LIVE)
        return LiveStreamSession(
            id = obj.optString("id"),
            hostId = hostId,
            hostName = host?.displayName ?: "AM Creator",
            hostHandle = host?.handle ?: "@creator",
            hostVerified = host?.isVerified == true,
            title = obj.optString("title", "AM Studio Live"),
            category = obj.optString("category", "Music & Studio"),
            roomName = obj.optString("room_name"),
            status = status,
            viewerCount = obj.optInt("viewer_count", 1),
            recordingPermitted = obj.optBoolean("recording_permitted", false),
            recordingStatus = obj.optString("recording_status", "NONE"),
            startedAtLabel = SupabaseParsers.formatRelativeTime(obj.optString("started_at")),
        )
    }

    fun parseLiveChat(obj: JSONObject, usersById: Map<String, CreatorUser>): LiveStreamChatMessage {
        val senderId = obj.optString("sender_id")
        val sender = usersById[senderId]
        val type = runCatching { LiveChatType.valueOf(obj.optString("message_type", "CHAT").uppercase()) }
            .getOrDefault(LiveChatType.CHAT)
        return LiveStreamChatMessage(
            id = obj.optString("id"),
            streamId = obj.optString("stream_id"),
            senderId = senderId,
            senderName = sender?.displayName ?: "Viewer",
            senderHandle = sender?.handle ?: "@viewer",
            text = obj.optString("body", ""),
            type = type,
            timestamp = SupabaseParsers.formatClockTime(obj.optString("created_at")),
        )
    }

    fun parsePlatformSettings(obj: JSONObject): MonetizationSettings {
        val countriesArr = obj.optJSONArray("eligible_countries")
        val countries = buildList {
            if (countriesArr != null) {
                for (i in 0 until countriesArr.length()) {
                    val code = countriesArr.optString(i).trim().uppercase()
                    if (code.length == 2) add(code)
                }
            }
        }.ifEmpty { listOf("PK", "US", "GB", "CA", "AE", "SA", "AU", "DE", "FR", "JP", "KR") }

        return MonetizationSettings(
            minFollowers = obj.optInt("min_followers", 1000),
            minLikes = obj.optInt("min_likes", 10000),
            minWatchMinutes = obj.optInt("min_watch_minutes", 3600),
            requireVerified = obj.optBoolean("require_verified", true),
            platformCommissionPercent = obj.optDouble("platform_commission_percent", 30.0),
            minWithdrawalUsd = obj.optDouble("min_withdrawal_usd", 25.0),
            eligibleCountries = countries,
        )
    }

    fun parseMonetizationApplication(obj: JSONObject, usersById: Map<String, CreatorUser>): MonetizationApplication {
        val uid = obj.optString("user_id")
        val user = usersById[uid]
        val status = runCatching {
            MonetizationApplicationStatus.valueOf(obj.optString("status", "PENDING").uppercase())
        }.getOrDefault(MonetizationApplicationStatus.PENDING)
        return MonetizationApplication(
            id = obj.optString("id"),
            userId = uid,
            creatorName = user?.displayName ?: "Creator",
            creatorHandle = user?.handle ?: "@creator",
            countryCode = obj.optString("country_code", "US"),
            followersAtApply = obj.optInt("followers_at_apply", 0),
            likesAtApply = obj.optInt("likes_at_apply", 0),
            watchMinutesAtApply = obj.optInt("watch_minutes_at_apply", 0),
            policyAccepted = obj.optBoolean("policy_accepted", false),
            age18Confirmed = obj.optBoolean("age_18_confirmed", false),
            status = status,
            reviewerNote = obj.optString("reviewer_note", ""),
            createdAtLabel = SupabaseParsers.formatRelativeTime(obj.optString("created_at")),
        )
    }

    fun parseGiftTransaction(obj: JSONObject, usersById: Map<String, CreatorUser>): GiftTransaction {
        val senderId = obj.optString("sender_id")
        val creatorId = obj.optString("creator_id")
        val status = runCatching {
            TransactionPaymentStatus.valueOf(obj.optString("payment_status", "PENDING").uppercase())
        }.getOrDefault(TransactionPaymentStatus.PENDING)
        return GiftTransaction(
            id = obj.optString("id"),
            senderId = senderId,
            senderName = usersById[senderId]?.displayName ?: "Supporter",
            creatorId = creatorId,
            creatorName = usersById[creatorId]?.displayName ?: "Creator",
            streamId = obj.optString("stream_id").takeIf { it.isNotBlank() && it != "null" },
            postId = obj.optString("post_id").takeIf { it.isNotBlank() && it != "null" },
            giftCode = obj.optString("gift_code", "STUDIO_STAR"),
            giftName = obj.optString("gift_name", "Studio Star"),
            grossAmountUsd = obj.optDouble("gross_amount_usd", 0.0),
            platformFeeUsd = obj.optDouble("platform_fee_usd", 0.0),
            creatorNetUsd = obj.optDouble("creator_net_usd", 0.0),
            paymentProvider = obj.optString("payment_provider", "STRIPE_CONNECT"),
            paymentStatus = status,
            gatewayReference = obj.optString("gateway_reference").takeIf { it.isNotBlank() && it != "null" },
            fraudFlag = obj.optBoolean("fraud_flag", false),
            timestampLabel = SupabaseParsers.formatRelativeTime(obj.optString("created_at")),
        )
    }

    fun parsePayoutMethod(obj: JSONObject): PayoutMethodRecord {
        val rail = runCatching { PayoutRailType.valueOf(obj.optString("rail_type", "PAYPAL").uppercase()) }
            .getOrDefault(PayoutRailType.PAYPAL)
        return PayoutMethodRecord(
            id = obj.optString("id"),
            userId = obj.optString("user_id"),
            countryCode = obj.optString("country_code", "US"),
            currencyCode = obj.optString("currency_code", "USD"),
            railType = rail,
            accountHolderName = obj.optString("account_holder_name", ""),
            maskedDestination = obj.optString("masked_destination", ""),
            kycAgeConfirmed = obj.optBoolean("kyc_age_confirmed", false),
            isVerified = obj.optBoolean("is_verified", false),
        )
    }

    fun parseWithdrawalRequest(
        obj: JSONObject,
        usersById: Map<String, CreatorUser>,
        methodsById: Map<String, PayoutMethodRecord>,
    ): WithdrawalRequestRecord {
        val creatorId = obj.optString("creator_id")
        val methodId = obj.optString("payout_method_id")
        val method = methodsById[methodId]
        val creator = usersById[creatorId]
        val status = runCatching {
            WithdrawalStatus.valueOf(obj.optString("status", "PENDING_ADMIN").uppercase())
        }.getOrDefault(WithdrawalStatus.PENDING_ADMIN)
        return WithdrawalRequestRecord(
            id = obj.optString("id"),
            creatorId = creatorId,
            creatorName = creator?.displayName ?: "Creator",
            creatorHandle = creator?.handle ?: "@creator",
            payoutMethodId = methodId,
            railLabel = method?.railType?.label ?: "Payout Method",
            maskedDestination = method?.maskedDestination ?: "****",
            amountUsd = obj.optDouble("amount_usd", 0.0),
            currencyCode = obj.optString("currency_code", method?.currencyCode ?: "USD"),
            status = status,
            gatewayReference = obj.optString("gateway_reference").takeIf { it.isNotBlank() && it != "null" },
            failureReason = obj.optString("failure_reason").takeIf { it.isNotBlank() && it != "null" },
            timestampLabel = SupabaseParsers.formatRelativeTime(obj.optString("created_at")),
        )
    }

    fun parseAuditLog(obj: JSONObject, usersById: Map<String, CreatorUser>): AdminAuditLogEntry {
        val adminId = obj.optString("admin_id")
        return AdminAuditLogEntry(
            id = obj.optString("id"),
            adminHandle = usersById[adminId]?.handle ?: "@admin",
            actionType = obj.optString("action_type", ""),
            targetType = obj.optString("target_type", ""),
            targetId = obj.optString("target_id", ""),
            details = obj.optString("details", ""),
            timestampLabel = SupabaseParsers.formatRelativeTime(obj.optString("created_at")),
        )
    }

    fun parseAppeal(obj: JSONObject, usersById: Map<String, CreatorUser>): ModerationAppeal {
        val uid = obj.optString("appellant_id")
        val cat = runCatching { AppealCategory.valueOf(obj.optString("category", "MODERATION_APPEAL").uppercase()) }
            .getOrDefault(AppealCategory.MODERATION_APPEAL)
        return ModerationAppeal(
            id = obj.optString("id"),
            appellantHandle = usersById[uid]?.handle ?: "@user",
            category = cat,
            referenceId = obj.optString("reference_id", ""),
            statement = obj.optString("statement", ""),
            status = obj.optString("status", "PENDING"),
            timestampLabel = SupabaseParsers.formatRelativeTime(obj.optString("created_at")),
        )
    }
}

class SupabasePlatformApi(private val client: SupabaseClient) {

    suspend fun incrementPostView(accessToken: String, postId: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("target_post_id", postId)
            val req = client.restBuilder(accessToken, "rpc/increment_post_view")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req).trim().toIntOrNull() ?: 0
        }
    }

    suspend fun recordWatchTime(
        accessToken: String,
        postId: String,
        viewerId: String,
        watchedSeconds: Int,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("post_id", postId)
                .put("viewer_id", viewerId)
                .put("watched_seconds", watchedSeconds.coerceIn(1, 3600))
            val req = client.restBuilder(accessToken, "watch_time_events")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req)
            Unit
        }
    }

    suspend fun addCommentReply(
        accessToken: String,
        postId: String,
        userId: String,
        body: String,
        parentCommentId: String?,
    ): Result<SupabaseCommentRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("post_id", postId)
                .put("user_id", userId)
                .put("body", body.trim().take(500))
                .apply {
                    if (!parentCommentId.isNullOrBlank()) put("parent_comment_id", parentCommentId)
                }
            val req = client.restBuilder(accessToken, "post_comments")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            val arr = JSONArray(client.executeRaw(req))
            SupabaseParsers.parseComment(arr.getJSONObject(0))
        }
    }

    suspend fun fetchLiveStreams(accessToken: String, usersById: Map<String, CreatorUser>): Result<List<LiveStreamSession>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray(client.getRest(accessToken, "live_streams?select=*&order=started_at.desc&limit=40"))
                buildList {
                    for (i in 0 until arr.length()) {
                        add(SupabasePlatformParsers.parseLiveStream(arr.getJSONObject(i), usersById))
                    }
                }
            }
        }

    suspend fun createLiveStream(
        accessToken: String,
        hostId: String,
        title: String,
        category: String,
        roomName: String,
        recordingPermitted: Boolean,
        usersById: Map<String, CreatorUser>,
    ): Result<LiveStreamSession> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("host_id", hostId)
                .put("title", title.trim().take(120))
                .put("category", category.trim().take(50))
                .put("room_name", roomName)
                .put("status", "LIVE")
                .put("recording_permitted", recordingPermitted)
                .put("recording_status", if (recordingPermitted) "RECORDING" else "NONE")
            val req = client.restBuilder(accessToken, "live_streams")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            val arr = JSONArray(client.executeRaw(req))
            SupabasePlatformParsers.parseLiveStream(arr.getJSONObject(0), usersById)
        }
    }

    suspend fun endLiveStream(accessToken: String, streamId: String, terminated: Boolean = false): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject()
                    .put("status", if (terminated) "TERMINATED" else "ENDED")
                    .put("ended_at", SupabaseParsers.isoNowUtc())
                val req = client.restBuilder(accessToken, "live_streams?id=eq.${client.enc(streamId)}")
                    .patch(payload.toString().toRequestBody(client.jsonMediaType))
                    .build()
                client.executeRaw(req)
                Unit
            }
        }

    suspend fun sendLiveChatMessage(
        accessToken: String,
        streamId: String,
        senderId: String,
        body: String,
        type: LiveChatType,
        usersById: Map<String, CreatorUser>,
    ): Result<LiveStreamChatMessage> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("stream_id", streamId)
                .put("sender_id", senderId)
                .put("body", body.trim().take(500))
                .put("message_type", type.name)
            val req = client.restBuilder(accessToken, "live_stream_chat")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            val arr = JSONArray(client.executeRaw(req))
            SupabasePlatformParsers.parseLiveChat(arr.getJSONObject(0), usersById)
        }
    }

    suspend fun fetchLiveChat(
        accessToken: String,
        streamId: String,
        usersById: Map<String, CreatorUser>,
    ): Result<List<LiveStreamChatMessage>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(
                client.getRest(accessToken, "live_stream_chat?stream_id=eq.${client.enc(streamId)}&select=*&order=created_at.asc&limit=200")
            )
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabasePlatformParsers.parseLiveChat(arr.getJSONObject(i), usersById))
                }
            }
        }
    }

    suspend fun banOrMuteLiveViewer(
        accessToken: String,
        streamId: String,
        targetUserId: String,
        bannedBy: String,
        isMutedOnly: Boolean,
        reason: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("stream_id", streamId)
                .put("user_id", targetUserId)
                .put("is_muted_only", isMutedOnly)
                .put("banned_by", bannedBy)
                .put("reason", reason.take(200))
            val req = client.restBuilder(accessToken, "live_stream_bans")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req)
            Unit
        }
    }

    suspend fun fetchPlatformSettings(accessToken: String): Result<MonetizationSettings> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(client.getRest(accessToken, "platform_settings?id=eq.1&select=*"))
            if (arr.length() > 0) SupabasePlatformParsers.parsePlatformSettings(arr.getJSONObject(0)) else MonetizationSettings()
        }
    }

    suspend fun updatePlatformSettings(accessToken: String, settings: MonetizationSettings): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject()
                    .put("min_followers", settings.minFollowers)
                    .put("min_likes", settings.minLikes)
                    .put("min_watch_minutes", settings.minWatchMinutes)
                    .put("require_verified", settings.requireVerified)
                    .put("platform_commission_percent", settings.platformCommissionPercent)
                    .put("min_withdrawal_usd", settings.minWithdrawalUsd)
                    .put("eligible_countries", JSONArray(settings.eligibleCountries))
                    .put("updated_at", SupabaseParsers.isoNowUtc())
                val req = client.restBuilder(accessToken, "platform_settings?id=eq.1")
                    .patch(payload.toString().toRequestBody(client.jsonMediaType))
                    .build()
                client.executeRaw(req)
                Unit
            }
        }

    suspend fun fetchMonetizationApplications(
        accessToken: String,
        usersById: Map<String, CreatorUser>,
    ): Result<List<MonetizationApplication>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(client.getRest(accessToken, "monetization_applications?select=*&order=created_at.desc"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabasePlatformParsers.parseMonetizationApplication(arr.getJSONObject(i), usersById))
                }
            }
        }
    }

    suspend fun submitMonetizationApplication(
        accessToken: String,
        userId: String,
        countryCode: String,
        followers: Int,
        likes: Int,
        watchMinutes: Int,
        usersById: Map<String, CreatorUser>,
    ): Result<MonetizationApplication> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("user_id", userId)
                .put("country_code", countryCode.uppercase())
                .put("followers_at_apply", followers)
                .put("likes_at_apply", likes)
                .put("watch_minutes_at_apply", watchMinutes)
                .put("policy_accepted", true)
                .put("age_18_confirmed", true)
            val req = client.restBuilder(accessToken, "monetization_applications")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            val arr = JSONArray(client.executeRaw(req))
            SupabasePlatformParsers.parseMonetizationApplication(arr.getJSONObject(0), usersById)
        }
    }

    suspend fun reviewMonetizationApplication(
        accessToken: String,
        applicationId: String,
        reviewerId: String,
        approved: Boolean,
        note: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("status", if (approved) "APPROVED" else "REJECTED")
                .put("reviewer_note", note.trim().take(300))
                .put("reviewed_by", reviewerId)
                .put("updated_at", SupabaseParsers.isoNowUtc())
            val req = client.restBuilder(accessToken, "monetization_applications?id=eq.${client.enc(applicationId)}")
                .patch(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req)
            Unit
        }
    }

    suspend fun fetchGiftTransactions(
        accessToken: String,
        usersById: Map<String, CreatorUser>,
    ): Result<List<GiftTransaction>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(client.getRest(accessToken, "gift_transactions?select=*&order=created_at.desc&limit=100"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabasePlatformParsers.parseGiftTransaction(arr.getJSONObject(i), usersById))
                }
            }
        }
    }

    suspend fun createPendingGiftTransaction(
        accessToken: String,
        senderId: String,
        creatorId: String,
        streamId: String?,
        postId: String?,
        giftCode: String,
        giftName: String,
        grossUsd: Double,
        feeUsd: Double,
        netUsd: Double,
        provider: String,
        usersById: Map<String, CreatorUser>,
    ): Result<GiftTransaction> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("sender_id", senderId)
                .put("creator_id", creatorId)
                .put("gift_code", giftCode)
                .put("gift_name", giftName)
                .put("gross_amount_usd", grossUsd)
                .put("platform_fee_usd", feeUsd)
                .put("creator_net_usd", netUsd)
                .put("payment_provider", provider)
                .apply {
                    if (!streamId.isNullOrBlank()) put("stream_id", streamId)
                    if (!postId.isNullOrBlank()) put("post_id", postId)
                }
            val req = client.restBuilder(accessToken, "gift_transactions")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            val arr = JSONArray(client.executeRaw(req))
            SupabasePlatformParsers.parseGiftTransaction(arr.getJSONObject(0), usersById)
        }
    }

    suspend fun updateGiftStatusAdmin(
        accessToken: String,
        transactionId: String,
        status: TransactionPaymentStatus,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("payment_status", status.name)
            val req = client.restBuilder(accessToken, "gift_transactions?id=eq.${client.enc(transactionId)}")
                .patch(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req)
            Unit
        }
    }

    suspend fun fetchPayoutMethods(accessToken: String): Result<List<PayoutMethodRecord>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(client.getRest(accessToken, "payout_methods?select=*&order=created_at.desc"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabasePlatformParsers.parsePayoutMethod(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun addPayoutMethod(
        accessToken: String,
        method: PayoutMethodRecord,
    ): Result<PayoutMethodRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("user_id", method.userId)
                .put("country_code", method.countryCode)
                .put("currency_code", method.currencyCode)
                .put("rail_type", method.railType.name)
                .put("account_holder_name", method.accountHolderName)
                .put("masked_destination", method.maskedDestination)
                .put("kyc_age_confirmed", method.kycAgeConfirmed)
            val req = client.restBuilder(accessToken, "payout_methods")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            val arr = JSONArray(client.executeRaw(req))
            SupabasePlatformParsers.parsePayoutMethod(arr.getJSONObject(0))
        }
    }

    suspend fun fetchWithdrawals(
        accessToken: String,
        usersById: Map<String, CreatorUser>,
        methodsById: Map<String, PayoutMethodRecord>,
    ): Result<List<WithdrawalRequestRecord>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(client.getRest(accessToken, "withdrawal_requests?select=*&order=created_at.desc"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabasePlatformParsers.parseWithdrawalRequest(arr.getJSONObject(i), usersById, methodsById))
                }
            }
        }
    }

    suspend fun submitWithdrawalRequest(
        accessToken: String,
        creatorId: String,
        payoutMethod: PayoutMethodRecord,
        amountUsd: Double,
        usersById: Map<String, CreatorUser>,
    ): Result<WithdrawalRequestRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("creator_id", creatorId)
                .put("payout_method_id", payoutMethod.id)
                .put("amount_usd", amountUsd)
                .put("currency_code", payoutMethod.currencyCode)
            val req = client.restBuilder(accessToken, "withdrawal_requests")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            val arr = JSONArray(client.executeRaw(req))
            SupabasePlatformParsers.parseWithdrawalRequest(
                arr.getJSONObject(0),
                usersById,
                mapOf(payoutMethod.id to payoutMethod),
            )
        }
    }

    suspend fun processWithdrawalViaEdge(
        accessToken: String,
        withdrawalId: String,
        endpointOverride: String? = null,
    ): Result<Pair<Boolean, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = endpointOverride ?: LiveKitEndpointResolver.resolvePaymentEndpoint(supabaseUrl = client.baseUrl)
            require(endpoint.startsWith("https://") || (endpointOverride != null && endpoint.startsWith("http://127.0.0.1"))) {
                "Payment Processor Edge Function endpoint is not configured."
            }
            val body = JSONObject()
                .put("action", "process_withdrawal")
                .put("withdrawal_id", withdrawalId)
            val req = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(body.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                val ok = res.isSuccessful && (json?.optBoolean("ok", false) == true)
                val msg = if (ok) {
                    "Disbursed via gateway (${json?.optString("gatewayReference").orEmpty()})"
                } else {
                    json?.optString("error").orEmpty().ifBlank { "Gateway returned HTTP ${res.code}" }
                }
                ok to msg
            }
        }
    }

    suspend fun insertAuditLog(
        accessToken: String,
        adminId: String,
        actionType: String,
        targetType: String,
        targetId: String,
        details: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("admin_id", adminId)
                .put("action_type", actionType)
                .put("target_type", targetType)
                .put("target_id", targetId)
                .put("details", details.take(400))
            val req = client.restBuilder(accessToken, "admin_audit_logs")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req)
            Unit
        }
    }

    suspend fun fetchAuditLogs(accessToken: String, usersById: Map<String, CreatorUser>): Result<List<AdminAuditLogEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray(client.getRest(accessToken, "admin_audit_logs?select=*&order=created_at.desc&limit=80"))
                buildList {
                    for (i in 0 until arr.length()) {
                        add(SupabasePlatformParsers.parseAuditLog(arr.getJSONObject(i), usersById))
                    }
                }
            }
        }

    suspend fun submitAppeal(
        accessToken: String,
        appellantId: String,
        category: AppealCategory,
        referenceId: String,
        statement: String,
        usersById: Map<String, CreatorUser>,
    ): Result<ModerationAppeal> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("appellant_id", appellantId)
                .put("category", category.name)
                .put("reference_id", referenceId.take(80))
                .put("statement", statement.trim().take(1500))
            val req = client.restBuilder(accessToken, "moderation_appeals")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            val arr = JSONArray(client.executeRaw(req))
            SupabasePlatformParsers.parseAppeal(arr.getJSONObject(0), usersById)
        }
    }

    suspend fun fetchAppeals(accessToken: String, usersById: Map<String, CreatorUser>): Result<List<ModerationAppeal>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray(client.getRest(accessToken, "moderation_appeals?select=*&order=created_at.desc&limit=60"))
                buildList {
                    for (i in 0 until arr.length()) {
                        add(SupabasePlatformParsers.parseAppeal(arr.getJSONObject(i), usersById))
                    }
                }
            }
        }

    suspend fun resolveAppeal(
        accessToken: String,
        appealId: String,
        approved: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("status", if (approved) "APPROVED" else "REJECTED")
            val req = client.restBuilder(accessToken, "moderation_appeals?id=eq.${client.enc(appealId)}")
                .patch(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req)
            Unit
        }
    }

    suspend fun updateReportStatusAdmin(
        accessToken: String,
        reportId: String,
        status: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("status", status)
            val req = client.restBuilder(accessToken, "reports?id=eq.${client.enc(reportId)}")
                .patch(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req)
            Unit
        }
    }

    suspend fun updatePostStatusAdmin(
        accessToken: String,
        postId: String,
        status: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("status", status)
            val req = client.restBuilder(accessToken, "posts?id=eq.${client.enc(postId)}")
                .patch(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req)
            Unit
        }
    }

    suspend fun updateProfileModerationAdmin(
        accessToken: String,
        userId: String,
        isSuspended: Boolean? = null,
        isVerified: Boolean? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                if (isSuspended != null) put("is_suspended", isSuspended)
                if (isVerified != null) put("is_verified", isVerified)
            }
            if (payload.length() == 0) return@runCatching
            val req = client.restBuilder(accessToken, "profiles?id=eq.${client.enc(userId)}")
                .patch(payload.toString().toRequestBody(client.jsonMediaType))
                .build()
            client.executeRaw(req)
            Unit
        }
    }
}
