package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.supabase.SupabaseParsers
import com.example.model.CallRecord
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.CreatorUser
import com.example.model.ReportTargetType
import com.example.ui.components.ReportAndBlockDialog
import com.example.ui.components.StudioAvatar
import com.example.ui.theme.ChatBlueBorder
import com.example.ui.theme.ChatCyanAccent
import com.example.ui.theme.ChatElectricBlue
import com.example.ui.theme.ChatMidnightSurface
import com.example.ui.theme.ChatNavyElevated
import com.example.ui.theme.ChatObsidianBg
import com.example.ui.theme.ChatSoftBlueText
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class PendingCallRequest(
    val peerUserId: String?,
    val peerName: String,
    val peerHandle: String,
    val isVideo: Boolean,
)

private enum class ChatFilterChip(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    DIRECT("1-to-1"),
    GROUPS("Groups"),
}

@Composable
fun MessagesScreen(
    conversations: List<ChatConversation>,
    callHistory: List<CallRecord>,
    users: List<CreatorUser>,
    currentUserId: String,
    selectedConversationId: String?,
    typingConversationId: String?,
    typingPeersByConversation: Map<String, String> = emptyMap(),
    playingVoiceMessageId: String?,
    onSelectConversation: (String?) -> Unit,
    onSendMessage: (conversationId: String, text: String, isVoice: Boolean, voiceSec: Int, mediaUri: String?, isVideoHint: Boolean) -> Unit,
    onDeleteMessage: (conversationId: String, messageId: String) -> Unit,
    onTypingChanged: (conversationId: String, isTyping: Boolean) -> Unit,
    onCreateConversation: (title: String, peerUserId: String?, isGroup: Boolean, memberIds: List<String>) -> String,
    onToggleMuteConversation: (String) -> Unit,
    onMarkRead: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onStartVoiceRecording: (Context) -> Boolean,
    onStopAndSendVoiceRecording: (conversationId: String, fallbackSec: Int) -> Unit,
    onCancelVoiceRecording: () -> Unit,
    onToggleVoicePlayback: (Context, ChatMessage) -> Unit,
    onStartCall: (peerUserId: String?, peerName: String, peerHandle: String, isVideo: Boolean) -> Unit,
    onReport: (ReportTargetType, String, String, String) -> Unit,
    onBlockUser: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf("Chats") }
    var conversationSearchQuery by remember { mutableStateOf("") }
    var activeChatFilter by remember { mutableStateOf(ChatFilterChip.ALL) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showProfileInChat by remember { mutableStateOf(false) }
    var pendingCallRequest by remember { mutableStateOf<PendingCallRequest?>(null) }
    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val pending = pendingCallRequest
        pendingCallRequest = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationsGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }
        if (pending != null) {
            val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            val camOk = !pending.isVideo || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            if (micOk && camOk) {
                onStartCall(pending.peerUserId, pending.peerName, pending.peerHandle, pending.isVideo)
            }
        }
    }

    fun launchSafeCall(peerUserId: String?, peerName: String, peerHandle: String, isVideo: Boolean) {
        val micMissing = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        val camMissing = isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        val notifMissing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

        if (micMissing || camMissing) {
            val toRequest = buildList {
                if (micMissing) add(Manifest.permission.RECORD_AUDIO)
                if (camMissing) add(Manifest.permission.CAMERA)
                if (notifMissing) add(Manifest.permission.POST_NOTIFICATIONS)
            }.toTypedArray()
            pendingCallRequest = PendingCallRequest(peerUserId, peerName, peerHandle, isVideo)
            callPermissionsLauncher.launch(toRequest)
        } else {
            onStartCall(peerUserId, peerName, peerHandle, isVideo)
        }
    }

    val filteredConversations = remember(conversations, conversationSearchQuery, activeChatFilter) {
        val q = conversationSearchQuery.trim().lowercase()
        conversations.filter { convo ->
            val matchesFilter = when (activeChatFilter) {
                ChatFilterChip.ALL -> true
                ChatFilterChip.UNREAD -> convo.unreadCount > 0
                ChatFilterChip.DIRECT -> !convo.isGroup
                ChatFilterChip.GROUPS -> convo.isGroup
            }
            val matchesQuery = q.isEmpty() ||
                convo.title.lowercase().contains(q) ||
                convo.handleOrSubtitle.lowercase().contains(q) ||
                convo.lastMessage.lowercase().contains(q) ||
                convo.messages.any { it.text.lowercase().contains(q) }
            matchesFilter && matchesQuery
        }
    }

    val totalUnreadCount = remember(conversations) { conversations.sumOf { it.unreadCount } }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ChatObsidianBg),
    ) {
        val isTwoPane = maxWidth >= 840.dp
        val activeConversation = conversations.find { it.id == selectedConversationId }
            ?: if (isTwoPane) conversations.firstOrNull() else null
        val activePeerUser = remember(activeConversation, users) {
            activeConversation?.peerUserId?.let { pid -> users.find { it.id == pid } }
        }
        val activeTypistName = remember(activeConversation, typingConversationId, typingPeersByConversation) {
            val cid = activeConversation?.id
            when {
                cid == null -> null
                typingPeersByConversation.containsKey(cid) -> typingPeersByConversation[cid]
                typingConversationId == cid -> activeConversation.title
                else -> null
            }
        }

        if (!isTwoPane && activeConversation != null) {
            BackHandler {
                if (showProfileInChat) {
                    showProfileInChat = false
                } else {
                    onSelectConversation(null)
                }
            }
            if (showProfileInChat) {
                var profileImagePreview by remember { mutableStateOf<String?>(null) }
                var profileVideoPreview by remember { mutableStateOf<String?>(null) }
                var showReportBlockFromProfile by remember { mutableStateOf(false) }

                ChatUserProfileContent(
                    conversation = activeConversation,
                    peerUser = activePeerUser,
                    allUsers = users,
                    playingVoiceMessageId = playingVoiceMessageId,
                    onToggleFollow = onToggleFollow,
                    onStartVoiceCall = {
                        launchSafeCall(
                            activeConversation.peerUserId,
                            activeConversation.title,
                            activeConversation.handleOrSubtitle,
                            false,
                        )
                    },
                    onStartVideoCall = {
                        launchSafeCall(
                            activeConversation.peerUserId,
                            activeConversation.title,
                            activeConversation.handleOrSubtitle,
                            true,
                        )
                    },
                    onToggleMute = { onToggleMuteConversation(activeConversation.id) },
                    onOpenReportOrBlock = { showReportBlockFromProfile = true },
                    onImageClick = { uri -> profileImagePreview = uri },
                    onVideoClick = { uri -> profileVideoPreview = uri },
                    onToggleVoicePlay = { msg -> onToggleVoicePlayback(context, msg) },
                    onClose = { showProfileInChat = false },
                    modifier = Modifier
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                )

                if (profileImagePreview != null) {
                    ImageLightboxDialog(imageUri = profileImagePreview!!, onDismiss = { profileImagePreview = null })
                }
                if (profileVideoPreview != null) {
                    VideoLightboxDialog(videoUri = profileVideoPreview!!, onDismiss = { profileVideoPreview = null })
                }
                if (showReportBlockFromProfile) {
                    ReportAndBlockDialog(
                        targetLabel = activeConversation.title,
                        canBlockUser = activeConversation.peerUserId != null,
                        onDismiss = { showReportBlockFromProfile = false },
                        onSubmitReport = { reason ->
                            onReport(ReportTargetType.MESSAGE, activeConversation.id, activeConversation.title, reason)
                        },
                        onBlockUser = {
                            activeConversation.peerUserId?.let { peerId ->
                                onBlockUser(peerId, activeConversation.title)
                                showProfileInChat = false
                                onSelectConversation(null)
                            }
                        },
                    )
                }
            } else {
                ChatDetailScreen(
                    conversation = activeConversation,
                    peerUser = activePeerUser,
                    allUsers = users,
                    typistName = activeTypistName,
                    playingVoiceMessageId = playingVoiceMessageId,
                    showBackArrow = true,
                    onBack = {
                        showProfileInChat = false
                        onSelectConversation(null)
                    },
                    onOpenProfile = { showProfileInChat = true },
                    onSendMessage = { text, mediaUri, isVideo ->
                        onSendMessage(activeConversation.id, text, false, 0, mediaUri, isVideo)
                    },
                    onDeleteMessage = { msgId ->
                        onDeleteMessage(activeConversation.id, msgId)
                    },
                    onTypingChanged = { isTyping ->
                        onTypingChanged(activeConversation.id, isTyping)
                    },
                    onStartVoiceRecording = onStartVoiceRecording,
                    onStopAndSendVoiceRecording = { fallbackSec ->
                        onStopAndSendVoiceRecording(activeConversation.id, fallbackSec)
                    },
                    onCancelVoiceRecording = onCancelVoiceRecording,
                    onToggleVoicePlayback = onToggleVoicePlayback,
                    onToggleMute = { onToggleMuteConversation(activeConversation.id) },
                    onStartVoiceCall = {
                        launchSafeCall(
                            activeConversation.peerUserId,
                            activeConversation.title,
                            activeConversation.handleOrSubtitle,
                            false,
                        )
                    },
                    onStartVideoCall = {
                        launchSafeCall(
                            activeConversation.peerUserId,
                            activeConversation.title,
                            activeConversation.handleOrSubtitle,
                            true,
                        )
                    },
                    onReport = { reason ->
                        onReport(ReportTargetType.MESSAGE, activeConversation.id, activeConversation.title, reason)
                    },
                    onBlockPeer = {
                        activeConversation.peerUserId?.let { peerId ->
                            onBlockUser(peerId, activeConversation.title)
                            onSelectConversation(null)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = (if (isTwoPane) Modifier.width(360.dp) else Modifier.fillMaxWidth())
                        .fillMaxHeight()
                        .background(ChatObsidianBg)
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                "AM Studio Chat",
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = ChatCyanAccent)
                                Text(
                                    "Supabase Realtime • Black & Blue Encrypted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChatSoftBlueText,
                                )
                            }
                        }
                        IconButton(
                            onClick = { showNewChatDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(ChatElectricBlue)
                                .testTag("new_chat_button"),
                        ) {
                            Icon(Icons.Filled.AddComment, contentDescription = "New chat or group", tint = PureWhite)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Chats", "Calls").forEach { tab ->
                            val selected = activeTab == tab
                            Surface(
                                color = if (selected) ChatElectricBlue else ChatNavyElevated,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .border(1.dp, if (selected) ChatCyanAccent.copy(alpha = 0.5f) else ChatBlueBorder, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { activeTab = tab }
                                    .testTag("messages_tab_${tab.lowercase()}"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        tab,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) PureWhite else ChatSoftBlueText,
                                    )
                                    if (tab == "Chats" && totalUnreadCount > 0) {
                                        Spacer(Modifier.width(6.dp))
                                        Badge(containerColor = if (selected) PureWhite else ChatCyanAccent, contentColor = ChatObsidianBg) {
                                            Text(totalUnreadCount.toString())
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (activeTab == "Chats") {
                        OutlinedTextField(
                            value = conversationSearchQuery,
                            onValueChange = { conversationSearchQuery = it },
                            placeholder = { Text("Search chats, creators, or messages...", color = MutedAsh) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ChatSoftBlueText) },
                            trailingIcon = {
                                if (conversationSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { conversationSearchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = PureWhite)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ChatMidnightSurface,
                                unfocusedContainerColor = ChatMidnightSurface,
                                focusedBorderColor = ChatElectricBlue,
                                unfocusedBorderColor = ChatBlueBorder,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("conversation_search_input"),
                        )

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(ChatFilterChip.entries, key = { it.name }) { chip ->
                                val selected = activeChatFilter == chip
                                val chipLabel = if (chip == ChatFilterChip.UNREAD && totalUnreadCount > 0) {
                                    "${chip.label} ($totalUnreadCount)"
                                } else {
                                    chip.label
                                }
                                Surface(
                                    color = if (selected) ChatElectricBlue else ChatMidnightSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .border(1.dp, if (selected) ChatCyanAccent.copy(alpha = 0.6f) else ChatBlueBorder, RoundedCornerShape(12.dp))
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { activeChatFilter = chip }
                                        .testTag("chat_filter_${chip.name.lowercase()}"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = chipLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) PureWhite else ChatSoftBlueText,
                                        )
                                    }
                                }
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
                            Surface(
                                color = ChatMidnightSurface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .border(1.dp, ChatBlueBorder, RoundedCornerShape(14.dp)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = ChatCyanAccent)
                                    Text(
                                        "Enable notifications for unread messages & calls",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMist,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Button(
                                        onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ChatElectricBlue, contentColor = PureWhite),
                                        modifier = Modifier.height(36.dp),
                                    ) {
                                        Text("Enable")
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (filteredConversations.isEmpty()) {
                                item(key = "empty_chats") {
                                    Surface(
                                        color = ChatMidnightSurface,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, ChatBlueBorder, RoundedCornerShape(16.dp)),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(Icons.Filled.Search, contentDescription = null, tint = ChatSoftBlueText)
                                            Text("No matching conversations", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                            Text(
                                                "Try another search query or start a new 1-to-1 chat.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedAsh,
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(filteredConversations, key = { it.id }) { convo ->
                                    val isTypingHere = typingPeersByConversation.containsKey(convo.id) || typingConversationId == convo.id
                                    val selectedInTwoPane = isTwoPane && activeConversation?.id == convo.id
                                    Surface(
                                        color = if (selectedInTwoPane) ChatNavyElevated else ChatMidnightSurface,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(
                                                width = if (selectedInTwoPane || convo.unreadCount > 0) 1.5.dp else 1.dp,
                                                color = when {
                                                    selectedInTwoPane -> ChatElectricBlue
                                                    convo.unreadCount > 0 -> ChatCyanAccent.copy(alpha = 0.5f)
                                                    else -> ChatBlueBorder
                                                },
                                                shape = RoundedCornerShape(16.dp),
                                            )
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                onMarkRead(convo.id)
                                                onSelectConversation(convo.id)
                                            }
                                            .testTag("conversation_${convo.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box {
                                                StudioAvatar(
                                                    displayName = convo.title,
                                                    avatarRes = convo.avatarRes,
                                                    avatarUri = convo.avatarUri,
                                                    size = 50.dp,
                                                )
                                                if (convo.isGroup) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .size(18.dp)
                                                            .clip(CircleShape)
                                                            .background(ChatElectricBlue),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(Icons.Filled.Group, contentDescription = "Group", tint = PureWhite, modifier = Modifier.size(12.dp))
                                                    }
                                                } else {
                                                    OnlineStatusDot(
                                                        isOnline = convo.isPeerOnline,
                                                        borderColor = if (selectedInTwoPane) ChatNavyElevated else ChatMidnightSurface,
                                                        size = 13.dp,
                                                        showOfflineDot = true,
                                                        modifier = Modifier.align(Alignment.BottomEnd),
                                                    )
                                                }
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        convo.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = PureWhite,
                                                        fontWeight = if (convo.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (convo.isMuted) {
                                                        Spacer(Modifier.width(6.dp))
                                                        Icon(Icons.Filled.NotificationsOff, contentDescription = "Muted", tint = MutedAsh, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                                Text(
                                                    text = if (isTypingHere) {
                                                        "${typingPeersByConversation[convo.id] ?: convo.title} is typing..."
                                                    } else {
                                                        convo.lastMessage
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = when {
                                                        isTypingHere -> ChatCyanAccent
                                                        convo.unreadCount > 0 -> PureWhite
                                                        else -> SilverMist.copy(alpha = 0.78f)
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    convo.lastTimestamp,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (convo.unreadCount > 0) ChatCyanAccent else MutedAsh,
                                                )
                                                if (convo.unreadCount > 0) {
                                                    Badge(containerColor = ChatElectricBlue, contentColor = PureWhite) {
                                                        Text(convo.unreadCount.toString())
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val callablePeers = users.filter {
                            it.id != currentUserId && !it.isBlocked && !it.isSuspended
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
                                item(key = "notif_prompt") {
                                    Surface(
                                        color = ChatNavyElevated,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, ChatBlueBorder, RoundedCornerShape(16.dp)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Icon(
                                                Icons.Filled.NotificationsActive,
                                                contentDescription = null,
                                                tint = ChatCyanAccent,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Incoming Call Alerts",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = PureWhite,
                                                )
                                                Text(
                                                    "Allow notifications so incoming voice and video calls ring in the background.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SilverMist,
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = ChatElectricBlue,
                                                    contentColor = PureWhite,
                                                ),
                                                modifier = Modifier.testTag("enable_call_notifications_button"),
                                            ) {
                                                Text("Allow")
                                            }
                                        }
                                    }
                                }
                            }

                            if (callablePeers.isNotEmpty()) {
                                item(key = "quick_call_header") {
                                    Text(
                                        "START 1-TO-1 WEBRTC CALL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChatSoftBlueText,
                                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                                    )
                                }
                                items(callablePeers, key = { "peer_${it.id}" }) { peer ->
                                    Surface(
                                        color = ChatMidnightSurface,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, ChatBlueBorder, RoundedCornerShape(16.dp)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box {
                                                StudioAvatar(
                                                    displayName = peer.displayName,
                                                    avatarRes = peer.avatarRes,
                                                    avatarUri = peer.avatarUri,
                                                    size = 44.dp,
                                                )
                                                OnlineStatusDot(
                                                    isOnline = peer.isOnline,
                                                    borderColor = ChatMidnightSurface,
                                                    size = 11.dp,
                                                    modifier = Modifier.align(Alignment.BottomEnd),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    peer.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = PureWhite,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    "${peer.handle} • ${peer.lastSeenLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (peer.isOnline) OnlineGreen else MutedAsh,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            IconButton(
                                                onClick = { launchSafeCall(peer.id, peer.displayName, peer.handle, false) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("quick_voice_call_${peer.id}"),
                                            ) {
                                                Icon(Icons.Filled.Call, contentDescription = "Voice call ${peer.displayName}", tint = ChatCyanAccent)
                                            }
                                            IconButton(
                                                onClick = { launchSafeCall(peer.id, peer.displayName, peer.handle, true) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("quick_video_call_${peer.id}"),
                                            ) {
                                                Icon(Icons.Filled.Videocam, contentDescription = "Video call ${peer.displayName}", tint = ChatCyanAccent)
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "call_history_header") {
                                Text(
                                    "RECENT CALL HISTORY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChatSoftBlueText,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                )
                            }

                            if (callHistory.isEmpty()) {
                                item(key = "empty_call_history") {
                                    Surface(
                                        color = ChatMidnightSurface,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, ChatBlueBorder, RoundedCornerShape(16.dp)),
                                    ) {
                                        Text(
                                            "No voice or video calls yet. Tap a creator above or open any 1-to-1 chat to place a real WebRTC call.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedAsh,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }
                            } else {
                                items(callHistory, key = { it.id }) { call ->
                                    Surface(
                                        color = ChatMidnightSurface,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, ChatBlueBorder, RoundedCornerShape(16.dp)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    call.isMissed -> Icons.AutoMirrored.Filled.CallMissed
                                                    call.isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                                                    else -> Icons.AutoMirrored.Filled.CallReceived
                                                },
                                                contentDescription = null,
                                                tint = if (call.isMissed) SignalRed else ChatCyanAccent,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(call.peerName, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                                Text(
                                                    "${if (call.isVideo) "Video" else "Voice"} • ${call.durationLabel} • ${call.timestamp}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (call.isMissed) SignalRed else MutedAsh,
                                                )
                                            }
                                            IconButton(
                                                onClick = { launchSafeCall(call.peerUserId, call.peerName, call.peerHandle, false) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("redial_voice_${call.id}"),
                                            ) {
                                                Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = PureWhite)
                                            }
                                            IconButton(
                                                onClick = { launchSafeCall(call.peerUserId, call.peerName, call.peerHandle, true) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("redial_video_${call.id}"),
                                            ) {
                                                Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = PureWhite)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isTwoPane) {
                    VerticalDivider(color = ChatBlueBorder)
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (activeConversation != null) {
                            ChatDetailScreen(
                                conversation = activeConversation,
                                peerUser = activePeerUser,
                                allUsers = users,
                                typistName = activeTypistName,
                                playingVoiceMessageId = playingVoiceMessageId,
                                showBackArrow = false,
                                onBack = { onSelectConversation(null) },
                                onOpenProfile = { showProfileInChat = !showProfileInChat },
                                onSendMessage = { text, mediaUri, isVideo ->
                                    onSendMessage(activeConversation.id, text, false, 0, mediaUri, isVideo)
                                },
                                onDeleteMessage = { msgId ->
                                    onDeleteMessage(activeConversation.id, msgId)
                                },
                                onTypingChanged = { isTyping ->
                                    onTypingChanged(activeConversation.id, isTyping)
                                },
                                onStartVoiceRecording = onStartVoiceRecording,
                                onStopAndSendVoiceRecording = { fallbackSec ->
                                    onStopAndSendVoiceRecording(activeConversation.id, fallbackSec)
                                },
                                onCancelVoiceRecording = onCancelVoiceRecording,
                                onToggleVoicePlayback = onToggleVoicePlayback,
                                onToggleMute = { onToggleMuteConversation(activeConversation.id) },
                                onStartVoiceCall = {
                                    launchSafeCall(
                                        activeConversation.peerUserId,
                                        activeConversation.title,
                                        activeConversation.handleOrSubtitle,
                                        false,
                                    )
                                },
                                onStartVideoCall = {
                                    launchSafeCall(
                                        activeConversation.peerUserId,
                                        activeConversation.title,
                                        activeConversation.handleOrSubtitle,
                                        true,
                                    )
                                },
                                onReport = { reason ->
                                    onReport(ReportTargetType.MESSAGE, activeConversation.id, activeConversation.title, reason)
                                },
                                onBlockPeer = {
                                    activeConversation.peerUserId?.let { peerId ->
                                        onBlockUser(peerId, activeConversation.title)
                                        onSelectConversation(null)
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ChatObsidianBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Select a conversation to begin real-time messaging", color = ChatSoftBlueText)
                            }
                        }
                    }

                    if (showProfileInChat && activeConversation != null) {
                        var desktopImg by remember { mutableStateOf<String?>(null) }
                        var desktopVid by remember { mutableStateOf<String?>(null) }
                        var desktopReport by remember { mutableStateOf(false) }

                        VerticalDivider(color = ChatBlueBorder)
                        ChatUserProfileContent(
                            conversation = activeConversation,
                            peerUser = activePeerUser,
                            allUsers = users,
                            playingVoiceMessageId = playingVoiceMessageId,
                            onToggleFollow = onToggleFollow,
                            onStartVoiceCall = {
                                launchSafeCall(
                                    activeConversation.peerUserId,
                                    activeConversation.title,
                                    activeConversation.handleOrSubtitle,
                                    false,
                                )
                            },
                            onStartVideoCall = {
                                launchSafeCall(
                                    activeConversation.peerUserId,
                                    activeConversation.title,
                                    activeConversation.handleOrSubtitle,
                                    true,
                                )
                            },
                            onToggleMute = { onToggleMuteConversation(activeConversation.id) },
                            onOpenReportOrBlock = { desktopReport = true },
                            onImageClick = { desktopImg = it },
                            onVideoClick = { desktopVid = it },
                            onToggleVoicePlay = { msg -> onToggleVoicePlayback(context, msg) },
                            onClose = { showProfileInChat = false },
                            modifier = Modifier
                                .width(320.dp)
                                .fillMaxHeight()
                                .statusBarsPadding(),
                        )
                        if (desktopImg != null) {
                            ImageLightboxDialog(imageUri = desktopImg!!, onDismiss = { desktopImg = null })
                        }
                        if (desktopVid != null) {
                            VideoLightboxDialog(videoUri = desktopVid!!, onDismiss = { desktopVid = null })
                        }
                        if (desktopReport) {
                            ReportAndBlockDialog(
                                targetLabel = activeConversation.title,
                                canBlockUser = activeConversation.peerUserId != null,
                                onDismiss = { desktopReport = false },
                                onSubmitReport = { reason ->
                                    onReport(ReportTargetType.MESSAGE, activeConversation.id, activeConversation.title, reason)
                                },
                                onBlockUser = {
                                    activeConversation.peerUserId?.let { peerId ->
                                        onBlockUser(peerId, activeConversation.title)
                                        showProfileInChat = false
                                        onSelectConversation(null)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewChatDialog) {
        val availablePeers = users.filter { it.id != currentUserId && !it.isBlocked && !it.isSuspended }
        NewConversationDialog(
            availablePeers = availablePeers,
            onDismiss = { showNewChatDialog = false },
            onCreateDirect = { peer ->
                val newId = onCreateConversation(peer.displayName, peer.id, false, listOf(peer.id))
                showNewChatDialog = false
                onSelectConversation(newId)
            },
            onCreateGroup = { title, memberIds ->
                val newId = onCreateConversation(title, null, true, memberIds)
                showNewChatDialog = false
                onSelectConversation(newId)
            },
        )
    }
}

@Composable
private fun ChatDetailScreen(
    conversation: ChatConversation,
    peerUser: CreatorUser?,
    allUsers: List<CreatorUser>,
    typistName: String?,
    playingVoiceMessageId: String?,
    showBackArrow: Boolean,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onSendMessage: (text: String, mediaUri: String?, isVideo: Boolean) -> Unit,
    onDeleteMessage: (messageId: String) -> Unit,
    onTypingChanged: (isTyping: Boolean) -> Unit,
    onStartVoiceRecording: (Context) -> Boolean,
    onStopAndSendVoiceRecording: (fallbackSec: Int) -> Unit,
    onCancelVoiceRecording: () -> Unit,
    onToggleVoicePlayback: (Context, ChatMessage) -> Unit,
    onToggleMute: () -> Unit,
    onStartVoiceCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onReport: (String) -> Unit,
    onBlockPeer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var draftText by remember { mutableStateOf("") }
    var stagedMediaUri by remember { mutableStateOf<String?>(null) }
    var stagedMediaIsVideo by remember { mutableStateOf(false) }
    var lightboxImageUri by remember { mutableStateOf<String?>(null) }
    var lightboxVideoUri by remember { mutableStateOf<String?>(null) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingSec by remember { mutableIntStateOf(0) }
    var showMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showInChatSearch by remember { mutableStateOf(false) }
    var inChatSearchQuery by remember { mutableStateOf("") }
    var activeMatchCursor by remember { mutableIntStateOf(0) }

    val matchingMessageIds = remember(conversation.messages, inChatSearchQuery) {
        val q = inChatSearchQuery.trim()
        if (q.isEmpty()) {
            emptyList()
        } else {
            conversation.messages.filter { it.text.contains(q, ignoreCase = true) }.map { it.id }
        }
    }

    LaunchedEffect(matchingMessageIds) {
        activeMatchCursor = 0
        val firstMatchId = matchingMessageIds.lastOrNull()
        if (firstMatchId != null) {
            val idx = conversation.messages.indexOfFirst { it.id == firstMatchId }
            if (idx >= 0) listState.animateScrollToItem(idx)
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            stagedMediaIsVideo = mime?.startsWith("video/", ignoreCase = true) == true
            stagedMediaUri = uri.toString()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoiceRecording(context)
        }
        isRecordingVoice = true
        recordingSec = 0
    }

    LaunchedEffect(conversation.messages.size, typistName) {
        if (conversation.messages.isNotEmpty() && !showInChatSearch) {
            listState.animateScrollToItem(conversation.messages.lastIndex)
        }
    }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            while (isRecordingVoice) {
                delay(1_000L)
                recordingSec++
            }
        }
    }

    LaunchedEffect(draftText) {
        if (draftText.isNotEmpty()) {
            onTypingChanged(true)
            delay(2_800L)
            onTypingChanged(false)
        } else {
            onTypingChanged(false)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChatObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Surface(color = ChatMidnightSurface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBackArrow) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to messages", tint = PureWhite)
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenProfile() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("chat_header_profile_button"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        StudioAvatar(
                            displayName = conversation.title,
                            avatarRes = conversation.avatarRes,
                            avatarUri = conversation.avatarUri,
                            size = 42.dp,
                        )
                        OnlineStatusDot(
                            isOnline = conversation.isPeerOnline,
                            borderColor = ChatMidnightSurface,
                            size = 12.dp,
                            showOfflineDot = !conversation.isGroup,
                            modifier = Modifier.align(Alignment.BottomEnd),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            conversation.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (!typistName.isNullOrBlank()) {
                                "$typistName is typing..."
                            } else {
                                conversation.handleOrSubtitle
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                !typistName.isNullOrBlank() -> ChatCyanAccent
                                conversation.isPeerOnline -> OnlineGreen
                                else -> ChatSoftBlueText.copy(alpha = 0.78f)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = {
                        showInChatSearch = !showInChatSearch
                        if (!showInChatSearch) inChatSearchQuery = ""
                    },
                    modifier = Modifier.testTag("toggle_in_chat_search_button"),
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = "Search inside chat",
                        tint = if (showInChatSearch) ChatCyanAccent else PureWhite,
                    )
                }
                if (!conversation.isGroup && !conversation.peerUserId.isNullOrBlank()) {
                    IconButton(onClick = onStartVoiceCall, modifier = Modifier.testTag("chat_voice_call_button")) {
                        Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = ChatCyanAccent)
                    }
                    IconButton(onClick = onStartVideoCall, modifier = Modifier.testTag("chat_video_call_button")) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = ChatCyanAccent)
                    }
                }
                IconButton(onClick = onOpenProfile, modifier = Modifier.testTag("chat_info_button")) {
                    Icon(Icons.Filled.Info, contentDescription = "View user profile in chat", tint = ChatSoftBlueText)
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Conversation options", tint = PureWhite)
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = ChatNavyElevated,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Creator profile & media", color = PureWhite) },
                            onClick = {
                                showMenu = false
                                onOpenProfile()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (conversation.isMuted) "Unmute notifications" else "Mute notifications", color = PureWhite) },
                            onClick = {
                                showMenu = false
                                onToggleMute()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Report or Block", color = SignalRed) },
                            onClick = {
                                showMenu = false
                                showReportDialog = true
                            },
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = ChatBlueBorder)

        AnimatedVisibility(visible = showInChatSearch) {
            Surface(color = ChatMidnightSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = inChatSearchQuery,
                        onValueChange = { inChatSearchQuery = it },
                        placeholder = { Text("Find message in this chat...", color = MutedAsh) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ChatNavyElevated,
                            unfocusedContainerColor = ChatNavyElevated,
                            focusedBorderColor = ChatElectricBlue,
                            unfocusedBorderColor = ChatBlueBorder,
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("in_chat_search_input"),
                    )
                    if (matchingMessageIds.isNotEmpty()) {
                        val reversedMatches = matchingMessageIds.reversed()
                        val safeCursor = activeMatchCursor.coerceIn(0, reversedMatches.lastIndex)
                        Text(
                            "${safeCursor + 1}/${reversedMatches.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChatCyanAccent,
                        )
                        IconButton(onClick = {
                            val next = (safeCursor + 1) % reversedMatches.size
                            activeMatchCursor = next
                            val targetIdx = conversation.messages.indexOfFirst { it.id == reversedMatches[next] }
                            if (targetIdx >= 0) coroutineScope.launch { listState.animateScrollToItem(targetIdx) }
                        }) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous match", tint = PureWhite)
                        }
                        IconButton(onClick = {
                            val prev = if (safeCursor - 1 < 0) reversedMatches.lastIndex else safeCursor - 1
                            activeMatchCursor = prev
                            val targetIdx = conversation.messages.indexOfFirst { it.id == reversedMatches[prev] }
                            if (targetIdx >= 0) coroutineScope.launch { listState.animateScrollToItem(targetIdx) }
                        }) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next match", tint = PureWhite)
                        }
                    }
                    IconButton(onClick = {
                        showInChatSearch = false
                        inChatSearchQuery = ""
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close search", tint = PureWhite)
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ChatObsidianBg),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val activeSearchMsgId = matchingMessageIds.reversed().getOrNull(activeMatchCursor)
            itemsIndexed(conversation.messages, key = { _, msg -> msg.id }) { index, msg ->
                val currentDateLabel = SupabaseParsers.formatDateDivider(msg.createdAtMillis)
                val prevDateLabel = if (index > 0) {
                    SupabaseParsers.formatDateDivider(conversation.messages[index - 1].createdAtMillis)
                } else {
                    null
                }
                if (prevDateLabel == null || prevDateLabel != currentDateLabel) {
                    ChatDateDivider(label = currentDateLabel)
                }
                val isReadByPeer = msg.isFromMe &&
                    conversation.peerLastReadAtMillis > 0L &&
                    msg.createdAtMillis > 0L &&
                    conversation.peerLastReadAtMillis >= msg.createdAtMillis
                ChatBubble(
                    message = msg,
                    isGroup = conversation.isGroup,
                    isVoicePlaying = playingVoiceMessageId == msg.id,
                    isReadByPeer = isReadByPeer,
                    isSearchActiveMatch = activeSearchMsgId == msg.id,
                    searchHighlightQuery = inChatSearchQuery,
                    onToggleVoicePlay = { onToggleVoicePlayback(context, msg) },
                    onImageClick = { uri -> lightboxImageUri = uri },
                    onVideoClick = { uri -> lightboxVideoUri = uri },
                    onDeleteMessage = { onDeleteMessage(msg.id) },
                    onReportMessage = {
                        onReport("Reported message (${msg.id}): ${msg.text.take(60)}")
                    },
                )
            }
            if (!typistName.isNullOrBlank()) {
                item(key = "typing_indicator") {
                    TypingIndicatorBubble(typistName = typistName)
                }
            }
        }

        if (stagedMediaUri != null) {
            Surface(
                color = ChatMidnightSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChatBlueBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ChatNavyElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = Uri.parse(stagedMediaUri),
                            contentDescription = "Selected media to send",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (stagedMediaIsVideo) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, tint = ChatCyanAccent)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (stagedMediaIsVideo) "Video ready to send" else "Photo ready to send",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Private RLS bucket (am-chat-media)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChatSoftBlueText,
                        )
                    }
                    IconButton(onClick = {
                        stagedMediaUri = null
                        stagedMediaIsVideo = false
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove attachment", tint = PureWhite)
                    }
                }
            }
        }

        Surface(color = ChatMidnightSurface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isRecordingVoice) {
                    IconButton(
                        onClick = {
                            onCancelVoiceRecording()
                            isRecordingVoice = false
                            recordingSec = 0
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ChatNavyElevated)
                            .border(1.dp, ChatBlueBorder, CircleShape)
                            .testTag("cancel_voice_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel recording", tint = PureWhite)
                    }
                    Surface(
                        color = ChatNavyElevated,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, ChatCyanAccent.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(SignalRed),
                            )
                            Text(
                                "Recording Voice • 0:${recordingSec.toString().padStart(2, '0')}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val sec = recordingSec.coerceAtLeast(1)
                            isRecordingVoice = false
                            recordingSec = 0
                            onStopAndSendVoiceRecording(sec)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ChatElectricBlue)
                            .testTag("stop_send_voice_button"),
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop and send voice note", tint = PureWhite)
                    }
                } else {
                    IconButton(
                        onClick = {
                            mediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ChatNavyElevated)
                            .border(1.dp, ChatBlueBorder, CircleShape)
                            .testTag("pick_chat_media_button"),
                    ) {
                        Icon(Icons.Filled.AttachFile, contentDescription = "Share image or video", tint = ChatCyanAccent)
                    }
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        placeholder = {
                            Text(
                                if (stagedMediaUri != null) "Add caption..." else "Message...",
                                color = MutedAsh,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (draftText.isNotBlank() || stagedMediaUri != null) {
                                    onSendMessage(draftText, stagedMediaUri, stagedMediaIsVideo)
                                    draftText = ""
                                    stagedMediaUri = null
                                    stagedMediaIsVideo = false
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ChatNavyElevated,
                            unfocusedContainerColor = ChatNavyElevated,
                            focusedBorderColor = ChatElectricBlue,
                            unfocusedBorderColor = ChatBlueBorder,
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                    )
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                onStartVoiceRecording(context)
                                isRecordingVoice = true
                                recordingSec = 0
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ChatNavyElevated)
                            .border(1.dp, ChatBlueBorder, CircleShape)
                            .testTag("record_voice_button"),
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = "Record voice message", tint = ChatSoftBlueText)
                    }
                    IconButton(
                        onClick = {
                            if (draftText.isNotBlank() || stagedMediaUri != null) {
                                onSendMessage(draftText, stagedMediaUri, stagedMediaIsVideo)
                                draftText = ""
                                stagedMediaUri = null
                                stagedMediaIsVideo = false
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ChatElectricBlue)
                            .testTag("send_message_button"),
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = "Send message", tint = PureWhite)
                    }
                }
            }
        }
    }

    if (lightboxImageUri != null) {
        ImageLightboxDialog(
            imageUri = lightboxImageUri!!,
            onDismiss = { lightboxImageUri = null },
        )
    }

    if (lightboxVideoUri != null) {
        VideoLightboxDialog(
            videoUri = lightboxVideoUri!!,
            onDismiss = { lightboxVideoUri = null },
        )
    }

    if (showReportDialog) {
        ReportAndBlockDialog(
            targetLabel = conversation.title,
            canBlockUser = conversation.peerUserId != null,
            onDismiss = { showReportDialog = false },
            onSubmitReport = onReport,
            onBlockUser = onBlockPeer,
        )
    }
}
