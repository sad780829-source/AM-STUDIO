package com.example.model

import androidx.annotation.DrawableRes

enum class UserRole {
    CREATOR,
    MODERATOR,
    ADMIN,
}

data class CreatorUser(
    val id: String,
    val handle: String,
    val displayName: String,
    val bio: String,
    @DrawableRes val avatarRes: Int? = null,
    val avatarUri: String? = null,
    val followersCount: Int,
    val followingCount: Int,
    val postsCount: Int,
    val isVerified: Boolean = false,
    val isFollowing: Boolean = false,
    val isBlocked: Boolean = false,
    val isSuspended: Boolean = false,
    val isPrivateAccount: Boolean = false,
    val isOnline: Boolean = false,
    val lastSeenLabel: String = "Offline",
    val role: UserRole = UserRole.CREATOR,
)

enum class PostStatus {
    PUBLISHED,
    FLAGGED,
    REMOVED,
}

data class CommentItem(
    val id: String,
    val authorName: String,
    val authorHandle: String,
    val text: String,
    val timestamp: String,
    val likesCount: Int,
    val isLiked: Boolean = false,
    val parentCommentId: String? = null,
)

data class VideoPost(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorVerified: Boolean,
    @DrawableRes val authorAvatarRes: Int? = null,
    val authorAvatarUri: String? = null,
    val caption: String,
    val tags: List<String>,
    @DrawableRes val mediaRes: Int? = null,
    val mediaUri: String? = null,
    val isVideo: Boolean = true,
    val durationSec: Int = 18,
    val musicTrackId: String,
    val musicTitle: String,
    val templateName: String? = null,
    val filterStyle: String = "35mm Noir",
    val likesCount: Int,
    val commentsCount: Int,
    val sharesCount: Int,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val comments: List<CommentItem> = emptyList(),
    val createdAtLabel: String = "2h ago",
    val status: PostStatus = PostStatus.PUBLISHED,
    val viewsCount: Int = 0,
)

data class StoryViewer(
    val userId: String,
    val displayName: String,
    val handle: String,
    val avatarUri: String? = null,
    @DrawableRes val avatarRes: Int? = null,
    val viewedAtLabel: String = "Just now",
)

data class StoryReaction(
    val id: String,
    val userId: String,
    val displayName: String,
    val handle: String,
    val emoji: String,
    val timestampLabel: String = "Just now",
)

data class StoryItem(
    val id: String,
    val userId: String,
    val handle: String,
    val displayName: String,
    @DrawableRes val avatarRes: Int? = null,
    val avatarUri: String? = null,
    @DrawableRes val mediaRes: Int? = null,
    val mediaUri: String? = null,
    val isVideo: Boolean = false,
    val caption: String,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val isViewed: Boolean = false,
    val isOwnStory: Boolean = false,
    val viewers: List<StoryViewer> = emptyList(),
    val reactions: List<StoryReaction> = emptyList(),
) {
    val viewsCount: Int get() = viewers.size
}

enum class MusicRepeatMode {
    OFF,
    ALL,
    ONE,
}

data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val bpm: Int,
    val durationSec: Int,
    val usesCount: Int,
    val isSaved: Boolean = false,
    val waveformSeed: Int = 1,
    val uploaderId: String? = null,
    val albumName: String = "AM Studio Sessions",
    val description: String = "",
    val audioUrl: String? = null,
    val artworkUrl: String? = null,
    @DrawableRes val artworkRes: Int? = null,
    val audioStoragePath: String? = null,
    val artworkStoragePath: String? = null,
    val licenseType: String = "ORIGINAL",
    val isRightsConfirmed: Boolean = true,
    val playsCount: Int = usesCount,
    val releaseYear: Int = 2026,
    val isNewRelease: Boolean = false,
    val isTrending: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val lyrics: String = "",
)

data class LyricLine(
    val timestampMs: Long? = null,
    val text: String,
)

data class MusicPlaylist(
    val id: String,
    val ownerId: String,
    val title: String,
    val description: String = "",
    val trackIds: List<String> = emptyList(),
    val artworkUrl: String? = null,
    val isPublic: Boolean = false,
    val createdAtLabel: String = "Just now",
)

data class MusicAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val releaseYear: Int,
    val genre: String,
    val artworkUrl: String? = null,
    @DrawableRes val artworkRes: Int? = null,
    val tracks: List<MusicTrack>,
) {
    val totalDurationSec: Int get() = tracks.sumOf { it.durationSec }
    val totalPlays: Int get() = tracks.sumOf { it.playsCount }
}

data class MusicArtistProfile(
    val id: String,
    val name: String,
    val handle: String,
    val bio: String,
    val avatarUrl: String? = null,
    @DrawableRes val avatarRes: Int? = null,
    val isVerified: Boolean = true,
    val isFollowing: Boolean = false,
    val linkedUserId: String? = null,
    val followersCount: Int = 0,
    val tracks: List<MusicTrack>,
    val totalPlays: Int,
)

data class UserSettings(
    val darkTheme: Boolean = true,
    val defaultPlaybackSpeed: Float = 1.0f,
    val autoplayNext: Boolean = true,
    val highQualityAudio: Boolean = true,
    val saveListeningHistory: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val notifyLikesComments: Boolean = true,
    val notifyFollowers: Boolean = true,
    val notifyMessagesCalls: Boolean = true,
)

data class EditingTemplate(
    val id: String,
    val title: String,
    val category: String,
    val clipsCount: Int,
    val durationLabel: String,
    val aspectRatio: String,
    val bpmSync: Int,
    @DrawableRes val previewRes: Int? = null,
    val description: String,
    val filterPreset: String,
)

enum class MessageMediaType {
    TEXT,
    VOICE,
    IMAGE,
    VIDEO,
}

data class ChatMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val isVoiceMessage: Boolean = false,
    val voiceDurationSec: Int = 0,
    val mediaUri: String? = null,
    val mediaType: MessageMediaType = if (isVoiceMessage) MessageMediaType.VOICE else MessageMediaType.TEXT,
    val isFromMe: Boolean = false,
    val timestamp: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val storagePath: String? = null,
)

data class ChatConversation(
    val id: String,
    val peerUserId: String?,
    val title: String,
    val handleOrSubtitle: String,
    val isGroup: Boolean = false,
    val participantCount: Int = 2,
    val participantIds: List<String> = emptyList(),
    @DrawableRes val avatarRes: Int? = null,
    val avatarUri: String? = null,
    val lastMessage: String,
    val lastTimestamp: String,
    val unreadCount: Int = 0,
    val isPeerOnline: Boolean = false,
    val isMuted: Boolean = false,
    val isEncrypted: Boolean = true,
    val peerLastReadAtMillis: Long = 0L,
    val isPeerTyping: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
)

enum class CallStatus {
    IDLE,
    RINGING,
    INCOMING_RINGING,
    CONNECTING,
    CONNECTED,
    REJECTED,
    MISSED,
    FAILED,
    ENDED,
}

data class ActiveCallState(
    val callId: String,
    val peerUserId: String,
    val peerName: String,
    val peerHandle: String,
    val isVideo: Boolean,
    val isIncoming: Boolean = false,
    val status: CallStatus = CallStatus.RINGING,
    val durationSec: Int = 0,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraEnabled: Boolean = true,
    val isFrontCamera: Boolean = true,
    val hasLocalVideo: Boolean = false,
    val hasRemoteVideo: Boolean = false,
    val iceStateLabel: String = "Initializing WebRTC...",
    val errorMessage: String? = null,
    val securityFingerprint: String = "DTLS-SRTP • WebRTC",
)

data class CallRecord(
    val id: String,
    val peerName: String,
    val peerHandle: String,
    val isVideo: Boolean,
    val isOutgoing: Boolean,
    val isMissed: Boolean = false,
    val durationLabel: String,
    val timestamp: String,
    val peerUserId: String? = null,
    val statusLabel: String = "",
)

enum class NotificationType {
    LIKE,
    COMMENT,
    FOLLOW,
    MESSAGE,
    SYSTEM,
    LIVE_STREAM,
    GIFT,
    MONETIZATION,
}

data class NotificationItem(
    val id: String,
    val type: NotificationType,
    val actorName: String,
    val actorHandle: String,
    val message: String,
    val timestamp: String,
    val isRead: Boolean = false,
    val targetPostId: String? = null,
)

data class WalletLedgerEntry(
    val id: String,
    val title: String,
    val category: String,
    val demoAmountUsd: Double,
    val timestamp: String,
    val viewsMetric: String,
)

data class WalletSummary(
    val demoBalanceUsd: Double,
    val estimatedMonthlyDemoUsd: Double,
    val qualifiedViews: Int,
    val engagementRatePercent: Double,
    val entries: List<WalletLedgerEntry>,
)

enum class ReportTargetType {
    POST,
    USER,
    MESSAGE,
    LIVE_STREAM,
    MUSIC,
}

enum class ReportStatus {
    PENDING,
    RESOLVED,
    DISMISSED,
}

data class ModerationReport(
    val id: String,
    val targetType: ReportTargetType,
    val targetId: String,
    val targetLabel: String,
    val reason: String,
    val reporterHandle: String,
    val timestamp: String,
    val status: ReportStatus = ReportStatus.PENDING,
)

data class ArchitectureLayerSpec(
    val title: String,
    val technology: String,
    val securityModel: String,
    val statusLabel: String,
)
