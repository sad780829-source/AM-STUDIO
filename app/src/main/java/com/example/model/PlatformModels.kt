package com.example.model

// -----------------------------------------------------------------------------
// LIVE STREAMING MODELS
// -----------------------------------------------------------------------------
enum class LiveStreamStatus {
    SCHEDULED,
    LIVE,
    ENDED,
    TERMINATED,
}

enum class LiveChatType {
    CHAT,
    REACTION,
    GIFT,
    SYSTEM,
}

data class LiveStreamSession(
    val id: String,
    val hostId: String,
    val hostName: String,
    val hostHandle: String,
    val hostVerified: Boolean = false,
    val title: String,
    val category: String,
    val roomName: String,
    val status: LiveStreamStatus = LiveStreamStatus.LIVE,
    val viewerCount: Int = 1,
    val recordingPermitted: Boolean = false,
    val recordingStatus: String = "NONE",
    val startedAtLabel: String = "Live now",
    val livekitUrl: String? = null,
    val hasServerToken: Boolean = false,
    val tokenStatusMessage: String = "",
)

data class LiveStreamChatMessage(
    val id: String,
    val streamId: String,
    val senderId: String,
    val senderName: String,
    val senderHandle: String,
    val text: String,
    val type: LiveChatType = LiveChatType.CHAT,
    val timestamp: String,
)

data class LiveStreamBan(
    val streamId: String,
    val userId: String,
    val userHandle: String,
    val isMutedOnly: Boolean,
    val reason: String,
)

// -----------------------------------------------------------------------------
// CREATOR STUDIO ANALYTICS & MONETIZATION MODELS
// -----------------------------------------------------------------------------
data class MonthlyReportRow(
    val monthLabel: String,
    val views: Int,
    val watchMinutes: Int,
    val confirmedNetUsd: Double,
    val payoutsUsd: Double,
)

data class CreatorAnalyticsSummary(
    val followersCount: Int,
    val totalLikesCount: Int,
    val totalViewsCount: Int,
    val totalWatchMinutes: Int,
    val engagementRatePercent: Double,
    val uploadedVideosCount: Int,
    val uploadedTracksCount: Int,
    val musicTotalPlays: Int,
    val liveStreamsCount: Int,
    val confirmedGiftEarningsUsd: Double,
    val pendingGiftVolumeUsd: Double,
    val refundedVolumeUsd: Double,
    val withdrawnPaidUsd: Double,
    val pendingWithdrawalUsd: Double,
    val availableCreatorBalanceUsd: Double,
    val monthlyReports: List<MonthlyReportRow>,
)

data class MonetizationSettings(
    val minFollowers: Int = 1000,
    val minLikes: Int = 10000,
    val minWatchMinutes: Int = 3600,
    val requireVerified: Boolean = true,
    val platformCommissionPercent: Double = 30.0,
    val minWithdrawalUsd: Double = 25.0,
    val eligibleCountries: List<String> = listOf("PK", "US", "GB", "CA", "AE", "SA", "AU", "DE", "FR", "JP", "KR"),
)

enum class MonetizationApplicationStatus {
    NOT_APPLIED,
    PENDING,
    APPROVED,
    REJECTED,
}

data class MonetizationEligibilityReport(
    val followersCount: Int,
    val minFollowers: Int,
    val likesCount: Int,
    val minLikes: Int,
    val watchMinutes: Int,
    val minWatchMinutes: Int,
    val isVerified: Boolean,
    val requireVerified: Boolean,
    val countryCode: String,
    val isCountryEligible: Boolean,
    val isPolicyClean: Boolean,
) {
    val isEligible: Boolean
        get() = followersCount >= minFollowers &&
            likesCount >= minLikes &&
            watchMinutes >= minWatchMinutes &&
            (!requireVerified || isVerified) &&
            isCountryEligible &&
            isPolicyClean
}

data class MonetizationApplication(
    val id: String,
    val userId: String,
    val creatorName: String,
    val creatorHandle: String,
    val countryCode: String,
    val followersAtApply: Int,
    val likesAtApply: Int,
    val watchMinutesAtApply: Int,
    val policyAccepted: Boolean,
    val age18Confirmed: Boolean,
    val status: MonetizationApplicationStatus,
    val reviewerNote: String = "",
    val createdAtLabel: String = "Just now",
)

// -----------------------------------------------------------------------------
// VIRTUAL GIFTS & GLOBAL PAYOUT MODELS (NO PIN/OTP/PASSWORD STORAGE)
// -----------------------------------------------------------------------------
data class VirtualGiftItem(
    val code: String,
    val name: String,
    val priceUsd: Double,
    val badgeTag: String,
)

enum class TransactionPaymentStatus {
    PENDING,
    CONFIRMED,
    FAILED,
    REFUNDED,
}

data class GiftTransaction(
    val id: String,
    val senderId: String,
    val senderName: String,
    val creatorId: String,
    val creatorName: String,
    val streamId: String? = null,
    val postId: String? = null,
    val giftCode: String,
    val giftName: String,
    val grossAmountUsd: Double,
    val platformFeeUsd: Double,
    val creatorNetUsd: Double,
    val paymentProvider: String,
    val paymentStatus: TransactionPaymentStatus,
    val gatewayReference: String? = null,
    val fraudFlag: Boolean = false,
    val timestampLabel: String = "Just now",
)

enum class PayoutRailType(
    val label: String,
    val isPakistanOnly: Boolean,
    val defaultCurrency: String,
    val destinationHint: String,
) {
    JAZZCASH("JazzCash Mobile Wallet (Pakistan)", true, "PKR", "03XXXXXXXXX (11-digit mobile)"),
    EASYPAISA("Easypaisa Mobile Wallet (Pakistan)", true, "PKR", "03XXXXXXXXX (11-digit mobile)"),
    PK_BANK_TRANSFER("Pakistani Bank Transfer (IBAN)", true, "PKR", "PKXX XXXX XXXX XXXX XXXX XXXX (24 chars)"),
    STRIPE_CONNECT("Stripe Connect (International)", false, "USD", "acct_... (Verified Connect ID)"),
    PAYPAL("PayPal Payouts (International)", false, "USD", "creator@example.com"),
    INTL_BANK_TRANSFER("International Bank Transfer (SWIFT/IBAN)", false, "USD", "IBAN / Account Reference"),
}

data class PayoutCountryOption(
    val code: String,
    val name: String,
    val currency: String,
    val supportedRails: List<PayoutRailType>,
)

data class PayoutMethodRecord(
    val id: String,
    val userId: String,
    val countryCode: String,
    val currencyCode: String,
    val railType: PayoutRailType,
    val accountHolderName: String,
    val maskedDestination: String,
    val kycAgeConfirmed: Boolean,
    val isVerified: Boolean = false,
)

enum class WithdrawalStatus {
    PENDING_ADMIN,
    PROCESSING,
    PAID,
    FAILED,
    REFUNDED,
}

data class WithdrawalRequestRecord(
    val id: String,
    val creatorId: String,
    val creatorName: String,
    val creatorHandle: String,
    val payoutMethodId: String,
    val railLabel: String,
    val maskedDestination: String,
    val amountUsd: Double,
    val currencyCode: String,
    val status: WithdrawalStatus,
    val gatewayReference: String? = null,
    val failureReason: String? = null,
    val timestampLabel: String = "Just now",
)

// -----------------------------------------------------------------------------
// ADMIN AUDIT LOGS, MODERATION APPEALS & POLICY DOCUMENTS
// -----------------------------------------------------------------------------
data class AdminAuditLogEntry(
    val id: String,
    val adminHandle: String,
    val actionType: String,
    val targetType: String,
    val targetId: String,
    val details: String,
    val timestampLabel: String = "Just now",
)

enum class AppealCategory(val label: String) {
    COPYRIGHT("Copyright Claim / Counter-Notice"),
    MODERATION_APPEAL("Moderation Decision Appeal"),
    MONETIZATION("Monetization Review"),
    PAYMENT_DISPUTE("Payment / Refund Dispute"),
}

data class ModerationAppeal(
    val id: String,
    val appellantHandle: String,
    val category: AppealCategory,
    val referenceId: String,
    val statement: String,
    val status: String = "PENDING",
    val timestampLabel: String = "Just now",
)

data class PolicyDocumentSection(
    val id: String,
    val title: String,
    val summary: String,
    val fullText: String,
)
