package com.example

import com.example.data.DemoStudioRepository
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseParsers
import com.example.data.supabase.SupabasePresenceTracker
import com.example.data.supabase.SupabaseRealtimeEvent
import com.example.data.supabase.SupabaseRealtimeParser
import com.example.model.ChatMessage
import com.example.model.MessageMediaType
import com.example.model.NotificationType
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress

class SupabaseMessagingTest {

    private lateinit var server: HttpServer
    private lateinit var client: SupabaseClient
    private val testKey = "sb_publishable_amstudio_messaging_test"
    private val testToken = "jwt_user_token_abc"

    private var lastDirectRpcBody: String? = null
    private var lastGroupConvBody: String? = null
    private var lastParticipantsBody: String? = null
    private var lastMessageInsertBody: String? = null
    private var lastParticipantPatchQuery: String? = null
    private var lastParticipantPatchBody: String? = null
    private var lastProfilePatchQuery: String? = null
    private var lastProfilePatchBody: String? = null
    private var lastDeletedMessageQuery: String? = null
    private var lastDeletedMediaPath: String? = null
    private var mockIncludeVideoMessage: Boolean = false
    private var signedUrlRequests = 0

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

        server.createContext("/rest/v1/rpc/create_direct_conversation") { exchange ->
            lastDirectRpcBody = exchange.requestBody.bufferedReader().readText()
            val body = "\"11111111-1111-1111-1111-111111111111\"".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }

        server.createContext("/rest/v1/conversations") { exchange ->
            if (exchange.requestMethod == "POST") {
                lastGroupConvBody = exchange.requestBody.bufferedReader().readText()
                val body = """[{"id":"22222222-2222-2222-2222-222222222222","title":"Night Shoot Crew","is_group":true}]""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(201, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            } else {
                val body = """
                    [
                      {"id":"conv-direct-1","title":"Sora Takahashi","is_group":false,"created_at":"2026-12-06T10:00:00Z"}
                    ]
                """.trimIndent().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }

        server.createContext("/rest/v1/conversation_participants") { exchange ->
            when (exchange.requestMethod) {
                "POST" -> {
                    lastParticipantsBody = exchange.requestBody.bufferedReader().readText()
                    exchange.sendResponseHeaders(201, -1)
                }
                "PATCH" -> {
                    lastParticipantPatchQuery = exchange.requestURI.query
                    lastParticipantPatchBody = exchange.requestBody.bufferedReader().readText()
                    exchange.sendResponseHeaders(204, -1)
                }
                else -> {
                    val body = """
                        [
                          {"conversation_id":"conv-direct-1","user_id":"user-me","last_read_at":"2026-12-06T10:05:00Z"},
                          {"conversation_id":"conv-direct-1","user_id":"user-peer","last_read_at":"2026-12-06T10:00:00Z"}
                        ]
                    """.trimIndent().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }

        server.createContext("/rest/v1/messages") { exchange ->
            when (exchange.requestMethod) {
                "POST" -> {
                    val raw = exchange.requestBody.bufferedReader().readText()
                    lastMessageInsertBody = raw
                    val reqObj = JSONObject(raw)
                    val respObj = JSONObject()
                        .put("id", "msg-server-99")
                        .put("conversation_id", reqObj.optString("conversation_id"))
                        .put("sender_id", reqObj.optString("sender_id"))
                        .put("body", reqObj.optString("body"))
                        .put("is_voice", reqObj.optBoolean("is_voice", false))
                        .put("voice_duration_sec", reqObj.optInt("voice_duration_sec", 0))
                        .put("media_url", reqObj.opt("media_url"))
                        .put("media_type", reqObj.optString("media_type", "text"))
                        .put("created_at", "2026-12-06T10:15:00Z")
                    val body = JSONArray().put(respObj).toString().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(201, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
                "DELETE" -> {
                    lastDeletedMessageQuery = exchange.requestURI.query
                    exchange.sendResponseHeaders(204, -1)
                }
                else -> {
                    val rows = JSONArray(
                        """
                        [
                          {
                            "id":"msg-1",
                            "conversation_id":"conv-direct-1",
                            "sender_id":"user-peer",
                            "body":"Already read earlier",
                            "is_voice":false,
                            "voice_duration_sec":0,
                            "media_url":null,
                            "media_type":"text",
                            "created_at":"2026-12-06T10:02:00Z"
                          },
                          {
                            "id":"msg-2",
                            "conversation_id":"conv-direct-1",
                            "sender_id":"user-me",
                            "body":"My own reply",
                            "is_voice":false,
                            "voice_duration_sec":0,
                            "media_url":null,
                            "media_type":"text",
                            "created_at":"2026-12-06T10:06:00Z"
                          },
                          {
                            "id":"msg-3",
                            "conversation_id":"conv-direct-1",
                            "sender_id":"user-peer",
                            "body":"Shared an image",
                            "is_voice":false,
                            "voice_duration_sec":0,
                            "media_url":"am-chat-media/conv-direct-1/user-peer/frame.jpg",
                            "media_type":"image",
                            "created_at":"2026-12-06T10:09:00Z"
                          },
                          {
                            "id":"msg-4",
                            "conversation_id":"conv-direct-1",
                            "sender_id":"user-peer",
                            "body":"Voice note (8s)",
                            "is_voice":true,
                            "voice_duration_sec":8,
                            "media_url":"am-chat-media/conv-direct-1/user-peer/clip.m4a",
                            "media_type":"voice",
                            "created_at":"2026-12-06T10:11:00Z"
                          }
                        ]
                        """.trimIndent()
                    )
                    if (mockIncludeVideoMessage) {
                        rows.put(
                            JSONObject()
                                .put("id", "msg-5")
                                .put("conversation_id", "conv-direct-1")
                                .put("sender_id", "user-peer")
                                .put("body", "Shared a video clip")
                                .put("is_voice", false)
                                .put("voice_duration_sec", 0)
                                .put("media_url", "am-chat-media/conv-direct-1/user-peer/cut.mp4")
                                .put("media_type", "video")
                                .put("created_at", "2026-12-06T10:12:00Z")
                        )
                    }
                    val body = rows.toString().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }

        server.createContext("/rest/v1/profiles") { exchange ->
            if (exchange.requestMethod == "PATCH") {
                lastProfilePatchQuery = exchange.requestURI.query
                lastProfilePatchBody = exchange.requestBody.bufferedReader().readText()
                exchange.sendResponseHeaders(204, -1)
            } else {
                exchange.sendResponseHeaders(200, 2)
                exchange.responseBody.use { it.write("[]".toByteArray()) }
            }
        }

        server.createContext("/storage/v1/object/sign/") { exchange ->
            signedUrlRequests++
            val path = exchange.requestURI.path.removePrefix("/storage/v1/object/sign/")
            val body = """{"signedURL":"/object/sign/$path?token=signed_secret_token"}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }

        server.createContext("/storage/v1/object/am-chat-media/") { exchange ->
            if (exchange.requestMethod == "DELETE") {
                lastDeletedMediaPath = exchange.requestURI.path.removePrefix("/storage/v1/object/am-chat-media/")
                exchange.sendResponseHeaders(200, 2)
                exchange.responseBody.use { it.write("{}".toByteArray()) }
            } else {
                exchange.sendResponseHeaders(405, -1)
            }
        }

        server.start()
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        client = SupabaseClient(
            baseUrlProvider = { baseUrl },
            apiKeyProvider = { testKey },
            keyKindProvider = { "Publishable Key" },
        )
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `1_direct_chat_creation_calls_rls_rpc_and_group_chat_inserts_members`() = runBlocking {
        val directId = client.createDirectConversation(testToken, "user-peer", "Sora Takahashi").getOrThrow()
        assertEquals("11111111-1111-1111-1111-111111111111", directId)
        val rpcJson = JSONObject(lastDirectRpcBody!!)
        assertEquals("user-peer", rpcJson.getString("peer_id"))
        assertEquals("Sora Takahashi", rpcJson.getString("conv_title"))

        val groupId = client.createGroupConversation(
            accessToken = testToken,
            myId = "user-me",
            title = "Night Shoot Crew",
            memberIds = listOf("user-peer", "user-kuro", "user-me"),
        ).getOrThrow()
        assertEquals("22222222-2222-2222-2222-222222222222", groupId)

        val groupJson = JSONObject(lastGroupConvBody!!)
        assertTrue(groupJson.getBoolean("is_group"))
        assertEquals("user-me", groupJson.getString("created_by"))

        val partArr = JSONArray(lastParticipantsBody!!)
        assertEquals(3, partArr.length())
    }

    @Test
    fun `2_text_voice_and_image_messages_persist_media_type_and_signed_urls`() = runBlocking {
        val textMsg = client.sendMessage(
            accessToken = testToken,
            conversationId = "conv-direct-1",
            senderId = "user-me",
            body = "Ready for tonight's monochrome edit?",
            isVoice = false,
            voiceDurationSec = 0,
            mediaType = "text",
        ).getOrThrow()
        assertEquals("text", textMsg.mediaType)
        assertFalse(textMsg.isVoice)
        assertNotNull(SupabaseParsers.parseIsoMillis(textMsg.createdAtIso))

        val voiceMsg = client.sendMessage(
            accessToken = testToken,
            conversationId = "conv-direct-1",
            senderId = "user-me",
            body = "Voice note (14s)",
            isVoice = true,
            voiceDurationSec = 14,
            mediaUrl = "am-chat-media/conv-direct-1/user-me/note.m4a",
            mediaType = "voice",
        ).getOrThrow()
        assertEquals("voice", voiceMsg.mediaType)
        assertTrue(voiceMsg.isVoice)
        assertEquals(14, voiceMsg.voiceDurationSec)
        assertEquals("am-chat-media/conv-direct-1/user-me/note.m4a", voiceMsg.mediaUrl)

        val imageMsg = client.sendMessage(
            accessToken = testToken,
            conversationId = "conv-direct-1",
            senderId = "user-me",
            body = "Lighting test still",
            isVoice = false,
            voiceDurationSec = 0,
            mediaUrl = "am-chat-media/conv-direct-1/user-me/still.jpg",
            mediaType = "image",
        ).getOrThrow()
        assertEquals("image", imageMsg.mediaType)
        assertEquals("am-chat-media/conv-direct-1/user-me/still.jpg", imageMsg.mediaUrl)
        val payload = JSONObject(lastMessageInsertBody!!)
        assertEquals("image", payload.getString("media_type"))
    }

    @Test
    fun `3_fetch_conversations_computes_unread_counts_and_signs_private_chat_media`() = runBlocking {
        val bundles = client.fetchConversationsAndMessages(testToken, myUserId = "user-me").getOrThrow()
        assertEquals(1, bundles.size)
        val convo = bundles.first()

        // Messages after user-me last_read_at (10:05:00Z): msg-2 is from user-me (ignored), msg-3 & msg-4 are from user-peer -> unread = 2
        assertEquals(2, convo.unreadCount)
        assertEquals(4, convo.messages.size)
        assertEquals(2, signedUrlRequests)

        val imgMsg = convo.messages[2]
        assertEquals("image", imgMsg.mediaType)
        assertTrue(imgMsg.mediaUrl!!.startsWith("http://127.0.0.1:${server.address.port}/storage/v1/object/sign/am-chat-media/"))
        assertTrue(imgMsg.mediaUrl.contains("token=signed_secret_token"))

        val voiceMsg = convo.messages[3]
        assertEquals("voice", voiceMsg.mediaType)
        assertTrue(voiceMsg.isVoice)
        assertTrue(voiceMsg.mediaUrl!!.contains("clip.m4a?token=signed_secret_token"))

        client.markConversationRead(testToken, "conv-direct-1", "user-me").getOrThrow()
        assertTrue(lastParticipantPatchQuery!!.contains("conversation_id=eq.conv-direct-1"))
        assertTrue(lastParticipantPatchQuery!!.contains("user_id=eq.user-me"))
        assertTrue(JSONObject(lastParticipantPatchBody!!).has("last_read_at"))
    }

    @Test
    fun `4_presence_tracker_and_last_seen_track_online_users`() = runBlocking {
        val initialState = JSONObject(
            """
            {
              "user-peer": { "metas": [{"phx_ref": "1"}] },
              "user-kuro": { "metas": [{"phx_ref": "2"}] }
            }
            """.trimIndent()
        )
        val online = SupabasePresenceTracker.parsePresenceState(initialState)
        assertEquals(setOf("user-peer", "user-kuro"), online)

        val diff = JSONObject(
            """
            {
              "joins": { "user-elena": { "metas": [{"phx_ref": "3"}] } },
              "leaves": { "user-kuro": { "metas": [{"phx_ref": "2"}] } }
            }
            """.trimIndent()
        )
        val updated = SupabasePresenceTracker.applyPresenceDiff(online, diff)
        assertEquals(setOf("user-peer", "user-elena"), updated)

        client.touchLastSeen(testToken, "user-me").getOrThrow()
        assertTrue(lastProfilePatchQuery!!.contains("id=eq.user-me"))
        assertTrue(JSONObject(lastProfilePatchBody!!).has("last_seen_at"))

        val now = 1_765_000_000_000L
        assertEquals("Online", SupabaseParsers.formatLastSeenLabel(SupabaseParsers.isoNowUtc(now - 30_000L), false, now))
        assertEquals("Active 10m ago", SupabaseParsers.formatLastSeenLabel(SupabaseParsers.isoNowUtc(now - 600_000L), false, now))
    }

    @Test
    fun `5_repository_handles_image_voice_unread_increments_and_online_presence`() {
        val repo = DemoStudioRepository()
        val initialUnread = repo.conversations.value.first { it.id == "chat_1" }.unreadCount

        repo.appendIncomingMessage(
            conversationId = "chat_1",
            message = ChatMessage(
                id = "incoming_img",
                senderId = "user_sora",
                senderName = "Sora",
                text = "Frame check",
                mediaUri = "https://example.com/frame.jpg",
                mediaType = MessageMediaType.IMAGE,
                isFromMe = false,
                timestamp = "10:20",
            ),
            markAsUnread = true,
        )
        val afterIncoming = repo.conversations.value.first { it.id == "chat_1" }
        assertEquals(initialUnread + 1, afterIncoming.unreadCount)
        assertEquals("Photo: Frame check", afterIncoming.lastMessage)

        repo.markConversationRead("chat_1")
        assertEquals(0, repo.conversations.value.first { it.id == "chat_1" }.unreadCount)

        repo.updateOnlinePresence(setOf("user_kuro"))
        val kuro = repo.users.value.first { it.id == "user_kuro" }
        val sora = repo.users.value.first { it.id == "user_sora" }
        assertTrue(kuro.isOnline)
        assertFalse(sora.isOnline)
    }

    @Test
    fun `6_supabase_schema_enforces_rls_and_private_chat_media_bucket`() {
        val candidates = listOf(
            File("supabase/schema.sql"),
            File("../supabase/schema.sql"),
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
        assertNotNull("Expected supabase/schema.sql to exist", schemaFile)
        val sql = schemaFile!!.readText()

        assertTrue(sql.contains("alter table public.conversations enable row level security"))
        assertTrue(sql.contains("alter table public.conversation_participants enable row level security"))
        assertTrue(sql.contains("alter table public.messages enable row level security"))
        assertTrue(sql.contains("public.is_conversation_member"))
        assertTrue(sql.contains("participants_update_own_read"))
        assertTrue(sql.contains("('am-chat-media', 'am-chat-media', false)"))
        assertTrue(sql.contains("am_chat_media_member_read"))
        assertTrue(sql.contains("am_chat_media_member_insert"))
        assertTrue(sql.contains("('text', 'voice', 'image', 'video')"))
        assertTrue(sql.contains("messages_delete_own"))
        assertTrue(sql.contains("alter table public.messages replica identity full"))
        assertTrue(sql.contains("public.conversation_participants"))
    }

    @Test
    fun `7_video_messages_persist_storage_path_and_delete_message_cleans_db_and_storage`() = runBlocking {
        val videoMsg = client.sendMessage(
            accessToken = testToken,
            conversationId = "conv-direct-1",
            senderId = "user-me",
            body = "Behind the scenes reel",
            isVoice = false,
            voiceDurationSec = 0,
            mediaUrl = "am-chat-media/conv-direct-1/user-me/cut.mp4",
            mediaType = "video",
        ).getOrThrow()
        assertEquals("video", videoMsg.mediaType)
        assertFalse(videoMsg.isVoice)
        assertEquals("video", JSONObject(lastMessageInsertBody!!).getString("media_type"))

        mockIncludeVideoMessage = true
        val bundles = client.fetchConversationsAndMessages(testToken, myUserId = "user-me").getOrThrow()
        val fetchedVideo = bundles.first().messages.last()
        assertEquals("video", fetchedVideo.mediaType)
        assertEquals("am-chat-media/conv-direct-1/user-peer/cut.mp4", fetchedVideo.storagePath)
        assertTrue(fetchedVideo.mediaUrl!!.contains("cut.mp4?token=signed_secret_token"))

        client.deleteMessage(testToken, "msg-server-99").getOrThrow()
        assertTrue(lastDeletedMessageQuery!!.contains("id=eq.msg-server-99"))

        client.deleteChatMediaObject(testToken, "am-chat-media/conv-direct-1/user-me/cut.mp4").getOrThrow()
        assertEquals("conv-direct-1/user-me/cut.mp4", lastDeletedMediaPath)
    }

    @Test
    fun `8_realtime_parser_handles_message_delete_read_receipts_and_typing_broadcasts`() {
        val typingFrame = SupabaseRealtimeParser.buildTypingBroadcastFrame(
            conversationId = "conv-1",
            userId = "user-me",
            isTyping = true,
            ref = "42",
        )
        assertEquals("broadcast", typingFrame.getString("event"))
        val parsedTyping = SupabaseRealtimeParser.parsePostgresOrBroadcastEvent(typingFrame)
        assertTrue(parsedTyping is SupabaseRealtimeEvent.TypingStatusReceived)
        val typingEvt = parsedTyping as SupabaseRealtimeEvent.TypingStatusReceived
        assertEquals("conv-1", typingEvt.conversationId)
        assertEquals("user-me", typingEvt.userId)
        assertTrue(typingEvt.isTyping)

        val deleteJson = JSONObject(
            """
            {
              "event": "postgres_changes",
              "payload": {
                "data": {
                  "table": "messages",
                  "type": "DELETE",
                  "old_record": { "id": "msg-del-1", "conversation_id": "conv-1" }
                }
              }
            }
            """.trimIndent()
        )
        val parsedDelete = SupabaseRealtimeParser.parsePostgresOrBroadcastEvent(deleteJson)
        assertEquals(SupabaseRealtimeEvent.MessageDeleted("msg-del-1", "conv-1"), parsedDelete)

        val readJson = JSONObject(
            """
            {
              "event": "postgres_changes",
              "payload": {
                "data": {
                  "table": "conversation_participants",
                  "type": "UPDATE",
                  "record": {
                    "conversation_id": "conv-1",
                    "user_id": "user-peer",
                    "last_read_at": "2026-12-06T10:25:00Z"
                  }
                }
              }
            }
            """.trimIndent()
        )
        val parsedRead = SupabaseRealtimeParser.parsePostgresOrBroadcastEvent(readJson)
        assertEquals(
            SupabaseRealtimeEvent.ParticipantReadUpdated("conv-1", "user-peer", "2026-12-06T10:25:00Z"),
            parsedRead,
        )
    }

    @Test
    fun `9_peer_read_receipt_computation_and_date_divider_formatting`() {
        val map = mapOf(
            "user-me" to "2026-12-06T10:30:00Z",
            "user-peer-a" to "2026-12-06T10:15:00Z",
            "user-peer-b" to "2026-12-06T10:22:00Z",
        )
        val peerReadMillis = SupabaseParsers.computePeerLastReadAtMillis(map, "user-me")
        assertEquals(SupabaseParsers.parseIsoMillis("2026-12-06T10:22:00Z"), peerReadMillis)

        val dayMs = 24L * 3600L * 1000L
        val noonToday = 1_765_022_400_000L
        assertEquals("Today", SupabaseParsers.formatDateDivider(noonToday - 1000L, noonToday))
        assertEquals("Yesterday", SupabaseParsers.formatDateDivider(noonToday - dayMs, noonToday))
    }

    @Test
    fun `10_repository_handles_video_delete_read_receipt_and_unread_notifications`() {
        val repo = DemoStudioRepository()
        val initialNotifs = repo.notifications.value.size

        repo.sendMessage(
            conversationId = "chat_1",
            text = "Shared raw footage",
            isVoice = false,
            voiceDurationSec = 0,
            mediaUri = "content://media/clip.mp4",
            isVideo = true,
        )
        val convoWithVideo = repo.conversations.value.first { it.id == "chat_1" }
        val sentVideoMsg = convoWithVideo.messages.last()
        assertEquals(MessageMediaType.VIDEO, sentVideoMsg.mediaType)
        assertTrue(convoWithVideo.lastMessage.startsWith("Video:"))

        val deleted = repo.deleteMessage("chat_1", sentVideoMsg.id)
        assertNotNull(deleted)
        val convoAfterDelete = repo.conversations.value.first { it.id == "chat_1" }
        assertFalse(convoAfterDelete.messages.any { it.id == sentVideoMsg.id })

        val readStamp = System.currentTimeMillis() + 5_000L
        repo.updatePeerReadReceipt("chat_1", "user_sora", readStamp)
        assertEquals(readStamp, repo.conversations.value.first { it.id == "chat_1" }.peerLastReadAtMillis)

        repo.appendIncomingMessage(
            conversationId = "chat_1",
            message = ChatMessage(
                id = "incoming_notif_1",
                senderId = "user_sora",
                senderName = "Sora",
                text = "Check the new color pass!",
                isFromMe = false,
                timestamp = "10:40",
            ),
            markAsUnread = true,
        )
        assertTrue(repo.notifications.value.size > initialNotifs)
        val latestNotif = repo.notifications.value.first()
        assertEquals(NotificationType.MESSAGE, latestNotif.type)
        assertTrue(latestNotif.message.contains("Check the new color pass!"))
    }
}
