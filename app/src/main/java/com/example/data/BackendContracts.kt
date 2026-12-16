package com.example.data

import com.example.model.ArchitectureLayerSpec
import com.example.model.CallRecord
import com.example.model.ChatConversation
import com.example.model.CreatorUser
import com.example.model.EditingTemplate
import com.example.model.ModerationReport
import com.example.model.MusicPlaylist
import com.example.model.MusicTrack
import com.example.model.NotificationItem
import com.example.model.ReportTargetType
import com.example.model.StoryItem
import com.example.model.VideoPost
import com.example.model.WalletSummary
import kotlinx.coroutines.flow.StateFlow

/**
 * Supabase & Secure Backend Architecture Contracts.
 *
 * Production integration mapping:
 * - AuthBackendContract -> Supabase Auth (GoTrue Email/Password + DataStore session persistence)
 * - FeedAndStoryContract -> Supabase PostgREST (/posts, /stories, /post_likes, /post_comments, /follows) with RLS
 * - MediaStorageContract -> Supabase Storage buckets (am-media, am-stories, am-avatars) with owner-folder RLS
 * - MessagingAndCallsContract -> Supabase Realtime WebSocket channels on public.messages + E2EE call signaling
 */
interface AuthBackendContract {
    val currentUser: StateFlow<CreatorUser>
    val isSupabaseConnected: Boolean
    fun updateProfile(
        displayName: String,
        bio: String,
        isPrivate: Boolean,
        avatarUri: String?,
        handle: String? = null,
    )
}

interface FeedAndStoryContract {
    val posts: StateFlow<List<VideoPost>>
    val stories: StateFlow<List<StoryItem>>
    fun toggleLike(postId: String)
    fun toggleSave(postId: String)
    fun addComment(postId: String, text: String)
    fun incrementShare(postId: String)
    fun toggleFollow(userId: String)
    fun publishPost(
        caption: String,
        tags: List<String>,
        mediaUri: String?,
        isVideo: Boolean,
        musicTrackId: String,
        templateName: String?,
        filterStyle: String,
    )
    fun addStory(caption: String, mediaUri: String?, isVideo: Boolean)
    fun markStoryViewed(storyId: String)
    fun reactToStory(storyId: String, emoji: String)
}

interface MessagingAndCallsContract {
    val conversations: StateFlow<List<ChatConversation>>
    val callHistory: StateFlow<List<CallRecord>>
    fun sendMessage(
        conversationId: String,
        text: String,
        isVoice: Boolean,
        voiceDurationSec: Int = 0,
        mediaUri: String? = null,
        isVideo: Boolean = false,
    )
    fun deleteMessage(conversationId: String, messageId: String): com.example.model.ChatMessage?
    fun createConversation(
        title: String,
        peerUserId: String?,
        isGroup: Boolean,
        memberIds: List<String> = emptyList(),
    ): String
    fun toggleMuteConversation(conversationId: String)
    fun markConversationRead(conversationId: String)
    fun logCallRecord(record: CallRecord)
}

interface StudioLibraryContract {
    val musicTracks: StateFlow<List<MusicTrack>>
    val musicPlaylists: StateFlow<List<MusicPlaylist>>
    val favoriteTrackIds: StateFlow<Set<String>>
    val recentlyPlayedTrackIds: StateFlow<List<String>>
    val templates: StateFlow<List<EditingTemplate>>
    val notifications: StateFlow<List<NotificationItem>>
    val walletSummary: StateFlow<WalletSummary>
    fun toggleSaveTrack(trackId: String)
    fun toggleFavoriteTrack(trackId: String)
    fun recordRecentlyPlayed(trackId: String)
    fun clearRecentlyPlayed()
    fun createMusicPlaylist(title: String, description: String): String
    fun deleteMusicPlaylist(playlistId: String)
    fun addTrackToPlaylist(playlistId: String, trackId: String)
    fun removeTrackFromPlaylist(playlistId: String, trackId: String)
    fun addUploadedMusicTrack(track: MusicTrack)
    fun updateMusicTrackMetadata(
        trackId: String,
        title: String,
        artist: String,
        albumName: String,
        genre: String,
        description: String,
        bpm: Int,
        lyrics: String = "",
    )
    fun removeUploadedMusicTrack(trackId: String)
    fun markAllNotificationsRead()
    fun simulateDemoCreatorMilestone(title: String, demoUsd: Double, viewsAdded: Int)
}

interface SafetyAndAdminContract {
    val users: StateFlow<List<CreatorUser>>
    val reports: StateFlow<List<ModerationReport>>
    fun blockUser(userId: String)
    fun unblockUser(userId: String)
    fun submitReport(targetType: ReportTargetType, targetId: String, targetLabel: String, reason: String)
    fun resolveReport(reportId: String, removeTargetContent: Boolean)
    fun dismissReport(reportId: String)
    fun toggleUserSuspension(userId: String)
    fun toggleUserVerified(userId: String)
}

object BackendArchitectureBlueprint {
    fun buildLayers(isSupabaseConfigured: Boolean, isLiveSession: Boolean): List<ArchitectureLayerSpec> = listOf(
        ArchitectureLayerSpec(
            title = "Authentication & Identity",
            technology = "Supabase Auth (GoTrue) + DataStore Session Store",
            securityModel = "JWT bearer sessions, auth.uid()-scoped writes, zero service-role key on client",
            statusLabel = when {
                isLiveSession -> "Live (Supabase Session)"
                isSupabaseConfigured -> "Configured (Ready to Sign In)"
                else -> "Demo Mode (Add Secrets)"
            },
        ),
        ArchitectureLayerSpec(
            title = "Cloud Database & Row Level Security",
            technology = "Supabase PostgreSQL (/profiles, /posts, /stories, /follows, /reports)",
            securityModel = "Strict RLS enforcing auth.uid() ownership, private-account checks & blocklists",
            statusLabel = if (isLiveSession) "Live (RLS Enforced)" else "Local Store Active",
        ),
        ArchitectureLayerSpec(
            title = "Media & 24h Story Storage",
            technology = "Supabase Storage (am-media, am-stories, am-avatars) + 24h TTL",
            securityModel = "Owner-folder storage RLS (auth.uid()/*), Photo Picker URI byte upload",
            statusLabel = if (isLiveSession) "Live (Storage Wired)" else "Photo Picker Local",
        ),
        ArchitectureLayerSpec(
            title = "Realtime Messaging & Calls",
            technology = "Supabase Realtime WebSocket (Phoenix Channels) + E2EE Call Overlay",
            securityModel = "Participant-only RLS on public.messages & conversations",
            statusLabel = if (isLiveSession) "Live (Realtime WS)" else "Prepared (Sim Mode)",
        ),
    )
}
