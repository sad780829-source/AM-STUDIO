package com.example.data

import com.example.R
import com.example.model.CallRecord
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.CommentItem
import com.example.model.CreatorUser
import com.example.model.EditingTemplate
import com.example.model.MessageMediaType
import com.example.model.ModerationReport
import com.example.model.MusicPlaylist
import com.example.model.MusicTrack
import com.example.model.NotificationItem
import com.example.model.NotificationType
import com.example.model.PostStatus
import com.example.model.ReportStatus
import com.example.model.ReportTargetType
import com.example.model.StoryItem
import com.example.model.StoryReaction
import com.example.model.StoryViewer
import com.example.model.UserRole
import com.example.model.VideoPost
import com.example.model.WalletLedgerEntry
import com.example.model.WalletSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

class DemoStudioRepository :
    AuthBackendContract,
    FeedAndStoryContract,
    MessagingAndCallsContract,
    StudioLibraryContract,
    SafetyAndAdminContract {

    private val nowMillis = System.currentTimeMillis()
    private val dayMillis = 24L * 60L * 60L * 1000L

    private val seedCurrentUser = CreatorUser(
        id = "user_me",
        handle = "@alex.mercer",
        displayName = "Alex Mercer",
        bio = "Creative Director • Monochrome Cinema & Soundscapes • AM Studio Lead",
        avatarRes = R.drawable.img_avatar_creator,
        followersCount = 14820,
        followingCount = 312,
        postsCount = 3,
        isVerified = true,
        isFollowing = false,
        role = UserRole.ADMIN,
    )

    private val seedUsers = listOf(
        seedCurrentUser,
        CreatorUser(
            id = "user_sora",
            handle = "@sora.visuals",
            displayName = "Sora Takahashi",
            bio = "35mm night street reels • Tokyo & Seoul",
            avatarRes = R.drawable.img_feed_cinema,
            followersCount = 92400,
            followingCount = 198,
            postsCount = 46,
            isVerified = true,
            isFollowing = true,
            isOnline = true,
            lastSeenLabel = "Online",
            role = UserRole.CREATOR,
        ),
        CreatorUser(
            id = "user_kuro",
            handle = "@kuro.arch",
            displayName = "Kuroda Studio",
            bio = "Brutalist light studies & monolithic spatial design",
            avatarRes = R.drawable.img_feed_architecture,
            followersCount = 58100,
            followingCount = 140,
            postsCount = 29,
            isVerified = true,
            isFollowing = true,
            isOnline = false,
            lastSeenLabel = "12m ago",
            role = UserRole.CREATOR,
        ),
        CreatorUser(
            id = "user_elena",
            handle = "@elena.sound",
            displayName = "Elena Vance",
            bio = "Modular synth scoring • Tape loops • Analog mastering",
            avatarRes = R.drawable.img_feed_studio,
            followersCount = 41300,
            followingCount = 264,
            postsCount = 38,
            isVerified = true,
            isFollowing = false,
            isOnline = true,
            lastSeenLabel = "Online",
            role = UserRole.CREATOR,
        ),
        CreatorUser(
            id = "user_noah",
            handle = "@noah.frames",
            displayName = "Noah Lindqvist",
            bio = "Editorial motion designer • Template architect",
            avatarRes = null,
            followersCount = 19650,
            followingCount = 410,
            postsCount = 22,
            isVerified = false,
            isFollowing = false,
            role = UserRole.MODERATOR,
        ),
        CreatorUser(
            id = "user_nova",
            handle = "@nova.archive",
            displayName = "Nova Archive",
            bio = "Experimental monochrome visual diary",
            avatarRes = null,
            followersCount = 7420,
            followingCount = 520,
            postsCount = 14,
            isVerified = false,
            isFollowing = false,
            role = UserRole.CREATOR,
        ),
    )

    private val appPkg = "com.aistudio.amstudio.kxzmpq"

    private val seedTracks = listOf(
        MusicTrack(
            id = "trk_1",
            title = "Midnight Asphalt (35mm Mix)",
            artist = "Elena Vance",
            genre = "Dark Ambient",
            bpm = 118,
            durationSec = 12,
            usesCount = 12480,
            isSaved = true,
            waveformSeed = 11,
            uploaderId = "user_elena",
            albumName = "Nocturne Tape Loops",
            description = "Analog sub-bass pulse and tape-saturated nocturnal synth textures. AM Studio Original Stem.",
            audioUrl = "android.resource://$appPkg/${R.raw.am_track_midnight_asphalt}",
            artworkRes = R.drawable.img_feed_studio,
            licenseType = "ORIGINAL",
            isRightsConfirmed = true,
            playsCount = 48920,
            releaseYear = 2026,
            isNewRelease = true,
            isTrending = true,
            createdAtMillis = nowMillis - 2 * dayMillis,
            lyrics = "[00:00] Midnight asphalt humming under sodium glow\n[00:03] Thirty-five millimeter shadows moving slow\n[00:06] Tape loops breathing through the crimson static haze\n[00:09] Hold the frame until the city fades away",
        ),
        MusicTrack(
            id = "trk_2",
            title = "Concrete Echoes",
            artist = "Kuroda Soundlab",
            genre = "Minimal Techno",
            bpm = 126,
            durationSec = 12,
            usesCount = 8920,
            isSaved = false,
            waveformSeed = 27,
            uploaderId = "user_kuro",
            albumName = "Brutalist Acoustics",
            description = "Hypnotic 126 BPM percussive minimalism recorded in a cast-concrete atrium.",
            audioUrl = "android.resource://$appPkg/${R.raw.am_track_concrete_echoes}",
            artworkRes = R.drawable.img_feed_architecture,
            licenseType = "ORIGINAL",
            isRightsConfirmed = true,
            playsCount = 34210,
            releaseYear = 2026,
            isNewRelease = false,
            isTrending = true,
            createdAtMillis = nowMillis - 8 * dayMillis,
            lyrics = "[00:00] Cast-concrete chamber, pulse at one-twenty-six\n[00:04] Steel reflections shatter into rhythmic clicks\n[00:08] Monochrome geometry echoing in the dark",
        ),
        MusicTrack(
            id = "trk_3",
            title = "Subway Rain Loop",
            artist = "Sora & Vance",
            genre = "Lo-Fi Noir",
            bpm = 92,
            durationSec = 12,
            usesCount = 19340,
            isSaved = true,
            waveformSeed = 43,
            uploaderId = "user_sora",
            albumName = "Tokyo 35mm Sessions",
            description = "Warm Rhodes chords over Shibuya station rain acoustics. Public-domain & studio master.",
            audioUrl = "android.resource://$appPkg/${R.raw.am_track_subway_rain}",
            artworkRes = R.drawable.img_feed_cinema,
            licenseType = "CC_LICENSED",
            isRightsConfirmed = true,
            playsCount = 67400,
            releaseYear = 2026,
            isNewRelease = true,
            isTrending = true,
            createdAtMillis = nowMillis - 1 * dayMillis,
            lyrics = "[00:00] Last train rolling through the silver station rain\n[00:03] Warm Rhodes chords wash the fog across the pane\n[00:06] Red signal blinking on the platform edge tonight\n[00:09] Lo-fi tape whispers keep the cutting room alive",
        ),
        MusicTrack(
            id = "trk_4",
            title = "Silver Gelatin Pulse",
            artist = "AM Collective",
            genre = "Cinematic Synth",
            bpm = 110,
            durationSec = 12,
            usesCount = 6150,
            isSaved = false,
            waveformSeed = 59,
            uploaderId = "user_elena",
            albumName = "Nocturne Tape Loops",
            description = "Widescreen arpeggiated analog synth score crafted for monochrome editorial cuts.",
            audioUrl = "android.resource://$appPkg/${R.raw.am_track_silver_gelatin}",
            artworkRes = R.drawable.img_avatar_creator,
            licenseType = "ORIGINAL",
            isRightsConfirmed = true,
            playsCount = 21800,
            releaseYear = 2025,
            isNewRelease = false,
            isTrending = false,
            createdAtMillis = nowMillis - 18 * dayMillis,
            lyrics = "[00:00] Silver gelatin rising in the darkroom tray\n[00:04] Analog arpeggio cuts the night to day\n[00:08] Contrast locked in monochrome, let the reels roll",
        ),
        MusicTrack(
            id = "trk_5",
            title = "Monolith Dawn",
            artist = "Noah Lindqvist",
            genre = "Neo-Classical",
            bpm = 84,
            durationSec = 12,
            usesCount = 4210,
            isSaved = false,
            waveformSeed = 73,
            uploaderId = "user_noah",
            albumName = "Brutalist Acoustics",
            description = "Intimate felt piano & resonant cello overtones for quiet architectural time-lapses.",
            audioUrl = "android.resource://$appPkg/${R.raw.am_track_monolith_dawn}",
            artworkRes = R.drawable.img_feed_architecture,
            licenseType = "PUBLIC_DOMAIN",
            isRightsConfirmed = true,
            playsCount = 15430,
            releaseYear = 2026,
            isNewRelease = true,
            isTrending = false,
            createdAtMillis = nowMillis - 3 * dayMillis,
            lyrics = "[00:00] First pale light over quiet granite stone\n[00:04] Felt hammer falling in a resonant tone\n[00:08] Stillness breathing before the city wakes",
        ),
    )

    private val seedFavoriteTrackIds = setOf("trk_1", "trk_3")
    private val seedRecentlyPlayedTrackIds = listOf("trk_3", "trk_1", "trk_2")
    private val seedPlaylists = listOf(
        MusicPlaylist(
            id = "pl_1",
            ownerId = "user_me",
            title = "After Hours Monochrome",
            description = "Deep analog synth & rain-soaked lo-fi cuts for late editing sessions.",
            trackIds = listOf("trk_1", "trk_3", "trk_4"),
            isPublic = true,
            createdAtLabel = "Curated",
        ),
        MusicPlaylist(
            id = "pl_2",
            ownerId = "user_me",
            title = "Architectural Pulse",
            description = "Beat-locked minimal techno & neo-classical stems.",
            trackIds = listOf("trk_2", "trk_5"),
            isPublic = false,
            createdAtLabel = "Personal",
        ),
    )

    private val seedTemplates = listOf(
        EditingTemplate(
            id = "tpl_1",
            title = "35mm Noir Cut",
            category = "Cinema",
            clipsCount = 6,
            durationLabel = "0:15",
            aspectRatio = "9:16",
            bpmSync = 118,
            previewRes = R.drawable.img_feed_cinema,
            description = "Rapid beat-synced whip transitions with high-contrast silver film grain.",
            filterPreset = "35mm Noir",
        ),
        EditingTemplate(
            id = "tpl_2",
            title = "Brutalist Grid Split",
            category = "Architecture",
            clipsCount = 4,
            durationLabel = "0:22",
            aspectRatio = "9:16",
            bpmSync = 126,
            previewRes = R.drawable.img_feed_architecture,
            description = "Architectural hairline wipe frames with crisp timecode metadata overlay.",
            filterPreset = "Raw Concrete",
        ),
        EditingTemplate(
            id = "tpl_3",
            title = "Analog Session Reel",
            category = "Music",
            clipsCount = 5,
            durationLabel = "0:18",
            aspectRatio = "9:16",
            bpmSync = 92,
            previewRes = R.drawable.img_feed_studio,
            description = "Beat-reactive spotlight pulse with studio waveform lower-third.",
            filterPreset = "Obsidian Matte",
        ),
        EditingTemplate(
            id = "tpl_4",
            title = "Editorial Lookbook",
            category = "Portrait",
            clipsCount = 8,
            durationLabel = "0:24",
            aspectRatio = "9:16",
            bpmSync = 110,
            previewRes = R.drawable.img_avatar_creator,
            description = "Clean Swiss typography titles paired with slow shutter cross-dissolves.",
            filterPreset = "Silver Gelatin",
        ),
    )

    private val seedPosts = listOf(
        VideoPost(
            id = "post_1",
            authorId = "user_sora",
            authorName = "Sora Takahashi",
            authorHandle = "@sora.visuals",
            authorVerified = true,
            authorAvatarRes = R.drawable.img_avatar_creator,
            caption = "Rain-soaked streets after midnight. Shot handheld on 35mm monochrome stock with zero artificial lights.",
            tags = listOf("cinema", "tokyo", "noir", "35mm"),
            mediaRes = R.drawable.img_feed_cinema,
            isVideo = true,
            durationSec = 19,
            musicTrackId = "trk_1",
            musicTitle = "Midnight Asphalt (35mm Mix) • Elena Vance",
            templateName = "35mm Noir Cut",
            filterStyle = "35mm Noir",
            likesCount = 18420,
            commentsCount = 3,
            sharesCount = 612,
            isLiked = false,
            isSaved = true,
            comments = listOf(
                CommentItem("c1", "Kuroda Studio", "@kuro.arch", "The reflections on the asphalt look unreal.", "12m", 42),
                CommentItem("c2", "Elena Vance", "@elena.sound", "Synced so cleanly with the synth drop.", "28m", 19),
                CommentItem("c3", "Noah Lindqvist", "@noah.frames", "Which shutter angle did you lock for this?", "1h", 8),
            ),
            createdAtLabel = "2h ago",
        ),
        VideoPost(
            id = "post_2",
            authorId = "user_kuro",
            authorName = "Kuroda Studio",
            authorHandle = "@kuro.arch",
            authorVerified = true,
            authorAvatarRes = R.drawable.img_feed_architecture,
            caption = "Geometric light cutting across cast concrete at 15:40. Patience is the sharpest lens.",
            tags = listOf("architecture", "brutalism", "monochrome", "minimal"),
            mediaRes = R.drawable.img_feed_architecture,
            isVideo = true,
            durationSec = 22,
            musicTrackId = "trk_2",
            musicTitle = "Concrete Echoes • Kuroda Soundlab",
            templateName = "Brutalist Grid Split",
            filterStyle = "Raw Concrete",
            likesCount = 24910,
            commentsCount = 2,
            sharesCount = 940,
            isLiked = true,
            isSaved = false,
            comments = listOf(
                CommentItem("c4", "Sora Takahashi", "@sora.visuals", "Pure geometry. That diagonal shaft is timeless.", "35m", 64),
                CommentItem("c5", "Alex Mercer", "@alex.mercer", "Featured this on the AM Studio curated reel.", "1h", 31),
            ),
            createdAtLabel = "4h ago",
        ),
        VideoPost(
            id = "post_3",
            authorId = "user_elena",
            authorName = "Elena Vance",
            authorHandle = "@elena.sound",
            authorVerified = true,
            authorAvatarRes = R.drawable.img_feed_studio,
            caption = "Late night modular tape loop session. Building textures for the upcoming AM Studio sound pack.",
            tags = listOf("music", "synth", "studio", "sounddesign"),
            mediaRes = R.drawable.img_feed_studio,
            isVideo = true,
            durationSec = 26,
            musicTrackId = "trk_3",
            musicTitle = "Subway Rain Loop • Sora & Vance",
            templateName = "Analog Session Reel",
            filterStyle = "Obsidian Matte",
            likesCount = 13205,
            commentsCount = 2,
            sharesCount = 415,
            isLiked = false,
            isSaved = false,
            comments = listOf(
                CommentItem("c6", "Noah Lindqvist", "@noah.frames", "Need this stem pack for my next edit!", "19m", 14),
                CommentItem("c7", "Nova Archive", "@nova.archive", "That warm condenser tone hits different.", "44m", 9),
            ),
            createdAtLabel = "6h ago",
        ),
        VideoPost(
            id = "post_4",
            authorId = "user_me",
            authorName = "Alex Mercer",
            authorHandle = "@alex.mercer",
            authorVerified = true,
            authorAvatarRes = R.drawable.img_avatar_creator,
            caption = "Studio portrait lighting test — single rim light, zero fill, pure obsidian backdrop.",
            tags = listOf("portrait", "editorial", "amstudio", "lighting"),
            mediaRes = R.drawable.img_avatar_creator,
            isVideo = false,
            durationSec = 12,
            musicTrackId = "trk_4",
            musicTitle = "Silver Gelatin Pulse • AM Collective",
            templateName = "Editorial Lookbook",
            filterStyle = "Silver Gelatin",
            likesCount = 9840,
            commentsCount = 1,
            sharesCount = 210,
            isLiked = false,
            isSaved = false,
            comments = listOf(
                CommentItem("c8", "Sora Takahashi", "@sora.visuals", "Cleanest portrait tone on the feed today.", "2h", 27),
            ),
            createdAtLabel = "9h ago",
        ),
    )

    private val seedStories = listOf(
        StoryItem(
            id = "story_me",
            userId = "user_me",
            handle = "@alex.mercer",
            displayName = "Your Story",
            avatarRes = R.drawable.img_avatar_creator,
            mediaRes = R.drawable.img_avatar_creator,
            isVideo = false,
            caption = "AM Studio director's cut behind the scenes.",
            createdAtMillis = nowMillis - (2L * 3600L * 1000L),
            expiresAtMillis = nowMillis + (22L * 3600L * 1000L),
            isViewed = false,
            isOwnStory = true,
            viewers = listOf(
                StoryViewer("user_sora", "Sora Takahashi", "@sora.visuals", avatarRes = R.drawable.img_feed_cinema, viewedAtLabel = "12m ago"),
                StoryViewer("user_kuro", "Kuroda Studio", "@kuro.arch", avatarRes = R.drawable.img_feed_architecture, viewedAtLabel = "34m ago"),
                StoryViewer("user_elena", "Elena Vance", "@elena.sound", avatarRes = R.drawable.img_feed_studio, viewedAtLabel = "1h ago"),
            ),
            reactions = listOf(
                StoryReaction("sr_1", "user_sora", "Sora Takahashi", "@sora.visuals", "🔥", "10m ago"),
                StoryReaction("sr_2", "user_elena", "Elena Vance", "@elena.sound", "🖤", "42m ago"),
            ),
        ),
        StoryItem(
            id = "story_sora",
            userId = "user_sora",
            handle = "@sora.visuals",
            displayName = "Sora",
            avatarRes = R.drawable.img_feed_cinema,
            mediaRes = R.drawable.img_feed_cinema,
            isVideo = true,
            caption = "Shinjuku midnight rain test reel (disappears in 20h).",
            createdAtMillis = nowMillis - (4L * 3600L * 1000L),
            expiresAtMillis = nowMillis + (20L * 3600L * 1000L),
            isViewed = false,
            viewers = listOf(
                StoryViewer("user_kuro", "Kuroda Studio", "@kuro.arch", avatarRes = R.drawable.img_feed_architecture, viewedAtLabel = "18m ago"),
            ),
            reactions = listOf(
                StoryReaction("sr_3", "user_kuro", "Kuroda Studio", "@kuro.arch", "🎬", "15m ago"),
            ),
        ),
        StoryItem(
            id = "story_kuro",
            userId = "user_kuro",
            handle = "@kuro.arch",
            displayName = "Kuroda",
            avatarRes = R.drawable.img_feed_architecture,
            mediaRes = R.drawable.img_feed_architecture,
            isVideo = false,
            caption = "Shadow calibration at the concrete pavilion.",
            createdAtMillis = nowMillis - (7L * 3600L * 1000L),
            expiresAtMillis = nowMillis + (17L * 3600L * 1000L),
            isViewed = false,
        ),
        StoryItem(
            id = "story_elena",
            userId = "user_elena",
            handle = "@elena.sound",
            displayName = "Elena",
            avatarRes = R.drawable.img_feed_studio,
            mediaRes = R.drawable.img_feed_studio,
            isVideo = true,
            caption = "Patching the bassline for Midnight Asphalt.",
            createdAtMillis = nowMillis - (10L * 3600L * 1000L),
            expiresAtMillis = nowMillis + (14L * 3600L * 1000L),
            isViewed = true,
            viewers = listOf(
                StoryViewer("user_me", "Alex Mercer", "@alex.mercer", avatarRes = R.drawable.img_avatar_creator, viewedAtLabel = "2h ago"),
            ),
        ),
    )

    private val seedConversations = listOf(
        ChatConversation(
            id = "chat_1",
            peerUserId = "user_sora",
            title = "Sora Takahashi",
            handleOrSubtitle = "@sora.visuals • Online",
            isGroup = false,
            participantCount = 2,
            participantIds = listOf("user_me", "user_sora"),
            avatarRes = R.drawable.img_feed_cinema,
            lastMessage = "Sent the final 35mm color LUT for tonight's reel.",
            lastTimestamp = "10:12",
            unreadCount = 2,
            isPeerOnline = true,
            isEncrypted = true,
            peerLastReadAtMillis = nowMillis - 240_000L,
            messages = listOf(
                ChatMessage("m1", "user_sora", "Sora", "Hey Alex, just wrapped the rain sequence in Shibuya.", isFromMe = false, timestamp = "10:04", createdAtMillis = nowMillis - 600_000L),
                ChatMessage("m2", "user_me", "Alex", "Looks super crisp. Did you pair it with Elena's 118 BPM stem?", isFromMe = true, timestamp = "10:06", createdAtMillis = nowMillis - 480_000L),
                ChatMessage("m3", "user_sora", "Sora", "Voice note • Studio mic mix preview", isVoiceMessage = true, voiceDurationSec = 14, isFromMe = false, timestamp = "10:09", createdAtMillis = nowMillis - 300_000L),
                ChatMessage("m4", "user_sora", "Sora", "Sent the final 35mm color LUT for tonight's reel.", isFromMe = false, timestamp = "10:12", createdAtMillis = nowMillis - 120_000L),
            ),
        ),
        ChatConversation(
            id = "chat_2",
            peerUserId = null,
            title = "AM Directors Collective",
            handleOrSubtitle = "Group • 4 creators • 2 online",
            isGroup = true,
            participantCount = 4,
            participantIds = listOf("user_me", "user_sora", "user_kuro", "user_elena"),
            avatarRes = R.drawable.img_feed_architecture,
            lastMessage = "Elena: Uploaded 3 new monochrome synth stems.",
            lastTimestamp = "09:50",
            unreadCount = 1,
            isPeerOnline = true,
            isEncrypted = true,
            peerLastReadAtMillis = nowMillis - 1_200_000L,
            messages = listOf(
                ChatMessage("m5", "user_kuro", "Kuroda", "Sharing the brutalist split template specs for Friday's drop.", isFromMe = false, timestamp = "09:30", createdAtMillis = nowMillis - 2_400_000L),
                ChatMessage("m6", "user_noah", "Noah", "I synced the 126 BPM beat markers in Template Studio.", isFromMe = false, timestamp = "09:41", createdAtMillis = nowMillis - 1_800_000L),
                ChatMessage("m7", "user_elena", "Elena", "Uploaded 3 new monochrome synth stems.", isFromMe = false, timestamp = "09:50", createdAtMillis = nowMillis - 1_440_000L),
            ),
        ),
        ChatConversation(
            id = "chat_3",
            peerUserId = "user_elena",
            title = "Elena Vance",
            handleOrSubtitle = "@elena.sound • Online",
            isGroup = false,
            participantCount = 2,
            participantIds = listOf("user_me", "user_elena"),
            avatarRes = R.drawable.img_feed_studio,
            lastMessage = "Voice note (0:21)",
            lastTimestamp = "08:52",
            unreadCount = 0,
            isPeerOnline = true,
            isEncrypted = true,
            peerLastReadAtMillis = nowMillis - 3_000_000L,
            messages = listOf(
                ChatMessage("m8", "user_me", "Alex", "Can we hop on a quick audio check before publishing?", isFromMe = true, timestamp = "08:45", createdAtMillis = nowMillis - 4_200_000L),
                ChatMessage("m9", "user_elena", "Elena", "Master bus check", isVoiceMessage = true, voiceDurationSec = 21, isFromMe = false, timestamp = "08:52", createdAtMillis = nowMillis - 3_600_000L),
            ),
        ),
    )

    private val seedCalls = listOf(
        CallRecord("call_1", "Sora Takahashi", "@sora.visuals", isVideo = true, isOutgoing = false, isMissed = false, durationLabel = "12:40", timestamp = "Yesterday", peerUserId = "user_sora", statusLabel = "Completed"),
        CallRecord("call_2", "Elena Vance", "@elena.sound", isVideo = false, isOutgoing = true, isMissed = false, durationLabel = "06:18", timestamp = "2d ago", peerUserId = "user_elena", statusLabel = "Completed"),
        CallRecord("call_3", "Kuroda Studio", "@kuro.arch", isVideo = true, isOutgoing = false, isMissed = true, durationLabel = "Missed", timestamp = "3d ago", peerUserId = "user_kuro", statusLabel = "Missed"),
    )

    private val seedNotifications = listOf(
        NotificationItem("n1", NotificationType.LIKE, "Sora Takahashi", "@sora.visuals", "liked your monochrome portrait study", "4m ago", isRead = false, targetPostId = "post_4"),
        NotificationItem("n2", NotificationType.COMMENT, "Kuroda Studio", "@kuro.arch", "commented: \"Sharpest tonal balance all week.\"", "18m ago", isRead = false, targetPostId = "post_4"),
        NotificationItem("n3", NotificationType.FOLLOW, "Elena Vance", "@elena.sound", "started following your studio", "1h ago", isRead = false),
        NotificationItem("n4", NotificationType.MESSAGE, "AM Directors Collective", "@studio.collective", "sent a new message in group chat", "2h ago", isRead = true),
        NotificationItem("n5", NotificationType.SYSTEM, "AM Studio Safety", "@system", "E2EE key fingerprint verified for WebRTC calls.", "1d ago", isRead = true),
    )

    private val seedWallet = WalletSummary(
        demoBalanceUsd = 0.0,
        estimatedMonthlyDemoUsd = 0.0,
        qualifiedViews = 0,
        engagementRatePercent = 0.0,
        entries = emptyList(),
    )

    private val seedReports = listOf(
        ModerationReport(
            id = "rep_1",
            targetType = ReportTargetType.POST,
            targetId = "post_3",
            targetLabel = "Post by @elena.sound (\"Late night modular tape loop...\")",
            reason = "Copyright audio verification check",
            reporterHandle = "@nova.archive",
            timestamp = "15m ago",
            status = ReportStatus.PENDING,
        ),
        ModerationReport(
            id = "rep_2",
            targetType = ReportTargetType.USER,
            targetId = "user_nova",
            targetLabel = "Account @nova.archive",
            reason = "Suspected automated comment spam",
            reporterHandle = "@noah.frames",
            timestamp = "2h ago",
            status = ReportStatus.PENDING,
        ),
    )

    private val _currentUser = MutableStateFlow(seedCurrentUser)
    override val currentUser: StateFlow<CreatorUser> = _currentUser.asStateFlow()

    private val _isSupabaseConnectedState = MutableStateFlow(false)
    override val isSupabaseConnected: Boolean
        get() = _isSupabaseConnectedState.value

    private val _isSignedIn = MutableStateFlow(false)
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()

    fun signInWithExistingUser(userId: String) {
        val found = _users.value.find { it.id == userId } ?: seedCurrentUser
        _currentUser.value = found
        _isSupabaseConnectedState.value = false
        _isSignedIn.value = true
    }

    fun signUpNewProfile(
        displayName: String,
        handleRaw: String,
        bio: String,
        avatarUri: String?,
    ) {
        val cleanName = displayName.trim().ifEmpty { "Studio Creator" }
        val cleanHandle = handleRaw.trim().let {
            when {
                it.isEmpty() -> "@${cleanName.lowercase().replace(" ", ".")}"
                it.startsWith("@") -> it.lowercase()
                else -> "@${it.lowercase()}"
            }
        }
        val newUser = CreatorUser(
            id = "user_${UUID.randomUUID().toString().take(6)}",
            handle = cleanHandle,
            displayName = cleanName,
            bio = bio.trim().ifEmpty { "AM Studio Creator" },
            avatarRes = if (avatarUri == null) R.drawable.img_avatar_creator else null,
            avatarUri = avatarUri,
            followersCount = 1,
            followingCount = 2,
            postsCount = 0,
            isVerified = true,
            role = UserRole.ADMIN,
        )
        _users.update { listOf(newUser) + it }
        _currentUser.value = newUser
        _isSupabaseConnectedState.value = false
        _isSignedIn.value = true
    }

    fun signOut() {
        _isSignedIn.value = false
        _isSupabaseConnectedState.value = false
        _currentUser.value = seedCurrentUser
        _users.value = seedUsers
        _posts.value = seedPosts
        _stories.value = seedStories
        _conversations.value = seedConversations
        _callHistory.value = seedCalls
        _reports.value = seedReports
        _musicTracks.value = seedTracks
        _musicPlaylists.value = seedPlaylists
        _favoriteTrackIds.value = seedFavoriteTrackIds
        _recentlyPlayedTrackIds.value = seedRecentlyPlayedTrackIds
    }

    fun applySupabaseSnapshot(
        me: CreatorUser,
        users: List<CreatorUser>,
        posts: List<VideoPost>,
        stories: List<StoryItem>,
        conversations: List<ChatConversation>,
        callHistory: List<CallRecord> = emptyList(),
        uploadedTracks: List<MusicTrack> = emptyList(),
        playlists: List<MusicPlaylist> = emptyList(),
        favoriteTrackIds: Set<String> = emptySet(),
        recentlyPlayedTrackIds: List<String> = emptyList(),
    ) {
        _currentUser.value = me
        _users.value = users.ifEmpty { listOf(me) }
        _posts.value = posts
        _stories.value = stories
        _conversations.value = conversations
        _callHistory.value = callHistory
        val mergedTracks = (uploadedTracks + seedTracks.filter { seed -> uploadedTracks.none { it.id == seed.id } })
            .map { track -> track.copy(isSaved = track.id in favoriteTrackIds) }
        _musicTracks.value = mergedTracks
        _favoriteTrackIds.value = favoriteTrackIds
        _recentlyPlayedTrackIds.value = recentlyPlayedTrackIds
        _musicPlaylists.value = playlists
        _isSupabaseConnectedState.value = true
        _isSignedIn.value = true
    }

    fun updateSupabaseSessionFlag(connected: Boolean) {
        _isSupabaseConnectedState.value = connected
        if (connected) _isSignedIn.value = true
    }

    fun replacePostIdAndMedia(oldId: String, realId: String, realMediaUrl: String?) {
        _posts.update { list ->
            list.map { post ->
                if (post.id == oldId) {
                    post.copy(
                        id = realId,
                        mediaUri = realMediaUrl ?: post.mediaUri,
                    )
                } else {
                    post
                }
            }
        }
    }

    fun replaceStoryIdAndMedia(oldId: String, realId: String, realMediaUrl: String?) {
        _stories.update { list ->
            list.map { story ->
                if (story.id == oldId) {
                    story.copy(
                        id = realId,
                        mediaUri = realMediaUrl ?: story.mediaUri,
                    )
                } else {
                    story
                }
            }
        }
    }

    fun upsertRealtimePost(post: VideoPost) {
        _posts.update { list ->
            if (list.any { it.id == post.id }) list else listOf(post) + list
        }
    }

    fun upsertRealtimeStory(story: StoryItem) {
        _stories.update { list ->
            if (list.any { it.id == story.id }) list else listOf(story) + list
        }
    }

    fun appendRealtimeStoryViewer(storyId: String, viewer: StoryViewer) {
        _stories.update { list ->
            list.map { story ->
                if (story.id == storyId && story.viewers.none { it.userId == viewer.userId }) {
                    story.copy(viewers = listOf(viewer) + story.viewers)
                } else {
                    story
                }
            }
        }
    }

    fun appendRealtimeStoryReaction(storyId: String, reaction: StoryReaction) {
        _stories.update { list ->
            list.map { story ->
                if (story.id == storyId && story.reactions.none { it.userId == reaction.userId && it.emoji == reaction.emoji }) {
                    story.copy(reactions = listOf(reaction) + story.reactions)
                } else {
                    story
                }
            }
        }
    }

    fun appendIncomingMessage(conversationId: String, message: ChatMessage, markAsUnread: Boolean = true) {
        var addedPreview: String? = null
        _conversations.update { list ->
            list.map { convo ->
                if (convo.id == conversationId) {
                    if (convo.messages.any { it.id == message.id }) {
                        convo
                    } else {
                        val preview = formatMessagePreview(message)
                        addedPreview = preview
                        convo.copy(
                            lastMessage = preview,
                            lastTimestamp = message.timestamp,
                            unreadCount = if (message.isFromMe || !markAsUnread) convo.unreadCount else convo.unreadCount + 1,
                            messages = convo.messages + message,
                        )
                    }
                } else {
                    convo
                }
            }
        }
        if (markAsUnread && !message.isFromMe && addedPreview != null) {
            val sender = _users.value.find { it.id == message.senderId }
            _notifications.update { current ->
                listOf(
                    NotificationItem(
                        id = "notif_msg_${message.id}",
                        type = NotificationType.MESSAGE,
                        actorName = message.senderName,
                        actorHandle = sender?.handle ?: "@creator",
                        message = "sent a message: ${addedPreview}",
                        timestamp = message.timestamp,
                        isRead = false,
                        targetPostId = conversationId,
                    )
                ) + current.filterNot { it.id == "notif_msg_${message.id}" }
            }
        }
    }

    fun replaceMessageIdAndMedia(
        conversationId: String,
        tempMsgId: String,
        realId: String,
        realMediaUrl: String?,
        formattedTimestamp: String?,
        storagePath: String? = null,
        createdAtMillis: Long? = null,
    ) {
        _conversations.update { list ->
            list.map { convo ->
                if (convo.id == conversationId) {
                    val updatedMessages = convo.messages.map { m ->
                        if (m.id == tempMsgId) {
                            m.copy(
                                id = realId,
                                mediaUri = realMediaUrl ?: m.mediaUri,
                                timestamp = formattedTimestamp ?: m.timestamp,
                                storagePath = storagePath ?: m.storagePath,
                                createdAtMillis = createdAtMillis ?: m.createdAtMillis,
                            )
                        } else {
                            m
                        }
                    }
                    convo.copy(
                        lastTimestamp = updatedMessages.lastOrNull()?.timestamp ?: convo.lastTimestamp,
                        messages = updatedMessages,
                    )
                } else {
                    convo
                }
            }
        }
    }

    fun updatePeerReadReceipt(
        conversationId: String,
        peerUserId: String,
        readAtMillis: Long,
    ) {
        if (peerUserId == _currentUser.value.id || readAtMillis <= 0L) return
        _conversations.update { list ->
            list.map { convo ->
                if (convo.id == conversationId && readAtMillis > convo.peerLastReadAtMillis) {
                    convo.copy(peerLastReadAtMillis = readAtMillis)
                } else {
                    convo
                }
            }
        }
    }

    override fun deleteMessage(conversationId: String, messageId: String): ChatMessage? {
        var deleted: ChatMessage? = null
        _conversations.update { list ->
            list.map { convo ->
                if (convo.id == conversationId) {
                    val target = convo.messages.find { it.id == messageId }
                    if (target != null) {
                        deleted = target
                        val remaining = convo.messages.filterNot { it.id == messageId }
                        val latest = remaining.lastOrNull()
                        convo.copy(
                            messages = remaining,
                            lastMessage = latest?.let { formatMessagePreview(it) } ?: "No messages yet",
                            lastTimestamp = latest?.timestamp ?: "Now",
                        )
                    } else {
                        convo
                    }
                } else {
                    convo
                }
            }
        }
        return deleted
    }

    fun removeMessageById(messageId: String, conversationId: String? = null) {
        _conversations.update { list ->
            list.map { convo ->
                if ((conversationId == null || convo.id == conversationId) && convo.messages.any { it.id == messageId }) {
                    val remaining = convo.messages.filterNot { it.id == messageId }
                    val latest = remaining.lastOrNull()
                    convo.copy(
                        messages = remaining,
                        lastMessage = latest?.let { formatMessagePreview(it) } ?: "No messages yet",
                        lastTimestamp = latest?.timestamp ?: "Now",
                    )
                } else {
                    convo
                }
            }
        }
    }

    private fun formatMessagePreview(message: ChatMessage): String {
        return when {
            message.isVoiceMessage || message.mediaType == MessageMediaType.VOICE ->
                "Voice note (0:${message.voiceDurationSec.toString().padStart(2, '0')})"
            message.mediaType == MessageMediaType.VIDEO ->
                if (message.text.isNotBlank() && message.text != "Shared a video") "Video: ${message.text}" else "Shared a video"
            message.mediaType == MessageMediaType.IMAGE ->
                if (message.text.isNotBlank() && message.text != "Shared an image") "Photo: ${message.text}" else "Shared a photo"
            else -> message.text
        }
    }

    fun updateOnlinePresence(onlineUserIds: Set<String>) {
        val myId = _currentUser.value.id
        _users.update { list ->
            list.map { user ->
                val online = user.id == myId || user.id in onlineUserIds
                user.copy(
                    isOnline = online,
                    lastSeenLabel = if (online) "Online" else user.lastSeenLabel.takeIf { it != "Online" } ?: "Recently active",
                )
            }
        }
        val usersById = _users.value.associateBy { it.id }
        _conversations.update { list ->
            list.map { convo ->
                if (!convo.isGroup && convo.peerUserId != null) {
                    val peer = usersById[convo.peerUserId]
                    val online = peer?.isOnline ?: false
                    convo.copy(
                        isPeerOnline = online,
                        handleOrSubtitle = "${peer?.handle ?: "@creator"} • ${if (online) "Online" else peer?.lastSeenLabel ?: "Offline"}",
                    )
                } else if (convo.isGroup) {
                    val onlineCount = convo.participantIds.count { it != myId && (usersById[it]?.isOnline == true) }
                    convo.copy(
                        isPeerOnline = onlineCount > 0,
                        handleOrSubtitle = "Group • ${convo.participantCount} creators • ${if (onlineCount > 0) "$onlineCount online" else "Encrypted"}",
                    )
                } else {
                    convo
                }
            }
        }
    }

    fun replaceConversationId(tempId: String, realId: String) {
        _conversations.update { list ->
            val alreadyHasReal = list.any { it.id == realId }
            if (alreadyHasReal) {
                list.filterNot { it.id == tempId }
            } else {
                list.map { if (it.id == tempId) it.copy(id = realId) else it }
            }
        }
    }

    private val _users = MutableStateFlow(seedUsers)
    override val users: StateFlow<List<CreatorUser>> = _users.asStateFlow()

    private val _posts = MutableStateFlow(seedPosts)
    override val posts: StateFlow<List<VideoPost>> = _posts.asStateFlow()

    private val _stories = MutableStateFlow(seedStories)
    override val stories: StateFlow<List<StoryItem>> = _stories.asStateFlow()

    private val _musicTracks = MutableStateFlow(seedTracks)
    override val musicTracks: StateFlow<List<MusicTrack>> = _musicTracks.asStateFlow()

    private val _musicPlaylists = MutableStateFlow(seedPlaylists)
    override val musicPlaylists: StateFlow<List<MusicPlaylist>> = _musicPlaylists.asStateFlow()

    private val _favoriteTrackIds = MutableStateFlow(seedFavoriteTrackIds)
    override val favoriteTrackIds: StateFlow<Set<String>> = _favoriteTrackIds.asStateFlow()

    private val _recentlyPlayedTrackIds = MutableStateFlow(seedRecentlyPlayedTrackIds)
    override val recentlyPlayedTrackIds: StateFlow<List<String>> = _recentlyPlayedTrackIds.asStateFlow()

    private val _templates = MutableStateFlow(seedTemplates)
    override val templates: StateFlow<List<EditingTemplate>> = _templates.asStateFlow()

    private val _conversations = MutableStateFlow(seedConversations)
    override val conversations: StateFlow<List<ChatConversation>> = _conversations.asStateFlow()

    private val _callHistory = MutableStateFlow(seedCalls)
    override val callHistory: StateFlow<List<CallRecord>> = _callHistory.asStateFlow()

    private val _notifications = MutableStateFlow(seedNotifications)
    override val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

    private val _walletSummary = MutableStateFlow(seedWallet)
    override val walletSummary: StateFlow<WalletSummary> = _walletSummary.asStateFlow()

    private val _reports = MutableStateFlow(seedReports)
    override val reports: StateFlow<List<ModerationReport>> = _reports.asStateFlow()

    override fun updateProfile(
        displayName: String,
        bio: String,
        isPrivate: Boolean,
        avatarUri: String?,
        handle: String?,
    ) {
        val cleanName = displayName.trim().take(80).ifEmpty { _currentUser.value.displayName }
        val cleanBio = bio.trim().take(300)
        val cleanHandle = if (!handle.isNullOrBlank()) {
            com.example.data.supabase.AuthValidator.normalizeHandle(handle, cleanName)
        } else {
            _currentUser.value.handle
        }
        val myId = _currentUser.value.id
        _currentUser.update { user ->
            user.copy(
                handle = cleanHandle,
                displayName = cleanName,
                bio = cleanBio,
                isPrivateAccount = isPrivate,
                avatarUri = avatarUri ?: user.avatarUri,
            )
        }
        _users.update { list ->
            list.map { if (it.id == myId) _currentUser.value else it }
        }
        _posts.update { list ->
            list.map { post ->
                if (post.authorId == myId) {
                    post.copy(
                        authorName = cleanName,
                        authorHandle = cleanHandle,
                        authorAvatarUri = avatarUri ?: post.authorAvatarUri,
                    )
                } else {
                    post
                }
            }
        }
    }

    override fun toggleLike(postId: String) {
        _posts.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    val liked = !post.isLiked
                    post.copy(
                        isLiked = liked,
                        likesCount = (post.likesCount + if (liked) 1 else -1).coerceAtLeast(0),
                    )
                } else {
                    post
                }
            }
        }
    }

    override fun toggleSave(postId: String) {
        _posts.update { list ->
            list.map { post ->
                if (post.id == postId) post.copy(isSaved = !post.isSaved) else post
            }
        }
    }

    override fun addComment(postId: String, text: String) {
        addCommentReply(postId, text, parentCommentId = null)
    }

    fun addCommentReply(postId: String, text: String, parentCommentId: String? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val me = _currentUser.value
        val newComment = CommentItem(
            id = "cmt_${UUID.randomUUID().toString().take(6)}",
            authorName = me.displayName,
            authorHandle = me.handle,
            text = trimmed,
            timestamp = "Just now",
            likesCount = 0,
            parentCommentId = parentCommentId,
        )
        _posts.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    post.copy(
                        comments = listOf(newComment) + post.comments,
                        commentsCount = post.commentsCount + 1,
                    )
                } else {
                    post
                }
            }
        }
    }

    fun incrementPostView(postId: String) {
        _posts.update { list ->
            list.map { post ->
                if (post.id == postId) post.copy(viewsCount = post.viewsCount + 1) else post
            }
        }
    }

    override fun incrementShare(postId: String) {
        _posts.update { list ->
            list.map { post ->
                if (post.id == postId) post.copy(sharesCount = post.sharesCount + 1) else post
            }
        }
    }

    override fun toggleFollow(userId: String) {
        if (userId == _currentUser.value.id) return
        var nowFollowing = false
        _users.update { list ->
            list.map { user ->
                if (user.id == userId) {
                    nowFollowing = !user.isFollowing
                    user.copy(
                        isFollowing = nowFollowing,
                        followersCount = (user.followersCount + if (nowFollowing) 1 else -1).coerceAtLeast(0),
                    )
                } else {
                    user
                }
            }
        }
        _currentUser.update { me ->
            me.copy(followingCount = (me.followingCount + if (nowFollowing) 1 else -1).coerceAtLeast(0))
        }
    }

    override fun publishPost(
        caption: String,
        tags: List<String>,
        mediaUri: String?,
        isVideo: Boolean,
        musicTrackId: String,
        templateName: String?,
        filterStyle: String,
    ) {
        val me = _currentUser.value
        val track = _musicTracks.value.find { it.id == musicTrackId } ?: _musicTracks.value.first()
        val fallbackRes = if (mediaUri == null) R.drawable.img_feed_cinema else null
        val newPost = VideoPost(
            id = "post_${UUID.randomUUID().toString().take(6)}",
            authorId = me.id,
            authorName = me.displayName,
            authorHandle = me.handle,
            authorVerified = me.isVerified,
            authorAvatarRes = me.avatarRes,
            caption = caption.trim().ifEmpty { "New monochrome studio creation." },
            tags = tags.ifEmpty { listOf("amstudio", "monochrome") },
            mediaRes = fallbackRes,
            mediaUri = mediaUri,
            isVideo = isVideo,
            durationSec = if (isVideo) 15 else 10,
            musicTrackId = track.id,
            musicTitle = "${track.title} • ${track.artist}",
            templateName = templateName,
            filterStyle = filterStyle,
            likesCount = 1,
            commentsCount = 0,
            sharesCount = 0,
            isLiked = true,
            createdAtLabel = "Just now",
        )
        _posts.update { listOf(newPost) + it }
        _currentUser.update { it.copy(postsCount = it.postsCount + 1) }
        _notifications.update {
            listOf(
                NotificationItem(
                    id = "notif_${UUID.randomUUID().toString().take(6)}",
                    type = NotificationType.SYSTEM,
                    actorName = "AM Studio",
                    actorHandle = me.handle,
                    message = "published your reel to the main feed",
                    timestamp = "Just now",
                    isRead = false,
                    targetPostId = newPost.id,
                )
            ) + it
        }
    }

    override fun addStory(caption: String, mediaUri: String?, isVideo: Boolean) {
        val me = _currentUser.value
        val now = System.currentTimeMillis()
        val newStory = StoryItem(
            id = "story_${UUID.randomUUID().toString().take(6)}",
            userId = me.id,
            handle = me.handle,
            displayName = "Your Story",
            avatarRes = me.avatarRes,
            mediaRes = if (mediaUri == null) R.drawable.img_feed_studio else null,
            mediaUri = mediaUri,
            isVideo = isVideo,
            caption = caption.trim().ifEmpty { "24h Studio Story" },
            createdAtMillis = now,
            expiresAtMillis = now + dayMillis,
            isViewed = false,
            isOwnStory = true,
        )
        _stories.update { list ->
            listOf(newStory) + list.filterNot { it.isOwnStory }
        }
    }

    override fun markStoryViewed(storyId: String) {
        val me = _currentUser.value
        _stories.update { list ->
            list.map { story ->
                if (story.id == storyId) {
                    val updatedViewers = if (!story.isOwnStory && story.viewers.none { it.userId == me.id }) {
                        listOf(
                            StoryViewer(
                                userId = me.id,
                                displayName = me.displayName,
                                handle = me.handle,
                                avatarUri = me.avatarUri,
                                avatarRes = me.avatarRes,
                                viewedAtLabel = "Just now",
                            )
                        ) + story.viewers
                    } else {
                        story.viewers
                    }
                    story.copy(isViewed = true, viewers = updatedViewers)
                } else {
                    story
                }
            }
        }
    }

    override fun reactToStory(storyId: String, emoji: String) {
        val me = _currentUser.value
        _stories.update { list ->
            list.map { story ->
                if (story.id == storyId) {
                    val alreadyReacted = story.reactions.any { it.userId == me.id && it.emoji == emoji }
                    val updated = if (alreadyReacted) {
                        story.reactions.filterNot { it.userId == me.id && it.emoji == emoji }
                    } else {
                        listOf(
                            StoryReaction(
                                id = "sr_${UUID.randomUUID().toString().take(6)}",
                                userId = me.id,
                                displayName = me.displayName,
                                handle = me.handle,
                                emoji = emoji,
                                timestampLabel = "Just now",
                            )
                        ) + story.reactions
                    }
                    story.copy(reactions = updated)
                } else {
                    story
                }
            }
        }
    }

    override fun sendMessage(
        conversationId: String,
        text: String,
        isVoice: Boolean,
        voiceDurationSec: Int,
        mediaUri: String?,
        isVideo: Boolean,
    ) {
        val cleanText = text.trim()
        val hasMedia = !isVoice && !mediaUri.isNullOrBlank()
        if (cleanText.isEmpty() && !isVoice && !hasMedia) return
        val me = _currentUser.value
        val msgType = when {
            isVoice -> MessageMediaType.VOICE
            hasMedia && isVideo -> MessageMediaType.VIDEO
            hasMedia -> MessageMediaType.IMAGE
            else -> MessageMediaType.TEXT
        }
        val displayBody = when (msgType) {
            MessageMediaType.VOICE -> "Voice note (${voiceDurationSec}s)"
            MessageMediaType.VIDEO -> cleanText.ifEmpty { "Shared a video" }
            MessageMediaType.IMAGE -> cleanText.ifEmpty { "Shared an image" }
            MessageMediaType.TEXT -> cleanText
        }
        val now = System.currentTimeMillis()
        val clockLabel = com.example.data.supabase.SupabaseParsers.formatClockTime(
            com.example.data.supabase.SupabaseParsers.isoNowUtc(now)
        )
        val msg = ChatMessage(
            id = "msg_${UUID.randomUUID().toString().take(6)}",
            senderId = me.id,
            senderName = me.displayName,
            text = displayBody,
            isVoiceMessage = isVoice,
            voiceDurationSec = voiceDurationSec,
            mediaUri = mediaUri,
            mediaType = msgType,
            isFromMe = true,
            timestamp = clockLabel,
            createdAtMillis = now,
        )
        val preview = formatMessagePreview(msg)
        _conversations.update { list ->
            list.map { convo ->
                if (convo.id == conversationId) {
                    convo.copy(
                        lastMessage = preview,
                        lastTimestamp = clockLabel,
                        unreadCount = 0,
                        messages = convo.messages + msg,
                    )
                } else {
                    convo
                }
            }
        }
    }

    fun receiveSimulatedPeerReply(
        conversationId: String,
        senderName: String,
        text: String,
        markAsUnread: Boolean = false,
    ) {
        val now = System.currentTimeMillis()
        val clockLabel = com.example.data.supabase.SupabaseParsers.formatClockTime(
            com.example.data.supabase.SupabaseParsers.isoNowUtc(now)
        )
        val convo = _conversations.value.find { it.id == conversationId }
        val senderId = convo?.peerUserId ?: "peer_reply"
        val reply = ChatMessage(
            id = "msg_${UUID.randomUUID().toString().take(6)}",
            senderId = senderId,
            senderName = senderName,
            text = text,
            isFromMe = false,
            timestamp = clockLabel,
            createdAtMillis = now,
        )
        _conversations.update { list ->
            list.map { item ->
                if (item.id == conversationId) {
                    item.copy(
                        lastMessage = text,
                        lastTimestamp = clockLabel,
                        unreadCount = if (markAsUnread) item.unreadCount + 1 else item.unreadCount,
                        peerLastReadAtMillis = now,
                        messages = item.messages + reply,
                    )
                } else {
                    item
                }
            }
        }
    }

    override fun createConversation(
        title: String,
        peerUserId: String?,
        isGroup: Boolean,
        memberIds: List<String>,
    ): String {
        val existing = if (!isGroup && peerUserId != null) {
            _conversations.value.find { !it.isGroup && it.peerUserId == peerUserId }
        } else {
            null
        }
        if (existing != null) return existing.id

        val newId = "chat_${UUID.randomUUID().toString().take(6)}"
        val peer = _users.value.find { it.id == peerUserId }
        val meId = _currentUser.value.id
        val participants = if (isGroup) {
            (listOf(meId) + memberIds).distinct()
        } else {
            listOfNotNull(meId, peerUserId).distinct()
        }
        val convo = ChatConversation(
            id = newId,
            peerUserId = peerUserId,
            title = peer?.displayName ?: title.ifBlank { "New Studio Group" },
            handleOrSubtitle = if (isGroup) {
                "Group • ${participants.size.coerceAtLeast(2)} creators • RLS Protected"
            } else {
                "${peer?.handle ?: "@creator"} • ${if (peer?.isOnline == true) "Online" else "RLS Verified"}"
            },
            isGroup = isGroup,
            participantCount = participants.size.coerceAtLeast(2),
            participantIds = participants,
            avatarRes = peer?.avatarRes,
            avatarUri = peer?.avatarUri,
            lastMessage = "Private RLS-secured chat started",
            lastTimestamp = "Now",
            unreadCount = 0,
            isPeerOnline = peer?.isOnline ?: false,
            isEncrypted = true,
            messages = emptyList(),
        )
        _conversations.update { listOf(convo) + it }
        return newId
    }

    override fun toggleMuteConversation(conversationId: String) {
        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(isMuted = !it.isMuted) else it }
        }
    }

    override fun markConversationRead(conversationId: String) {
        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(unreadCount = 0) else it }
        }
    }

    override fun logCallRecord(record: CallRecord) {
        _callHistory.update { list ->
            listOf(record) + list.filterNot { it.id == record.id }
        }
    }

    override fun toggleSaveTrack(trackId: String) = toggleFavoriteTrack(trackId)

    override fun toggleFavoriteTrack(trackId: String) {
        val nowFav = trackId !in _favoriteTrackIds.value
        _favoriteTrackIds.update { current ->
            if (nowFav) current + trackId else current - trackId
        }
        _musicTracks.update { list ->
            list.map { if (it.id == trackId) it.copy(isSaved = nowFav) else it }
        }
    }

    override fun recordRecentlyPlayed(trackId: String) {
        _recentlyPlayedTrackIds.update { current ->
            (listOf(trackId) + current.filterNot { it == trackId }).take(20)
        }
        _musicTracks.update { list ->
            list.map { track ->
                if (track.id == trackId) {
                    track.copy(playsCount = track.playsCount + 1)
                } else {
                    track
                }
            }
        }
    }

    override fun clearRecentlyPlayed() {
        _recentlyPlayedTrackIds.value = emptyList()
    }

    override fun createMusicPlaylist(title: String, description: String): String {
        val cleanTitle = title.trim().ifEmpty { "AM Studio Mix" }
        val newId = "pl_${UUID.randomUUID().toString().take(8)}"
        val playlist = MusicPlaylist(
            id = newId,
            ownerId = _currentUser.value.id,
            title = cleanTitle,
            description = description.trim(),
            trackIds = emptyList(),
            isPublic = false,
            createdAtLabel = "Just now",
        )
        _musicPlaylists.update { listOf(playlist) + it }
        return newId
    }

    override fun deleteMusicPlaylist(playlistId: String) {
        _musicPlaylists.update { list -> list.filterNot { it.id == playlistId } }
    }

    override fun addTrackToPlaylist(playlistId: String, trackId: String) {
        _musicPlaylists.update { list ->
            list.map { pl ->
                if (pl.id == playlistId && trackId !in pl.trackIds) {
                    pl.copy(trackIds = pl.trackIds + trackId)
                } else {
                    pl
                }
            }
        }
    }

    override fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        _musicPlaylists.update { list ->
            list.map { pl ->
                if (pl.id == playlistId) {
                    pl.copy(trackIds = pl.trackIds.filterNot { it == trackId })
                } else {
                    pl
                }
            }
        }
    }

    override fun addUploadedMusicTrack(track: MusicTrack) {
        _musicTracks.update { list ->
            listOf(track) + list.filterNot { it.id == track.id }
        }
    }

    override fun updateMusicTrackMetadata(
        trackId: String,
        title: String,
        artist: String,
        albumName: String,
        genre: String,
        description: String,
        bpm: Int,
        lyrics: String,
    ) {
        _musicTracks.update { list ->
            list.map { track ->
                if (track.id == trackId) {
                    track.copy(
                        title = title.trim().ifEmpty { track.title },
                        artist = artist.trim().ifEmpty { track.artist },
                        albumName = albumName.trim().ifEmpty { "Singles" },
                        genre = genre.trim().ifEmpty { track.genre },
                        description = description.trim(),
                        bpm = bpm.coerceIn(40, 240),
                        lyrics = lyrics.trim(),
                    )
                } else {
                    track
                }
            }
        }
    }

    override fun removeUploadedMusicTrack(trackId: String) {
        _musicTracks.update { list -> list.filterNot { it.id == trackId } }
        _favoriteTrackIds.update { it - trackId }
        _recentlyPlayedTrackIds.update { list -> list.filterNot { it == trackId } }
        _musicPlaylists.update { list ->
            list.map { pl -> pl.copy(trackIds = pl.trackIds.filterNot { it == trackId }) }
        }
    }

    fun upsertRealtimeMusicTrack(track: MusicTrack) {
        _musicTracks.update { list ->
            val withFav = track.copy(isSaved = track.id in _favoriteTrackIds.value)
            if (list.any { it.id == track.id }) {
                list.map { if (it.id == track.id) withFav else it }
            } else {
                listOf(withFav) + list
            }
        }
    }

    fun replaceMusicTrackIdAndUrls(
        tempId: String,
        realId: String,
        audioUrl: String,
        artworkUrl: String?,
        audioStoragePath: String?,
        artworkStoragePath: String?,
    ) {
        _musicTracks.update { list ->
            list.map { track ->
                if (track.id == tempId) {
                    track.copy(
                        id = realId,
                        audioUrl = audioUrl,
                        artworkUrl = artworkUrl ?: track.artworkUrl,
                        audioStoragePath = audioStoragePath,
                        artworkStoragePath = artworkStoragePath,
                    )
                } else {
                    track
                }
            }
        }
        _favoriteTrackIds.update { set -> if (tempId in set) (set - tempId) + realId else set }
        _recentlyPlayedTrackIds.update { ids -> ids.map { if (it == tempId) realId else it } }
        _musicPlaylists.update { pls ->
            pls.map { pl -> pl.copy(trackIds = pl.trackIds.map { if (it == tempId) realId else it }) }
        }
    }

    fun replacePlaylistId(tempId: String, realId: String) {
        _musicPlaylists.update { list ->
            list.map { if (it.id == tempId) it.copy(id = realId) else it }
        }
    }

    override fun markAllNotificationsRead() {
        _notifications.update { list ->
            list.map { it.copy(isRead = true) }
        }
    }

    override fun simulateDemoCreatorMilestone(title: String, demoUsd: Double, viewsAdded: Int) {
        _walletSummary.update { current ->
            val newEntry = WalletLedgerEntry(
                id = "w_${UUID.randomUUID().toString().take(6)}",
                title = title,
                category = "Demo Milestone",
                demoAmountUsd = demoUsd,
                timestamp = "Just now",
                viewsMetric = "+$viewsAdded views",
            )
            current.copy(
                demoBalanceUsd = current.demoBalanceUsd + demoUsd,
                estimatedMonthlyDemoUsd = current.estimatedMonthlyDemoUsd + demoUsd,
                qualifiedViews = current.qualifiedViews + viewsAdded,
                entries = listOf(newEntry) + current.entries,
            )
        }
    }

    override fun blockUser(userId: String) {
        if (userId == _currentUser.value.id) return
        _users.update { list ->
            list.map { if (it.id == userId) it.copy(isBlocked = true, isFollowing = false) else it }
        }
    }

    override fun unblockUser(userId: String) {
        _users.update { list ->
            list.map { if (it.id == userId) it.copy(isBlocked = false) else it }
        }
    }

    override fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        targetLabel: String,
        reason: String,
    ) {
        val report = ModerationReport(
            id = "rep_${UUID.randomUUID().toString().take(6)}",
            targetType = targetType,
            targetId = targetId,
            targetLabel = targetLabel,
            reason = reason.trim().ifEmpty { "Community guideline concern" },
            reporterHandle = _currentUser.value.handle,
            timestamp = "Just now",
            status = ReportStatus.PENDING,
        )
        _reports.update { listOf(report) + it }
        if (targetType == ReportTargetType.POST) {
            _posts.update { list ->
                list.map { if (it.id == targetId) it.copy(status = PostStatus.FLAGGED) else it }
            }
        }
    }

    override fun resolveReport(reportId: String, removeTargetContent: Boolean) {
        val target = _reports.value.find { it.id == reportId }
        _reports.update { list ->
            list.map { if (it.id == reportId) it.copy(status = ReportStatus.RESOLVED) else it }
        }
        if (target != null && removeTargetContent) {
            when (target.targetType) {
                ReportTargetType.POST -> {
                    _posts.update { list ->
                        list.map { if (it.id == target.targetId) it.copy(status = PostStatus.REMOVED) else it }
                    }
                }
                ReportTargetType.USER -> {
                    _users.update { list ->
                        list.map { if (it.id == target.targetId) it.copy(isSuspended = true) else it }
                    }
                }
                ReportTargetType.MESSAGE,
                ReportTargetType.LIVE_STREAM,
                ReportTargetType.MUSIC -> Unit
            }
        }
    }

    override fun dismissReport(reportId: String) {
        val target = _reports.value.find { it.id == reportId }
        _reports.update { list ->
            list.map { if (it.id == reportId) it.copy(status = ReportStatus.DISMISSED) else it }
        }
        if (target?.targetType == ReportTargetType.POST) {
            _posts.update { list ->
                list.map { if (it.id == target.targetId) it.copy(status = PostStatus.PUBLISHED) else it }
            }
        }
    }

    override fun toggleUserSuspension(userId: String) {
        if (userId == _currentUser.value.id) return
        _users.update { list ->
            list.map { if (it.id == userId) it.copy(isSuspended = !it.isSuspended) else it }
        }
    }

    override fun toggleUserVerified(userId: String) {
        _users.update { list ->
            list.map { if (it.id == userId) it.copy(isVerified = !it.isVerified) else it }
        }
    }
}
