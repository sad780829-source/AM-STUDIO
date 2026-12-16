package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.StudioVideoSurface
import com.example.model.StoryItem
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverMist
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoryViewerOverlay(
    stories: List<StoryItem>,
    initialIndex: Int,
    currentUserId: String,
    onMarkViewed: (String) -> Unit,
    onReactToStory: (StoryItem, String) -> Unit,
    onReplyStory: (StoryItem, String) -> Unit,
    onClose: () -> Unit,
) {
    if (stories.isEmpty()) {
        onClose()
        return
    }
    var currentIndex by remember { mutableIntStateOf(initialIndex.coerceIn(0, stories.lastIndex)) }
    var progress by remember { mutableFloatStateOf(0f) }
    var replyText by remember { mutableStateOf("") }
    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var showViewersSheet by remember { mutableStateOf(false) }
    var burstEmoji by remember { mutableStateOf<String?>(null) }

    val safeIndex = currentIndex.coerceIn(0, stories.lastIndex)
    val currentStory = stories[safeIndex]
    val hasRemoteVideo = currentStory.isVideo && !currentStory.mediaUri.isNullOrBlank()
    val effectivePaused = isPaused || showViewersSheet || replyText.isNotEmpty()

    LaunchedEffect(currentStory.id) {
        onMarkViewed(currentStory.id)
        progress = 0f
    }

    LaunchedEffect(currentStory.id, effectivePaused, hasRemoteVideo) {
        if (effectivePaused || hasRemoteVideo) return@LaunchedEffect
        while (progress < 1f) {
            delay(50L)
            progress += 0.008f
        }
        if (safeIndex < stories.lastIndex) {
            currentIndex = safeIndex + 1
        } else {
            onClose()
        }
    }

    LaunchedEffect(burstEmoji) {
        if (burstEmoji != null) {
            delay(650L)
            burstEmoji = null
        }
    }

    val remainingHours = ((currentStory.expiresAtMillis - System.currentTimeMillis()) / 3_600_000L)
        .coerceIn(1L, 24L)

    val reactionCounts = remember(currentStory.reactions) {
        currentStory.reactions.groupingBy { it.emoji }.eachCount()
    }
    val myReactionEmojis = remember(currentStory.reactions, currentUserId) {
        currentStory.reactions.filter { it.userId == currentUserId }.map { it.emoji }.toSet()
    }
    val quickReactions = listOf("🔥", "👏", "🖤", "🎬", "⚡", "🙌")

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.Center,
    ) {
        val isWide = maxWidth >= 700.dp

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (isWide) {
                IconButton(
                    onClick = {
                        if (safeIndex > 0) currentIndex = safeIndex - 1 else progress = 0f
                    },
                    enabled = safeIndex > 0,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(CharcoalElevated)
                        .border(1.dp, GraphiticBorder, CircleShape)
                        .testTag("story_prev_desktop"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous story",
                        tint = if (safeIndex > 0) PureWhite else MutedAsh,
                    )
                }
            }

            val cardModifier = if (isWide) {
                Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, GraphiticBorder, RoundedCornerShape(24.dp))
            } else {
                Modifier.fillMaxSize()
            }

            Box(
                modifier = cardModifier.pointerInput(safeIndex) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (offset.x < size.width * 0.30f) {
                                if (safeIndex > 0) currentIndex = safeIndex - 1 else progress = 0f
                            } else if (offset.x > size.width * 0.70f) {
                                if (safeIndex < stories.lastIndex) currentIndex = safeIndex + 1 else onClose()
                            } else {
                                isPaused = !isPaused
                            }
                        }
                    )
                },
            ) {
                StudioVideoSurface(
                    mediaRes = currentStory.mediaRes,
                    mediaUri = currentStory.mediaUri,
                    isVideo = currentStory.isVideo,
                    isPlaying = !effectivePaused,
                    isMuted = isMuted,
                    contentDescription = "${currentStory.displayName} 24-hour story",
                    onProgressUpdate = { p ->
                        if (hasRemoteVideo) {
                            progress = p
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianBlack.copy(alpha = 0.72f),
                                    Color.Transparent,
                                    ObsidianBlack.copy(alpha = 0.88f),
                                )
                            )
                        ),
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = burstEmoji != null,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Text(
                        text = burstEmoji.orEmpty(),
                        fontSize = 72.sp,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Top Progress + Creator Header + Media Controls
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            stories.forEachIndexed { idx, _ ->
                                val barValue = when {
                                    idx < safeIndex -> 1f
                                    idx == safeIndex -> progress
                                    else -> 0f
                                }
                                LinearProgressIndicator(
                                    progress = { barValue },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp)),
                                    color = PureWhite,
                                    trackColor = PureWhite.copy(alpha = 0.25f),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                StudioAvatar(
                                    displayName = currentStory.displayName,
                                    avatarRes = currentStory.avatarRes,
                                    avatarUri = currentStory.avatarUri,
                                    size = 38.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = currentStory.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PureWhite,
                                        )
                                        Surface(
                                            color = PureWhite.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = if (currentStory.isVideo) "VIDEO" else "PHOTO",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PureWhite,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${currentStory.handle} • ${remainingHours}h left${if (isPaused) " • Paused" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMist,
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (currentStory.isVideo) {
                                    IconButton(
                                        onClick = { isMuted = !isMuted },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("story_mute_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = if (isMuted) "Unmute story" else "Mute story",
                                            tint = PureWhite,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { isPaused = !isPaused },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("story_play_pause_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                        contentDescription = if (isPaused) "Resume story" else "Pause story",
                                        tint = PureWhite,
                                    )
                                }
                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("close_story_button"),
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close story", tint = PureWhite)
                                }
                            }
                        }
                    }

                    // Bottom Caption + Reactions + Viewer List + Reply
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (currentStory.caption.isNotBlank()) {
                            Surface(
                                color = ObsidianBlack.copy(alpha = 0.68f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp)),
                            ) {
                                Text(
                                    text = currentStory.caption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }

                        // Reaction pills + Viewer count row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (currentStory.isOwnStory || currentStory.viewsCount > 0) {
                                Surface(
                                    color = CharcoalElevated.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .border(1.dp, GraphiticBorder, RoundedCornerShape(18.dp))
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { showViewersSheet = true }
                                        .testTag("story_viewers_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Visibility,
                                            contentDescription = "Story viewers",
                                            tint = PureWhite,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Watched by ${currentStory.viewsCount}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PureWhite,
                                        )
                                    }
                                }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }

                            if (reactionCounts.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    reactionCounts.entries.take(4).forEach { (emoji, count) ->
                                        val isMine = emoji in myReactionEmojis
                                        Surface(
                                            color = if (isMine) PureWhite else ObsidianBlack.copy(alpha = 0.72f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp))
                                                .clickable {
                                                    onReactToStory(currentStory, emoji)
                                                    if (!isMine) burstEmoji = emoji
                                                },
                                        ) {
                                            Text(
                                                text = "$emoji $count",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isMine) ObsidianBlack else PureWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!currentStory.isOwnStory) {
                            // Quick Emoji Reaction Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                quickReactions.forEach { emoji ->
                                    val selected = emoji in myReactionEmojis
                                    Surface(
                                        color = if (selected) PureWhite else CharcoalElevated.copy(alpha = 0.78f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .border(1.dp, GraphiticBorder, CircleShape)
                                            .clip(CircleShape)
                                            .clickable {
                                                onReactToStory(currentStory, emoji)
                                                if (!selected) burstEmoji = emoji
                                            }
                                            .testTag("story_react_$emoji"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = emoji, fontSize = 18.sp)
                                        }
                                    }
                                }
                            }

                            // Private Reply Input
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = replyText,
                                    onValueChange = { replyText = it },
                                    placeholder = { Text("Reply privately to story...") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("story_reply_input"),
                                    shape = RoundedCornerShape(24.dp),
                                )
                                IconButton(
                                    onClick = {
                                        if (replyText.isNotBlank()) {
                                            onReplyStory(currentStory, replyText)
                                            replyText = ""
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(PureWhite)
                                        .testTag("story_reply_send_button"),
                                ) {
                                    Icon(
                                        Icons.Filled.Send,
                                        contentDescription = "Send story reply",
                                        tint = ObsidianBlack,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isWide) {
                IconButton(
                    onClick = {
                        if (safeIndex < stories.lastIndex) currentIndex = safeIndex + 1 else onClose()
                    },
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(CharcoalElevated)
                        .border(1.dp, GraphiticBorder, CircleShape)
                        .testTag("story_next_desktop"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next story",
                        tint = PureWhite,
                    )
                }
            }
        }
    }

    if (showViewersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showViewersSheet = false },
            containerColor = CharcoalElevated,
            contentColor = PureWhite,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Story Activity",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${currentStory.viewsCount} views • ${currentStory.reactions.size} reactions",
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverMist,
                    )
                }

                if (currentStory.reactions.isNotEmpty()) {
                    Text("Reactions", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        currentStory.reactions.forEach { reaction ->
                            Surface(
                                color = ObsidianBlack,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp)),
                            ) {
                                Text(
                                    text = "${reaction.emoji} ${reaction.handle}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = GraphiticBorder)
                }

                Text("Viewer List", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                if (currentStory.viewers.isEmpty()) {
                    Text(
                        text = "No viewers recorded yet. Viewers appear here in real time as creators watch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedAsh,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(currentStory.viewers, key = { it.userId }) { viewer ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    StudioAvatar(
                                        displayName = viewer.displayName,
                                        avatarRes = viewer.avatarRes,
                                        avatarUri = viewer.avatarUri,
                                        size = 38.dp,
                                    )
                                    Column {
                                        Text(viewer.displayName, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                                        Text(viewer.handle, style = MaterialTheme.typography.labelSmall, color = SilverMist)
                                    }
                                }
                                Text(
                                    text = viewer.viewedAtLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedAsh,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryCreatorSheet(
    onDismiss: () -> Unit,
    onPublishStory: (caption: String, mediaUri: String?, isVideo: Boolean) -> Unit,
) {
    val context = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<String?>(null) }
    var isVideo by remember { mutableStateOf(false) }
    var previewPlaying by remember { mutableStateOf(true) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            pickedUri = uri.toString()
            isVideo = mime.startsWith("video/", ignoreCase = true) ||
                uri.toString().contains("video", ignoreCase = true)
            previewPlaying = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        contentColor = PureWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Add 24h Story", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
            Text(
                "Upload a photo or short video. Stories automatically disappear after 24 hours.",
                style = MaterialTheme.typography.bodySmall,
                color = SilverMist,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianBlack)
                    .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp))
                    .clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (pickedUri != null) {
                    StudioVideoSurface(
                        mediaUri = pickedUri,
                        isVideo = isVideo,
                        isPlaying = previewPlaying,
                        isMuted = true,
                        contentDescription = "Selected story preview",
                        modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = if (isVideo) "VIDEO • Tap to change" else "PHOTO • Tap to change",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    if (isVideo) {
                        IconButton(
                            onClick = { previewPlaying = !previewPlaying },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.7f)),
                        ) {
                            Icon(
                                imageVector = if (previewPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (previewPlaying) "Pause preview" else "Play preview",
                                tint = PureWhite,
                            )
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = PureWhite, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Pick Photo or Video (Zero-Permission Picker)", style = MaterialTheme.typography.bodySmall, color = SilverMist)
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it },
                label = { Text("Story caption") },
                placeholder = { Text("Behind the scenes at the studio...") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Button(
                onClick = {
                    onPublishStory(caption, pickedUri, isVideo)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("publish_story_button"),
            ) {
                Text("Share Story (24h)", fontWeight = FontWeight.Bold)
            }
        }
    }
}
