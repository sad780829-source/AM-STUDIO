package com.example

import com.example.data.DemoStudioRepository
import com.example.data.PlatformOperationsStore
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabasePlatformApi
import com.example.live.LiveStreamingService
import com.example.model.AppealCategory
import com.example.model.CreatorUser
import com.example.model.ModerationAppeal
import com.example.model.MonetizationSettings
import com.example.model.PayoutMethodRecord
import com.example.model.PayoutRailType
import com.example.model.PostStatus
import com.example.model.ReportStatus
import com.example.model.ReportTargetType
import com.example.model.UserRole
import com.example.monetization.MonetizationAndPaymentEngine
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmStudioAuditVerificationTest {

    @Test
    fun `payment processor sandbox client handles PAID 400 PIN rejection 403 non-admin and 503 missing secrets`() = runBlocking {
        val requests = mutableListOf<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/payment-processor") { exchange ->
            val rawBody = exchange.requestBody.bufferedReader().readText()
            requests.add(rawBody)
            val json = JSONObject(rawBody)
            val wid = json.optString("withdrawal_id")
            val (status, resp) = when (wid) {
                "wd_ok" -> 200 to """{"ok":true,"statusCode":200,"gatewayReference":"tr_sandbox_991"}"""
                "wd_pin" -> 400 to """{"ok":false,"error":"Sensitive payment credentials (PIN/OTP/CVV) are strictly prohibited."}"""
                "wd_forbidden" -> 403 to """{"error":"Admin authorization required"}"""
                else -> 503 to """{"ok":false,"error":"STRIPE_SECRET_KEY is not configured in Supabase Edge Secrets."}"""
            }
            val bytes = resp.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val port = server.address.port
            val endpoint = "http://127.0.0.1:$port/payment-processor"
            val client = SupabaseClient(
                baseUrlProvider = { "http://127.0.0.1:$port" },
                apiKeyProvider = { "sb_publishable_test_key" },
            )
            val api = SupabasePlatformApi(client)

            val paid = api.processWithdrawalViaEdge("jwt_admin", "wd_ok", endpointOverride = endpoint).getOrThrow()
            assertTrue(paid.first)
            assertTrue(paid.second.contains("tr_sandbox_991"))

            val pinRejected = api.processWithdrawalViaEdge("jwt_admin", "wd_pin", endpointOverride = endpoint).getOrThrow()
            assertFalse(pinRejected.first)
            assertTrue(pinRejected.second.contains("PIN/OTP/CVV"))

            val nonAdmin = api.processWithdrawalViaEdge("jwt_mod", "wd_forbidden", endpointOverride = endpoint).getOrThrow()
            assertFalse(nonAdmin.first)
            assertTrue(nonAdmin.second.contains("Admin authorization required"))

            val missingSecret = api.processWithdrawalViaEdge("jwt_admin", "wd_missing", endpointOverride = endpoint).getOrThrow()
            assertFalse(missingSecret.first)
            assertTrue(missingSecret.second.contains("STRIPE_SECRET_KEY"))
            assertEquals(4, requests.size)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `livekit token service handles server-signed host token banned viewer 403 and unconfigured 503`() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/livekit-token") { exchange ->
            val json = JSONObject(exchange.requestBody.bufferedReader().readText())
            val streamId = json.optString("stream_id")
            val (status, resp) = when (streamId) {
                "stream_host" -> 200 to """{"token":"eyJhbGciOiJIUzI1NiJ9.mock.sig","livekit_url":"wss://livekit.amstudio.example","room_name":"am_live_1","role":"host"}"""
                "stream_banned" -> 403 to """{"error":"You are blocked from this live stream."}"""
                else -> 503 to """{"error":"LIVEKIT_API_KEY and LIVEKIT_API_SECRET must be configured in Supabase Edge Secrets."}"""
            }
            val bytes = resp.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val port = server.address.port
            val client = SupabaseClient(
                baseUrlProvider = { "http://127.0.0.1:$port" },
                apiKeyProvider = { "sb_publishable_test_key" },
            )
            val service = LiveStreamingService(client.httpClient) {
                "http://127.0.0.1:$port/livekit-token"
            }

            val ok = service.requestStreamAccessToken("jwt_host", "stream_host", "am_live_1")
            assertTrue(ok.hasValidToken)
            assertEquals("host", ok.role)
            assertEquals("wss://livekit.amstudio.example", ok.livekitUrl)

            val banned = service.requestStreamAccessToken("jwt_viewer", "stream_banned", "am_live_1")
            assertFalse(banned.hasValidToken)
            assertTrue(banned.statusDetail.contains("blocked"))

            val unconfigured = service.requestStreamAccessToken("jwt_viewer", "stream_503", "am_live_1")
            assertFalse(unconfigured.hasValidToken)
            assertTrue(unconfigured.statusDetail.contains("LIVEKIT_API_SECRET"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `supabase platform api moderation endpoints send expected PATCH payloads`() = runBlocking {
        val captured = mutableListOf<Triple<String, String, String>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/rest/v1/") { exchange ->
            val path = exchange.requestURI.rawPath + "?" + (exchange.requestURI.rawQuery ?: "")
            val body = exchange.requestBody.bufferedReader().readText()
            captured.add(Triple(exchange.requestMethod, path, body))
            val bytes = "[]".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val port = server.address.port
            val client = SupabaseClient(
                baseUrlProvider = { "http://127.0.0.1:$port" },
                apiKeyProvider = { "sb_publishable_test_key" },
            )
            val api = SupabasePlatformApi(client)

            assertTrue(api.resolveAppeal("jwt", "11111111-1111-1111-1111-111111111111", approved = false).isSuccess)
            assertTrue(api.updateReportStatusAdmin("jwt", "22222222-2222-2222-2222-222222222222", "RESOLVED").isSuccess)
            assertTrue(api.updatePostStatusAdmin("jwt", "33333333-3333-3333-3333-333333333333", "REMOVED").isSuccess)
            assertTrue(api.updateProfileModerationAdmin("jwt", "44444444-4444-4444-4444-444444444444", isSuspended = true, isVerified = false).isSuccess)

            assertEquals(4, captured.size)
            assertTrue(captured[0].second.contains("moderation_appeals"))
            assertTrue(captured[0].third.contains("\"REJECTED\""))
            assertTrue(captured[1].second.contains("reports"))
            assertTrue(captured[1].third.contains("\"RESOLVED\""))
            assertTrue(captured[2].second.contains("posts"))
            assertTrue(captured[2].third.contains("\"REMOVED\""))
            assertTrue(captured[3].second.contains("profiles"))
            assertTrue(captured[3].third.contains("\"is_suspended\":true"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `withdrawal validation blocks unapproved or suspended creators even with balance`() {
        val method = PayoutMethodRecord(
            id = "pm_1",
            userId = "u1",
            countryCode = "PK",
            currencyCode = "PKR",
            railType = PayoutRailType.EASYPAISA,
            accountHolderName = "Ali Studio",
            maskedDestination = "03XX-***-8899",
            kycAgeConfirmed = true,
            isVerified = true,
        )
        val settings = MonetizationSettings(minWithdrawalUsd = 25.0)

        val unapprovedErr = MonetizationAndPaymentEngine.validateWithdrawalRequest(
            amountUsd = 50.0,
            availableBalanceUsd = 200.0,
            method = method,
            settings = settings,
            isMonetizationApproved = false,
            isSuspended = false,
        )
        assertNotNull(unapprovedErr)
        assertTrue(unapprovedErr!!.contains("monetization approval"))

        val suspendedErr = MonetizationAndPaymentEngine.validateWithdrawalRequest(
            amountUsd = 50.0,
            availableBalanceUsd = 200.0,
            method = method,
            settings = settings,
            isMonetizationApproved = true,
            isSuspended = true,
        )
        assertNotNull(suspendedErr)
        assertTrue(suspendedErr!!.contains("moderation"))

        val validErr = MonetizationAndPaymentEngine.validateWithdrawalRequest(
            amountUsd = 50.0,
            availableBalanceUsd = 200.0,
            method = method,
            settings = settings,
            isMonetizationApproved = true,
            isSuspended = false,
        )
        assertNull(validErr)
    }

    @Test
    fun `repository moderation actions and platform appeal resolution update state deterministically`() {
        val repo = DemoStudioRepository()
        val store = PlatformOperationsStore()

        val firstPost = repo.posts.value.first()
        repo.submitReport(ReportTargetType.POST, firstPost.id, firstPost.caption, "Copyright claim")
        val report = repo.reports.value.first()
        assertEquals(ReportStatus.PENDING, report.status)
        assertEquals(PostStatus.FLAGGED, repo.posts.value.first { it.id == firstPost.id }.status)

        repo.resolveReport(report.id, removeTargetContent = true)
        assertEquals(ReportStatus.RESOLVED, repo.reports.value.first { it.id == report.id }.status)
        assertEquals(PostStatus.REMOVED, repo.posts.value.first { it.id == firstPost.id }.status)

        val appeal = ModerationAppeal(
            id = "app_test",
            appellantHandle = "@creator",
            category = AppealCategory.COPYRIGHT,
            referenceId = firstPost.id,
            statement = "I hold original stems and master copyright.",
            status = "PENDING",
            timestampLabel = "Now",
        )
        store.addAppeal(appeal)
        store.resolveAppeal("app_test", approved = false)
        assertEquals("REJECTED", store.appeals.value.first { it.id == "app_test" }.status)
    }
}
