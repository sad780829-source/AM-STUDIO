package com.example.data.supabase

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

sealed interface SupabaseRealtimeEvent {
    data class MessageInserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class MessageDeleted(val messageId: String, val conversationId: String?) : SupabaseRealtimeEvent
    data class ParticipantReadUpdated(
        val conversationId: String,
        val userId: String,
        val lastReadAtIso: String,
    ) : SupabaseRealtimeEvent
    data class TypingStatusReceived(
        val conversationId: String,
        val userId: String,
        val isTyping: Boolean,
    ) : SupabaseRealtimeEvent
    data class PostInserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class StoryInserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class StoryViewInserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class StoryReactionInserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class CallSessionInserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class CallSessionUpdated(val record: JSONObject) : SupabaseRealtimeEvent
    data class CallSignalInserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class MusicTrackUpserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class MusicTrackDeleted(val id: String) : SupabaseRealtimeEvent
    data class LiveStreamUpserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class LiveChatInserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class GiftTransactionUpserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class WithdrawalUpserted(val record: JSONObject) : SupabaseRealtimeEvent
    data class ConnectionChanged(val connected: Boolean) : SupabaseRealtimeEvent
    data class PresenceUpdated(val onlineUserIds: Set<String>) : SupabaseRealtimeEvent
}

object SupabasePresenceTracker {
    fun parsePresenceState(payload: JSONObject): Set<String> {
        val source = payload.optJSONObject("joins") ?: payload
        val ids = mutableSetOf<String>()
        val keys = source.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key.isNotBlank() && hasActiveMetas(source.opt(key))) {
                ids.add(key)
            }
        }
        return ids
    }

    fun applyPresenceDiff(current: Set<String>, diffPayload: JSONObject): Set<String> {
        val next = current.toMutableSet()
        val leaves = diffPayload.optJSONObject("leaves")
        if (leaves != null) {
            val keys = leaves.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                next.remove(key)
            }
        }
        val joins = diffPayload.optJSONObject("joins")
        if (joins != null) {
            val keys = joins.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key.isNotBlank() && hasActiveMetas(joins.opt(key))) {
                    next.add(key)
                }
            }
        }
        return next
    }

    private fun hasActiveMetas(entry: Any?): Boolean {
        return when (entry) {
            is JSONObject -> {
                val metas = entry.optJSONArray("metas")
                metas == null || metas.length() > 0
            }
            is JSONArray -> entry.length() > 0
            else -> entry != null
        }
    }
}

object SupabaseRealtimeParser {
    fun buildTypingBroadcastFrame(
        conversationId: String,
        userId: String,
        isTyping: Boolean,
        ref: String = "1",
    ): JSONObject {
        val innerPayload = JSONObject()
            .put("conversation_id", conversationId)
            .put("user_id", userId)
            .put("is_typing", isTyping)
        val broadcastBody = JSONObject()
            .put("type", "broadcast")
            .put("event", "typing")
            .put("payload", innerPayload)
        return JSONObject()
            .put("topic", "realtime:studio-feed")
            .put("event", "broadcast")
            .put("payload", broadcastBody)
            .put("ref", ref)
    }

    fun parsePostgresOrBroadcastEvent(json: JSONObject): SupabaseRealtimeEvent? {
        return when (json.optString("event")) {
            "postgres_changes" -> {
                val data = json.optJSONObject("payload")?.optJSONObject("data") ?: return null
                val table = data.optString("table")
                val eventType = data.optString("type").ifBlank { data.optString("eventType") }
                val record = data.optJSONObject("record")
                val oldRecord = data.optJSONObject("old_record")
                when (table) {
                    "messages" -> {
                        if (eventType.equals("DELETE", ignoreCase = true)) {
                            val deletedId = oldRecord?.optString("id")?.takeIf { it.isNotBlank() }
                                ?: record?.optString("id").orEmpty()
                            val convId = oldRecord?.optString("conversation_id")?.takeIf { it.isNotBlank() }
                                ?: record?.optString("conversation_id")?.takeIf { it.isNotBlank() }
                            if (deletedId.isNotBlank()) {
                                SupabaseRealtimeEvent.MessageDeleted(deletedId, convId)
                            } else null
                        } else if (record != null) {
                            SupabaseRealtimeEvent.MessageInserted(record)
                        } else null
                    }
                    "conversation_participants" -> {
                        if (record != null) {
                            val convId = record.optString("conversation_id")
                            val uid = record.optString("user_id")
                            val lastRead = record.optString("last_read_at")
                            if (convId.isNotBlank() && uid.isNotBlank() && lastRead.isNotBlank()) {
                                SupabaseRealtimeEvent.ParticipantReadUpdated(convId, uid, lastRead)
                            } else null
                        } else null
                    }
                    "posts" -> record?.let { SupabaseRealtimeEvent.PostInserted(it) }
                    "stories" -> record?.let { SupabaseRealtimeEvent.StoryInserted(it) }
                    "story_views" -> record?.let { SupabaseRealtimeEvent.StoryViewInserted(it) }
                    "story_reactions" -> record?.let { SupabaseRealtimeEvent.StoryReactionInserted(it) }
                    "call_sessions" -> record?.let {
                        if (eventType.equals("UPDATE", ignoreCase = true)) {
                            SupabaseRealtimeEvent.CallSessionUpdated(it)
                        } else {
                            SupabaseRealtimeEvent.CallSessionInserted(it)
                        }
                    }
                    "call_signals" -> record?.let { SupabaseRealtimeEvent.CallSignalInserted(it) }
                    "music_tracks" -> {
                        if (eventType.equals("DELETE", ignoreCase = true)) {
                            val deletedId = oldRecord?.optString("id")?.takeIf { it.isNotBlank() }
                                ?: record?.optString("id").orEmpty()
                            if (deletedId.isNotBlank()) {
                                SupabaseRealtimeEvent.MusicTrackDeleted(deletedId)
                            } else null
                        } else {
                            record?.let { SupabaseRealtimeEvent.MusicTrackUpserted(it) }
                        }
                    }
                    "live_streams" -> record?.let { SupabaseRealtimeEvent.LiveStreamUpserted(it) }
                    "live_stream_chat" -> record?.let { SupabaseRealtimeEvent.LiveChatInserted(it) }
                    "gift_transactions" -> record?.let { SupabaseRealtimeEvent.GiftTransactionUpserted(it) }
                    "withdrawal_requests" -> record?.let { SupabaseRealtimeEvent.WithdrawalUpserted(it) }
                    else -> null
                }
            }
            "broadcast" -> {
                val payloadObj = json.optJSONObject("payload") ?: return null
                if (payloadObj.optString("event") != "typing") return null
                val data = payloadObj.optJSONObject("payload") ?: return null
                val convId = data.optString("conversation_id")
                val userId = data.optString("user_id")
                val isTyping = data.optBoolean("is_typing", false)
                if (convId.isNotBlank() && userId.isNotBlank()) {
                    SupabaseRealtimeEvent.TypingStatusReceived(convId, userId, isTyping)
                } else {
                    null
                }
            }
            else -> null
        }
    }
}

class SupabaseRealtimeClient(
    private val httpClient: OkHttpClient,
    private val scope: CoroutineScope,
) {
    private val _events = MutableSharedFlow<SupabaseRealtimeEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<SupabaseRealtimeEvent> = _events.asSharedFlow()

    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var activeAccessToken: String? = null
    private var activeUserId: String = ""
    private var shouldStayConnected = false
    private var refCounter = 1
    private var trackedOnlineUsers: Set<String> = emptySet()

    fun connect(accessToken: String, userId: String = "") {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return
        shouldStayConnected = true
        activeAccessToken = accessToken
        activeUserId = userId
        openSocket(accessToken, userId)
    }

    fun updateAccessToken(accessToken: String) {
        activeAccessToken = accessToken
        if (shouldStayConnected && webSocket != null) {
            val payload = JSONObject().apply {
                put("topic", "realtime:studio-feed")
                put("event", "access_token")
                put("payload", JSONObject().put("access_token", accessToken))
                put("ref", nextRef())
            }
            webSocket?.send(payload.toString())
        }
    }

    fun sendTypingIndicator(conversationId: String, userId: String, isTyping: Boolean) {
        val socket = webSocket ?: return
        if (!shouldStayConnected || conversationId.isBlank() || userId.isBlank()) return
        val frame = SupabaseRealtimeParser.buildTypingBroadcastFrame(
            conversationId = conversationId,
            userId = userId,
            isTyping = isTyping,
            ref = nextRef(),
        )
        socket.send(frame.toString())
    }

    fun disconnect() {
        shouldStayConnected = false
        activeAccessToken = null
        activeUserId = ""
        trackedOnlineUsers = emptySet()
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        webSocket?.close(1000, "Signed out")
        webSocket = null
        _events.tryEmit(SupabaseRealtimeEvent.PresenceUpdated(emptySet()))
        _events.tryEmit(SupabaseRealtimeEvent.ConnectionChanged(false))
    }

    private fun openSocket(accessToken: String, userId: String) {
        heartbeatJob?.cancel()
        webSocket?.cancel()

        val request = Request.Builder()
            .url(SupabaseConfig.realtimeWebSocketUrl)
            .build()

        webSocket = httpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val changes = JSONArray().apply {
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "messages"))
                        put(JSONObject().put("event", "DELETE").put("schema", "public").put("table", "messages"))
                        put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "conversation_participants"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "posts"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "stories"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "story_views"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "story_reactions"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "call_sessions"))
                        put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "call_sessions"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "call_signals"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "music_tracks"))
                        put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "music_tracks"))
                        put(JSONObject().put("event", "DELETE").put("schema", "public").put("table", "music_tracks"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "live_streams"))
                        put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "live_streams"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "live_stream_chat"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "gift_transactions"))
                        put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "gift_transactions"))
                        put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "withdrawal_requests"))
                        put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "withdrawal_requests"))
                    }
                    val config = JSONObject().apply {
                        put("broadcast", JSONObject().put("self", false))
                        put("presence", JSONObject().put("key", userId))
                        put("postgres_changes", changes)
                    }
                    val joinFrame = JSONObject().apply {
                        put("topic", "realtime:studio-feed")
                        put("event", "phx_join")
                        put(
                            "payload",
                            JSONObject()
                                .put("config", config)
                                .put("access_token", accessToken),
                        )
                        put("ref", nextRef())
                    }
                    webSocket.send(joinFrame.toString())
                    if (userId.isNotBlank()) {
                        trackedOnlineUsers = setOf(userId)
                        _events.tryEmit(SupabaseRealtimeEvent.PresenceUpdated(trackedOnlineUsers))
                        sendPresenceTrack(webSocket, userId)
                    }
                    startHeartbeat(webSocket)
                    _events.tryEmit(SupabaseRealtimeEvent.ConnectionChanged(true))
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching {
                        val json = JSONObject(text)
                        when (json.optString("event")) {
                            "presence_state" -> {
                                val payload = json.optJSONObject("payload") ?: return@runCatching
                                val parsed = SupabasePresenceTracker.parsePresenceState(payload)
                                trackedOnlineUsers = if (activeUserId.isNotBlank()) parsed + activeUserId else parsed
                                _events.tryEmit(SupabaseRealtimeEvent.PresenceUpdated(trackedOnlineUsers))
                            }
                            "presence_diff" -> {
                                val payload = json.optJSONObject("payload") ?: return@runCatching
                                val updated = SupabasePresenceTracker.applyPresenceDiff(trackedOnlineUsers, payload)
                                trackedOnlineUsers = if (activeUserId.isNotBlank()) updated + activeUserId else updated
                                _events.tryEmit(SupabaseRealtimeEvent.PresenceUpdated(trackedOnlineUsers))
                            }
                            else -> {
                                SupabaseRealtimeParser.parsePostgresOrBroadcastEvent(json)?.let { parsedEvent ->
                                    _events.tryEmit(parsedEvent)
                                }
                            }
                        }
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    _events.tryEmit(SupabaseRealtimeEvent.ConnectionChanged(false))
                    scheduleReconnect()
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _events.tryEmit(SupabaseRealtimeEvent.ConnectionChanged(false))
                    scheduleReconnect()
                }
            },
        )
    }

    private fun sendPresenceTrack(socket: WebSocket, userId: String) {
        val frame = JSONObject().apply {
            put("topic", "realtime:studio-feed")
            put("event", "presence")
            put(
                "payload",
                JSONObject()
                    .put("type", "presence")
                    .put("event", "track")
                    .put(
                        "payload",
                        JSONObject()
                            .put("user_id", userId)
                            .put("online_at", SupabaseParsers.isoNowUtc()),
                    ),
            )
            put("ref", nextRef())
        }
        socket.send(frame.toString())
    }

    private fun startHeartbeat(socket: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isActive && shouldStayConnected) {
                delay(25_000L)
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", nextRef())
                }
                socket.send(hb.toString())
            }
        }
    }

    private fun scheduleReconnect() {
        val token = activeAccessToken
        val uid = activeUserId
        if (!shouldStayConnected || token.isNullOrBlank()) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.IO) {
            delay(5_000L)
            if (shouldStayConnected) {
                openSocket(token, uid)
            }
        }
    }

    private fun nextRef(): String = (refCounter++).toString()
}
