package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.media.StudioVideoSurface
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.CreatorUser
import com.example.model.MessageMediaType
import com.example.ui.components.StudioAvatar
import com.example.ui.components.WaveformVisualizer
import com.example.ui.theme.ChatBlueBorder
import com.example.ui.theme.ChatCyanAccent
import com.example.ui.theme.ChatDeepCobalt
import com.example.ui.theme.ChatElectricBlue
import com.example.ui.theme.ChatMidnightSurface
import com.example.ui.theme.ChatNavyElevated
import com.example.ui.theme.ChatObsidianBg
import com.example.ui.theme.ChatSoftBlueText
import com.example.ui.theme.ChatVibrantBlue
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist

@Composable
fun OnlineStatusDot(
    isOnline: Boolean,
    borderColor: Color,
    size: Dp = 12.dp,
    showOfflineDot: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (!isOnline && !showOfflineDot) return
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(borderColor)
            .padding(2.dp)
            .clip(CircleShape)
            .background(if (isOnline) OnlineGreen else MutedAsh.copy(alpha = 0.65f)),
    )
}

@Composable
fun ChatDateDivider(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ChatMidnightSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.border(1.dp, ChatBlueBorder, RoundedCornerShape(12.dp)),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ChatSoftBlueText,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun TypingIndicatorBubble(typistName: String) {
    val transition = rememberInfiniteTransition(label = "typingDots")
    val dot1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, delayMillis = 0), RepeatMode.Reverse),
        label = "d1",
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, delayMillis = 150), RepeatMode.Reverse),
        label = "d2",
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, delayMillis = 300), RepeatMode.Reverse),
        label = "d3",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("typing_indicator_row"),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = ChatNavyElevated,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp),
            modifier = Modifier.border(1.dp, ChatBlueBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(dot1, dot2, dot3).forEach { alphaVal ->
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(alphaVal)
                                .clip(CircleShape)
                                .background(ChatCyanAccent),
                        )
                    }
                }
                Text(
                    text = "$typistName is typing...",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChatSoftBlueText,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatBubble(
    message: ChatMessage,
    isGroup: Boolean,
    isVoicePlaying: Boolean,
    isReadByPeer: Boolean,
    isSearchActiveMatch: Boolean = false,
    searchHighlightQuery: String = "",
    onToggleVoicePlay: () -> Unit,
    onImageClick: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onDeleteMessage: () -> Unit,
    onReportMessage: () -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var showMenu by remember { mutableStateOf(false) }

    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (message.isFromMe) 18.dp else 4.dp,
        bottomEnd = if (message.isFromMe) 4.dp else 18.dp,
    )
    val bubbleBrush = if (message.isFromMe) {
        Brush.linearGradient(listOf(ChatVibrantBlue, ChatElectricBlue, ChatDeepCobalt))
    } else {
        Brush.linearGradient(listOf(ChatNavyElevated, ChatMidnightSurface))
    }
    val borderColor = when {
        isSearchActiveMatch -> ChatCyanAccent
        message.isFromMe -> ChatVibrantBlue.copy(alpha = 0.55f)
        else -> ChatBlueBorder
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_bubble_${message.id}"),
        horizontalAlignment = if (message.isFromMe) Alignment.End else Alignment.Start,
    ) {
        if (isGroup && !message.isFromMe) {
            Text(
                message.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = ChatSoftBlueText,
                modifier = Modifier.padding(start = 6.dp, bottom = 3.dp),
            )
        }

        Box {
            Box(
                modifier = Modifier
                    .widthIn(max = 292.dp)
                    .clip(bubbleShape)
                    .background(bubbleBrush)
                    .border(if (isSearchActiveMatch) 1.5.dp else 1.dp, borderColor, bubbleShape)
                    .combinedClickable(
                        onClick = {
                            when {
                                message.isVoiceMessage || message.mediaType == MessageMediaType.VOICE -> onToggleVoicePlay()
                                message.mediaType == MessageMediaType.VIDEO && !message.mediaUri.isNullOrBlank() -> onVideoClick(message.mediaUri)
                                message.mediaType == MessageMediaType.IMAGE && !message.mediaUri.isNullOrBlank() -> onImageClick(message.mediaUri)
                                else -> showMenu = true
                            }
                        },
                        onLongClick = { showMenu = true },
                    ),
            ) {
                when {
                    message.isVoiceMessage || message.mediaType == MessageMediaType.VOICE -> {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("voice_bubble_${message.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (message.isFromMe) PureWhite.copy(alpha = 0.18f) else ChatElectricBlue.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isVoicePlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isVoicePlaying) "Pause voice message" else "Play voice message",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            WaveformVisualizer(
                                isPlaying = isVoicePlaying,
                                seed = message.voiceDurationSec + 5,
                                barCount = 18,
                                accentColor = if (message.isFromMe) PureWhite else ChatCyanAccent,
                                modifier = Modifier
                                    .width(114.dp)
                                    .height(22.dp),
                            )
                            Text(
                                text = "0:${message.voiceDurationSec.toString().padStart(2, '0')}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (message.isFromMe) PureWhite else ChatSoftBlueText,
                            )
                        }
                    }

                    message.mediaType == MessageMediaType.VIDEO && !message.mediaUri.isNullOrBlank() -> {
                        Column(modifier = Modifier.padding(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ChatObsidianBg)
                                    .border(1.dp, ChatBlueBorder, RoundedCornerShape(12.dp))
                                    .testTag("chat_video_${message.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                AsyncImage(
                                    model = Uri.parse(message.mediaUri),
                                    contentDescription = "Shared chat video thumbnail",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(ChatObsidianBg.copy(alpha = 0.35f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(ChatElectricBlue.copy(alpha = 0.92f))
                                        .border(1.5.dp, PureWhite.copy(alpha = 0.8f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play shared video",
                                        tint = PureWhite,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                                Surface(
                                    color = ChatObsidianBg.copy(alpha = 0.8f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = ChatCyanAccent, modifier = Modifier.size(12.dp))
                                        Text("VIDEO", style = MaterialTheme.typography.labelSmall, color = PureWhite)
                                    }
                                }
                            }
                            if (message.text.isNotBlank() && message.text != "Shared a video") {
                                Text(
                                    text = highlightMessageText(message.text, searchHighlightQuery),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    message.mediaType == MessageMediaType.IMAGE && !message.mediaUri.isNullOrBlank() -> {
                        Column(modifier = Modifier.padding(6.dp)) {
                            AsyncImage(
                                model = Uri.parse(message.mediaUri),
                                contentDescription = "Shared chat photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 140.dp, max = 230.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("chat_image_${message.id}"),
                            )
                            if (message.text.isNotBlank() && message.text != "Shared an image") {
                                Text(
                                    text = highlightMessageText(message.text, searchHighlightQuery),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = highlightMessageText(message.text, searchHighlightQuery),
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = ChatNavyElevated,
            ) {
                if (message.text.isNotBlank()) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = ChatSoftBlueText) },
                        text = { Text("Copy message", color = PureWhite) },
                        onClick = {
                            clipboardManager.setText(AnnotatedString(message.text))
                            showMenu = false
                        },
                    )
                }
                if (message.isFromMe) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = SignalRed) },
                        text = { Text("Delete message", color = SignalRed) },
                        modifier = Modifier.testTag("delete_message_${message.id}"),
                        onClick = {
                            showMenu = false
                            onDeleteMessage()
                        },
                    )
                } else {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = SignalRed) },
                        text = { Text("Report message", color = PureWhite) },
                        onClick = {
                            showMenu = false
                            onReportMessage()
                        },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = message.timestamp,
                style = MaterialTheme.typography.labelSmall,
                color = MutedAsh,
            )
            if (message.isFromMe) {
                Icon(
                    imageVector = if (isReadByPeer) Icons.Filled.DoneAll else Icons.Filled.Done,
                    contentDescription = if (isReadByPeer) "Read by recipient" else "Sent",
                    tint = if (isReadByPeer) ChatCyanAccent else ChatSoftBlueText.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(14.dp)
                        .testTag(if (isReadByPeer) "read_receipt_read_${message.id}" else "read_receipt_sent_${message.id}"),
                )
            }
        }
    }
}

private fun highlightMessageText(text: String, query: String): AnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var startIndex = text.indexOf(cleanQuery, ignoreCase = true)
        while (startIndex >= 0) {
            addStyle(
                style = SpanStyle(
                    background = ChatCyanAccent.copy(alpha = 0.38f),
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                ),
                start = startIndex,
                end = startIndex + cleanQuery.length,
            )
            startIndex = text.indexOf(cleanQuery, startIndex + cleanQuery.length, ignoreCase = true)
        }
    }
}

@Composable
fun ImageLightboxDialog(
    imageUri: String,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChatObsidianBg.copy(alpha = 0.96f))
                .clickable { onDismiss() }
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = Uri.parse(imageUri),
                contentDescription = "Full screen image preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp)),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ChatNavyElevated)
                    .border(1.dp, ChatBlueBorder, CircleShape),
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close preview", tint = PureWhite)
            }
        }
    }
}

@Composable
fun VideoLightboxDialog(
    videoUri: String,
    onDismiss: () -> Unit,
) {
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChatObsidianBg)
                .padding(16.dp),
        ) {
            StudioVideoSurface(
                mediaUri = videoUri,
                isVideo = true,
                isPlaying = isPlaying,
                isMuted = isMuted,
                filterStyle = "Natural",
                contentDescription = "Chat video playback",
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.78f)
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, ChatBlueBorder, RoundedCornerShape(18.dp))
                    .clickable { isPlaying = !isPlaying },
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = ChatMidnightSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(1.dp, ChatBlueBorder, RoundedCornerShape(12.dp)),
                ) {
                    Text(
                        text = "Chat Video Clip",
                        style = MaterialTheme.typography.labelLarge,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ChatNavyElevated)
                        .border(1.dp, ChatBlueBorder, CircleShape),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close video", tint = PureWhite)
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Button(
                    onClick = { isPlaying = !isPlaying },
                    colors = ButtonDefaults.buttonColors(containerColor = ChatElectricBlue, contentColor = PureWhite),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isPlaying) "Pause" else "Play")
                }
                OutlinedButton(
                    onClick = { isMuted = !isMuted },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isMuted) "Unmute" else "Mute")
                }
            }
        }
    }
}

@Composable
fun ChatUserProfileContent(
    conversation: ChatConversation,
    peerUser: CreatorUser?,
    allUsers: List<CreatorUser>,
    playingVoiceMessageId: String?,
    onToggleFollow: (String) -> Unit,
    onStartVoiceCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenReportOrBlock: () -> Unit,
    onImageClick: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onToggleVoicePlay: (ChatMessage) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sharedMedia = remember(conversation.messages) {
        conversation.messages.filter {
            !it.mediaUri.isNullOrBlank() &&
                (it.mediaType == MessageMediaType.IMAGE || it.mediaType == MessageMediaType.VIDEO || it.mediaType == MessageMediaType.VOICE || it.isVoiceMessage)
        }.reversed()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChatMidnightSurface)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("chat_user_profile_panel"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (conversation.isGroup) "Group Info & Media" else "Creator Profile",
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite,
                fontWeight = FontWeight.SemiBold,
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("close_chat_profile_button"),
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close profile", tint = PureWhite)
            }
        }

        Surface(
            color = ChatNavyElevated,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ChatBlueBorder, RoundedCornerShape(18.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box {
                    StudioAvatar(
                        displayName = peerUser?.displayName ?: conversation.title,
                        avatarRes = peerUser?.avatarRes ?: conversation.avatarRes,
                        avatarUri = peerUser?.avatarUri ?: conversation.avatarUri,
                        size = 76.dp,
                    )
                    OnlineStatusDot(
                        isOnline = conversation.isPeerOnline,
                        borderColor = ChatNavyElevated,
                        size = 16.dp,
                        showOfflineDot = !conversation.isGroup,
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = peerUser?.displayName ?: conversation.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                    )
                    if (peerUser?.isVerified == true) {
                        Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = ChatCyanAccent, modifier = Modifier.size(18.dp))
                    }
                }

                Text(
                    text = if (conversation.isGroup) {
                        "${conversation.participantCount} participants"
                    } else {
                        "${peerUser?.handle ?: "@creator"} • ${if (conversation.isPeerOnline) "Online" else peerUser?.lastSeenLabel ?: "Offline"}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (conversation.isPeerOnline) OnlineGreen else ChatSoftBlueText,
                )

                if (!peerUser?.bio.isNullOrBlank()) {
                    Text(
                        text = peerUser!!.bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverMist,
                    )
                }

                if (peerUser != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        ProfileStatColumn("Followers", peerUser.followersCount.toString())
                        ProfileStatColumn("Following", peerUser.followingCount.toString())
                        ProfileStatColumn("Posts", peerUser.postsCount.toString())
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (peerUser != null) {
                Button(
                    onClick = { onToggleFollow(peerUser.id) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (peerUser.isFollowing) ChatNavyElevated else ChatElectricBlue,
                        contentColor = PureWhite,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("chat_profile_follow_button"),
                ) {
                    Icon(
                        if (peerUser.isFollowing) Icons.Filled.HowToReg else Icons.Filled.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (peerUser.isFollowing) "Following" else "Follow")
                }
            }
            OutlinedButton(
                onClick = onToggleMute,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("chat_profile_mute_button"),
            ) {
                Icon(
                    if (conversation.isMuted) Icons.Filled.NotificationsOff else Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = if (conversation.isMuted) SignalRed else ChatCyanAccent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (conversation.isMuted) "Muted" else "Mute")
            }
        }

        if (!conversation.isGroup && !conversation.peerUserId.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onStartVoiceCall,
                    colors = ButtonDefaults.buttonColors(containerColor = ChatNavyElevated, contentColor = PureWhite),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .border(1.dp, ChatBlueBorder, RoundedCornerShape(24.dp)),
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, tint = ChatCyanAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Voice Call")
                }
                Button(
                    onClick = onStartVideoCall,
                    colors = ButtonDefaults.buttonColors(containerColor = ChatNavyElevated, contentColor = PureWhite),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .border(1.dp, ChatBlueBorder, RoundedCornerShape(24.dp)),
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, tint = ChatCyanAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Video Call")
                }
            }
        }

        if (conversation.isGroup) {
            val members = allUsers.filter { it.id in conversation.participantIds }
            if (members.isNotEmpty()) {
                Text("MEMBERS", style = MaterialTheme.typography.labelSmall, color = ChatSoftBlueText)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    members.forEach { member ->
                        Surface(
                            color = ChatNavyElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ChatBlueBorder, RoundedCornerShape(12.dp)),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box {
                                    StudioAvatar(member.displayName, member.avatarRes, member.avatarUri, size = 34.dp)
                                    OnlineStatusDot(member.isOnline, ChatNavyElevated, 10.dp, modifier = Modifier.align(Alignment.BottomEnd))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.displayName, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                                    Text("${member.handle} • ${member.lastSeenLabel}", style = MaterialTheme.typography.labelSmall, color = if (member.isOnline) OnlineGreen else MutedAsh)
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "SHARED MEDIA (${sharedMedia.size})",
            style = MaterialTheme.typography.labelSmall,
            color = ChatSoftBlueText,
        )
        if (sharedMedia.isEmpty()) {
            Surface(
                color = ChatNavyElevated,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChatBlueBorder, RoundedCornerShape(14.dp)),
            ) {
                Text(
                    "Photos, videos, and voice notes shared in this chat appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedAsh,
                    modifier = Modifier.padding(14.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sharedMedia.take(12).forEach { item ->
                    Surface(
                        color = ChatNavyElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChatBlueBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                when {
                                    item.isVoiceMessage || item.mediaType == MessageMediaType.VOICE -> onToggleVoicePlay(item)
                                    item.mediaType == MessageMediaType.VIDEO -> item.mediaUri?.let(onVideoClick)
                                    else -> item.mediaUri?.let(onImageClick)
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            when {
                                item.isVoiceMessage || item.mediaType == MessageMediaType.VOICE -> {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ChatElectricBlue.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            if (playingVoiceMessageId == item.id) Icons.Filled.Pause else Icons.Filled.GraphicEq,
                                            contentDescription = null,
                                            tint = ChatCyanAccent,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Voice note • 0:${item.voiceDurationSec.toString().padStart(2, '0')}", style = MaterialTheme.typography.bodySmall, color = PureWhite)
                                        Text("${item.senderName} • ${item.timestamp}", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                                    }
                                }
                                item.mediaType == MessageMediaType.VIDEO -> {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ChatObsidianBg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = ChatCyanAccent)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.text.ifBlank { "Shared video" }, style = MaterialTheme.typography.bodySmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.senderName} • ${item.timestamp}", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                                    }
                                }
                                else -> {
                                    AsyncImage(
                                        model = Uri.parse(item.mediaUri),
                                        contentDescription = "Shared photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.text.ifBlank { "Shared photo" }, style = MaterialTheme.typography.bodySmall, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.senderName} • ${item.timestamp}", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onOpenReportOrBlock,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalRed),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("chat_profile_report_block_button"),
        ) {
            Icon(Icons.Filled.Block, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (conversation.isGroup) "Report Conversation" else "Report or Block Creator")
        }
    }
}

@Composable
private fun ProfileStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = ChatSoftBlueText)
    }
}

@Composable
fun NewConversationDialog(
    availablePeers: List<CreatorUser>,
    onDismiss: () -> Unit,
    onCreateDirect: (CreatorUser) -> Unit,
    onCreateGroup: (title: String, memberIds: List<String>) -> Unit,
) {
    var peerQuery by remember { mutableStateOf("") }
    var groupTitle by remember { mutableStateOf("") }
    val selectedMemberIds = remember { mutableStateListOf<String>() }

    val filteredPeers = remember(availablePeers, peerQuery) {
        val q = peerQuery.trim().lowercase()
        if (q.isEmpty()) availablePeers else availablePeers.filter {
            it.displayName.lowercase().contains(q) || it.handle.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChatMidnightSurface,
        titleContentColor = PureWhite,
        textContentColor = SilverMist,
        title = { Text("New Chat or Group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = peerQuery,
                    onValueChange = { peerQuery = it },
                    placeholder = { Text("Search creators by name or @handle", color = MutedAsh) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ChatSoftBlueText) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChatElectricBlue,
                        unfocusedBorderColor = ChatBlueBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Tap a creator for 1-to-1 chat (RLS Verified)", style = MaterialTheme.typography.labelLarge, color = ChatSoftBlueText)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filteredPeers, key = { it.id }) { peer ->
                        val isSelectedForGroup = peer.id in selectedMemberIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onCreateDirect(peer) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box {
                                StudioAvatar(
                                    displayName = peer.displayName,
                                    avatarRes = peer.avatarRes,
                                    avatarUri = peer.avatarUri,
                                    size = 38.dp,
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
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${peer.handle} • ${if (peer.isOnline) "Online" else peer.lastSeenLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (peer.isOnline) OnlineGreen else MutedAsh,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Checkbox(
                                checked = isSelectedForGroup,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (peer.id !in selectedMemberIds) selectedMemberIds.add(peer.id)
                                    } else {
                                        selectedMemberIds.remove(peer.id)
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = ChatElectricBlue,
                                    checkmarkColor = PureWhite,
                                    uncheckedColor = ChatSoftBlueText,
                                ),
                            )
                        }
                    }
                }
                HorizontalDivider(color = ChatBlueBorder)
                Text(
                    "Or create Group Chat (${selectedMemberIds.size} selected)",
                    style = MaterialTheme.typography.labelMedium,
                    color = PureWhite,
                    fontWeight = FontWeight.Medium,
                )
                OutlinedTextField(
                    value = groupTitle,
                    onValueChange = { groupTitle = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChatElectricBlue,
                        unfocusedBorderColor = ChatBlueBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_group_title_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = selectedMemberIds.toList().ifEmpty { availablePeers.take(3).map { it.id } }
                    onCreateGroup(groupTitle.ifBlank { "Studio Session Group" }, chosen)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChatElectricBlue, contentColor = PureWhite),
                modifier = Modifier.testTag("confirm_create_group_button"),
            ) {
                Text("Create Group (${selectedMemberIds.size.coerceAtLeast(availablePeers.take(3).size)})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SilverMist)
            }
        },
    )
}
