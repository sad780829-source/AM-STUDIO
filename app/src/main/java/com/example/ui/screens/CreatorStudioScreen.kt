package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CreatorAnalyticsSummary
import com.example.model.CreatorUser
import com.example.model.GiftTransaction
import com.example.model.LiveStreamSession
import com.example.model.MonetizationApplication
import com.example.model.MonetizationEligibilityReport
import com.example.model.MonetizationSettings
import com.example.model.MusicTrack
import com.example.model.PayoutMethodRecord
import com.example.model.PayoutRailType
import com.example.model.TransactionPaymentStatus
import com.example.model.VideoPost
import com.example.model.VirtualGiftItem
import com.example.model.WithdrawalRequestRecord
import com.example.monetization.MonetizationAndPaymentEngine
import com.example.ui.components.AMStudioBrandMark
import com.example.ui.components.StudioGradientPill
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.StudioCardSurface
import com.example.ui.theme.StudioDeepSpace
import com.example.ui.theme.StudioElectricBlue
import com.example.ui.theme.StudioGlassBorder
import com.example.ui.theme.StudioLavenderText
import com.example.ui.theme.StudioRoyalPurple

private enum class CreatorStudioTab(val label: String) {
    ANALYTICS("Analytics"),
    CONTENT("Content"),
    MONETIZATION("Monetization"),
    GIFTS("Gifts"),
    PAYOUTS("Payouts"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatorStudioScreen(
    currentUser: CreatorUser,
    allUsers: List<CreatorUser>,
    myPosts: List<VideoPost>,
    myTracks: List<MusicTrack>,
    myStreams: List<LiveStreamSession>,
    analytics: CreatorAnalyticsSummary,
    platformSettings: MonetizationSettings,
    watchSecondsByPost: Map<String, Int>,
    applications: List<MonetizationApplication>,
    giftTransactions: List<GiftTransaction>,
    payoutMethods: List<PayoutMethodRecord>,
    withdrawals: List<WithdrawalRequestRecord>,
    onApplyMonetization: (countryCode: String) -> Unit,
    onSendGift: (creatorId: String, gift: VirtualGiftItem, provider: String) -> String?,
    onAddPayoutMethod: (countryCode: String, rail: PayoutRailType, holderName: String, destination: String, kycConfirmed: Boolean) -> String?,
    onRequestWithdrawal: (methodId: String, amountUsd: Double) -> String?,
    onRemoveOwnTrack: (MusicTrack) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    var activeTab by remember { mutableStateOf(CreatorStudioTab.ANALYTICS) }
    var selectedCountryCode by remember { mutableStateOf("PK") }

    val eligibility = remember(currentUser, myPosts, watchSecondsByPost, selectedCountryCode, platformSettings) {
        MonetizationAndPaymentEngine.evaluateEligibility(
            user = currentUser,
            userPosts = myPosts,
            watchSecondsByPost = watchSecondsByPost,
            countryCode = selectedCountryCode,
            hasUnresolvedPolicyViolations = false,
            settings = platformSettings,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioDeepSpace)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("creator_studio_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                }
                AMStudioBrandMark(size = 30.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Creator Studio", style = MaterialTheme.typography.headlineSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                    Text("${currentUser.handle} • Verified Analytics & Global Payouts", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(CreatorStudioTab.entries) { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("studio_tab_${tab.name.lowercase()}"),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            when (activeTab) {
                CreatorStudioTab.ANALYTICS -> AnalyticsTabContent(analytics = analytics, onShowMessage = onShowMessage)
                CreatorStudioTab.CONTENT -> ContentTabContent(
                    myPosts = myPosts,
                    myTracks = myTracks,
                    myStreams = myStreams,
                    onRemoveOwnTrack = onRemoveOwnTrack,
                )
                CreatorStudioTab.MONETIZATION -> MonetizationTabContent(
                    selectedCountryCode = selectedCountryCode,
                    onSelectCountry = { selectedCountryCode = it },
                    eligibility = eligibility,
                    myApplications = applications.filter { it.userId == currentUser.id },
                    onApply = { onApplyMonetization(selectedCountryCode) },
                )
                CreatorStudioTab.GIFTS -> GiftsTabContent(
                    currentUserId = currentUser.id,
                    allUsers = allUsers,
                    transactions = giftTransactions,
                    onSendGift = onSendGift,
                )
                CreatorStudioTab.PAYOUTS -> GlobalPayoutsTabContent(
                    selectedCountryCode = selectedCountryCode,
                    onSelectCountry = { selectedCountryCode = it },
                    availableBalanceUsd = analytics.availableCreatorBalanceUsd,
                    minWithdrawalUsd = platformSettings.minWithdrawalUsd,
                    methods = payoutMethods.filter { it.userId == currentUser.id },
                    withdrawals = withdrawals.filter { it.creatorId == currentUser.id },
                    onAddMethod = onAddPayoutMethod,
                    onRequestWithdrawal = onRequestWithdrawal,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalyticsTabContent(
    analytics: CreatorAnalyticsSummary,
    onShowMessage: (String) -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(18.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("VERIFIED AVAILABLE PAYOUT BALANCE", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    Text(
                        text = "$${String.format("%.2f", analytics.availableCreatorBalanceUsd)}",
                        style = MaterialTheme.typography.displaySmall,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Confirmed Gift Net: $${String.format("%.2f", analytics.confirmedGiftEarningsUsd)} • Pending Verification: $${String.format("%.2f", analytics.pendingGiftVolumeUsd)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioElectricBlue,
                    )
                    Text(
                        text = "Only gateway-confirmed transactions count toward available balance. Earnings are never guaranteed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioLavenderText,
                    )
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MetricTile("Followers", formatCompactCount(analytics.followersCount))
                MetricTile("Total Likes", formatCompactCount(analytics.totalLikesCount))
                MetricTile("Total Views", formatCompactCount(analytics.totalViewsCount))
                MetricTile("Watch Mins", "${analytics.totalWatchMinutes}m")
                MetricTile("Engagement", "${analytics.engagementRatePercent}%")
                MetricTile("Music Plays", formatCompactCount(analytics.musicTotalPlays))
                MetricTile("Live Streams", "${analytics.liveStreamsCount}")
                MetricTile("Paid Out", "$${String.format("%.2f", analytics.withdrawnPaidUsd)}")
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Monthly Reports", style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = {
                        val csv = MonetizationAndPaymentEngine.formatMonthlyCsvReport(analytics.monthlyReports)
                        clipboard.setText(AnnotatedString(csv))
                        onShowMessage("Copied Monthly Earnings CSV report to clipboard")
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("copy_monthly_csv_button"),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export CSV", color = PureWhite)
                }
            }
        }

        items(analytics.monthlyReports) { row ->
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(14.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(row.monthLabel, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("${row.views} views • ${row.watchMinutes}m watch time", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("+$${String.format("%.2f", row.confirmedNetUsd)}", style = MaterialTheme.typography.titleSmall, color = StudioElectricBlue, fontWeight = FontWeight.Bold)
                        Text("Paid: $${String.format("%.2f", row.payoutsUsd)}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String) {
    Surface(
        color = StudioCardSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.border(1.dp, StudioGlassBorder, RoundedCornerShape(14.dp)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
        }
    }
}

@Composable
private fun ContentTabContent(
    myPosts: List<VideoPost>,
    myTracks: List<MusicTrack>,
    myStreams: List<LiveStreamSession>,
    onRemoveOwnTrack: (MusicTrack) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text("Uploaded Videos & Reels (${myPosts.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
        }
        if (myPosts.isEmpty()) {
            item { Text("No uploaded reels yet.", style = MaterialTheme.typography.bodySmall, color = StudioLavenderText) }
        } else {
            items(myPosts, key = { it.id }) { post ->
                Surface(
                    color = StudioCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(12.dp)),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(post.caption, style = MaterialTheme.typography.bodyMedium, color = PureWhite, maxLines = 2)
                        Text("${post.viewsCount} views • ${post.likesCount} likes • ${post.commentsCount} comments", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Uploaded Music Tracks (${myTracks.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
        }
        items(myTracks, key = { it.id }) { track ->
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(12.dp)),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("${track.playsCount} plays • ${track.licenseType}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    }
                    IconButton(onClick = { onRemoveOwnTrack(track) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete track", tint = SignalRed)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Live Stream History (${myStreams.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
        }
        items(myStreams, key = { it.id }) { s ->
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(12.dp)),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(s.title, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Text("${s.status.name} • ${s.viewerCount} viewers • Recording: ${s.recordingStatus}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                }
            }
        }
    }
}

@Composable
private fun MonetizationTabContent(
    selectedCountryCode: String,
    onSelectCountry: (String) -> Unit,
    eligibility: MonetizationEligibilityReport,
    myApplications: List<MonetizationApplication>,
    onApply: () -> Unit,
) {
    var acceptTerms by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text("Creator Country & Eligibility", style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MonetizationAndPaymentEngine.SUPPORTED_PAYOUT_COUNTRIES, key = { it.code }) { country ->
                    FilterChip(
                        selected = selectedCountryCode == country.code,
                        onClick = { onSelectCountry(country.code) },
                        label = { Text("${country.name} (${country.currency})") },
                    )
                }
            }
        }

        item {
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(18.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EligibilityRuleRow("Genuine Followers", eligibility.followersCount, eligibility.minFollowers)
                    EligibilityRuleRow("Genuine Likes", eligibility.likesCount, eligibility.minLikes)
                    EligibilityRuleRow("Qualified Watch Minutes", eligibility.watchMinutes, eligibility.minWatchMinutes)
                    BooleanRuleRow("Verified Creator Account", !eligibility.requireVerified || eligibility.isVerified)
                    BooleanRuleRow("Eligible Country (${eligibility.countryCode})", eligibility.isCountryEligible)
                    BooleanRuleRow("Clean Platform & Copyright Standing", eligibility.isPolicyClean)
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { acceptTerms = !acceptTerms },
            ) {
                Checkbox(checked = acceptTerms, onCheckedChange = { acceptTerms = it })
                Text("I am 18+ and accept AM Studio Creator Monetization, Licensing & Tax Terms.", style = MaterialTheme.typography.bodySmall, color = StudioLavenderText)
            }
            StudioGradientPill(
                text = if (eligibility.isEligible && acceptTerms) "Apply for Monetization" else "Meet Eligibility Targets to Apply",
                onClick = { if (acceptTerms) onApply() },
                modifier = Modifier.fillMaxWidth().testTag("apply_monetization_button"),
            )
        }

        if (myApplications.isNotEmpty()) {
            item {
                Text("Your Applications", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
            }
            items(myApplications, key = { it.id }) { app ->
                Surface(
                    color = StudioCardSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(14.dp)),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Status: ${app.status.name} (${app.countryCode})", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("Followers: ${app.followersAtApply} • Likes: ${app.likesAtApply} • Watch: ${app.watchMinutesAtApply}m", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                        if (app.reviewerNote.isNotBlank()) {
                            Text("Reviewer Note: ${app.reviewerNote}", style = MaterialTheme.typography.bodySmall, color = StudioElectricBlue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EligibilityRuleRow(label: String, current: Int, required: Int) {
    val ratio = (current.toFloat() / required.coerceAtLeast(1)).coerceIn(0f, 1f)
    val met = current >= required
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = if (met) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (met) StudioElectricBlue else StudioLavenderText,
                    modifier = Modifier.size(16.dp),
                )
                Text(label, style = MaterialTheme.typography.bodySmall, color = PureWhite)
            }
            Text("$current / $required", style = MaterialTheme.typography.labelSmall, color = if (met) StudioElectricBlue else StudioLavenderText)
        }
        LinearProgressIndicator(
            progress = { ratio },
            color = if (met) StudioElectricBlue else StudioRoyalPurple,
            trackColor = StudioGlassBorder,
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
        )
    }
}

@Composable
private fun BooleanRuleRow(label: String, met: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = if (met) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (met) StudioElectricBlue else SignalRed,
            modifier = Modifier.size(16.dp),
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = PureWhite)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GiftsTabContent(
    currentUserId: String,
    allUsers: List<CreatorUser>,
    transactions: List<GiftTransaction>,
    onSendGift: (creatorId: String, gift: VirtualGiftItem, provider: String) -> String?,
) {
    val recipients = remember(allUsers, currentUserId) { allUsers.filter { it.id != currentUserId } }
    var selectedCreatorId by remember(recipients) { mutableStateOf(recipients.firstOrNull()?.id.orEmpty()) }
    var selectedProvider by remember { mutableStateOf("STRIPE_CONNECT") }
    var feedback by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(16.dp)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Send a Creator Support Gift", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(recipients, key = { it.id }) { creator ->
                            FilterChip(
                                selected = selectedCreatorId == creator.id,
                                onClick = { selectedCreatorId = creator.id },
                                label = { Text(creator.handle) },
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("STRIPE_CONNECT" to "Stripe", "PAYPAL" to "PayPal", "JAZZCASH" to "JazzCash", "EASYPAISA" to "Easypaisa").forEach { (code, name) ->
                            FilterChip(selected = selectedProvider == code, onClick = { selectedProvider = code }, label = { Text(name) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MonetizationAndPaymentEngine.VIRTUAL_GIFT_CATALOG, key = { it.code }) { gift ->
                            OutlinedButton(
                                onClick = {
                                    feedback = onSendGift(selectedCreatorId, gift, selectedProvider)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("studio_send_gift_${gift.code}"),
                            ) {
                                Text("${gift.name} ($${String.format("%.2f", gift.priceUsd)})", color = PureWhite)
                            }
                        }
                    }
                    if (!feedback.isNullOrBlank()) {
                        Text(feedback!!, style = MaterialTheme.typography.labelSmall, color = SignalRed)
                    }
                }
            }
        }

        item {
            Text("Gift Ledger (${transactions.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
        }
        items(transactions, key = { it.id }) { tx ->
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(12.dp)),
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${tx.giftName} -> ${tx.creatorName}", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("${tx.paymentProvider} • ${tx.paymentStatus.name}", style = MaterialTheme.typography.labelSmall, color = if (tx.paymentStatus == TransactionPaymentStatus.CONFIRMED) StudioElectricBlue else StudioLavenderText)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Net $${String.format("%.2f", tx.creatorNetUsd)}", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("Gross $${String.format("%.2f", tx.grossAmountUsd)}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalPayoutsTabContent(
    selectedCountryCode: String,
    onSelectCountry: (String) -> Unit,
    availableBalanceUsd: Double,
    minWithdrawalUsd: Double,
    methods: List<PayoutMethodRecord>,
    withdrawals: List<WithdrawalRequestRecord>,
    onAddMethod: (countryCode: String, rail: PayoutRailType, holderName: String, destination: String, kycConfirmed: Boolean) -> String?,
    onRequestWithdrawal: (methodId: String, amountUsd: Double) -> String?,
) {
    val countryOption = MonetizationAndPaymentEngine.findCountry(selectedCountryCode)
    var selectedRail by remember(selectedCountryCode) { mutableStateOf(countryOption.supportedRails.first()) }
    var holderName by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var kycConfirmed by remember { mutableStateOf(false) }
    var methodError by remember { mutableStateOf<String?>(null) }

    var selectedMethodId by remember(methods) { mutableStateOf(methods.firstOrNull()?.id.orEmpty()) }
    var withdrawAmountText by remember { mutableStateOf(minWithdrawalUsd.toString()) }
    var withdrawError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioElectricBlue.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = StudioElectricBlue)
                    Text(
                        "Security Rule: Never enter JazzCash/Easypaisa MPINs, bank PINs, passwords, CVVs, or OTPs. Only public payout destinations are stored.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite,
                    )
                }
            }
        }

        item {
            Text("1. Add Payout Account (Pakistan & International)", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MonetizationAndPaymentEngine.SUPPORTED_PAYOUT_COUNTRIES, key = { it.code }) { c ->
                    FilterChip(
                        selected = selectedCountryCode == c.code,
                        onClick = { onSelectCountry(c.code) },
                        label = { Text("${c.name} (${c.currency})") },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(countryOption.supportedRails, key = { it.name }) { rail ->
                    FilterChip(
                        selected = selectedRail == rail,
                        onClick = { selectedRail = rail; methodError = null },
                        label = { Text(rail.label) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = holderName,
                    onValueChange = { holderName = it; methodError = null },
                    label = { Text("Account Holder Legal Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payout_holder_input"),
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it; methodError = null },
                    label = { Text(selectedRail.destinationHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payout_destination_input"),
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { kycConfirmed = !kycConfirmed }) {
                    Checkbox(checked = kycConfirmed, onCheckedChange = { kycConfirmed = it })
                    Text("I confirm I am 18+ and this account belongs to me (KYC compliance).", style = MaterialTheme.typography.bodySmall, color = StudioLavenderText)
                }
                if (!methodError.isNullOrBlank()) {
                    Text(methodError!!, style = MaterialTheme.typography.labelSmall, color = SignalRed)
                }
                Button(
                    onClick = {
                        val err = onAddMethod(selectedCountryCode, selectedRail, holderName, destination, kycConfirmed)
                        if (err != null) {
                            methodError = err
                        } else {
                            holderName = ""
                            destination = ""
                            methodError = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioRoyalPurple, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("add_payout_method_button"),
                ) {
                    Text("Save Payout Method")
                }
            }
        }

        item {
            Text("2. Request Withdrawal (Available: $${String.format("%.2f", availableBalanceUsd)} • Min $${String.format("%.2f", minWithdrawalUsd)})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
            if (methods.isEmpty()) {
                Text("Add a payout method above first.", style = MaterialTheme.typography.bodySmall, color = StudioLavenderText)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(methods, key = { it.id }) { m ->
                            FilterChip(
                                selected = selectedMethodId == m.id,
                                onClick = { selectedMethodId = m.id },
                                label = { Text("${m.railType.name} (${m.maskedDestination})") },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = withdrawAmountText,
                        onValueChange = { withdrawAmountText = it; withdrawError = null },
                        label = { Text("Withdrawal Amount (USD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("withdrawal_amount_input"),
                    )
                    if (!withdrawError.isNullOrBlank()) {
                        Text(withdrawError!!, style = MaterialTheme.typography.labelSmall, color = SignalRed)
                    }
                    StudioGradientPill(
                        text = "Submit Withdrawal Request",
                        onClick = {
                            val amt = withdrawAmountText.trim().toDoubleOrNull() ?: 0.0
                            withdrawError = onRequestWithdrawal(selectedMethodId, amt)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("request_withdrawal_button"),
                    )
                }
            }
        }

        item {
            Text("Withdrawal History (${withdrawals.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
        }
        items(withdrawals, key = { it.id }) { wd ->
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(12.dp)),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("$${String.format("%.2f", wd.amountUsd)} (${wd.currencyCode})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                        Text(wd.status.name, style = MaterialTheme.typography.labelMedium, color = StudioElectricBlue)
                    }
                    Text("${wd.railLabel} • ${wd.maskedDestination}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    wd.failureReason?.let { reason ->
                        Text(reason, style = MaterialTheme.typography.labelSmall, color = SignalRed)
                    }
                    wd.gatewayReference?.let { ref ->
                        Text("Gateway Ref: $ref", style = MaterialTheme.typography.labelSmall, color = StudioElectricBlue)
                    }
                }
            }
        }
    }
}
