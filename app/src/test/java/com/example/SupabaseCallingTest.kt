package com.example

import com.example.data.DemoStudioRepository
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseParsers
import com.example.model.CallRecord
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

class SupabaseCallingTest {

    private lateinit var server: HttpServer
    private lateinit var client: SupabaseClient
    private val testKey = "sb_publishable_amstudio_calls_test"
    private val testToken = "jwt_user_token_calls"

    private var lastCallInsertBody: String? = null
    private var lastCallPatchQuery: String? = null
    private var lastCallPatchBody: String? = null
    private var lastSignalInsertBody: String? = null

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

        server.createContext("/rest/v1/call_sessions") { exchange ->
            when (exchange.requestMethod) {
                "POST" -> {
                    val raw = exchange.requestBody.bufferedReader().readText()
                    lastCallInsertBody = raw
                    val req = JSONObject(raw)
                    val resp = JSONObject()
                        .put("id", "call-uuid-1001")
                        .put("caller_id", req.optString("caller_id"))
                        .put("callee_id", req.optString("callee_id"))
                        .put("is_video", req.optBoolean("is_video", false))
                        .put("status", req.optString("status", "RINGING"))
                        .put("offer_sdp", req.optString("offer_sdp"))
                        .put("answer_sdp", JSONObject.NULL)
                        .put("duration_sec", 0)
                        .put("created_at", "2026-12-07T10:00:00Z")
                        .put("ended_at", JSONObject.NULL)
                    val body = JSONArray().put(resp).toString().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(201, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
                "PATCH" -> {
                    lastCallPatchQuery = exchange.requestURI.query
                    val raw = exchange.requestBody.bufferedReader().readText()
                    lastCallPatchBody = raw
                    val req = JSONObject(raw)
                    val resp = JSONObject()
                        .put("id", "call-uuid-1001")
                        .put("caller_id", "user-caller")
                        .put("callee_id", "user-callee")
                        .put("is_video", true)
                        .put("status", req.optString("status", "ACCEPTED"))
                        .put("offer_sdp", "v=0 offer")
                        .put("answer_sdp", req.opt("answer_sdp") ?: JSONObject.NULL)
                        .put("duration_sec", req.optInt("duration_sec", 0))
                        .put("created_at", "2026-12-07T10:00:00Z")
                        .put("ended_at", req.opt("ended_at") ?: JSONObject.NULL)
                    val body = JSONArray().put(resp).toString().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
                else -> {
                    val body = """
                        [
                          {
                            "id":"call-uuid-1001",
                            "caller_id":"user-caller",
                            "callee_id":"user-callee",
                            "is_video":true,
                            "status":"ENDED",
                            "offer_sdp":"v=0 offer",
                            "answer_sdp":"v=0 answer",
                            "duration_sec":125,
                            "created_at":"2026-12-07T09:50:00Z",
                            "ended_at":"2026-12-07T09:52:05Z"
                          },
                          {
                            "id":"call-uuid-1002",
                            "caller_id":"user-callee",
                            "callee_id":"user-caller",
                            "is_video":false,
                            "status":"MISSED",
                            "offer_sdp":"v=0 offer",
                            "answer_sdp":null,
                            "duration_sec":0,
                            "created_at":"2026-12-07T09:10:00Z",
                            "ended_at":"2026-12-07T09:10:45Z"
                          }
                        ]
                    """.trimIndent().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }

        server.createContext("/rest/v1/call_signals") { exchange ->
            if (exchange.requestMethod == "POST") {
                val raw = exchange.requestBody.bufferedReader().readText()
                lastSignalInsertBody = raw
                val req = JSONObject(raw)
                val resp = JSONObject()
                    .put("id", "sig-uuid-1")
                    .put("call_id", req.optString("call_id"))
                    .put("sender_id", req.optString("sender_id"))
                    .put("recipient_id", req.optString("recipient_id"))
                    .put("signal_type", req.optString("signal_type"))
                    .put("payload", req.optJSONObject("payload") ?: JSONObject())
                    .put("created_at", "2026-12-07T10:00:02Z")
                val body = JSONArray().put(resp).toString().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(201, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            } else {
                val body = """
                    [
                      {
                        "id":"sig-ice-1",
                        "call_id":"call-uuid-1001",
                        "sender_id":"user-caller",
                        "recipient_id":"user-callee",
                        "signal_type":"ICE_CANDIDATE",
                        "payload":{"sdpMid":"0","sdpMLineIndex":0,"candidate":"candidate:1 1 UDP 2122252543 192.168.1.5 54321 typ host"},
                        "created_at":"2026-12-07T10:00:01Z"
                      }
                    ]
                """.trimIndent().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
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
    fun `1_create_and_accept_and_end_call_session_signaling`() = runBlocking {
        val created = client.createCallSession(
            accessToken = testToken,
            callerId = "user-caller",
            calleeId = "user-callee",
            isVideo = true,
            offerSdp = "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
        ).getOrThrow()

        assertEquals("call-uuid-1001", created.id)
        assertEquals("RINGING", created.status)
        assertTrue(created.isVideo)
        assertTrue(created.offerSdp!!.contains("v=0"))

        val insertJson = JSONObject(lastCallInsertBody!!)
        assertEquals("user-caller", insertJson.getString("caller_id"))
        assertEquals("user-callee", insertJson.getString("callee_id"))

        val accepted = client.updateCallSession(
            accessToken = testToken,
            callId = created.id,
            status = "ACCEPTED",
            answerSdp = "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
            markStarted = true,
        ).getOrThrow()

        assertEquals("ACCEPTED", accepted.status)
        assertTrue(accepted.answerSdp!!.contains("456"))
        assertTrue(lastCallPatchQuery!!.contains("id=eq.call-uuid-1001"))
        val patchAcceptJson = JSONObject(lastCallPatchBody!!)
        assertTrue(patchAcceptJson.has("started_at"))

        val ended = client.updateCallSession(
            accessToken = testToken,
            callId = created.id,
            status = "ENDED",
            durationSec = 94,
            markEnded = true,
        ).getOrThrow()

        assertEquals("ENDED", ended.status)
        assertEquals(94, ended.durationSec)
        val patchEndJson = JSONObject(lastCallPatchBody!!)
        assertTrue(patchEndJson.has("ended_at"))
        assertEquals(94, patchEndJson.getInt("duration_sec"))
    }

    @Test
    fun `2_send_and_fetch_ice_candidate_signals_and_call_history`() = runBlocking {
        val sent = client.sendCallSignal(
            accessToken = testToken,
            callId = "call-uuid-1001",
            senderId = "user-callee",
            recipientId = "user-caller",
            signalType = "ICE_CANDIDATE",
            payload = JSONObject()
                .put("sdpMid", "audio")
                .put("sdpMLineIndex", 0)
                .put("candidate", "candidate:99 1 UDP 12345 10.0.0.2 40000 typ srflx"),
        ).getOrThrow()

        assertEquals("ICE_CANDIDATE", sent.signalType)
        assertEquals("audio", sent.payload.getString("sdpMid"))
        assertTrue(lastSignalInsertBody!!.contains("srflx"))

        val signals = client.fetchCallSignals(testToken, "call-uuid-1001").getOrThrow()
        assertEquals(1, signals.size)
        assertEquals("ICE_CANDIDATE", signals.first().signalType)
        assertTrue(signals.first().payload.getString("candidate").contains("192.168.1.5"))

        val sessions = client.fetchCallSessions(testToken).getOrThrow()
        assertEquals(2, sessions.size)
        assertEquals("ENDED", sessions[0].status)
        assertEquals(125, sessions[0].durationSec)
        assertEquals("MISSED", sessions[1].status)
        assertFalse(sessions[1].isVideo)
    }

    @Test
    fun `3_realtime_call_parsers_and_repository_dedupe_behave_correctly`() {
        val sessionJson = JSONObject(
            """
            {
              "id":"rt-call-9",
              "caller_id":"u-a",
              "callee_id":"u-b",
              "is_video":false,
              "status":"RINGING",
              "offer_sdp":"v=0 rt-offer",
              "answer_sdp":null,
              "duration_sec":0,
              "created_at":"2026-12-07T10:15:00Z"
            }
            """.trimIndent()
        )
        val parsedSession = SupabaseParsers.parseCallSession(sessionJson)
        assertEquals("rt-call-9", parsedSession.id)
        assertFalse(parsedSession.isVideo)
        assertEquals("RINGING", parsedSession.status)

        val signalJson = JSONObject(
            """
            {
              "id":"rt-sig-9",
              "call_id":"rt-call-9",
              "sender_id":"u-a",
              "recipient_id":"u-b",
              "signal_type":"ICE_CANDIDATE",
              "payload":"{\"sdpMid\":\"0\",\"sdpMLineIndex\":1,\"candidate\":\"candidate:rt\"}",
              "created_at":"2026-12-07T10:15:01Z"
            }
            """.trimIndent()
        )
        val parsedSignal = SupabaseParsers.parseCallSignal(signalJson)
        assertEquals("ICE_CANDIDATE", parsedSignal.signalType)
        assertEquals(1, parsedSignal.payload.getInt("sdpMLineIndex"))
        assertEquals("candidate:rt", parsedSignal.payload.getString("candidate"))

        val repo = DemoStudioRepository()
        val initialSize = repo.callHistory.value.size
        val rec = CallRecord(
            id = "call-dedupe-1",
            peerName = "Sora Takahashi",
            peerHandle = "@sora.visuals",
            isVideo = true,
            isOutgoing = true,
            isMissed = false,
            durationLabel = "01:45",
            timestamp = "Just now",
            peerUserId = "u-b",
            statusLabel = "Completed",
        )
        repo.logCallRecord(rec)
        repo.logCallRecord(rec.copy(durationLabel = "01:46"))
        assertEquals(initialSize + 1, repo.callHistory.value.size)
        assertEquals("01:46", repo.callHistory.value.first().durationLabel)
    }

    @Test
    fun `4_supabase_schema_enforces_call_rls_and_realtime_publication`() {
        val candidates = listOf(
            File("supabase/schema.sql"),
            File("../supabase/schema.sql"),
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
        assertNotNull("Expected supabase/schema.sql to exist", schemaFile)
        val sql = schemaFile!!.readText()

        assertTrue(sql.contains("create table if not exists public.call_sessions"))
        assertTrue(sql.contains("create table if not exists public.call_signals"))
        assertTrue(sql.contains("alter table public.call_sessions enable row level security"))
        assertTrue(sql.contains("alter table public.call_signals enable row level security"))
        assertTrue(sql.contains("public.is_call_participant"))
        assertTrue(sql.contains("call_sessions_select_participant"))
        assertTrue(sql.contains("call_sessions_insert_caller"))
        assertTrue(sql.contains("call_sessions_update_participant"))
        assertTrue(sql.contains("call_signals_select_participant"))
        assertTrue(sql.contains("call_signals_insert_participant"))
        assertTrue(sql.contains("alter publication supabase_realtime add table public.call_sessions"))
        assertTrue(sql.contains("alter publication supabase_realtime add table public.call_signals"))
    }
}
