package com.example.monetization

import com.example.model.CreatorAnalyticsSummary
import com.example.model.CreatorUser
import com.example.model.GiftTransaction
import com.example.model.LiveStreamSession
import com.example.model.MonetizationEligibilityReport
import com.example.model.MonetizationSettings
import com.example.model.MonthlyReportRow
import com.example.model.MusicTrack
import com.example.model.PayoutCountryOption
import com.example.model.PayoutMethodRecord
import com.example.model.PayoutRailType
import com.example.model.TransactionPaymentStatus
import com.example.model.VideoPost
import com.example.model.VirtualGiftItem
import com.example.model.WithdrawalRequestRecord
import com.example.model.WithdrawalStatus
import kotlin.math.roundToInt

data class CommissionSplit(
    val grossUsd: Double,
    val platformFeeUsd: Double,
    val creatorNetUsd: Double,
)

object MonetizationAndPaymentEngine {

    val SUPPORTED_PAYOUT_COUNTRIES: List<PayoutCountryOption> = listOf(
        PayoutCountryOption(
            code = "PK",
            name = "Pakistan",
            currency = "PKR",
            supportedRails = listOf(
                PayoutRailType.JAZZCASH,
                PayoutRailType.EASYPAISA,
                PayoutRailType.PK_BANK_TRANSFER,
            ),
        ),
        PayoutCountryOption(
            code = "US",
            name = "United States",
            currency = "USD",
            supportedRails = listOf(PayoutRailType.STRIPE_CONNECT, PayoutRailType.PAYPAL, PayoutRailType.INTL_BANK_TRANSFER),
        ),
        PayoutCountryOption(
            code = "GB",
            name = "United Kingdom",
            currency = "GBP",
            supportedRails = listOf(PayoutRailType.STRIPE_CONNECT, PayoutRailType.PAYPAL, PayoutRailType.INTL_BANK_TRANSFER),
        ),
        PayoutCountryOption(
            code = "CA",
            name = "Canada",
            currency = "CAD",
            supportedRails = listOf(PayoutRailType.STRIPE_CONNECT, PayoutRailType.PAYPAL, PayoutRailType.INTL_BANK_TRANSFER),
        ),
        PayoutCountryOption(
            code = "AE",
            name = "United Arab Emirates",
            currency = "AED",
            supportedRails = listOf(PayoutRailType.PAYPAL, PayoutRailType.INTL_BANK_TRANSFER),
        ),
        PayoutCountryOption(
            code = "SA",
            name = "Saudi Arabia",
            currency = "SAR",
            supportedRails = listOf(PayoutRailType.INTL_BANK_TRANSFER),
        ),
        PayoutCountryOption(
            code = "AU",
            name = "Australia",
            currency = "AUD",
            supportedRails = listOf(PayoutRailType.STRIPE_CONNECT, PayoutRailType.PAYPAL, PayoutRailType.INTL_BANK_TRANSFER),
        ),
        PayoutCountryOption(
            code = "DE",
            name = "Germany",
            currency = "EUR",
            supportedRails = listOf(PayoutRailType.STRIPE_CONNECT, PayoutRailType.PAYPAL, PayoutRailType.INTL_BANK_TRANSFER),
        ),
        PayoutCountryOption(
            code = "FR",
            name = "France",
            currency = "EUR",
            supportedRails = listOf(PayoutRailType.STRIPE_CONNECT, PayoutRailType.PAYPAL, PayoutRailType.INTL_BANK_TRANSFER),
        ),
        PayoutCountryOption(
            code = "JP",
            name = "Japan",
            currency = "JPY",
            supportedRails = listOf(PayoutRailType.STRIPE_CONNECT, PayoutRailType.PAYPAL, PayoutRailType.INTL_BANK_TRANSFER),
        ),
        PayoutCountryOption(
            code = "KR",
            name = "South Korea",
            currency = "KRW",
            supportedRails = listOf(PayoutRailType.PAYPAL, PayoutRailType.INTL_BANK_TRANSFER),
        ),
    )

    val VIRTUAL_GIFT_CATALOG: List<VirtualGiftItem> = listOf(
        VirtualGiftItem("STUDIO_STAR", "Studio Star", 1.99, "1.99 USD"),
        VirtualGiftItem("BLUE_FLAME", "Electric Blue Flame", 4.99, "4.99 USD"),
        VirtualGiftItem("NEON_MIC", "Neon Studio Mic", 9.99, "9.99 USD"),
        VirtualGiftItem("DIAMOND_CROWN", "Purple Diamond Crown", 24.99, "24.99 USD"),
    )

    private val pkMobileRegex = Regex("^03\\d{9}$")
    private val pkIbanRegex = Regex("^PK\\d{2}[A-Z0-9]{20}$")
    private val stripeAcctRegex = Regex("^acct_[A-Za-z0-9]{8,}$")
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val sensitiveCredentialPattern = Regex("\\b(pin|mpin|otp|cvv|passcode|password)\\b", RegexOption.IGNORE_CASE)

    fun findCountry(countryCode: String): PayoutCountryOption {
        val clean = countryCode.trim().uppercase()
        return SUPPORTED_PAYOUT_COUNTRIES.find { it.code == clean } ?: SUPPORTED_PAYOUT_COUNTRIES.first()
    }

    fun evaluateEligibility(
        user: CreatorUser,
        userPosts: List<VideoPost>,
        watchSecondsByPost: Map<String, Int>,
        countryCode: String,
        hasUnresolvedPolicyViolations: Boolean,
        settings: MonetizationSettings,
    ): MonetizationEligibilityReport {
        val ownPosts = userPosts.filter { it.authorId == user.id }
        val totalLikes = ownPosts.sumOf { it.likesCount.coerceAtLeast(0) }
        val totalWatchSeconds = ownPosts.sumOf { post -> watchSecondsByPost[post.id] ?: 0 }
        val watchMinutes = totalWatchSeconds / 60
        val cleanCountry = countryCode.trim().uppercase()
        val countryEligible = cleanCountry in settings.eligibleCountries.map { it.uppercase() }
        return MonetizationEligibilityReport(
            followersCount = user.followersCount.coerceAtLeast(0),
            minFollowers = settings.minFollowers,
            likesCount = totalLikes,
            minLikes = settings.minLikes,
            watchMinutes = watchMinutes.coerceAtLeast(0),
            minWatchMinutes = settings.minWatchMinutes,
            isVerified = user.isVerified,
            requireVerified = settings.requireVerified,
            countryCode = cleanCountry,
            isCountryEligible = countryEligible,
            isPolicyClean = !user.isSuspended && !hasUnresolvedPolicyViolations,
        )
    }

    fun computeAnalytics(
        user: CreatorUser,
        userPosts: List<VideoPost>,
        userTracks: List<MusicTrack>,
        userStreams: List<LiveStreamSession>,
        watchSecondsByPost: Map<String, Int>,
        giftTransactions: List<GiftTransaction>,
        withdrawals: List<WithdrawalRequestRecord>,
    ): CreatorAnalyticsSummary {
        val ownPosts = userPosts.filter { it.authorId == user.id }
        val ownTracks = userTracks.filter {
            it.uploaderId == user.id || it.artist.equals(user.displayName, ignoreCase = true)
        }
        val ownStreams = userStreams.filter { it.hostId == user.id }
        val totalLikes = ownPosts.sumOf { it.likesCount.coerceAtLeast(0) }
        val totalViews = ownPosts.sumOf { it.viewsCount.coerceAtLeast(0) }
        val totalComments = ownPosts.sumOf { it.commentsCount.coerceAtLeast(0) }
        val totalShares = ownPosts.sumOf { it.sharesCount.coerceAtLeast(0) }
        val totalWatchSeconds = ownPosts.sumOf { p -> watchSecondsByPost[p.id] ?: 0 }
        val totalWatchMinutes = totalWatchSeconds / 60

        val engagementPercent = if (totalViews > 0) {
            val raw = ((totalLikes + totalComments + totalShares).toDouble() / totalViews.toDouble()) * 100.0
            (raw * 10.0).roundToInt() / 10.0
        } else {
            0.0
        }

        val ownGifts = giftTransactions.filter { it.creatorId == user.id }
        val confirmedNet = roundUsd(
            ownGifts.filter { it.paymentStatus == TransactionPaymentStatus.CONFIRMED && !it.fraudFlag }
                .sumOf { it.creatorNetUsd }
        )
        val pendingGiftVol = roundUsd(
            ownGifts.filter { it.paymentStatus == TransactionPaymentStatus.PENDING }.sumOf { it.grossAmountUsd }
        )
        val refundedVol = roundUsd(
            ownGifts.filter { it.paymentStatus == TransactionPaymentStatus.REFUNDED }.sumOf { it.grossAmountUsd }
        )

        val ownWithdrawals = withdrawals.filter { it.creatorId == user.id }
        val paidOut = roundUsd(ownWithdrawals.filter { it.status == WithdrawalStatus.PAID }.sumOf { it.amountUsd })
        val pendingOut = roundUsd(
            ownWithdrawals.filter {
                it.status == WithdrawalStatus.PENDING_ADMIN || it.status == WithdrawalStatus.PROCESSING
            }.sumOf { it.amountUsd }
        )
        val availableBalance = roundUsd((confirmedNet - paidOut - pendingOut).coerceAtLeast(0.0))

        val monthlyRow = MonthlyReportRow(
            monthLabel = "Current Cycle",
            views = totalViews,
            watchMinutes = totalWatchMinutes,
            confirmedNetUsd = confirmedNet,
            payoutsUsd = paidOut,
        )

        return CreatorAnalyticsSummary(
            followersCount = user.followersCount.coerceAtLeast(0),
            totalLikesCount = totalLikes,
            totalViewsCount = totalViews,
            totalWatchMinutes = totalWatchMinutes,
            engagementRatePercent = engagementPercent,
            uploadedVideosCount = ownPosts.size,
            uploadedTracksCount = ownTracks.size,
            musicTotalPlays = ownTracks.sumOf { it.playsCount.coerceAtLeast(0) },
            liveStreamsCount = ownStreams.size,
            confirmedGiftEarningsUsd = confirmedNet,
            pendingGiftVolumeUsd = pendingGiftVol,
            refundedVolumeUsd = refundedVol,
            withdrawnPaidUsd = paidOut,
            pendingWithdrawalUsd = pendingOut,
            availableCreatorBalanceUsd = availableBalance,
            monthlyReports = listOf(monthlyRow),
        )
    }

    fun splitGiftCommission(
        grossUsd: Double,
        commissionPercent: Double,
    ): CommissionSplit {
        val safeGross = roundUsd(grossUsd.coerceAtLeast(0.0))
        val pct = commissionPercent.coerceIn(0.0, 50.0) / 100.0
        val fee = roundUsd(safeGross * pct)
        val net = roundUsd((safeGross - fee).coerceAtLeast(0.0))
        return CommissionSplit(grossUsd = safeGross, platformFeeUsd = fee, creatorNetUsd = net)
    }

    fun detectGiftFraud(
        senderId: String,
        creatorId: String,
        recentGiftCount: Int,
    ): String? {
        if (senderId.isBlank() || creatorId.isBlank()) return "Authenticated sender and creator required."
        if (senderId == creatorId) return "Self-gifting is strictly prohibited."
        if (recentGiftCount >= 20) return "Unusual transaction burst flagged for fraud review."
        return null
    }

    fun validateAndMaskPayoutMethod(
        userId: String,
        countryCode: String,
        rail: PayoutRailType,
        accountHolderName: String,
        destinationInput: String,
        kycAgeConfirmed: Boolean,
    ): Result<PayoutMethodRecord> {
        if (!kycAgeConfirmed) {
            return Result.failure(IllegalArgumentException("You must confirm 18+ age & KYC compliance before linking a payout method."))
        }
        val cleanCountry = countryCode.trim().uppercase()
        val countryOption = SUPPORTED_PAYOUT_COUNTRIES.find { it.code == cleanCountry }
            ?: return Result.failure(IllegalArgumentException("Country $cleanCountry is not supported for payouts."))
        if (rail !in countryOption.supportedRails) {
            return Result.failure(IllegalArgumentException("${rail.label} is not available in ${countryOption.name}."))
        }
        val cleanHolder = accountHolderName.trim()
        if (cleanHolder.length < 2) {
            return Result.failure(IllegalArgumentException("Enter the legal account holder name."))
        }
        val dest = destinationInput.trim()
        if (sensitiveCredentialPattern.containsMatchIn(dest) || sensitiveCredentialPattern.containsMatchIn(cleanHolder)) {
            return Result.failure(IllegalArgumentException("Never enter PINs, MPINs, passwords, or OTPs."))
        }

        val normalizedDest = dest.replace(" ", "").replace("-", "")
        val masked: String = when (rail) {
            PayoutRailType.JAZZCASH, PayoutRailType.EASYPAISA -> {
                if (!pkMobileRegex.matches(normalizedDest)) {
                    return Result.failure(IllegalArgumentException("Enter a valid 11-digit Pakistan mobile wallet number (03XXXXXXXXX)."))
                }
                "03XX-***-${normalizedDest.takeLast(4)}"
            }
            PayoutRailType.PK_BANK_TRANSFER -> {
                val upperIban = normalizedDest.uppercase()
                if (!pkIbanRegex.matches(upperIban)) {
                    return Result.failure(IllegalArgumentException("Enter a valid 24-character Pakistani IBAN starting with PK."))
                }
                "${upperIban.take(4)}••••••••${upperIban.takeLast(4)}"
            }
            PayoutRailType.STRIPE_CONNECT -> {
                if (!stripeAcctRegex.matches(dest)) {
                    return Result.failure(IllegalArgumentException("Enter a valid Stripe Connect Express account ID (acct_...)."))
                }
                dest
            }
            PayoutRailType.PAYPAL -> {
                if (!emailRegex.matches(dest)) {
                    return Result.failure(IllegalArgumentException("Enter a valid PayPal account email address."))
                }
                dest
            }
            PayoutRailType.INTL_BANK_TRANSFER -> {
                val upper = normalizedDest.uppercase()
                if (upper.length < 10) {
                    return Result.failure(IllegalArgumentException("Enter a valid international IBAN or bank account reference."))
                }
                "${upper.take(4)}••••••${upper.takeLast(4)}"
            }
        }

        return Result.success(
            PayoutMethodRecord(
                id = "pm_${java.util.UUID.randomUUID().toString().take(8)}",
                userId = userId,
                countryCode = countryOption.code,
                currencyCode = countryOption.currency,
                railType = rail,
                accountHolderName = cleanHolder,
                maskedDestination = masked,
                kycAgeConfirmed = true,
                isVerified = false,
            )
        )
    }

    fun validateWithdrawalRequest(
        amountUsd: Double,
        availableBalanceUsd: Double,
        method: PayoutMethodRecord?,
        settings: MonetizationSettings,
        isMonetizationApproved: Boolean = true,
        isSuspended: Boolean = false,
    ): String? {
        if (isSuspended) return "Withdrawals are paused while account moderation is active."
        if (!isMonetizationApproved) return "Creator monetization approval is required before requesting payouts."
        if (method == null || !method.kycAgeConfirmed) return "Select a KYC-verified payout method."
        if (amountUsd < settings.minWithdrawalUsd) {
            return "Minimum withdrawal is $${String.format("%.2f", settings.minWithdrawalUsd)} USD."
        }
        if (amountUsd > availableBalanceUsd) {
            return "Requested amount exceeds your confirmed available balance ($${String.format("%.2f", availableBalanceUsd)} USD)."
        }
        return null
    }

    fun formatMonthlyCsvReport(monthlyReports: List<MonthlyReportRow>): String {
        val header = "Cycle,Views,WatchMinutes,ConfirmedNetUSD,PaidOutUSD"
        val rows = monthlyReports.joinToString("\n") { row ->
            "${row.monthLabel},${row.views},${row.watchMinutes},${String.format("%.2f", row.confirmedNetUsd)},${String.format("%.2f", row.payoutsUsd)}"
        }
        return "$header\n$rows"
    }

    fun roundUsd(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}
