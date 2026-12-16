package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.LiveChatType
import com.example.model.LiveStreamChatMessage
import com.example.model.LiveStreamSession
import com.example.model.LiveStreamStatus
import com.example.model.ReportTargetType
import com.example.model.VirtualGiftItem
import com.example.monetization.MonetizationAndPaymentEngine
import com.example.ui.components.StudioBrandGradient
import com.example.ui.components.StudioGradientPill
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.StudioCardSurface
import com.example.ui.theme.StudioDeepSpace
import com.example.ui.theme.StudioElectricBlue
import com.example.ui.theme.StudioGlassBorder
import com.example.ui.theme.StudioLavenderText
import com.example.ui.theme.StudioRoyalPurple

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveStreamsScreen(
    streams: List<LiveStreamSession>,
    activeStreamId: String?,
    liveChatByStream: Map<String, List<LiveStreamChatMessage>>,
    currentUserId: String,
    isAdminOrMod: Boolean,
    onStartLive: (title: String, category: String, recordingPermitted: Boolean) -> Unit,
    onJoinLive: (String) -> Unit,
    onLeaveLive: () -> Unit,
    onEndLive: (streamId: String, forceTerminate: Boolean) -> Unit,
    onSendLiveChat: (streamId: String, text: String, type: LiveChatType) -> Unit,
    onSendGift: (creatorId: String, gift: VirtualGiftItem, provider: String, streamId: String) -> Unit,
    onMuteOrBanViewer: (streamId: String, userId: String, handle: String, muteOnly: Boolean) -> Unit,
    onReportStream: (ReportTargetType, String, String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeStream = streams.find { it.id == activeStreamId }
    BackHandler {
        if (activeStream != null) {
            onLeaveLive()
        } else {
            onBack()
        }
    }

    var showGoLiveDialog by remember { mutableStateOf(false) }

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
                .widthIn(max = 780.dp)
                .fillMaxSize(),
        ) {
            if (activeStream == null) {
                LiveLobbyView(
                    streams = streams,
                    onOpenGoLive = { showGoLiveDialog = true },
                    onJoinLive = onJoinLive,
                    onBack = onBack,
                )
            } else {
                LiveRoomView(
                    stream = activeStream,
                    messages = liveChatByStream[activeStream.id].orEmpty(),
                    currentUserId = currentUserId,
                    isAdminOrMod = isAdminOrMod,
                    onLeave = onLeaveLive,
                    onEndLive = onEndLive,
                    onSendLiveChat = onSendLiveChat,
                    onSendGift = onSendGift,
                    onMuteOrBanViewer = onMuteOrBanViewer,
                    onReportStream = onReportStream,
                )
            }
        }
    }

    if (showGoLiveDialog) {
        GoLiveSetupDialog(
            onDismiss = { showGoLiveDialog = false },
            onConfirmGoLive = { title, category, rec ->
                showGoLiveDialog = false
                onStartLive(title, category, rec)
            },
        )
    }
}

@Composable
private fun LiveLobbyView(
    streams: List<LiveStreamSession>,
    onOpenGoLive: () -> Unit,
    onJoinLive: (String) -> Unit,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp).testTag("live_lobby_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
            }
            Column {
                Text("AM Live Studio", style = MaterialTheme.typography.headlineSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                Text("LiveKit SFU token-authenticated broadcasts", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
            }
        }
        StudioGradientPill(
            text = "Go Live",
            onClick = onOpenGoLive,
            modifier = Modifier.testTag("go_live_button"),
        )
    }

    val liveNow = streams.filter { it.status == LiveStreamStatus.LIVE }
    val recentEnded = streams.filter { it.status != LiveStreamStatus.LIVE }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (liveNow.isEmpty()) {
            item {
                Surface(
                    color = StudioCardSurface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioGlassBorder, RoundedCornerShape(18.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.LiveTv, contentDescription = null, tint = StudioElectricBlue, modifier = Modifier.size(36.dp))
                        Text("No Active Live Streams", style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
                        Text(
                            "Tap Go Live with camera and microphone permissions to start a real LiveKit broadcast room synced over Supabase Realtime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioLavenderText,
                        )
                    }
                }
            }
        } else {
            item {
                Text("LIVE NOW (${liveNow.size})", style = MaterialTheme.typography.labelMedium, color = SignalRed, fontWeight = FontWeight.Bold)
            }
            items(liveNow, key = { it.id }) { stream ->
                LiveStreamCard(stream = stream, onJoin = { onJoinLive(stream.id) })
            }
        }

        if (recentEnded.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("ENDED / RECORDED SESSIONS", style = MaterialTheme.typography.labelMedium, color = StudioLavenderText)
            }
            items(recentEnded, key = { it.id }) { stream ->
                LiveStreamCard(stream = stream, onJoin = { onJoinLive(stream.id) })
            }
        }
    }
}

@Composable
private fun LiveStreamCard(
    stream: LiveStreamSession,
    onJoin: () -> Unit,
) {
    Surface(
        color = StudioCardSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (stream.status == LiveStreamStatus.LIVE) SignalRed.copy(alpha = 0.7f) else StudioGlassBorder, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable { onJoin() }
            .testTag("join_live_${stream.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (stream.status == LiveStreamStatus.LIVE) SignalRed else StudioElectricBlue.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = stream.status.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Text(stream.category, style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Visibility, contentDescription = "Viewers", tint = PureWhite, modifier = Modifier.size(14.dp))
                    Text("${stream.viewerCount}", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                }
            }
            Text(stream.title, style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${stream.hostName} (${stream.hostHandle})", style = MaterialTheme.typography.bodySmall, color = StudioLavenderText)
                if (stream.hostVerified) {
                    Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = StudioElectricBlue, modifier = Modifier.size(14.dp))
                }
            }
            if (stream.recordingPermitted) {
                Text("Recording enabled with host consent", style = MaterialTheme.typography.labelSmall, color = StudioElectricBlue)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveRoomView(
    stream: LiveStreamSession,
    messages: List<LiveStreamChatMessage>,
    currentUserId: String,
    isAdminOrMod: Boolean,
    onLeave: () -> Unit,
    onEndLive: (streamId: String, forceTerminate: Boolean) -> Unit,
    onSendLiveChat: (streamId: String, text: String, type: LiveChatType) -> Unit,
    onSendGift: (creatorId: String, gift: VirtualGiftItem, provider: String, streamId: String) -> Unit,
    onMuteOrBanViewer: (streamId: String, userId: String, handle: String, muteOnly: Boolean) -> Unit,
    onReportStream: (ReportTargetType, String, String, String) -> Unit,
) {
    val isHost = stream.hostId == currentUserId
    var chatDraft by remember { mutableStateOf("") }
    var showGiftSheet by remember { mutableStateOf(false) }
    var selectedProvider by remember { mutableStateOf("STRIPE_CONNECT") }
    var moderateMsg by remember { mutableStateOf<LiveStreamChatMessage?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Room Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onLeave, modifier = Modifier.size(48.dp).testTag("live_room_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Leave room", tint = PureWhite)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.FiberManualRecord, contentDescription = null, tint = SignalRed, modifier = Modifier.size(10.dp))
                        Text(stream.title, style = MaterialTheme.typography.titleMedium, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${stream.hostHandle} • ${stream.viewerCount} watching", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onReportStream(ReportTargetType.LIVE_STREAM, stream.id, stream.title, "Live stream safety review") },
                    modifier = Modifier.size(48.dp).testTag("report_live_stream_button"),
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = "Report live stream", tint = PureWhite)
                }
                if (isHost || isAdminOrMod) {
                    Button(
                        onClick = { onEndLive(stream.id, !isHost && isAdminOrMod) },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("end_live_stream_button"),
                    ) {
                        Icon(Icons.Filled.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isHost) "End" else "Terminate")
                    }
                }
            }
        }

        // LiveKit Connection Stage Banner
        Surface(
            color = StudioCardSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(1.dp, if (stream.hasServerToken) StudioElectricBlue else StudioGlassBorder, RoundedCornerShape(14.dp)),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (stream.hasServerToken) "LIVEKIT SFU TOKEN ACTIVE • ${stream.roomName}" else "BROADCAST SIGNAL STATUS • ${stream.roomName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (stream.hasServerToken) StudioElectricBlue else StudioLavenderText,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stream.tokenStatusMessage.ifBlank {
                        "Requires LiveKit Cloud secrets (LIVEKIT_API_KEY / LIVEKIT_API_SECRET) in Supabase Edge Secrets for live video relay."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite,
                )
                if (stream.recordingPermitted) {
                    Text("Recording notice: Host consented to session recording.", style = MaterialTheme.typography.labelSmall, color = StudioRoyalPurple)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Quick Reactions & Gift Trigger
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(listOf("🔥", "💜", "🎬", "👏", "✨"), key = { it }) { emoji ->
                Surface(
                    color = StudioCardSurface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .border(1.dp, StudioGlassBorder, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSendLiveChat(stream.id, emoji, LiveChatType.REACTION) },
                ) {
                    Text(emoji, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            if (!isHost) {
                item {
                    Surface(
                        color = StudioRoyalPurple,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { showGiftSheet = !showGiftSheet }
                            .testTag("open_live_gift_tray"),
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CardGiftcard, contentDescription = "Send Gift", tint = PureWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Send Gift", style = MaterialTheme.typography.labelMedium, color = PureWhite, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (showGiftSheet && !isHost) {
            Surface(
                color = StudioCardSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .border(1.dp, StudioElectricBlue, RoundedCornerShape(16.dp)),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Send Virtual Gift (Gateway Verified)", style = MaterialTheme.typography.labelLarge, color = PureWhite)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("STRIPE_CONNECT" to "Stripe", "PAYPAL" to "PayPal", "JAZZCASH" to "JazzCash", "EASYPAISA" to "Easypaisa").forEach { (key, label) ->
                            FilterChip(
                                selected = selectedProvider == key,
                                onClick = { selectedProvider = key },
                                label = { Text(label) },
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MonetizationAndPaymentEngine.VIRTUAL_GIFT_CATALOG, key = { it.code }) { gift ->
                            OutlinedButton(
                                onClick = {
                                    onSendGift(stream.hostId, gift, selectedProvider, stream.id)
                                    showGiftSheet = false
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("live_gift_${gift.code}"),
                            ) {
                                Text("${gift.name} ($${String.format("%.2f", gift.priceUsd)})", color = PureWhite)
                            }
                        }
                    }
                }
            }
        }

        // Live Chat Feed
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                Surface(
                    color = when (msg.type) {
                        LiveChatType.GIFT -> StudioRoyalPurple.copy(alpha = 0.25f)
                        LiveChatType.SYSTEM -> ObsidianBlack
                        else -> StudioCardSurface
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = (isHost || isAdminOrMod) && msg.senderId != currentUserId) {
                            moderateMsg = msg
                        },
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${msg.senderHandle} • ${msg.timestamp}", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                        }
                    }
                }
            }
        }

        // Chat Input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = chatDraft,
                onValueChange = { chatDraft = it },
                placeholder = { Text("Comment in live chat...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("live_chat_input"),
                shape = RoundedCornerShape(22.dp),
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(StudioBrandGradient)
                    .clickable {
                        if (chatDraft.isNotBlank()) {
                            onSendLiveChat(stream.id, chatDraft, LiveChatType.CHAT)
                            chatDraft = ""
                        }
                    }
                    .testTag("send_live_chat_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Send, contentDescription = "Send live comment", tint = PureWhite, modifier = Modifier.size(20.dp))
            }
        }
    }

    moderateMsg?.let { target ->
        AlertDialog(
            onDismissRequest = { moderateMsg = null },
            containerColor = StudioCardSurface,
            title = { Text("Moderate ${target.senderHandle}", color = PureWhite) },
            text = { Text("Mute viewer in live chat or block them from this broadcast.", color = StudioLavenderText) },
            confirmButton = {
                TextButton(onClick = {
                    onMuteOrBanViewer(stream.id, target.senderId, target.senderHandle, false)
                    moderateMsg = null
                }) {
                    Icon(Icons.Filled.Block, contentDescription = null, tint = SignalRed, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Block Viewer", color = SignalRed)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onMuteOrBanViewer(stream.id, target.senderId, target.senderHandle, true)
                    moderateMsg = null
                }) {
                    Icon(Icons.Filled.MicOff, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Mute Chat", color = PureWhite)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoLiveSetupDialog(
    onDismiss: () -> Unit,
    onConfirmGoLive: (title: String, category: String, recordingPermitted: Boolean) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Music & Studio") }
    var recordingPermitted by remember { mutableStateOf(false) }
    var permError by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        val camOk = granted[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val micOk = granted[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (camOk && micOk) {
            onConfirmGoLive(title, category, recordingPermitted)
        } else {
            permError = "Camera & Microphone permissions are required to broadcast live."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioCardSurface,
        title = { Text("Start AM Live Broadcast", color = PureWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; permError = null },
                    label = { Text("Stream Title") },
                    placeholder = { Text("Late Night Synth Jam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("live_title_input"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Music & Studio", "Cinema & Editing", "Q&A", "Behind the Scenes").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { recordingPermitted = !recordingPermitted },
                ) {
                    Checkbox(checked = recordingPermitted, onCheckedChange = { recordingPermitted = it })
                    Text("Permit session recording (host consent)", style = MaterialTheme.typography.bodySmall, color = StudioLavenderText)
                }
                if (!permError.isNullOrBlank()) {
                    Text(permError!!, style = MaterialTheme.typography.labelSmall, color = SignalRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length < 3) {
                        permError = "Enter a stream title (min 3 characters)."
                        return@Button
                    }
                    val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (camOk && micOk) {
                        onConfirmGoLive(title, category, recordingPermitted)
                    } else {
                        permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                modifier = Modifier.testTag("confirm_go_live_button"),
            ) {
                Text("Go Live Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = StudioLavenderText)
            }
        },
    )
}
