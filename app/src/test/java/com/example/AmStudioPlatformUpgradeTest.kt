package com.example

import com.example.data.DemoStudioRepository
import com.example.data.supabase.SupabasePlatformParsers
import com.example.data.supabase.SupabaseRealtimeEvent
import com.example.data.supabase.SupabaseRealtimeParser
import com.example.model.AppealCategory
import com.example.model.CreatorUser
import com.example.model.GiftTransaction
import com.example.model.LiveChatType
import com.example.model.LiveStreamSession
import com.example.model.LiveStreamStatus
import com.example.model.MonetizationApplicationStatus
import com.example.model.MonetizationSettings
import com.example.model.PayoutMethodRecord
import com.example.model.PayoutRailType
import com.example.model.TransactionPaymentStatus
import com.example.model.UserRole
import com.example.model.VideoPost
import com.example.model.WithdrawalRequestRecord
import com.example.model.WithdrawalStatus
import com.example.monetization.MonetizationAndPaymentEngine
import com.example.policies.PlatformPoliciesCatalog
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmStudioPlatformUpgradeTest {

    private fun sampleUser(
        id: String = "u1",
        followers: Int = 1500,
        verified: Boolean = true,
        suspended: Boolean = false,
    ) = CreatorUser(
        id = id,
        handle = "@creator.pk",
        displayName = "Ali Studio",
        bio = "Filmmaker & musician",
        avatarRes = 0,
        followersCount = followers,
        followingCount = 120,
        postsCount = 5,
        isVerified = verified,
        isSuspended = suspended,
        role = UserRole.CREATOR,
    )

    private fun samplePost(
        id: String = "p1",
        authorId: String = "u1",
        likes: Int = 12_000,
        views: Int = 45_000,
        comments: Int = 300,
        shares: Int = 150,
    ) = VideoPost(
        id = id,
        authorId = authorId,
        authorHandle = "@creator.pk",
        authorName = "Ali Studio",
        authorAvatarRes = 0,
        authorVerified = true,
        caption = "Studio session",
        tags = listOf("studio"),
        mediaRes = 0,
        isVideo = true,
        durationSec = 30,
        musicTitle = "Original Sound",
        musicTrackId = "t1",
        filterStyle = "Noir",
        likesCount = likes,
        commentsCount = comments,
        sharesCount = shares,
        viewsCount = views,
        createdAtLabel = "1h",
    )

    @Test
    fun `demo wallet starts with zero fabricated demo earnings`() {
        val repo = DemoStudioRepository()
        val wallet = repo.walletSummary.value
        assertEquals(0.0, wallet.demoBalanceUsd, 0.001)
        assertEquals(0.0, wallet.estimatedMonthlyDemoUsd, 0.001)
        assertEquals(0, wallet.qualifiedViews)
    }

    @Test
    fun `monetization eligibility enforces followers likes watch time verification country and clean policy`() {
        val settings = MonetizationSettings()
        val watchMap = mapOf("p1" to 4000 * 60)

        // Eligible creator in Pakistan
        val eligibleReport = MonetizationAndPaymentEngine.evaluateEligibility(
            user = sampleUser(followers = 1250, verified = true, suspended = false),
            userPosts = listOf(samplePost(likes = 10_500)),
            watchSecondsByPost = watchMap,
            countryCode = "PK",
            hasUnresolvedPolicyViolations = false,
            settings = settings,
        )
        assertTrue(eligibleReport.isEligible)

        // Below 1000 followers -> ineligible
        val lowFollowers = MonetizationAndPaymentEngine.evaluateEligibility(
            user = sampleUser(followers = 999, verified = true),
            userPosts = listOf(samplePost(likes = 12_000)),
            watchSecondsByPost = watchMap,
            countryCode = "US",
            hasUnresolvedPolicyViolations = false,
            settings = settings,
        )
        assertFalse(lowFollowers.isEligible)

        // Below 10000 likes -> ineligible
        val lowLikes = MonetizationAndPaymentEngine.evaluateEligibility(
            user = sampleUser(followers = 2000, verified = true),
            userPosts = listOf(samplePost(likes = 9999)),
            watchSecondsByPost = watchMap,
            countryCode = "US",
            hasUnresolvedPolicyViolations = false,
            settings = settings,
        )
        assertFalse(lowLikes.isEligible)

        // Below 3600 watch minutes -> ineligible
        val lowWatch = MonetizationAndPaymentEngine.evaluateEligibility(
            user = sampleUser(followers = 2000, verified = true),
            userPosts = listOf(samplePost(likes = 12_000)),
            watchSecondsByPost = mapOf("p1" to 3599 * 60),
            countryCode = "PK",
            hasUnresolvedPolicyViolations = false,
            settings = settings,
        )
        assertFalse(lowWatch.isEligible)

        // Unverified or policy violation -> ineligible
        val policyFlagged = MonetizationAndPaymentEngine.evaluateEligibility(
            user = sampleUser(followers = 2000, verified = true),
            userPosts = listOf(samplePost(likes = 12_000)),
            watchSecondsByPost = watchMap,
            countryCode = "PK",
            hasUnresolvedPolicyViolations = true,
            settings = settings,
        )
        assertFalse(policyFlagged.isEligible)
    }

    @Test
    fun `analytics and commission split compute genuine creator net balance without fake amounts`() {
        val split = MonetizationAndPaymentEngine.splitGiftCommission(grossUsd = 100.0, commissionPercent = 30.0)
        assertEquals(30.0, split.platformFeeUsd, 0.001)
        assertEquals(70.0, split.creatorNetUsd, 0.001)

        val user = sampleUser()
        val gifts = listOf(
            GiftTransaction(
                id = "g1", senderId = "u2", senderName = "Fan", creatorId = "u1", creatorName = "Ali",
                streamId = null, postId = "p1", giftCode = "DIAMOND_CROWN", giftName = "Crown",
                grossAmountUsd = 100.0, platformFeeUsd = 30.0, creatorNetUsd = 70.0,
                paymentProvider = "STRIPE_CONNECT", paymentStatus = TransactionPaymentStatus.CONFIRMED,
            ),
            GiftTransaction(
                id = "g2", senderId = "u3", senderName = "Fan2", creatorId = "u1", creatorName = "Ali",
                streamId = null, postId = "p1", giftCode = "STUDIO_STAR", giftName = "Star",
                grossAmountUsd = 50.0, platformFeeUsd = 15.0, creatorNetUsd = 35.0,
                paymentProvider = "PAYPAL", paymentStatus = TransactionPaymentStatus.PENDING,
            ),
            GiftTransaction(
                id = "g3", senderId = "u4", senderName = "Fan3", creatorId = "u1", creatorName = "Ali",
                streamId = null, postId = "p1", giftCode = "NEON_MIC", giftName = "Mic",
                grossAmountUsd = 10.0, platformFeeUsd = 3.0, creatorNetUsd = 7.0,
                paymentProvider = "JAZZCASH", paymentStatus = TransactionPaymentStatus.REFUNDED,
            ),
        )
        val withdrawals = listOf(
            WithdrawalRequestRecord(
                id = "w1", creatorId = "u1", creatorName = "Ali", creatorHandle = "@creator.pk",
                payoutMethodId = "pm1", railLabel = "JazzCash", maskedDestination = "03XX-***-4567",
                amountUsd = 30.0, currencyCode = "PKR", status = WithdrawalStatus.PAID,
            ),
            WithdrawalRequestRecord(
                id = "w2", creatorId = "u1", creatorName = "Ali", creatorHandle = "@creator.pk",
                payoutMethodId = "pm1", railLabel = "JazzCash", maskedDestination = "03XX-***-4567",
                amountUsd = 10.0, currencyCode = "PKR", status = WithdrawalStatus.PENDING_ADMIN,
            ),
        )

        val summary = MonetizationAndPaymentEngine.computeAnalytics(
            user = user,
            userPosts = listOf(samplePost(likes = 100, views = 1000, comments = 30, shares = 20)),
            userTracks = emptyList(),
            userStreams = listOf(
                LiveStreamSession("s1", "u1", "Ali", "@creator.pk", true, "Live Mix", "Music", "room1", LiveStreamStatus.ENDED, 10, false, "NONE", "1d")
            ),
            watchSecondsByPost = mapOf("p1" to 600),
            giftTransactions = gifts,
            withdrawals = withdrawals,
        )

        assertEquals(70.0, summary.confirmedGiftEarningsUsd, 0.001)
        assertEquals(50.0, summary.pendingGiftVolumeUsd, 0.001)
        assertEquals(10.0, summary.refundedVolumeUsd, 0.001)
        assertEquals(30.0, summary.withdrawnPaidUsd, 0.001)
        assertEquals(10.0, summary.pendingWithdrawalUsd, 0.001)
        // 70 confirmed - 30 paid - 10 pending = 30 available
        assertEquals(30.0, summary.availableCreatorBalanceUsd, 0.001)
        assertEquals(10, summary.totalWatchMinutes)
        assertEquals(15.0, summary.engagementRatePercent, 0.05)

        val csv = MonetizationAndPaymentEngine.formatMonthlyCsvReport(summary.monthlyReports)
        assertTrue(csv.contains("Cycle,Views,WatchMinutes,ConfirmedNetUSD,PaidOutUSD"))
        assertTrue(csv.contains("Current Cycle,1000,10,70.00,30.00"))
    }

    @Test
    fun `fraud detection blocks self gifting and high velocity bursts`() {
        val selfErr = MonetizationAndPaymentEngine.detectGiftFraud("u1", "u1", 0)
        assertNotNull(selfErr)

        val velocityErr = MonetizationAndPaymentEngine.detectGiftFraud("u1", "u2", 20)
        assertNotNull(velocityErr)

        assertNull(MonetizationAndPaymentEngine.detectGiftFraud("u1", "u2", 3))
    }

    @Test
    fun `pakistan and international payout validation masks destinations and rejects PINs or OTPs`() {
        val jazzCashOk = MonetizationAndPaymentEngine.validateAndMaskPayoutMethod(
            userId = "u1",
            countryCode = "PK",
            rail = PayoutRailType.JAZZCASH,
            accountHolderName = "Ali Raza",
            destinationInput = "0300-1234567",
            kycAgeConfirmed = true,
        )
        assertTrue(jazzCashOk.isSuccess)
        assertEquals("03XX-***-4567", jazzCashOk.getOrThrow().maskedDestination)
        assertEquals("PKR", jazzCashOk.getOrThrow().currencyCode)

        val pkIbanOk = MonetizationAndPaymentEngine.validateAndMaskPayoutMethod(
            userId = "u1",
            countryCode = "PK",
            rail = PayoutRailType.PK_BANK_TRANSFER,
            accountHolderName = "Ali Raza",
            destinationInput = "PK36SCBL0000001123456702",
            kycAgeConfirmed = true,
        )
        assertTrue(pkIbanOk.isSuccess)
        assertTrue(pkIbanOk.getOrThrow().maskedDestination.startsWith("PK36"))
        assertTrue(pkIbanOk.getOrThrow().maskedDestination.endsWith("6702"))

        // Reject PIN / MPIN / OTP / password leakage
        val pinLeak = MonetizationAndPaymentEngine.validateAndMaskPayoutMethod(
            userId = "u1",
            countryCode = "PK",
            rail = PayoutRailType.EASYPAISA,
            accountHolderName = "Ali MPIN 1234",
            destinationInput = "03001234567",
            kycAgeConfirmed = true,
        )
        assertTrue(pinLeak.isFailure)

        // Require 18+ KYC
        val noKyc = MonetizationAndPaymentEngine.validateAndMaskPayoutMethod(
            userId = "u1",
            countryCode = "US",
            rail = PayoutRailType.STRIPE_CONNECT,
            accountHolderName = "Alex Mercer",
            destinationInput = "acct_1234567890",
            kycAgeConfirmed = false,
        )
        assertTrue(noKyc.isFailure)

        val stripeOk = MonetizationAndPaymentEngine.validateAndMaskPayoutMethod(
            userId = "u1",
            countryCode = "US",
            rail = PayoutRailType.STRIPE_CONNECT,
            accountHolderName = "Alex Mercer",
            destinationInput = "acct_1234567890",
            kycAgeConfirmed = true,
        )
        assertTrue(stripeOk.isSuccess)

        val paypalOk = MonetizationAndPaymentEngine.validateAndMaskPayoutMethod(
            userId = "u1",
            countryCode = "GB",
            rail = PayoutRailType.PAYPAL,
            accountHolderName = "Alex Mercer",
            destinationInput = "creator@example.com",
            kycAgeConfirmed = true,
        )
        assertTrue(paypalOk.isSuccess)
    }

    @Test
    fun `withdrawal validation enforces minimum threshold and available balance`() {
        val method = PayoutMethodRecord(
            id = "pm1",
            userId = "u1",
            countryCode = "PK",
            currencyCode = "PKR",
            railType = PayoutRailType.JAZZCASH,
            accountHolderName = "Ali",
            maskedDestination = "03XX-***-4567",
            kycAgeConfirmed = true,
            isVerified = true,
        )
        val settings = MonetizationSettings(minWithdrawalUsd = 25.0)

        assertNotNull(MonetizationAndPaymentEngine.validateWithdrawalRequest(10.0, 100.0, method, settings))
        assertNotNull(MonetizationAndPaymentEngine.validateWithdrawalRequest(150.0, 100.0, method, settings))
        assertNull(MonetizationAndPaymentEngine.validateWithdrawalRequest(50.0, 100.0, method, settings))
    }

    @Test
    fun `platform policies catalog exposes all 12 legal and safety sections`() {
        val ids = PlatformPoliciesCatalog.allSections.map { it.id }
        assertEquals(12, ids.size)
        assertTrue(ids.containsAll(listOf("tos", "privacy", "community", "copyright", "music_licensing", "monetization", "payment", "refund", "live_rules", "creator_safety", "age", "appeals")))
    }

    @Test
    fun `supabase platform and realtime parsers handle live streams gifts withdrawals and appeals`() {
        val users = mapOf("u1" to sampleUser("u1"), "u2" to sampleUser("u2"))

        val streamJson = JSONObject()
            .put("id", "live_1")
            .put("host_id", "u1")
            .put("title", "Acoustic Late Night")
            .put("category", "Music")
            .put("room_name", "am_live_u1")
            .put("status", "LIVE")
            .put("viewer_count", 42)
            .put("recording_permitted", true)
            .put("recording_status", "RECORDING")
        val stream = SupabasePlatformParsers.parseLiveStream(streamJson, users)
        assertEquals("live_1", stream.id)
        assertEquals(LiveStreamStatus.LIVE, stream.status)
        assertEquals(42, stream.viewerCount)
        assertTrue(stream.recordingPermitted)

        val chatJson = JSONObject()
            .put("id", "lc_1")
            .put("stream_id", "live_1")
            .put("sender_id", "u2")
            .put("body", "Amazing set!")
            .put("message_type", "CHAT")
        val chat = SupabasePlatformParsers.parseLiveChat(chatJson, users)
        assertEquals(LiveChatType.CHAT, chat.type)
        assertEquals("Amazing set!", chat.text)

        val settingsJson = JSONObject()
            .put("min_followers", 1500)
            .put("min_likes", 12000)
            .put("min_watch_minutes", 4000)
            .put("require_verified", true)
            .put("platform_commission_percent", 25.0)
            .put("min_withdrawal_usd", 30.0)
            .put("eligible_countries", JSONArray().put("PK").put("US"))
        val parsedSettings = SupabasePlatformParsers.parsePlatformSettings(settingsJson)
        assertEquals(1500, parsedSettings.minFollowers)
        assertEquals(25.0, parsedSettings.platformCommissionPercent, 0.001)
        assertEquals(listOf("PK", "US"), parsedSettings.eligibleCountries)

        val appJson = JSONObject()
            .put("id", "ma_1")
            .put("user_id", "u1")
            .put("country_code", "PK")
            .put("followers_at_apply", 1500)
            .put("likes_at_apply", 12000)
            .put("watch_minutes_at_apply", 4000)
            .put("policy_accepted", true)
            .put("age_18_confirmed", true)
            .put("status", "APPROVED")
        val parsedApp = SupabasePlatformParsers.parseMonetizationApplication(appJson, users)
        assertEquals(MonetizationApplicationStatus.APPROVED, parsedApp.status)

        val giftJson = JSONObject()
            .put("id", "gf_1")
            .put("sender_id", "u2")
            .put("creator_id", "u1")
            .put("gift_code", "NEON_MIC")
            .put("gift_name", "Neon Studio Mic")
            .put("gross_amount_usd", 9.99)
            .put("platform_fee_usd", 3.00)
            .put("creator_net_usd", 6.99)
            .put("payment_provider", "JAZZCASH")
            .put("payment_status", "CONFIRMED")
        val parsedGift = SupabasePlatformParsers.parseGiftTransaction(giftJson, users)
        assertEquals(TransactionPaymentStatus.CONFIRMED, parsedGift.paymentStatus)
        assertEquals(6.99, parsedGift.creatorNetUsd, 0.001)

        val pmJson = JSONObject()
            .put("id", "pm_1")
            .put("user_id", "u1")
            .put("country_code", "PK")
            .put("currency_code", "PKR")
            .put("rail_type", "JAZZCASH")
            .put("account_holder_name", "Ali Raza")
            .put("masked_destination", "03XX-***-4567")
            .put("kyc_age_confirmed", true)
            .put("is_verified", true)
        val parsedPm = SupabasePlatformParsers.parsePayoutMethod(pmJson)
        assertEquals(PayoutRailType.JAZZCASH, parsedPm.railType)

        val wdJson = JSONObject()
            .put("id", "wd_1")
            .put("creator_id", "u1")
            .put("payout_method_id", "pm_1")
            .put("amount_usd", 50.0)
            .put("currency_code", "PKR")
            .put("status", "PAID")
        val parsedWd = SupabasePlatformParsers.parseWithdrawalRequest(wdJson, users, mapOf("pm_1" to parsedPm))
        assertEquals(WithdrawalStatus.PAID, parsedWd.status)
        assertEquals("03XX-***-4567", parsedWd.maskedDestination)

        val appealJson = JSONObject()
            .put("id", "ap_1")
            .put("appellant_id", "u1")
            .put("category", "COPYRIGHT")
            .put("reference_id", "post_4")
            .put("statement", "I hold original master rights.")
            .put("status", "PENDING")
        val parsedAppeal = SupabasePlatformParsers.parseAppeal(appealJson, users)
        assertEquals(AppealCategory.COPYRIGHT, parsedAppeal.category)

        // Realtime CDC events
        val rtLive = SupabaseRealtimeParser.parsePostgresOrBroadcastEvent(
            JSONObject()
                .put("event", "postgres_changes")
                .put(
                    "payload",
                    JSONObject().put(
                        "data",
                        JSONObject()
                            .put("table", "live_streams")
                            .put("type", "INSERT")
                            .put("record", streamJson)
                    )
                )
        )
        assertTrue(rtLive is SupabaseRealtimeEvent.LiveStreamUpserted)

        val rtChat = SupabaseRealtimeParser.parsePostgresOrBroadcastEvent(
            JSONObject()
                .put("event", "postgres_changes")
                .put(
                    "payload",
                    JSONObject().put(
                        "data",
                        JSONObject()
                            .put("table", "live_stream_chat")
                            .put("type", "INSERT")
                            .put("record", chatJson)
                    )
                )
        )
        assertTrue(rtChat is SupabaseRealtimeEvent.LiveChatInserted)

        val rtGift = SupabaseRealtimeParser.parsePostgresOrBroadcastEvent(
            JSONObject()
                .put("event", "postgres_changes")
                .put(
                    "payload",
                    JSONObject().put(
                        "data",
                        JSONObject()
                            .put("table", "gift_transactions")
                            .put("type", "UPDATE")
                            .put("record", giftJson)
                    )
                )
        )
        assertTrue(rtGift is SupabaseRealtimeEvent.GiftTransactionUpserted)

        val rtWd = SupabaseRealtimeParser.parsePostgresOrBroadcastEvent(
            JSONObject()
                .put("event", "postgres_changes")
                .put(
                    "payload",
                    JSONObject().put(
                        "data",
                        JSONObject()
                            .put("table", "withdrawal_requests")
                            .put("type", "UPDATE")
                            .put("record", wdJson)
                    )
                )
        )
        assertTrue(rtWd is SupabaseRealtimeEvent.WithdrawalUpserted)
    }
}
