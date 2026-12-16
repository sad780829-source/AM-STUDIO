package com.example.data.supabase

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class SupabaseConnectionTestResult(
    val isSuccess: Boolean,
    val keyKind: String,
    val authStatus: String,
    val databaseStatus: String,
    val latencyMs: Long,
    val summary: String,
)

data class SupabaseAuthUserInfo(
    val userId: String,
    val email: String,
    val emailConfirmedAt: String? = null,
    val displayName: String? = null,
    val handle: String? = null,
) {
    val isEmailVerified: Boolean get() = !emailConfirmedAt.isNullOrBlank()
}

data class SupabaseAuthResult(
    val session: SupabaseSession?,
    val email: String = session?.email.orEmpty(),
    val requiresEmailConfirmation: Boolean = false,
    val message: String? = null,
)

data class SupabaseProfileRow(
    val id: String,
    val handle: String,
    val displayName: String,
    val bio: String,
    val avatarUrl: String?,
    val isVerified: Boolean,
    val isPrivate: Boolean,
    val isSuspended: Boolean,
    val role: String,
    val lastSeenAtIso: String = "",
)

data class SupabasePostRow(
    val id: String,
    val authorId: String,
    val caption: String,
    val tags: List<String>,
    val mediaUrl: String?,
    val isVideo: Boolean,
    val durationSec: Int,
    val musicTrackId: String,
    val musicTitle: String,
    val templateName: String?,
    val filterStyle: String,
    val status: String,
    val sharesCount: Int,
    val createdAtIso: String,
    val viewsCount: Int = 0,
)

data class SupabaseCommentRow(
    val id: String,
    val postId: String,
    val userId: String,
    val body: String,
    val createdAtIso: String,
    val parentCommentId: String? = null,
)

data class SupabaseStoryRow(
    val id: String,
    val userId: String,
    val mediaUrl: String?,
    val isVideo: Boolean,
    val caption: String,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
)

data class SupabaseStoryViewRow(
    val storyId: String,
    val viewerId: String,
    val viewedAtIso: String,
)

data class SupabaseStoryReactionRow(
    val id: String,
    val storyId: String,
    val userId: String,
    val emoji: String,
    val createdAtIso: String,
)

data class SupabaseMessageRow(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val body: String,
    val isVoice: Boolean,
    val voiceDurationSec: Int,
    val mediaUrl: String? = null,
    val mediaType: String = "text",
    val createdAtIso: String,
    val storagePath: String? = null,
)

data class SupabaseParticipantRow(
    val conversationId: String,
    val userId: String,
    val lastReadAtIso: String,
)

data class SupabaseConversationBundle(
    val id: String,
    val title: String,
    val isGroup: Boolean,
    val participantIds: List<String>,
    val participantLastReadAtIso: Map<String, String> = emptyMap(),
    val unreadCount: Int = 0,
    val messages: List<SupabaseMessageRow>,
)

data class SupabaseCallSessionRow(
    val id: String,
    val callerId: String,
    val calleeId: String,
    val isVideo: Boolean,
    val status: String,
    val offerSdp: String?,
    val answerSdp: String?,
    val durationSec: Int,
    val createdAtIso: String,
    val endedAtIso: String?,
)

data class SupabaseCallSignalRow(
    val id: String,
    val callId: String,
    val senderId: String,
    val recipientId: String,
    val signalType: String,
    val payload: JSONObject,
    val createdAtIso: String,
)

data class SupabaseMusicTrackRow(
    val id: String,
    val uploaderId: String,
    val title: String,
    val artistName: String,
    val albumName: String,
    val category: String,
    val description: String,
    val bpm: Int,
    val durationSec: Int,
    val audioUrl: String,
    val artworkUrl: String?,
    val audioStoragePath: String?,
    val artworkStoragePath: String?,
    val licenseType: String,
    val isRightsConfirmed: Boolean,
    val playsCount: Int,
    val releaseYear: Int,
    val createdAtIso: String,
    val lyrics: String = "",
)

data class SupabaseMusicPlaylistRow(
    val id: String,
    val ownerId: String,
    val title: String,
    val description: String,
    val artworkUrl: String?,
    val isPublic: Boolean,
    val createdAtIso: String,
    val trackIds: List<String> = emptyList(),
)

data class SupabaseUserSettingsRow(
    val userId: String,
    val darkTheme: Boolean,
    val defaultPlaybackSpeed: Float,
    val autoplayNext: Boolean,
    val highQualityAudio: Boolean,
    val saveListeningHistory: Boolean,
    val showOnlineStatus: Boolean,
    val notifyLikesComments: Boolean,
    val notifyFollowers: Boolean,
    val notifyMessagesCalls: Boolean,
    val updatedAtIso: String = "",
)

object SupabaseParsers {
    fun parseProfile(obj: JSONObject): SupabaseProfileRow = SupabaseProfileRow(
        id = obj.optString("id"),
        handle = obj.optString("handle", "@creator"),
        displayName = obj.optString("display_name", "Studio Creator"),
        bio = obj.optString("bio", ""),
        avatarUrl = obj.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
        isVerified = obj.optBoolean("is_verified", false),
        isPrivate = obj.optBoolean("is_private", false),
        isSuspended = obj.optBoolean("is_suspended", false),
        role = obj.optString("role", "CREATOR"),
        lastSeenAtIso = obj.optString("last_seen_at", ""),
    )

    fun parsePost(obj: JSONObject): SupabasePostRow {
        val tagsArr: JSONArray? = obj.optJSONArray("tags")
        val tags = buildList {
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val t = tagsArr.optString(i).trim()
                    if (t.isNotEmpty()) add(t)
                }
            }
        }
        return SupabasePostRow(
            id = obj.optString("id"),
            authorId = obj.optString("author_id"),
            caption = obj.optString("caption", ""),
            tags = tags,
            mediaUrl = obj.optString("media_url").takeIf { it.isNotBlank() && it != "null" },
            isVideo = obj.optBoolean("is_video", true),
            durationSec = obj.optInt("duration_sec", 15),
            musicTrackId = obj.optString("music_track_id", "trk_1"),
            musicTitle = obj.optString("music_title", "Midnight Asphalt (35mm Mix) • Elena Vance"),
            templateName = obj.optString("template_name").takeIf { it.isNotBlank() && it != "null" },
            filterStyle = obj.optString("filter_style", "35mm Noir"),
            status = obj.optString("status", "PUBLISHED"),
            sharesCount = obj.optInt("shares_count", 0),
            createdAtIso = obj.optString("created_at", ""),
            viewsCount = obj.optInt("views_count", 0),
        )
    }

    fun parseComment(obj: JSONObject): SupabaseCommentRow = SupabaseCommentRow(
        id = obj.optString("id"),
        postId = obj.optString("post_id"),
        userId = obj.optString("user_id"),
        body = obj.optString("body", ""),
        createdAtIso = obj.optString("created_at", ""),
        parentCommentId = obj.optString("parent_comment_id").takeIf { it.isNotBlank() && it != "null" },
    )

    fun parseStory(obj: JSONObject): SupabaseStoryRow {
        val now = System.currentTimeMillis()
        val created = parseIsoMillis(obj.optString("created_at")) ?: now
        val expires = parseIsoMillis(obj.optString("expires_at")) ?: (created + 24L * 3600L * 1000L)
        return SupabaseStoryRow(
            id = obj.optString("id"),
            userId = obj.optString("user_id"),
            mediaUrl = obj.optString("media_url").takeIf { it.isNotBlank() && it != "null" },
            isVideo = obj.optBoolean("is_video", false),
            caption = obj.optString("caption", ""),
            createdAtMillis = created,
            expiresAtMillis = expires,
        )
    }

    fun parseStoryView(obj: JSONObject): SupabaseStoryViewRow = SupabaseStoryViewRow(
        storyId = obj.optString("story_id"),
        viewerId = obj.optString("viewer_id"),
        viewedAtIso = obj.optString("viewed_at", ""),
    )

    fun parseStoryReaction(obj: JSONObject): SupabaseStoryReactionRow = SupabaseStoryReactionRow(
        id = obj.optString("id"),
        storyId = obj.optString("story_id"),
        userId = obj.optString("user_id"),
        emoji = obj.optString("emoji", "🔥"),
        createdAtIso = obj.optString("created_at", ""),
    )

    fun parseMessage(obj: JSONObject): SupabaseMessageRow {
        val isVoice = obj.optBoolean("is_voice", false)
        val rawMediaType = obj.optString("media_type").takeIf { it.isNotBlank() && it != "null" }
        val mediaType = rawMediaType ?: if (isVoice) "voice" else "text"
        return SupabaseMessageRow(
            id = obj.optString("id"),
            conversationId = obj.optString("conversation_id"),
            senderId = obj.optString("sender_id"),
            body = obj.optString("body", ""),
            isVoice = isVoice || mediaType == "voice",
            voiceDurationSec = obj.optInt("voice_duration_sec", 0),
            mediaUrl = obj.optString("media_url").takeIf { it.isNotBlank() && it != "null" },
            mediaType = mediaType,
            createdAtIso = obj.optString("created_at", ""),
        )
    }

    fun parseCallSession(obj: JSONObject): SupabaseCallSessionRow = SupabaseCallSessionRow(
        id = obj.optString("id"),
        callerId = obj.optString("caller_id"),
        calleeId = obj.optString("callee_id"),
        isVideo = obj.optBoolean("is_video", false),
        status = obj.optString("status", "RINGING"),
        offerSdp = obj.optString("offer_sdp").takeIf { it.isNotBlank() && it != "null" },
        answerSdp = obj.optString("answer_sdp").takeIf { it.isNotBlank() && it != "null" },
        durationSec = obj.optInt("duration_sec", 0),
        createdAtIso = obj.optString("created_at", ""),
        endedAtIso = obj.optString("ended_at").takeIf { it.isNotBlank() && it != "null" },
    )

    fun parseCallSignal(obj: JSONObject): SupabaseCallSignalRow {
        val payloadObj = obj.optJSONObject("payload")
            ?: runCatching { JSONObject(obj.optString("payload", "{}")) }.getOrDefault(JSONObject())
        return SupabaseCallSignalRow(
            id = obj.optString("id"),
            callId = obj.optString("call_id"),
            senderId = obj.optString("sender_id"),
            recipientId = obj.optString("recipient_id"),
            signalType = obj.optString("signal_type", "ICE_CANDIDATE"),
            payload = payloadObj,
            createdAtIso = obj.optString("created_at", ""),
        )
    }

    fun parseMusicTrack(obj: JSONObject): SupabaseMusicTrackRow = SupabaseMusicTrackRow(
        id = obj.optString("id"),
        uploaderId = obj.optString("uploader_id"),
        title = obj.optString("title", "Untitled Track"),
        artistName = obj.optString("artist_name", "AM Creator"),
        albumName = obj.optString("album_name", "Singles"),
        category = obj.optString("category", "Electronic"),
        description = obj.optString("description", ""),
        bpm = obj.optInt("bpm", 110).coerceIn(40, 240),
        durationSec = obj.optInt("duration_sec", 30).coerceAtLeast(1),
        audioUrl = obj.optString("audio_url", ""),
        artworkUrl = obj.optString("artwork_url").takeIf { it.isNotBlank() && it != "null" },
        audioStoragePath = obj.optString("audio_storage_path").takeIf { it.isNotBlank() && it != "null" },
        artworkStoragePath = obj.optString("artwork_storage_path").takeIf { it.isNotBlank() && it != "null" },
        licenseType = obj.optString("license_type", "ORIGINAL"),
        isRightsConfirmed = obj.optBoolean("is_rights_confirmed", false),
        playsCount = obj.optInt("plays_count", 0).coerceAtLeast(0),
        releaseYear = obj.optInt("release_year", 2026),
        createdAtIso = obj.optString("created_at", ""),
        lyrics = obj.optString("lyrics", "").takeIf { it != "null" }.orEmpty(),
    )

    fun parseMusicPlaylist(obj: JSONObject): SupabaseMusicPlaylistRow = SupabaseMusicPlaylistRow(
        id = obj.optString("id"),
        ownerId = obj.optString("owner_id"),
        title = obj.optString("title", "Playlist"),
        description = obj.optString("description", ""),
        artworkUrl = obj.optString("artwork_url").takeIf { it.isNotBlank() && it != "null" },
        isPublic = obj.optBoolean("is_public", false),
        createdAtIso = obj.optString("created_at", ""),
    )

    fun parseUserSettings(obj: JSONObject): SupabaseUserSettingsRow = SupabaseUserSettingsRow(
        userId = obj.optString("user_id"),
        darkTheme = obj.optBoolean("dark_theme", true),
        defaultPlaybackSpeed = obj.optDouble("default_playback_speed", 1.0).toFloat().coerceIn(0.75f, 1.5f),
        autoplayNext = obj.optBoolean("autoplay_next", true),
        highQualityAudio = obj.optBoolean("high_quality_audio", true),
        saveListeningHistory = obj.optBoolean("save_listening_history", true),
        showOnlineStatus = obj.optBoolean("show_online_status", true),
        notifyLikesComments = obj.optBoolean("notify_likes_comments", true),
        notifyFollowers = obj.optBoolean("notify_followers", true),
        notifyMessagesCalls = obj.optBoolean("notify_messages_calls", true),
        updatedAtIso = obj.optString("updated_at", ""),
    )

    fun computeUnreadCount(
        messages: List<SupabaseMessageRow>,
        myUserId: String,
        myLastReadAtIso: String?,
    ): Int {
        if (myUserId.isBlank()) return 0
        val lastReadMs = parseIsoMillis(myLastReadAtIso) ?: 0L
        return messages.count { msg ->
            msg.senderId != myUserId && (parseIsoMillis(msg.createdAtIso) ?: Long.MAX_VALUE) > lastReadMs
        }
    }

    fun computePeerLastReadAtMillis(
        participantLastReadAtIso: Map<String, String>,
        myUserId: String,
    ): Long {
        if (participantLastReadAtIso.isEmpty()) return 0L
        return participantLastReadAtIso.entries
            .filter { (uid, _) -> uid != myUserId }
            .mapNotNull { (_, iso) -> parseIsoMillis(iso) }
            .maxOrNull() ?: 0L
    }

    fun isoNowUtc(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(java.util.Date(nowMillis))
    }

    fun isRecentlyActive(iso: String?, nowMillis: Long = System.currentTimeMillis(), windowMs: Long = 120_000L): Boolean {
        val millis = parseIsoMillis(iso) ?: return false
        return (nowMillis - millis) in 0L..windowMs
    }

    fun formatLastSeenLabel(iso: String?, isPresenceOnline: Boolean, nowMillis: Long = System.currentTimeMillis()): String {
        if (isPresenceOnline || isRecentlyActive(iso, nowMillis)) return "Online"
        val millis = parseIsoMillis(iso) ?: return "Offline"
        val diffSec = ((nowMillis - millis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 3600L -> "Active ${(diffSec / 60L).coerceAtLeast(1L)}m ago"
            diffSec < 86400L -> "Active ${diffSec / 3600L}h ago"
            else -> "Active ${diffSec / 86400L}d ago"
        }
    }

    fun parseIsoMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val normalized = iso.trim()
            .replace("Z", "+0000")
            .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
            .replace(Regex("\\.\\d+(?=[+-])"), "")
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            sdf.parse(normalized)?.time
        }.getOrNull()
    }

    fun formatRelativeTime(iso: String?): String {
        val millis = parseIsoMillis(iso) ?: return "Just now"
        val diffSec = ((System.currentTimeMillis() - millis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "Just now"
            diffSec < 3600L -> "${diffSec / 60L}m ago"
            diffSec < 86400L -> "${diffSec / 3600L}h ago"
            else -> "${diffSec / 86400L}d ago"
        }
    }

    fun formatClockTime(iso: String?): String {
        val millis = parseIsoMillis(iso) ?: return "Now"
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(java.util.Date(millis))
    }

    fun formatDateDivider(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (millis <= 0L) return "Today"
        val calNow = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val calMsg = java.util.Calendar.getInstance().apply { timeInMillis = millis }
        val sameYear = calNow.get(java.util.Calendar.YEAR) == calMsg.get(java.util.Calendar.YEAR)
        val dayNow = calNow.get(java.util.Calendar.DAY_OF_YEAR)
        val dayMsg = calMsg.get(java.util.Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayNow == dayMsg -> "Today"
            sameYear && dayNow - dayMsg == 1 -> "Yesterday"
            sameYear -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(java.util.Date(millis))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(java.util.Date(millis))
        }
    }
}

