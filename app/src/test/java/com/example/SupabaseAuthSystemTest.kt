package com.example

import com.example.data.DemoStudioRepository
import com.example.data.supabase.AuthDeepLinkParser
import com.example.data.supabase.AuthValidator
import com.example.data.supabase.ParsedAuthDeepLink
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseConfigParser
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress

class SupabaseAuthSystemTest {

    private lateinit var server: HttpServer
    private lateinit var client: SupabaseClient
    private val publishableKey = "sb_publishable_amstudio_auth_test_key"

    private var requireEmailConfirmationOnSignup = true
    private var emailConfirmed = false
    private var lastSignupPayload: String? = null
    private var lastResendPayload: String? = null
    private var lastVerifyPayload: String? = null
    private var lastRecoverPayload: String? = null
    private var lastUserUpdatePayload: String? = null
    private var lastLogoutAuthHeader: String? = null
    private var lastProfileUpsertPayload: String? = null
    private var forceDuplicateHandleError = false

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

        server.createContext("/auth/v1/signup") { exchange ->
            val raw = exchange.requestBody.bufferedReader().readText()
            lastSignupPayload = raw
            val req = JSONObject(raw)
            val email = req.optString("email")
            val userObj = JSONObject()
                .put("id", "auth-user-uuid-101")
                .put("email", email)
                .put("user_metadata", req.optJSONObject("data") ?: JSONObject())
            val resp = if (requireEmailConfirmationOnSignup) {
                JSONObject()
                    .put("id", "auth-user-uuid-101")
                    .put("email", email)
                    .put("user", userObj)
            } else {
                emailConfirmed = true
                userObj.put("email_confirmed_at", "2026-12-08T08:00:00Z")
                JSONObject()
                    .put("access_token", "jwt-access-signup-101")
                    .put("refresh_token", "jwt-refresh-signup-101")
                    .put("expires_in", 3600)
                    .put("user", userObj)
            }
            sendJson(exchange, 200, resp.toString())
        }

        server.createContext("/auth/v1/token") { exchange ->
            val query = exchange.requestURI.query.orEmpty()
            val req = JSONObject(exchange.requestBody.bufferedReader().readText())
            if (query.contains("grant_type=password")) {
                val email = req.optString("email")
                val password = req.optString("password")
                when {
                    password == "wrongpass" -> {
                        sendJson(exchange, 400, """{"error":"invalid_grant","error_description":"Invalid login credentials"}""")
                    }
                    !emailConfirmed -> {
                        sendJson(exchange, 400, """{"error":"email_not_confirmed","msg":"Email not confirmed"}""")
                    }
                    else -> {
                        val resp = JSONObject()
                            .put("access_token", "jwt-access-login-202")
                            .put("refresh_token", "jwt-refresh-login-202")
                            .put("expires_in", 3600)
                            .put(
                                "user",
                                JSONObject()
                                    .put("id", "auth-user-uuid-101")
                                    .put("email", email)
                                    .put("email_confirmed_at", "2026-12-08T08:05:00Z")
                            )
                        sendJson(exchange, 200, resp.toString())
                    }
                }
            } else if (query.contains("grant_type=refresh_token")) {
                val resp = JSONObject()
                    .put("access_token", "jwt-access-refreshed-303")
                    .put("refresh_token", "jwt-refresh-refreshed-303")
                    .put("expires_in", 3600)
                    .put(
                        "user",
                        JSONObject()
                            .put("id", "auth-user-uuid-101")
                            .put("email", "creator@amstudio.app")
                            .put("email_confirmed_at", "2026-12-08T08:05:00Z")
                    )
                sendJson(exchange, 200, resp.toString())
            } else {
                sendJson(exchange, 400, """{"msg":"Unsupported grant"}""")
            }
        }

        server.createContext("/auth/v1/resend") { exchange ->
            lastResendPayload = exchange.requestBody.bufferedReader().readText()
            sendJson(exchange, 200, "{}")
        }

        server.createContext("/auth/v1/verify") { exchange ->
            val raw = exchange.requestBody.bufferedReader().readText()
            lastVerifyPayload = raw
            val req = JSONObject(raw)
            val token = req.optString("token")
            val tokenHash = req.optString("token_hash")
            if (token == "000000") {
                sendJson(exchange, 400, """{"error":"otp_expired","msg":"Token has expired or is invalid"}""")
            } else if (token.length == 6 || tokenHash.isNotBlank()) {
                emailConfirmed = true
                val email = req.optString("email").ifBlank { "creator@amstudio.app" }
                val resp = JSONObject()
                    .put("access_token", "jwt-access-verified-404")
                    .put("refresh_token", "jwt-refresh-verified-404")
                    .put("expires_in", 3600)
                    .put(
                        "user",
                        JSONObject()
                            .put("id", "auth-user-uuid-101")
                            .put("email", email)
                            .put("email_confirmed_at", "2026-12-08T08:06:00Z")
                    )
                sendJson(exchange, 200, resp.toString())
            } else {
                sendJson(exchange, 400, """{"msg":"Invalid OTP"}""")
            }
        }

        server.createContext("/auth/v1/recover") { exchange ->
            lastRecoverPayload = exchange.requestBody.bufferedReader().readText()
            sendJson(exchange, 200, "{}")
        }

        server.createContext("/auth/v1/user") { exchange ->
            when (exchange.requestMethod) {
                "PUT" -> {
                    lastUserUpdatePayload = exchange.requestBody.bufferedReader().readText()
                    val resp = JSONObject()
                        .put("id", "auth-user-uuid-101")
                        .put("email", "creator@amstudio.app")
                        .put("email_confirmed_at", "2026-12-08T08:06:00Z")
                    sendJson(exchange, 200, resp.toString())
                }
                else -> {
                    val resp = JSONObject()
                        .put("id", "auth-user-uuid-101")
                        .put("email", "creator@amstudio.app")
                        .put("email_confirmed_at", if (emailConfirmed) "2026-12-08T08:06:00Z" else JSONObject.NULL)
                        .put(
                            "user_metadata",
                            JSONObject()
                                .put("display_name", "Elena Vance")
                                .put("handle", "@elena.studio")
                        )
                    sendJson(exchange, 200, resp.toString())
                }
            }
        }

        server.createContext("/auth/v1/logout") { exchange ->
            lastLogoutAuthHeader = exchange.requestHeaders.getFirst("Authorization")
            exchange.sendResponseHeaders(204, -1)
            exchange.responseBody.close()
        }

        server.createContext("/rest/v1/profiles") { exchange ->
            val raw = exchange.requestBody.bufferedReader().readText()
            lastProfileUpsertPayload = raw
            if (forceDuplicateHandleError) {
                sendJson(exchange, 409, """{"message":"duplicate key value violates unique constraint \"profiles_handle_key\""}""")
            } else {
                val req = JSONObject(raw)
                val row = JSONObject()
                    .put("id", req.optString("id", "auth-user-uuid-101"))
                    .put("handle", req.optString("handle", "@creator"))
                    .put("display_name", req.optString("display_name", "Studio Creator"))
                    .put("bio", req.optString("bio", ""))
                    .put("avatar_url", req.opt("avatar_url") ?: JSONObject.NULL)
                    .put("is_verified", false)
                    .put("is_private", req.optBoolean("is_private", false))
                    .put("is_suspended", false)
                    .put("role", "CREATOR")
                sendJson(exchange, 201, JSONArray().put(row).toString())
            }
        }

        server.start()
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        client = SupabaseClient(
            baseUrlProvider = { baseUrl },
            apiKeyProvider = { publishableKey },
            keyKindProvider = { "Publishable Key" },
        )
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun signup_with_email_confirmation_then_otp_verify_login_and_logout() = runBlocking {
        requireEmailConfirmationOnSignup = true
        emailConfirmed = false

        // 1. Sign up requiring email confirmation
        val signUpRes = client.signUp(
            email = "creator@amstudio.app",
            password = "StrongPassword99",
            displayName = "Elena Vance",
            handle = "elena.studio",
            bio = "Director of Photography",
        ).getOrThrow()

        assertNull(signUpRes.session)
        assertTrue(signUpRes.requiresEmailConfirmation)
        assertEquals("creator@amstudio.app", signUpRes.email)
        assertNotNull(lastSignupPayload)

        // 2. Unconfirmed login rejected cleanly with friendly error
        val unconfirmedLogin = client.signIn("creator@amstudio.app", "StrongPassword99")
        assertTrue(unconfirmedLogin.isFailure)
        assertTrue(AuthValidator.isEmailNotConfirmedError(unconfirmedLogin.exceptionOrNull()?.message))

        // 3. Resend verification email
        val resendRes = client.resendVerificationEmail("creator@amstudio.app").getOrThrow()
        assertTrue(resendRes.contains("creator@amstudio.app"))
        assertEquals("signup", JSONObject(lastResendPayload!!).optString("type"))

        // 4. Verify 6-digit OTP confirms email & creates session
        val verifyRes = client.verifyEmailOtp("creator@amstudio.app", "482910", type = "signup").getOrThrow()
        val verifiedSession = requireNotNull(verifyRes.session)
        assertTrue(verifiedSession.isEmailVerified)
        assertEquals("jwt-access-verified-404", verifiedSession.accessToken)

        // 5. Subsequent login works
        val loginRes = client.signIn("creator@amstudio.app", "StrongPassword99").getOrThrow()
        val loggedInSession = requireNotNull(loginRes.session)
        assertEquals("jwt-access-login-202", loggedInSession.accessToken)
        assertTrue(loggedInSession.isEmailVerified)

        // 6. Wrong password maps to friendly error
        val badLogin = client.signIn("creator@amstudio.app", "wrongpass")
        assertTrue(badLogin.isFailure)
        assertEquals("Incorrect email or password.", badLogin.exceptionOrNull()?.message)

        // 7. Refresh session rotates tokens
        val refreshed = client.refreshSession(loggedInSession.refreshToken).getOrThrow()
        assertEquals("jwt-access-refreshed-303", refreshed.accessToken)
        assertEquals("jwt-refresh-refreshed-303", refreshed.refreshToken)

        // 8. Logout calls GoTrue /logout with bearer token
        client.signOut(refreshed.accessToken)
        assertEquals("Bearer jwt-access-refreshed-303", lastLogoutAuthHeader)
    }

    @Test
    fun signup_autoconfirm_creates_profile_and_profile_editing_updates_username_bio_and_avatar() = runBlocking {
        requireEmailConfirmationOnSignup = false

        val signUpRes = client.signUp(
            email = "nova@amstudio.app",
            password = "StudioPass123",
            displayName = "Nova Archive",
            handle = "nova.archive",
            bio = "Monochrome reels",
        ).getOrThrow()

        val signUpSession = requireNotNull(signUpRes.session)
        assertEquals("@nova.archive", JSONObject(lastProfileUpsertPayload!!).optString("handle"))

        val updatedRow = client.upsertProfile(
            accessToken = signUpSession.accessToken,
            userId = signUpSession.userId,
            displayName = "Nova Studio",
            handle = "nova.rebrand",
            bio = "Updated director bio",
            isPrivate = true,
            avatarUrl = "https://cdn.amstudio.test/am-avatars/user/avatar.png",
        ).getOrThrow()

        assertEquals("@nova.rebrand", updatedRow.handle)
        assertEquals("Nova Studio", updatedRow.displayName)
        assertEquals("Updated director bio", updatedRow.bio)
        assertTrue(updatedRow.isPrivate)
        assertEquals("https://cdn.amstudio.test/am-avatars/user/avatar.png", updatedRow.avatarUrl)

        forceDuplicateHandleError = true
        val dupAttempt = client.upsertProfile(
            accessToken = signUpSession.accessToken,
            userId = signUpSession.userId,
            displayName = "Nova Studio",
            handle = "taken.handle",
            bio = "Updated director bio",
            isPrivate = false,
            avatarUrl = null,
        )
        assertTrue(dupAttempt.isFailure)
        assertEquals("That username is already taken. Please choose another.", dupAttempt.exceptionOrNull()?.message)
    }

    @Test
    fun forgot_password_recovery_verify_update_and_deep_link_parser() = runBlocking {
        emailConfirmed = true

        // 1. Request reset email
        val msg = client.sendPasswordResetEmail("creator@amstudio.app").getOrThrow()
        assertTrue(msg.contains("creator@amstudio.app"))
        assertEquals("creator@amstudio.app", JSONObject(lastRecoverPayload!!).optString("email"))

        // 2. Verify recovery OTP code
        val recoveryAuth = client.verifyEmailOtp("creator@amstudio.app", "739201", type = "recovery").getOrThrow()
        assertNotNull(recoveryAuth.session)
        assertEquals("recovery", JSONObject(lastVerifyPayload!!).optString("type"))

        // 3. Update password with recovery session token
        val updatedUser = client.updatePassword(recoveryAuth.session!!.accessToken, "BrandNewPass88").getOrThrow()
        assertEquals("BrandNewPass88", JSONObject(lastUserUpdatePayload!!).optString("password"))
        assertTrue(updatedUser.isEmailVerified)

        // 4. Deep link parsing for recovery & token_hash callbacks
        val recoveryLink = AuthDeepLinkParser.parse(
            "amstudio://auth-callback#access_token=deep-tok-1&refresh_token=deep-ref-1&expires_at=9999999999&type=recovery"
        )
        assertTrue(recoveryLink is ParsedAuthDeepLink.SessionTokens)
        val tokens = recoveryLink as ParsedAuthDeepLink.SessionTokens
        assertEquals("deep-tok-1", tokens.accessToken)
        assertEquals("recovery", tokens.type)

        val hashLink = AuthDeepLinkParser.parse(
            "amstudio://auth-callback?token_hash=pkce_hash_abc&type=signup"
        )
        assertTrue(hashLink is ParsedAuthDeepLink.OtpTokenHash)
        assertEquals("pkce_hash_abc", (hashLink as ParsedAuthDeepLink.OtpTokenHash).tokenHash)
    }

    @Test
    fun repository_profile_editing_and_protected_logout_reset_state() {
        val repo = DemoStudioRepository()
        assertFalse(repo.isSignedIn.value)

        repo.signUpNewProfile(
            displayName = "Aria Vance",
            handleRaw = "aria.cinema",
            bio = "Original soundtracks",
            avatarUri = "file:///tmp/avatar.jpg",
        )
        assertTrue(repo.isSignedIn.value)
        assertEquals("@aria.cinema", repo.currentUser.value.handle)

        repo.updateProfile(
            displayName = "Aria Vance Studio",
            bio = "Updated film director bio",
            isPrivate = true,
            avatarUri = "https://cdn.amstudio.test/am-avatars/aria.png",
            handle = "aria.director",
        )
        assertEquals("@aria.director", repo.currentUser.value.handle)
        assertEquals("Aria Vance Studio", repo.currentUser.value.displayName)
        assertEquals("Updated film director bio", repo.currentUser.value.bio)
        assertTrue(repo.currentUser.value.isPrivateAccount)
        assertEquals("https://cdn.amstudio.test/am-avatars/aria.png", repo.currentUser.value.avatarUri)

        repo.signOut()
        assertFalse(repo.isSignedIn.value)
    }

    @Test
    fun validators_and_security_configs_block_secret_keys_and_invalid_inputs() {
        assertNotNull(AuthValidator.validateEmail("bad-email"))
        assertNull(AuthValidator.validateEmail("creator@amstudio.app"))
        assertNotNull(AuthValidator.validatePassword("123"))
        assertNotNull(AuthValidator.validatePassword("Strong123", "Mismatch123"))
        assertNull(AuthValidator.validatePassword("Strong123", "Strong123"))
        assertNotNull(AuthValidator.validateHandle("a"))
        assertNotNull(AuthValidator.validateHandle("bad handle!"))
        assertNull(AuthValidator.validateHandle("@valid_user.01"))

        val rejectedSecret = SupabaseConfigParser.parse(
            rawUrl = "https://example.supabase.co",
            rawPublishableKey = "sb_secret_not_allowed_on_client",
            rawAnonKey = "",
        )
        assertFalse(rejectedSecret.isConfigured)
        assertTrue(rejectedSecret.rejectionReason!!.contains("blocked", ignoreCase = true))

        val acceptedPublishable = SupabaseConfigParser.parse(
            rawUrl = "https://example.supabase.co",
            rawPublishableKey = "sb_publishable_valid_key_123456",
            rawAnonKey = "",
        )
        assertTrue(acceptedPublishable.isConfigured)

        val schemaFile = File("supabase/schema.sql").takeIf { it.exists() } ?: File("../supabase/schema.sql")
        val schema = schemaFile.readText()
        assertTrue(schema.contains("handle_new_auth_user"))
        assertTrue(schema.contains("prevent_profile_privilege_escalation"))
        assertTrue(schema.contains("profiles_update_own"))
        assertTrue(schema.contains("'am-avatars'"))
        assertTrue(schema.contains("5242880"))
    }

    private fun sendJson(exchange: com.sun.net.httpserver.HttpExchange, code: Int, json: String) {
        val bytes = json.toByteArray()
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(code, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}
