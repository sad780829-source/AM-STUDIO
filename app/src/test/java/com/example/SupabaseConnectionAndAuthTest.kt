package com.example

import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.SupabaseConfigParser
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.util.Base64

class SupabaseConnectionAndAuthTest {

    private lateinit var server: HttpServer
    private var lastAuthHeader: String? = null
    private var lastApiKeyHeader: String? = null
    private var logoutCalled = false

    private val testPublishableKey = "sb_publishable_amstudio_test_key_987654"

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/auth/v1/settings") { exchange ->
            lastApiKeyHeader = exchange.requestHeaders.getFirst("apikey")
            val body = """{"external":{"email":true},"disable_signup":false}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("/auth/v1/signup") { exchange ->
            lastApiKeyHeader = exchange.requestHeaders.getFirst("apikey")
            val body = """
                {
                  "access_token": "jwt_access_signup_123",
                  "refresh_token": "jwt_refresh_signup_123",
                  "user": { "id": "user-uuid-1", "email": "creator@amstudio.app" }
                }
            """.trimIndent().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("/auth/v1/token") { exchange ->
            lastApiKeyHeader = exchange.requestHeaders.getFirst("apikey")
            val body = """
                {
                  "access_token": "jwt_access_login_456",
                  "refresh_token": "jwt_refresh_login_456",
                  "user": { "id": "user-uuid-1", "email": "creator@amstudio.app" }
                }
            """.trimIndent().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("/auth/v1/logout") { exchange ->
            lastApiKeyHeader = exchange.requestHeaders.getFirst("apikey")
            lastAuthHeader = exchange.requestHeaders.getFirst("Authorization")
            logoutCalled = true
            exchange.sendResponseHeaders(204, -1)
        }
        server.createContext("/rest/v1/profiles") { exchange ->
            lastApiKeyHeader = exchange.requestHeaders.getFirst("apikey")
            lastAuthHeader = exchange.requestHeaders.getFirst("Authorization")
            val body = """
                [
                  {
                    "id": "user-uuid-1",
                    "handle": "@alex.mercer",
                    "display_name": "Alex Mercer",
                    "bio": "Monochrome Cinema",
                    "avatar_url": null,
                    "is_verified": true,
                    "is_private": false,
                    "is_suspended": false,
                    "role": "CREATOR"
                  }
                ]
            """.trimIndent().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `config parser accepts https project url and publishable key`() {
        val parsed = SupabaseConfigParser.parse(
            rawUrl = "https://demo-project.supabase.co/",
            rawPublishableKey = "sb_publishable_live_key_123456",
            rawAnonKey = "",
        )
        assertTrue(parsed.isConfigured)
        assertEquals("https://demo-project.supabase.co", parsed.url)
        assertEquals("Publishable Key", parsed.keyKind)
    }

    @Test
    fun `config parser rejects secret keys and service_role jwts`() {
        val secretKeyAttempt = SupabaseConfigParser.parse(
            rawUrl = "https://demo-project.supabase.co",
            rawPublishableKey = "sb_secret_never_ship_on_client_1234",
            rawAnonKey = "",
        )
        assertFalse(secretKeyAttempt.isConfigured)
        assertEquals("Rejected Secret Key", secretKeyAttempt.keyKind)

        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())
        val payload = encoder.encodeToString("""{"role":"service_role","iss":"supabase"}""".toByteArray())
        val fakeServiceJwt = "$header.$payload.signature"

        val jwtAttempt = SupabaseConfigParser.parse(
            rawUrl = "https://demo-project.supabase.co",
            rawPublishableKey = "",
            rawAnonKey = fakeServiceJwt,
        )
        assertFalse(jwtAttempt.isConfigured)
    }

    @Test
    fun `config parser rejects placeholders and cleartext http urls`() {
        val placeholder = SupabaseConfigParser.parse(
            rawUrl = "https://YOUR_PROJECT_ID.supabase.co",
            rawPublishableKey = "YOUR_SUPABASE_PUBLISHABLE_KEY",
            rawAnonKey = "YOUR_SUPABASE_ANON_KEY",
        )
        assertFalse(placeholder.isConfigured)

        val httpUrl = SupabaseConfigParser.parse(
            rawUrl = "http://demo-project.supabase.co",
            rawPublishableKey = "sb_publishable_1234567890abcdef",
            rawAnonKey = "",
        )
        assertFalse(httpUrl.isConfigured)
    }

    @Test
    fun `client connection test, signup, login, profile upsert and logout work end to end`() = runBlocking {
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        val client = SupabaseClient(
            baseUrlProvider = { baseUrl },
            apiKeyProvider = { testPublishableKey },
            keyKindProvider = { "Publishable Key" },
        )

        val conn = client.testConnection()
        assertTrue("Expected connection test success: ${conn.summary}", conn.isSuccess)
        assertEquals("Publishable Key", conn.keyKind)
        assertEquals(testPublishableKey, lastApiKeyHeader)

        val signUpRes = client.signUp(
            email = "creator@amstudio.app",
            password = "StrongPassword123",
            displayName = "Alex Mercer",
            handle = "@alex.mercer",
            bio = "Monochrome Cinema",
        ).getOrThrow()
        assertNotNull(signUpRes.session)
        assertEquals("user-uuid-1", signUpRes.session?.userId)

        val loginRes = client.signIn("creator@amstudio.app", "StrongPassword123").getOrThrow()
        val token = loginRes.session?.accessToken
        assertEquals("jwt_access_login_456", token)

        val profiles = client.fetchProfiles(token!!).getOrThrow()
        assertEquals(1, profiles.size)
        assertEquals("@alex.mercer", profiles.first().handle)
        assertEquals("Bearer $token", lastAuthHeader)
        assertEquals(testPublishableKey, lastApiKeyHeader)

        client.signOut(token)
        assertTrue(logoutCalled)
        assertEquals("Bearer $token", lastAuthHeader)
    }

    @Test
    fun `environment config never loads secret keys and tests live connection when configured`() = runBlocking {
        assertFalse(SupabaseConfigParser.isSecretKey(SupabaseConfig.clientKey))
        if (SupabaseConfig.isConfigured) {
            val liveResult = SupabaseClient().testConnection()
            assertTrue("Live Supabase connection failed: ${liveResult.summary}", liveResult.isSuccess)
        }
    }
}
