package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.StudioVideoSurface
import com.example.model.CommentItem
import com.example.model.CreatorUser
import com.example.model.ReportTargetType
import com.example.model.StoryItem
import com.example.model.VideoPost
import com.example.model.VirtualGiftItem
import com.example.monetization.MonetizationAndPaymentEngine
import com.example.ui.components.ReportAndBlockDialog
import com.example.ui.components.StudioAvatar
import com.example.ui.components.StudioBrandGradient
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist
import com.example.ui.theme.StudioElectricBlue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeFeedScreen(
    posts: List<VideoPost>,
    stories: List<StoryItem>,
    users: List<CreatorUser>,
    currentUserId: String,
    unreadNotificationsCount: Int,
    onToggleLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onAddComment: (String, String, String?) -> Unit,
    onSharePost: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenStory: (Int) -> Unit,
    onOpenAddStory: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenMusicTrack: (String) -> Unit,
    onOpenMusicHub: () -> Unit = {},
    onOpenLiveStreams: () -> Unit = {},
    onReelViewed: (postId: String, watchedSec: Int) -> Unit = { _, _ -> },
    onSendGift: (creatorId: String, gift: VirtualGiftItem, provider: String, postId: String) -> String? = { _, _, _, _ -> null },
    onHashtagClick: (String) -> Unit,
    onReport: (ReportTargetType, String, String, String) -> Unit,
    onBlockUser: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var feedMode by remember { mutableStateOf("For You") }
    var commentsPostId by remember { mutableStateOf<String?>(null) }
    var reportTargetPost by remember { mutableStateOf<VideoPost?>(null) }
    var giftTargetPost by remember { mutableStateOf<VideoPost?>(null) }

    val followingIds = remember(users) {
        users.filter { it.isFollowing || it.id == currentUserId }.map { it.id }.toSet()
    }
    val displayedPosts = remember(posts, feedMode, followingIds) {
        if (feedMode == "Following") posts.filter { it.authorId in followingIds } else posts
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
    ) {
        if (displayedPosts.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No reels in Following yet", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Follow creators in For You or Discover to curate your personal monochrome stream.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverMist,
                )
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { displayedPosts.size })
            val coroutineScope = rememberCoroutineScope()
            @Suppress("DEPRECATION")
            val clipboardManager = LocalClipboardManager.current

            val currentVisiblePostId = displayedPosts.getOrNull(pagerState.currentPage)?.id
            LaunchedEffect(currentVisiblePostId) {
                val postId = currentVisiblePostId ?: return@LaunchedEffect
                onReelViewed(postId, 0)
                while (true) {
                    delay(5_000L)
                    onReelViewed(postId, 5)
                }
            }

            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val isDesktopOrTablet = maxWidth >= 700.dp
                val reelWidthModifier = if (isDesktopOrTablet) {
                    Modifier
                        .width(480.dp)
                        .fillMaxSize()
                        .padding(vertical = 8.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, GraphiticBorder, RoundedCornerShape(24.dp))
                } else {
                    Modifier.fillMaxSize()
                }
                VerticalPager(
                    state = pagerState,
                    modifier = reelWidthModifier,
                ) { page ->
                    val post = displayedPosts[page]
                    val authorUser = users.find { it.id == post.authorId }
                    val isFollowingAuthor = authorUser?.isFollowing == true
                    VerticalFeedReelItem(
                        post = post,
                        isOwnPost = post.authorId == currentUserId,
                        isFollowingAuthor = isFollowingAuthor,
                        isActivePage = pagerState.currentPage == page,
                        onLike = { onToggleLike(post.id) },
                        onSave = { onToggleSave(post.id) },
                        onComment = { commentsPostId = post.id },
                        onShare = {
                            clipboardManager.setText(
                                AnnotatedString("AM Studio • ${post.authorHandle}: ${post.caption.take(60)}")
                            )
                            onSharePost(post.id)
                        },
                        onGift = { giftTargetPost = post },
                        onFollow = { onToggleFollow(post.authorId) },
                        onMusicClick = { onOpenMusicTrack(post.musicTrackId) },
                        onHashtagClick = onHashtagClick,
                        onMoreClick = { reportTargetPost = post },
                    )
                }

                if (isDesktopOrTablet && displayedPosts.size > 1) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconButton(
                            onClick = {
                                val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                coroutineScope.launch { pagerState.animateScrollToPage(prev) }
                            },
                            enabled = pagerState.currentPage > 0,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CharcoalElevated)
                                .border(1.dp, GraphiticBorder, CircleShape)
                                .testTag("desktop_reel_prev"),
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Previous video",
                                tint = if (pagerState.currentPage > 0) PureWhite else MutedAsh,
                            )
                        }
                        IconButton(
                            onClick = {
                                val next = (pagerState.currentPage + 1).coerceAtMost(displayedPosts.lastIndex)
                                coroutineScope.launch { pagerState.animateScrollToPage(next) }
                            },
                            enabled = pagerState.currentPage < displayedPosts.lastIndex,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CharcoalElevated)
                                .border(1.dp, GraphiticBorder, CircleShape)
                                .testTag("desktop_reel_next"),
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Next video",
                                tint = if (pagerState.currentPage < displayedPosts.lastIndex) PureWhite else MutedAsh,
                            )
                        }
                    }
                }
            }
        }

        // Top Floating Header + 24h Stories Rail
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBlack.copy(alpha = 0.88f),
                            ObsidianBlack.copy(alpha = 0.45f),
                            Color.Transparent,
                        )
                    )
                )
                .statusBarsPadding()
                .padding(top = 6.dp, bottom = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "AM STUDIO",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("Following", "For You").forEach { tab ->
                        val selected = feedMode == tab
                        Text(
                            text = tab,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) PureWhite else MutedAsh,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { feedMode = tab }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("feed_tab_${tab.lowercase().replace(" ", "_")}"),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioBrandGradient)
                            .clickable { onOpenLiveStreams() }
                            .testTag("home_open_live_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LiveTv,
                                contentDescription = "Open Live Streams",
                                tint = PureWhite,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Live",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Surface(
                        color = SignalRed.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenMusicHub() }
                            .testTag("home_open_music_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = "Open AM Music",
                                tint = PureWhite,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Music",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("notifications_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationsCount > 0) {
                                    Badge(containerColor = PureWhite, contentColor = ObsidianBlack) {
                                        Text(unreadNotificationsCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Notifications",
                                tint = PureWhite,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // 24h Stories Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onOpenAddStory() }
                            .testTag("add_story_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(CharcoalElevated)
                                .border(1.5.dp, PureWhite, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add 24h story", tint = PureWhite)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Add 24h", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                    }
                }

                itemsIndexed(stories, key = { _, s -> s.id }) { index, story ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onOpenStory(index) }
                            .testTag("story_item_${story.id}"),
                    ) {
                        StudioAvatar(
                            displayName = story.displayName,
                            avatarRes = story.avatarRes,
                            avatarUri = story.avatarUri,
                            size = 54.dp,
                            hasStoryRing = true,
                            isStoryViewed = story.isViewed,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = story.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (story.isViewed) MutedAsh else PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    // Comments Bottom Sheet (with Reply Threading)
    val commentPost = posts.find { it.id == commentsPostId }
    if (commentPost != null) {
        var newComment by remember(commentPost.id) { mutableStateOf("") }
        var replyingTo by remember(commentPost.id) { mutableStateOf<CommentItem?>(null) }
        val topLevelComments = remember(commentPost.comments) {
            commentPost.comments.filter { it.parentCommentId == null }
        }
        val repliesByParent = remember(commentPost.comments) {
            commentPost.comments.filter { it.parentCommentId != null }.groupBy { it.parentCommentId }
        }
        ModalBottomSheet(
            onDismissRequest = { commentsPostId = null },
            containerColor = CharcoalElevated,
            contentColor = PureWhite,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = "${commentPost.commentsCount} Comments",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (commentPost.comments.isEmpty()) {
                        item {
                            Text(
                                "Be the first to comment on this studio reel.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedAsh,
                            )
                        }
                    } else {
                        items(topLevelComments, key = { it.id }) { comment ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    StudioAvatar(displayName = comment.authorName, size = 34.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(comment.authorHandle, style = MaterialTheme.typography.labelMedium, color = PureWhite)
                                            Text(comment.timestamp, style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                                        }
                                        Text(comment.text, style = MaterialTheme.typography.bodyMedium, color = SilverMist)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { replyingTo = comment }
                                                .padding(vertical = 2.dp),
                                        ) {
                                            Icon(Icons.Filled.Reply, contentDescription = null, tint = StudioElectricBlue, modifier = Modifier.size(14.dp))
                                            Text("Reply", style = MaterialTheme.typography.labelSmall, color = StudioElectricBlue)
                                        }
                                    }
                                }
                                repliesByParent[comment.id].orEmpty().forEach { reply ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 36.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StudioAvatar(displayName = reply.authorName, size = 26.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(reply.authorHandle, style = MaterialTheme.typography.labelSmall, color = PureWhite, fontWeight = FontWeight.SemiBold)
                                                Text(reply.timestamp, style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                                            }
                                            Text(reply.text, style = MaterialTheme.typography.bodySmall, color = SilverMist)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = GraphiticBorder, modifier = Modifier.padding(vertical = 10.dp))
                replyingTo?.let { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Replying to ${target.authorHandle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioElectricBlue,
                        )
                        IconButton(onClick = { replyingTo = null }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply", tint = SilverMist, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newComment,
                        onValueChange = { newComment = it },
                        placeholder = {
                            Text(if (replyingTo != null) "Reply to ${replyingTo!!.authorHandle}..." else "Add a comment...")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("comment_input"),
                        shape = RoundedCornerShape(24.dp),
                    )
                    IconButton(
                        onClick = {
                            if (newComment.isNotBlank()) {
                                onAddComment(commentPost.id, newComment, replyingTo?.id)
                                newComment = ""
                                replyingTo = null
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(PureWhite)
                            .testTag("send_comment_button"),
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = "Send comment", tint = ObsidianBlack)
                    }
                }
            }
        }
    }

    giftTargetPost?.let { post ->
        var selectedGift by remember { mutableStateOf(MonetizationAndPaymentEngine.VIRTUAL_GIFT_CATALOG.first()) }
        var selectedProvider by remember { mutableStateOf("Stripe Connect") }
        AlertDialog(
            onDismissRequest = { giftTargetPost = null },
            containerColor = CharcoalElevated,
            titleContentColor = PureWhite,
            textContentColor = SilverMist,
            title = { Text("Send Gift to ${post.authorHandle}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Gifts remain PENDING until server webhook verification from the selected payment processor.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMist,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MonetizationAndPaymentEngine.VIRTUAL_GIFT_CATALOG.forEach { gift ->
                            FilterChip(
                                selected = selectedGift.code == gift.code,
                                onClick = { selectedGift = gift },
                                label = { Text("${gift.name} ($${gift.priceUsd})") },
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Stripe Connect", "PayPal", "JazzCash", "Easypaisa").forEach { gw ->
                            FilterChip(
                                selected = selectedProvider == gw,
                                onClick = { selectedProvider = gw },
                                label = { Text(gw) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendGift(post.authorId, selectedGift, selectedProvider, post.id)
                        giftTargetPost = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                ) {
                    Text("Send $${selectedGift.priceUsd}")
                }
            },
            dismissButton = {
                TextButton(onClick = { giftTargetPost = null }) { Text("Cancel", color = SilverMist) }
            },
        )
    }

    reportTargetPost?.let { target ->
        ReportAndBlockDialog(
            targetLabel = "${target.authorHandle}'s post",
            canBlockUser = target.authorId != currentUserId,
            onDismiss = { reportTargetPost = null },
            onSubmitReport = { reason ->
                onReport(
                    ReportTargetType.POST,
                    target.id,
                    "Post by ${target.authorHandle}: \"${target.caption.take(40)}\"",
                    reason,
                )
            },
            onBlockUser = { onBlockUser(target.authorId, target.authorName) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VerticalFeedReelItem(
    post: VideoPost,
    isOwnPost: Boolean,
    isFollowingAuthor: Boolean,
    isActivePage: Boolean,
    onLike: () -> Unit,
    onSave: () -> Unit,
    onComment: () -> Unit,
    onShare: () -> Unit,
    onGift: () -> Unit,
    onFollow: () -> Unit,
    onMusicClick: () -> Unit,
    onHashtagClick: (String) -> Unit,
    onMoreClick: () -> Unit,
) {
    var isPlaying by remember(post.id, isActivePage) { mutableStateOf(isActivePage) }
    var isMuted by remember(post.id) { mutableStateOf(false) }
    var progress by remember(post.id) { mutableFloatStateOf(0f) }
    var showDoubleTapHeart by remember { mutableStateOf(false) }
    val hasRemoteVideo = post.isVideo && !post.mediaUri.isNullOrBlank()

    LaunchedEffect(isPlaying, isActivePage, hasRemoteVideo) {
        if (isPlaying && isActivePage && !hasRemoteVideo) {
            while (true) {
                delay(100L)
                progress = (progress + (0.1f / post.durationSec.coerceAtLeast(5))).let {
                    if (it >= 1f) 0f else it
                }
            }
        }
    }

    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            delay(700L)
            showDoubleTapHeart = false
        }
    }

    val likeScale by animateFloatAsState(
        targetValue = if (post.isLiked) 1.18f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "like_scale",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(post.id) {
                detectTapGestures(
                    onTap = { isPlaying = !isPlaying },
                    onDoubleTap = {
                        if (!post.isLiked) onLike()
                        showDoubleTapHeart = true
                    },
                )
            },
    ) {
        StudioVideoSurface(
            mediaRes = post.mediaRes,
            mediaUri = post.mediaUri,
            isVideo = post.isVideo,
            isPlaying = isPlaying && isActivePage,
            isMuted = isMuted,
            filterStyle = post.filterStyle,
            contentDescription = "${post.authorName} reel",
            onProgressUpdate = { p ->
                if (hasRemoteVideo) {
                    progress = p
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Bottom vignette for crystal-clear typography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1f to ObsidianBlack.copy(alpha = 0.92f),
                    )
                ),
        )

        // Play/Pause feedback badge
        AnimatedVisibility(
            visible = !isPlaying,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack.copy(alpha = 0.65f))
                    .border(1.dp, PureWhite.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Paused", tint = PureWhite, modifier = Modifier.size(36.dp))
            }
        }

        // Double tap heart burst
        AnimatedVisibility(
            visible = showDoubleTapHeart,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(96.dp),
            )
        }

        // Bottom Info + Right Action Rail
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, bottom = 18.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // Left metadata
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioAvatar(
                        displayName = post.authorName,
                        avatarRes = post.authorAvatarRes,
                        avatarUri = post.authorAvatarUri,
                        size = 40.dp,
                        isVerified = post.authorVerified,
                    )
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = post.authorHandle,
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                            )
                            if (post.authorVerified) {
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Filled.Verified, contentDescription = null, tint = PureWhite, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            text = "${post.filterStyle} • ${formatCompactCount(post.viewsCount)} views • ${post.createdAtLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMist,
                        )
                    }
                    if (!isOwnPost) {
                        Surface(
                            color = if (isFollowingAuthor) Color.Transparent else PureWhite,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .border(1.dp, PureWhite, RoundedCornerShape(16.dp))
                                .clickable { onFollow() }
                                .testTag("follow_button_${post.id}"),
                        ) {
                            Text(
                                text = if (isFollowingAuthor) "Following" else "Follow",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isFollowingAuthor) PureWhite else ObsidianBlack,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    post.tags.forEach { tag ->
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelMedium,
                            color = SilverMist,
                            modifier = Modifier
                                .clickable { onHashtagClick(tag) }
                                .padding(vertical = 2.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = CharcoalElevated.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .border(1.dp, GraphiticBorder, RoundedCornerShape(18.dp))
                            .clickable { onMusicClick() },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.MusicNote, contentDescription = "Audio track", tint = PureWhite, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = post.musicTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    post.templateName?.let { tpl ->
                        Surface(
                            color = ObsidianBlack.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SilverMist, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tpl, style = MaterialTheme.typography.labelSmall, color = SilverMist)
                            }
                        }
                    }
                }
            }

            // Right Action Rail
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (post.isVideo) {
                    ReelActionButton(
                        icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        tint = PureWhite,
                        label = if (isPlaying) "Pause" else "Play",
                        contentDescription = if (isPlaying) "Pause video" else "Play video",
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier.testTag("play_pause_button_${post.id}"),
                    )
                    ReelActionButton(
                        icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        tint = PureWhite,
                        label = if (isMuted) "Muted" else "Sound",
                        contentDescription = if (isMuted) "Unmute video" else "Mute video",
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier.testTag("mute_button_${post.id}"),
                    )
                }
                ReelActionButton(
                    icon = if (post.isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    tint = if (post.isLiked) SignalRed else PureWhite,
                    label = formatCompactCount(post.likesCount),
                    contentDescription = "Like reel",
                    onClick = onLike,
                    modifier = Modifier
                        .scale(likeScale)
                        .testTag("like_button_${post.id}"),
                )
                ReelActionButton(
                    icon = Icons.AutoMirrored.Filled.Comment,
                    tint = PureWhite,
                    label = formatCompactCount(post.commentsCount),
                    contentDescription = "Open comments",
                    onClick = onComment,
                    modifier = Modifier.testTag("comment_button_${post.id}"),
                )
                ReelActionButton(
                    icon = if (post.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    tint = PureWhite,
                    label = if (post.isSaved) "Saved" else "Save",
                    contentDescription = "Save reel",
                    onClick = onSave,
                    modifier = Modifier.testTag("save_button_${post.id}"),
                )
                ReelActionButton(
                    icon = Icons.Filled.Share,
                    tint = PureWhite,
                    label = formatCompactCount(post.sharesCount),
                    contentDescription = "Share reel",
                    onClick = onShare,
                    modifier = Modifier.testTag("share_button_${post.id}"),
                )
                if (!isOwnPost) {
                    ReelActionButton(
                        icon = Icons.Filled.CardGiftcard,
                        tint = StudioElectricBlue,
                        label = "Gift",
                        contentDescription = "Send virtual gift",
                        onClick = onGift,
                        modifier = Modifier.testTag("gift_button_${post.id}"),
                    )
                }
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.testTag("more_options_${post.id}"),
                ) {
                    Icon(Icons.Filled.MoreHoriz, contentDescription = "Report or block", tint = PureWhite)
                }
            }
        }

        if (post.isVideo) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.dp),
                color = PureWhite,
                trackColor = PureWhite.copy(alpha = 0.2f),
            )
        }
    }
}

@Composable
private fun ReelActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = PureWhite)
    }
}

fun formatCompactCount(count: Int): String {
    return when {
        count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000f)
        count >= 1_000 -> String.format("%.1fK", count / 1_000f)
        else -> count.toString()
    }
}
