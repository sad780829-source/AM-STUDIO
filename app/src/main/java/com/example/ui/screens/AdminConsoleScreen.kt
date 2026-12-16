package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AdminAuditLogEntry
import com.example.model.CreatorUser
import com.example.model.GiftTransaction
import com.example.model.LiveStreamSession
import com.example.model.LiveStreamStatus
import com.example.model.ModerationAppeal
import com.example.model.ModerationReport
import com.example.model.MonetizationApplication
import com.example.model.MonetizationApplicationStatus
import com.example.model.MonetizationSettings
import com.example.model.ReportStatus
import com.example.model.TransactionPaymentStatus
import com.example.model.UserRole
import com.example.model.WithdrawalRequestRecord
import com.example.model.WithdrawalStatus
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.StudioCardSurface
import com.example.ui.theme.StudioDeepSpace
import com.example.ui.theme.StudioElectricBlue
import com.example.ui.theme.StudioGlassBorder
import com.example.ui.theme.StudioLavenderText
import com.example.ui.theme.StudioRoyalPurple

private enum class AdminConsoleTab(val label: String) {
    OVERVIEW("Overview"),
    REPORTS("Reports & Appeals"),
    USERS("Users"),
    LIVE("Live Streams"),
    MONETIZATION("Monetization"),
    PAYOUTS("Payouts & Refunds"),
    SETTINGS_LOGS("Rules & Audit"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminConsoleScreen(
    currentUser: CreatorUser,
    users: List<CreatorUser>,
    postsCount: Int,
    reports: List<ModerationReport>,
    appeals: List<ModerationAppeal>,
    liveStreams: List<LiveStreamSession>,
    monetizationApplications: List<MonetizationApplication>,
    giftTransactions: List<GiftTransaction>,
    withdrawals: List<WithdrawalRequestRecord>,
    platformSettings: MonetizationSettings,
    auditLogs: List<AdminAuditLogEntry>,
    onResolveReport: (String, Boolean) -> Unit,
    onDismissReport: (String) -> Unit,
    onResolveAppeal: (String, Boolean) -> Unit,
    onToggleUserSuspended: (String) -> Unit,
    onToggleUserVerified: (String) -> Unit,
    onTerminateLiveStream: (String) -> Unit,
    onReviewMonetization: (String, Boolean, String) -> Unit,
    onProcessWithdrawal: (String) -> Unit,
    onRefundGift: (String) -> Unit,
    onUpdateSettings: (MonetizationSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    var activeTab by remember { mutableStateOf(AdminConsoleTab.OVERVIEW) }
    val isAuthorized = currentUser.role == UserRole.ADMIN || currentUser.role == UserRole.MODERATOR

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioDeepSpace)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 860.dp).fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("admin_console_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                }
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = StudioElectricBlue)
                Column {
                    Text("Admin & Safety Console", style = MaterialTheme.typography.headlineSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                    Text("${currentUser.handle} • Role: ${currentUser.role.name}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                }
            }

            if (!isAuthorized) {
                Surface(
                    color = StudioCardSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(16.dp).fillMaxWidth().border(1.dp, SignalRed, RoundedCornerShape(16.dp)),
                ) {
                    Text(
                        "Access Denied: This console is restricted to verified ADMIN and MODERATOR studio accounts via role-based access control and database RLS.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite,
                        modifier = Modifier.padding(18.dp),
                    )
                }
                return@Column
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(AdminConsoleTab.entries) { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}"),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            when (activeTab) {
                AdminConsoleTab.OVERVIEW -> AdminOverviewTab(users, postsCount, reports, appeals, liveStreams, monetizationApplications, withdrawals)
                AdminConsoleTab.REPORTS -> AdminReportsTab(reports, appeals, onResolveReport, onDismissReport, onResolveAppeal)
                AdminConsoleTab.USERS -> AdminUsersTab(users, currentUser.id, onToggleUserSuspended, onToggleUserVerified)
                AdminConsoleTab.LIVE -> AdminLiveTab(liveStreams, onTerminateLiveStream)
                AdminConsoleTab.MONETIZATION -> AdminMonetizationTab(monetizationApplications, onReviewMonetization)
                AdminConsoleTab.PAYOUTS -> AdminPayoutsTab(withdrawals, giftTransactions, onProcessWithdrawal, onRefundGift)
                AdminConsoleTab.SETTINGS_LOGS -> AdminSettingsAndLogsTab(platformSettings, auditLogs, onUpdateSettings)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOverviewTab(
    users: List<CreatorUser>,
    postsCount: Int,
    reports: List<ModerationReport>,
    appeals: List<ModerationAppeal>,
    streams: List<LiveStreamSession>,
    apps: List<MonetizationApplication>,
    withdrawals: List<WithdrawalRequestRecord>,
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminStatPill("Total Users", "${users.size}")
                AdminStatPill("Verified Creators", "${users.count { it.isVerified }}")
                AdminStatPill("Active Posts", "$postsCount")
                AdminStatPill("Pending Reports", "${reports.count { it.status == ReportStatus.PENDING }}")
                AdminStatPill("Open Appeals", "${appeals.count { it.status == "PENDING" }}")
                AdminStatPill("Live Broadcasts", "${streams.count { it.status == LiveStreamStatus.LIVE }}")
                AdminStatPill("Monetization Queue", "${apps.count { it.status == MonetizationApplicationStatus.PENDING }}")
                AdminStatPill("Payout Queue", "${withdrawals.count { it.status == WithdrawalStatus.PENDING_ADMIN }}")
            }
        }
        item {
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(16.dp)),
            ) {
                Text(
                    "All administrative actions record an immutable audit trail entry (action, actor, target, timestamp) and enforce server-side RLS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioLavenderText,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun AdminStatPill(label: String, value: String) {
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
private fun AdminReportsTab(
    reports: List<ModerationReport>,
    appeals: List<ModerationAppeal>,
    onResolveReport: (String, Boolean) -> Unit,
    onDismissReport: (String) -> Unit,
    onResolveAppeal: (String, Boolean) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item { Text("Moderation Reports (${reports.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold) }
        items(reports, key = { it.id }) { rep ->
            Surface(color = StudioCardSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(14.dp))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${rep.targetType.name} • ${rep.status.name}", style = MaterialTheme.typography.labelSmall, color = if (rep.status == ReportStatus.PENDING) SignalRed else StudioElectricBlue)
                    Text(rep.targetLabel, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Text("Reason: ${rep.reason} • By ${rep.reporterHandle}", style = MaterialTheme.typography.bodySmall, color = StudioLavenderText)
                    if (rep.status == ReportStatus.PENDING) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onResolveReport(rep.id, true) }, colors = ButtonDefaults.buttonColors(containerColor = SignalRed)) { Text("Remove & Resolve") }
                            OutlinedButton(onClick = { onDismissReport(rep.id) }) { Text("Dismiss", color = PureWhite) }
                        }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
            Text("Appeals & Copyright Counter-Notices (${appeals.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
        }
        items(appeals, key = { it.id }) { app ->
            Surface(color = StudioCardSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(14.dp))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${app.category.label} • ${app.status}", style = MaterialTheme.typography.labelSmall, color = StudioElectricBlue)
                    Text("${app.appellantHandle} (Ref: ${app.referenceId})", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Text(app.statement, style = MaterialTheme.typography.bodySmall, color = StudioLavenderText)
                    if (app.status == "PENDING") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onResolveAppeal(app.id, true) }, colors = ButtonDefaults.buttonColors(containerColor = StudioRoyalPurple)) { Text("Approve Appeal") }
                            OutlinedButton(onClick = { onResolveAppeal(app.id, false) }) { Text("Reject", color = SignalRed) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<CreatorUser>,
    currentUserId: String,
    onToggleSuspended: (String) -> Unit,
    onToggleVerified: (String) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        items(users, key = { it.id }) { user ->
            Surface(color = StudioCardSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(14.dp))) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${user.displayName} (${user.handle})", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("${user.role.name} • ${if (user.isVerified) "Verified" else "Unverified"} • ${if (user.isSuspended) "SUSPENDED" else "Active"}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onToggleVerified(user.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Text(if (user.isVerified) "Unverify" else "Verify", color = PureWhite)
                        }
                        if (user.id != currentUserId) {
                            OutlinedButton(onClick = { onToggleSuspended(user.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Text(if (user.isSuspended) "Restore" else "Suspend", color = SignalRed)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminLiveTab(
    streams: List<LiveStreamSession>,
    onTerminateStream: (String) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        if (streams.isEmpty()) {
            item { Text("No active or recent live broadcasts.", style = MaterialTheme.typography.bodyMedium, color = StudioLavenderText) }
        } else {
            items(streams, key = { it.id }) { s ->
                Surface(color = StudioCardSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(14.dp))) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                            Text("${s.hostHandle} • ${s.status.name} • ${s.viewerCount} viewers", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                        }
                        if (s.status == LiveStreamStatus.LIVE) {
                            Button(onClick = { onTerminateStream(s.id) }, colors = ButtonDefaults.buttonColors(containerColor = SignalRed)) {
                                Text("Terminate")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMonetizationTab(
    applications: List<MonetizationApplication>,
    onReview: (String, Boolean, String) -> Unit,
) {
    var noteDraft by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = { Text("Reviewer Decision Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (applications.isEmpty()) {
            item { Text("No creator monetization applications yet.", style = MaterialTheme.typography.bodyMedium, color = StudioLavenderText) }
        } else {
            items(applications, key = { it.id }) { app ->
                Surface(color = StudioCardSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(14.dp))) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${app.creatorName} (${app.creatorHandle}) • ${app.countryCode}", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("Followers: ${app.followersAtApply} • Likes: ${app.likesAtApply} • Watch: ${app.watchMinutesAtApply}m • Status: ${app.status.name}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                        if (app.status == MonetizationApplicationStatus.PENDING) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onReview(app.id, true, noteDraft) }, colors = ButtonDefaults.buttonColors(containerColor = StudioElectricBlue)) {
                                    Text("Approve")
                                }
                                OutlinedButton(onClick = { onReview(app.id, false, noteDraft.ifBlank { "Eligibility or policy criteria incomplete" }) }) {
                                    Text("Reject", color = SignalRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPayoutsTab(
    withdrawals: List<WithdrawalRequestRecord>,
    gifts: List<GiftTransaction>,
    onProcessWithdrawal: (String) -> Unit,
    onRefundGift: (String) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item { Text("Withdrawal Disbursements (${withdrawals.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold) }
        items(withdrawals, key = { it.id }) { wd ->
            Surface(color = StudioCardSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(14.dp))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${wd.creatorHandle} • $${String.format("%.2f", wd.amountUsd)} (${wd.status.name})", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Text("${wd.railLabel} • ${wd.maskedDestination}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    if (wd.status == WithdrawalStatus.PENDING_ADMIN) {
                        Button(
                            onClick = { onProcessWithdrawal(wd.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioRoyalPurple),
                            modifier = Modifier.testTag("admin_process_withdrawal_${wd.id}"),
                        ) {
                            Text("Disburse via Payment Processor Edge")
                        }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
            Text("Gift Transactions & Refunds (${gifts.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
        }
        items(gifts, key = { it.id }) { tx ->
            Surface(color = StudioCardSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(12.dp))) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${tx.giftName} ($${String.format("%.2f", tx.grossAmountUsd)}) • ${tx.paymentStatus.name}", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("${tx.senderName} -> ${tx.creatorName} (${tx.paymentProvider})", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                    }
                    if (tx.paymentStatus != TransactionPaymentStatus.REFUNDED) {
                        OutlinedButton(onClick = { onRefundGift(tx.id) }) { Text("Mark Refunded", color = SignalRed) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSettingsAndLogsTab(
    settings: MonetizationSettings,
    logs: List<AdminAuditLogEntry>,
    onUpdateSettings: (MonetizationSettings) -> Unit,
) {
    var minFollowers by remember(settings) { mutableStateOf(settings.minFollowers.toString()) }
    var minLikes by remember(settings) { mutableStateOf(settings.minLikes.toString()) }
    var minWatch by remember(settings) { mutableStateOf(settings.minWatchMinutes.toString()) }
    var commission by remember(settings) { mutableStateOf(settings.platformCommissionPercent.toString()) }
    var minWithdrawal by remember(settings) { mutableStateOf(settings.minWithdrawalUsd.toString()) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Surface(color = StudioCardSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(16.dp))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Configurable Monetization Thresholds", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = minFollowers, onValueChange = { minFollowers = it }, label = { Text("Min Genuine Followers") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = minLikes, onValueChange = { minLikes = it }, label = { Text("Min Genuine Likes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = minWatch, onValueChange = { minWatch = it }, label = { Text("Min Watch Minutes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = commission, onValueChange = { commission = it }, label = { Text("Platform Fee (%)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = minWithdrawal, onValueChange = { minWithdrawal = it }, label = { Text("Minimum Withdrawal ($ USD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onUpdateSettings(
                                settings.copy(
                                    minFollowers = minFollowers.toIntOrNull()?.coerceAtLeast(100) ?: settings.minFollowers,
                                    minLikes = minLikes.toIntOrNull()?.coerceAtLeast(100) ?: settings.minLikes,
                                    minWatchMinutes = minWatch.toIntOrNull()?.coerceAtLeast(60) ?: settings.minWatchMinutes,
                                    platformCommissionPercent = commission.toDoubleOrNull()?.coerceIn(5.0, 50.0) ?: settings.platformCommissionPercent,
                                    minWithdrawalUsd = minWithdrawal.toDoubleOrNull()?.coerceAtLeast(5.0) ?: settings.minWithdrawalUsd,
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioElectricBlue),
                        modifier = Modifier.fillMaxWidth().testTag("save_platform_settings_button"),
                    ) {
                        Text("Save Platform Rules")
                    }
                }
            }
        }
        item {
            Text("Admin Audit Trail (${logs.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
        }
        items(logs, key = { it.id }) { log ->
            Surface(color = StudioCardSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(12.dp))) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${log.actionType} • ${log.adminHandle}", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Text("${log.targetType}/${log.targetId}: ${log.details}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                }
            }
        }
    }
}
