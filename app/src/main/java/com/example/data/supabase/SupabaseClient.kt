package com.example.data.supabase

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ChatMediaUploadResult(
    val storageRef: String,
    val signedUrl: String,
)

data class MusicAssetUploadResult(
    val storagePath: String,
    val publicUrl: String,
)

data class ContentFileMetadata(
    val fileName: String?,
    val mimeType: String?,
    val sizeBytes: Long,
)

class SupabaseClient(
    private val baseUrlProvider: () -> String = { SupabaseConfig.url },
    private val apiKeyProvider: () -> String = { SupabaseConfig.clientKey },
    private val keyKindProvider: () -> String = { SupabaseConfig.keyKind },
) {

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    internal val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    internal val baseUrl: String get() = baseUrlProvider().trim().trimEnd('/')
    internal val apiKey: String get() = apiKeyProvider().trim()
    private val authBaseUrl: String get() = "$baseUrl/auth/v1"
    private val restBaseUrl: String get() = "$baseUrl/rest/v1"
    private val storageBaseUrl: String get() = "$baseUrl/storage/v1"

    // -------------------------------------------------------------------------
    // CONNECTION DIAGNOSTICS
    // -------------------------------------------------------------------------
    suspend fun testConnection(accessToken: String? = null): SupabaseConnectionTestResult = withContext(Dispatchers.IO) {
        val currentBaseUrl = baseUrl
        val currentKey = apiKey
        val currentKind = keyKindProvider()

        if (currentBaseUrl.isBlank() || currentKey.isBlank()) {
            return@withContext SupabaseConnectionTestResult(
                isSuccess = false,
                keyKind = currentKind,
                authStatus = "Not Configured",
                databaseStatus = "Skipped",
                latencyMs = 0L,
                summary = SupabaseConfig.rejectionReason ?: "Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets.",
            )
        }
        if (SupabaseConfigParser.isSecretKey(currentKey)) {
            return@withContext SupabaseConnectionTestResult(
                isSuccess = false,
                keyKind = "Blocked Secret Key",
                authStatus = "Blocked",
                databaseStatus = "Blocked",
                latencyMs = 0L,
                summary = "Secret / service_role keys cannot be used on Android. Use your Publishable Key.",
            )
        }

        val startMs = System.currentTimeMillis()
        var authStatus = "Unreachable"
        var authOk = false

        runCatching {
            val authReq = Request.Builder()
                .url("$authBaseUrl/settings")
                .addHeader("apikey", currentKey)
                .get()
                .build()
            httpClient.newCall(authReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val json = runCatching { JSONObject(body) }.getOrNull()
                    val emailEnabled = json?.optJSONObject("external")?.optBoolean("email", true) ?: true
                    authOk = true
                    authStatus = if (emailEnabled) "Reachable (Email Auth On)" else "Reachable (HTTP ${resp.code})"
                } else {
                    authStatus = "Rejected (HTTP ${resp.code})"
                }
            }
        }.onFailure { err ->
            authStatus = "Network Error: ${err.message ?: "Failed"}"
        }

        var dbStatus = "Not Checked"
        var dbOk = false
        runCatching {
            val dbReqBuilder = Request.Builder()
                .url("$restBaseUrl/profiles?select=id&limit=1")
                .addHeader("apikey", currentKey)
                .get()
            if (!accessToken.isNullOrBlank()) {
                dbReqBuilder.addHeader("Authorization", "Bearer $accessToken")
            }
            httpClient.newCall(dbReqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                dbOk = resp.isSuccessful || resp.code == 401 || resp.code == 403
                dbStatus = when {
                    resp.isSuccessful -> "Connected (profiles table + RLS active)"
                    resp.code == 401 || resp.code == 403 -> "Reachable (RLS requires sign-in)"
                    raw.contains("PGRST205") || resp.code == 404 -> "Connected, run supabase/schema.sql in SQL Editor"
                    else -> "HTTP ${resp.code}"
                }
            }
        }.onFailure { err ->
            dbStatus = "Error: ${err.message ?: "Failed"}"
        }

        val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        val overallSuccess = authOk && dbOk
        val summary = if (overallSuccess) {
            "Supabase $currentKind verified in ${latency}ms • Auth & PostgreSQL RLS reachable."
        } else {
            "Auth: $authStatus • DB: $dbStatus"
        }

        SupabaseConnectionTestResult(
            isSuccess = overallSuccess,
            keyKind = currentKind,
            authStatus = authStatus,
            databaseStatus = dbStatus,
            latencyMs = latency,
            summary = summary,
        )
    }

    // -------------------------------------------------------------------------
    // AUTHENTICATION (GoTrue)
    // -------------------------------------------------------------------------
    suspend fun signUp(
        email: String,
        password: String,
        displayName: String,
        handle: String,
        bio: String,
        redirectTo: String = AUTH_REDIRECT_URI,
    ): Result<SupabaseAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanEmail = email.trim()
            AuthValidator.validateEmail(cleanEmail)?.let { error(it) }
            AuthValidator.validatePassword(password)?.let { error(it) }
            val cleanName = displayName.trim().ifEmpty { "Studio Creator" }.take(80)
            val cleanHandle = formatHandle(handle, cleanName)
            val cleanBio = bio.trim().take(300).ifEmpty { "AM Studio Creator" }

            val metadata = JSONObject()
                .put("display_name", cleanName)
                .put("handle", cleanHandle)
                .put("bio", cleanBio)

            val payload = JSONObject()
                .put("email", cleanEmail)
                .put("password", password)
                .put("data", metadata)
                .put("gotrue_meta_security", JSONObject())
            if (redirectTo.isNotBlank()) {
                payload.put("redirect_to", redirectTo)
            }

            val signupUrl = if (redirectTo.isNotBlank()) {
                "$authBaseUrl/signup?redirect_to=${enc(redirectTo)}"
            } else {
                "$authBaseUrl/signup"
            }
            val request = Request.Builder()
                .url(signupUrl)
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            val bodyJson = JSONObject(executeRaw(request))
            val session = parseSessionFromAuthJson(bodyJson, fallbackEmail = cleanEmail)
            if (session != null) {
                upsertProfile(
                    accessToken = session.accessToken,
                    userId = session.userId,
                    displayName = cleanName,
                    handle = cleanHandle,
                    bio = cleanBio,
                    isPrivate = false,
                    avatarUrl = null,
                )
                SupabaseAuthResult(session = session, email = session.email)
            } else {
                val userObj = bodyJson.optJSONObject("user") ?: bodyJson
                val userEmail = userObj.optString("email").ifBlank { cleanEmail }
                SupabaseAuthResult(
                    session = null,
                    email = userEmail,
                    requiresEmailConfirmation = true,
                    message = "Verification email sent to $userEmail. Enter your 6-digit code or tap the email link to activate your account.",
                )
            }
        }
    }

    suspend fun signIn(email: String, password: String): Result<SupabaseAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanEmail = email.trim()
            AuthValidator.validateEmail(cleanEmail)?.let { error(it) }
            AuthValidator.validatePassword(password)?.let { error(it) }

            val payload = JSONObject()
                .put("email", cleanEmail)
                .put("password", password)

            val request = Request.Builder()
                .url("$authBaseUrl/token?grant_type=password")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            val bodyJson = JSONObject(executeRaw(request))
            val session = parseSessionFromAuthJson(bodyJson, fallbackEmail = cleanEmail)
                ?: error("Sign in failed: missing session token")

            SupabaseAuthResult(session = session, email = session.email)
        }
    }

    suspend fun resendVerificationEmail(
        email: String,
        type: String = "signup",
        redirectTo: String = AUTH_REDIRECT_URI,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanEmail = email.trim()
            AuthValidator.validateEmail(cleanEmail)?.let { error(it) }
            val payload = JSONObject()
                .put("type", type)
                .put("email", cleanEmail)
            if (redirectTo.isNotBlank()) {
                payload.put("options", JSONObject().put("email_redirect_to", redirectTo))
            }
            val request = Request.Builder()
                .url("$authBaseUrl/resend")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            executeRaw(request)
            "Verification email resent to $cleanEmail."
        }
    }

    suspend fun verifyEmailOtp(
        email: String,
        token: String,
        type: String = "signup",
    ): Result<SupabaseAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanEmail = email.trim()
            val cleanToken = token.trim()
            AuthValidator.validateEmail(cleanEmail)?.let { error(it) }
            require(cleanToken.length >= 6) { "Enter the 6-digit verification code from your email." }

            val payload = JSONObject()
                .put("email", cleanEmail)
                .put("token", cleanToken)
                .put("type", type)

            val request = Request.Builder()
                .url("$authBaseUrl/verify")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            val bodyJson = JSONObject(executeRaw(request))
            val session = parseSessionFromAuthJson(bodyJson, fallbackEmail = cleanEmail)
            SupabaseAuthResult(
                session = session,
                email = cleanEmail,
                requiresEmailConfirmation = session == null,
                message = if (session != null) "Email verified successfully." else "Verification confirmed. You can now sign in.",
            )
        }
    }

    suspend fun verifyTokenHash(
        tokenHash: String,
        type: String = "signup",
    ): Result<SupabaseAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(tokenHash.isNotBlank()) { "Missing verification token." }
            val payload = JSONObject()
                .put("token_hash", tokenHash.trim())
                .put("type", type)
            val request = Request.Builder()
                .url("$authBaseUrl/verify")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val bodyJson = JSONObject(executeRaw(request))
            val session = parseSessionFromAuthJson(bodyJson)
            SupabaseAuthResult(
                session = session,
                email = session?.email.orEmpty(),
                requiresEmailConfirmation = session == null,
                message = "Verification completed.",
            )
        }
    }

    suspend fun sendPasswordResetEmail(
        email: String,
        redirectTo: String = AUTH_REDIRECT_URI,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanEmail = email.trim()
            AuthValidator.validateEmail(cleanEmail)?.let { error(it) }
            val payload = JSONObject().put("email", cleanEmail)
            val url = if (redirectTo.isNotBlank()) {
                "$authBaseUrl/recover?redirect_to=${enc(redirectTo)}"
            } else {
                "$authBaseUrl/recover"
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            executeRaw(request)
            "Password reset instructions sent to $cleanEmail."
        }
    }

    suspend fun updatePassword(
        accessToken: String,
        newPassword: String,
    ): Result<SupabaseAuthUserInfo> = withContext(Dispatchers.IO) {
        runCatching {
            AuthValidator.validatePassword(newPassword)?.let { error(it) }
            val payload = JSONObject().put("password", newPassword)
            val request = Request.Builder()
                .url("$authBaseUrl/user")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .put(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val obj = JSONObject(executeRaw(request))
            parseAuthUser(obj)
        }
    }

    suspend fun fetchCurrentAuthUser(accessToken: String): Result<SupabaseAuthUserInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("$authBaseUrl/user")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val obj = JSONObject(executeRaw(request))
            parseAuthUser(obj)
        }
    }

    suspend fun refreshSession(refreshToken: String): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("refresh_token", refreshToken)
            val request = Request.Builder()
                .url("$authBaseUrl/token?grant_type=refresh_token")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            val bodyJson = JSONObject(executeRaw(request))
            val session = parseSessionFromAuthJson(bodyJson, fallbackRefreshToken = refreshToken)
            requireNotNull(session) { "Session expired. Please sign in again." }
            session
        }
    }

    suspend fun signOut(accessToken: String) = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("$authBaseUrl/logout")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(request).execute().close()
        }
    }

    private fun parseSessionFromAuthJson(
        bodyJson: JSONObject,
        fallbackEmail: String = "",
        fallbackRefreshToken: String = "",
    ): SupabaseSession? {
        val accessToken = bodyJson.optString("access_token")
        val refreshToken = bodyJson.optString("refresh_token").ifBlank { fallbackRefreshToken }
        val userObj = bodyJson.optJSONObject("user")
        val userId = userObj?.optString("id").orEmpty().ifBlank { bodyJson.optString("id") }
        if (accessToken.isBlank() || userId.isBlank()) return null
        val email = userObj?.optString("email").orEmpty().ifBlank { fallbackEmail }
        val confirmedAt = userObj?.optString("email_confirmed_at")
            ?.takeIf { it.isNotBlank() && it != "null" }
            ?: userObj?.optString("confirmed_at")?.takeIf { it.isNotBlank() && it != "null" }
        val expiresAt = bodyJson.optLong("expires_at", 0L).takeIf { it > 0L }
            ?: bodyJson.optLong("expires_in", 0L).takeIf { it > 0L }?.let { (System.currentTimeMillis() / 1000L) + it }
            ?: 0L
        return SupabaseSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            userId = userId,
            email = email,
            emailConfirmedAt = confirmedAt,
            expiresAtEpochSec = expiresAt,
        )
    }

    private fun parseAuthUser(obj: JSONObject): SupabaseAuthUserInfo {
        val meta = obj.optJSONObject("user_metadata")
        return SupabaseAuthUserInfo(
            userId = obj.optString("id"),
            email = obj.optString("email", ""),
            emailConfirmedAt = obj.optString("email_confirmed_at")
                .takeIf { it.isNotBlank() && it != "null" }
                ?: obj.optString("confirmed_at").takeIf { it.isNotBlank() && it != "null" },
            displayName = meta?.optString("display_name")?.takeIf { it.isNotBlank() && it != "null" },
            handle = meta?.optString("handle")?.takeIf { it.isNotBlank() && it != "null" },
        )
    }

    // -------------------------------------------------------------------------
    // PROFILES & SOCIAL GRAPH
    // -------------------------------------------------------------------------
    suspend fun fetchProfiles(accessToken: String): Result<List<SupabaseProfileRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "profiles?select=*&order=created_at.desc"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabaseParsers.parseProfile(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun upsertProfile(
        accessToken: String,
        userId: String,
        displayName: String,
        handle: String,
        bio: String,
        isPrivate: Boolean,
        avatarUrl: String?,
    ): Result<SupabaseProfileRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("id", userId)
                put("display_name", displayName.trim().take(80).ifEmpty { "Studio Creator" })
                put("handle", formatHandle(handle, displayName))
                put("bio", bio.trim().take(300))
                put("is_private", isPrivate)
                if (!avatarUrl.isNullOrBlank()) {
                    put("avatar_url", avatarUrl)
                }
            }
            val request = restBuilder(accessToken, "profiles?on_conflict=id")
                .addHeader("Prefer", "resolution=merge-duplicates,return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(request))
            SupabaseParsers.parseProfile(arr.getJSONObject(0))
        }
    }

    suspend fun touchLastSeen(accessToken: String, userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("last_seen_at", SupabaseParsers.isoNowUtc())
            val req = restBuilder(accessToken, "profiles?id=eq.${enc(userId)}")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            executeRaw(req)
            Unit
        }
    }

    suspend fun fetchFollows(accessToken: String): Result<List<Pair<String, String>>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "follows?select=follower_id,following_id"))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(obj.optString("follower_id") to obj.optString("following_id"))
                }
            }
        }
    }

    suspend fun setFollow(
        accessToken: String,
        followerId: String,
        followingId: String,
        follow: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (follow) {
                val payload = JSONObject()
                    .put("follower_id", followerId)
                    .put("following_id", followingId)
                val req = restBuilder(accessToken, "follows?on_conflict=follower_id,following_id")
                    .addHeader("Prefer", "resolution=ignore-duplicates")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                executeRaw(req)
            } else {
                val req = restBuilder(
                    accessToken,
                    "follows?follower_id=eq.${enc(followerId)}&following_id=eq.${enc(followingId)}"
                ).delete().build()
                executeRaw(req)
            }
            Unit
        }
    }

    suspend fun fetchBlockedIds(accessToken: String, blockerId: String): Result<Set<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "blocked_users?select=blocked_id&blocker_id=eq.${enc(blockerId)}"))
            buildSet {
                for (i in 0 until arr.length()) {
                    add(arr.getJSONObject(i).optString("blocked_id"))
                }
            }
        }
    }

    suspend fun setBlock(
        accessToken: String,
        blockerId: String,
        blockedId: String,
        block: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (block) {
                val payload = JSONObject()
                    .put("blocker_id", blockerId)
                    .put("blocked_id", blockedId)
                val req = restBuilder(accessToken, "blocked_users?on_conflict=blocker_id,blocked_id")
                    .addHeader("Prefer", "resolution=ignore-duplicates")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                executeRaw(req)
            } else {
                val req = restBuilder(
                    accessToken,
                    "blocked_users?blocker_id=eq.${enc(blockerId)}&blocked_id=eq.${enc(blockedId)}"
                ).delete().build()
                executeRaw(req)
            }
            Unit
        }
    }

    // -------------------------------------------------------------------------
    // POSTS, LIKES, COMMENTS & 24H STORIES
    // -------------------------------------------------------------------------
    suspend fun fetchPosts(accessToken: String): Result<List<SupabasePostRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "posts?select=*&order=created_at.desc&limit=50"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabaseParsers.parsePost(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun fetchPostLikes(accessToken: String): Result<List<Pair<String, String>>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "post_likes?select=post_id,user_id"))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(obj.optString("post_id") to obj.optString("user_id"))
                }
            }
        }
    }

    suspend fun fetchPostComments(accessToken: String): Result<List<SupabaseCommentRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "post_comments?select=*&order=created_at.desc&limit=200"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabaseParsers.parseComment(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun createPost(
        accessToken: String,
        authorId: String,
        caption: String,
        tags: List<String>,
        mediaUrl: String?,
        isVideo: Boolean,
        musicTrackId: String,
        musicTitle: String,
        templateName: String?,
        filterStyle: String,
    ): Result<SupabasePostRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("author_id", authorId)
                put("caption", caption.trim().take(1000))
                put("tags", JSONArray(tags))
                if (!mediaUrl.isNullOrBlank()) put("media_url", mediaUrl)
                put("is_video", isVideo)
                put("duration_sec", if (isVideo) 15 else 10)
                put("music_track_id", musicTrackId)
                put("music_title", musicTitle)
                if (!templateName.isNullOrBlank()) put("template_name", templateName)
                put("filter_style", filterStyle)
            }
            val req = restBuilder(accessToken, "posts")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(req))
            SupabaseParsers.parsePost(arr.getJSONObject(0))
        }
    }

    suspend fun setPostLike(
        accessToken: String,
        postId: String,
        userId: String,
        like: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (like) {
                val payload = JSONObject().put("post_id", postId).put("user_id", userId)
                val req = restBuilder(accessToken, "post_likes?on_conflict=post_id,user_id")
                    .addHeader("Prefer", "resolution=ignore-duplicates")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                executeRaw(req)
            } else {
                val req = restBuilder(
                    accessToken,
                    "post_likes?post_id=eq.${enc(postId)}&user_id=eq.${enc(userId)}"
                ).delete().build()
                executeRaw(req)
            }
            Unit
        }
    }

    suspend fun addComment(
        accessToken: String,
        postId: String,
        userId: String,
        body: String,
    ): Result<SupabaseCommentRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("post_id", postId)
                .put("user_id", userId)
                .put("body", body.trim().take(500))
            val req = restBuilder(accessToken, "post_comments")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(req))
            SupabaseParsers.parseComment(arr.getJSONObject(0))
        }
    }

    suspend fun incrementPostShare(accessToken: String, postId: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("target_post_id", postId)
            val req = restBuilder(accessToken, "rpc/increment_post_share")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            executeRaw(req).trim().toIntOrNull() ?: 0
        }
    }

    suspend fun fetchActiveStories(accessToken: String): Result<List<SupabaseStoryRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "stories?select=*&order=created_at.desc&limit=40"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabaseParsers.parseStory(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun createStory(
        accessToken: String,
        userId: String,
        caption: String,
        mediaUrl: String?,
        isVideo: Boolean,
    ): Result<SupabaseStoryRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("user_id", userId)
                if (!mediaUrl.isNullOrBlank()) put("media_url", mediaUrl)
                put("is_video", isVideo)
                put("caption", caption.trim().take(280))
            }
            val req = restBuilder(accessToken, "stories")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(req))
            SupabaseParsers.parseStory(arr.getJSONObject(0))
        }
    }

    suspend fun fetchStoryViews(accessToken: String): Result<List<SupabaseStoryViewRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "story_views?select=*&order=viewed_at.desc&limit=300"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabaseParsers.parseStoryView(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun recordStoryView(
        accessToken: String,
        storyId: String,
        viewerId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("story_id", storyId)
                .put("viewer_id", viewerId)
            val req = restBuilder(accessToken, "story_views?on_conflict=story_id,viewer_id")
                .addHeader("Prefer", "resolution=ignore-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            executeRaw(req)
            Unit
        }
    }

    suspend fun fetchStoryReactions(accessToken: String): Result<List<SupabaseStoryReactionRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "story_reactions?select=*&order=created_at.desc&limit=300"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabaseParsers.parseStoryReaction(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun setStoryReaction(
        accessToken: String,
        storyId: String,
        userId: String,
        emoji: String,
        add: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (add) {
                val payload = JSONObject()
                    .put("story_id", storyId)
                    .put("user_id", userId)
                    .put("emoji", emoji)
                val req = restBuilder(accessToken, "story_reactions?on_conflict=story_id,user_id,emoji")
                    .addHeader("Prefer", "resolution=ignore-duplicates")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                executeRaw(req)
            } else {
                val req = restBuilder(
                    accessToken,
                    "story_reactions?story_id=eq.${enc(storyId)}&user_id=eq.${enc(userId)}&emoji=eq.${enc(emoji)}"
                ).delete().build()
                executeRaw(req)
            }
            Unit
        }
    }

    // -------------------------------------------------------------------------
    // PRIVATE 1-TO-1 WEBRTC CALL SIGNALING & HISTORY
    // -------------------------------------------------------------------------
    suspend fun fetchCallSessions(accessToken: String): Result<List<SupabaseCallSessionRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "call_sessions?select=*&order=created_at.desc&limit=60"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabaseParsers.parseCallSession(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun createCallSession(
        accessToken: String,
        callerId: String,
        calleeId: String,
        isVideo: Boolean,
        offerSdp: String,
    ): Result<SupabaseCallSessionRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("caller_id", callerId)
                .put("callee_id", calleeId)
                .put("is_video", isVideo)
                .put("status", "RINGING")
                .put("offer_sdp", offerSdp)
            val req = restBuilder(accessToken, "call_sessions")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(req))
            SupabaseParsers.parseCallSession(arr.getJSONObject(0))
        }
    }

    suspend fun updateCallSession(
        accessToken: String,
        callId: String,
        status: String,
        answerSdp: String? = null,
        durationSec: Int? = null,
        markStarted: Boolean = false,
        markEnded: Boolean = false,
    ): Result<SupabaseCallSessionRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("status", status)
                if (!answerSdp.isNullOrBlank()) put("answer_sdp", answerSdp)
                if (durationSec != null) put("duration_sec", durationSec.coerceAtLeast(0))
                if (markStarted) put("started_at", SupabaseParsers.isoNowUtc())
                if (markEnded) put("ended_at", SupabaseParsers.isoNowUtc())
            }
            val req = restBuilder(accessToken, "call_sessions?id=eq.${enc(callId)}")
                .addHeader("Prefer", "return=representation")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(req))
            SupabaseParsers.parseCallSession(arr.getJSONObject(0))
        }
    }

    suspend fun sendCallSignal(
        accessToken: String,
        callId: String,
        senderId: String,
        recipientId: String,
        signalType: String,
        payload: JSONObject,
    ): Result<SupabaseCallSignalRow> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject()
                .put("call_id", callId)
                .put("sender_id", senderId)
                .put("recipient_id", recipientId)
                .put("signal_type", signalType)
                .put("payload", payload)
            val req = restBuilder(accessToken, "call_signals")
                .addHeader("Prefer", "return=representation")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(req))
            SupabaseParsers.parseCallSignal(arr.getJSONObject(0))
        }
    }

    suspend fun fetchCallSignals(accessToken: String, callId: String): Result<List<SupabaseCallSignalRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(
                getRest(accessToken, "call_signals?call_id=eq.${enc(callId)}&select=*&order=created_at.asc&limit=100")
            )
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabaseParsers.parseCallSignal(arr.getJSONObject(i)))
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // CONVERSATIONS & REALTIME PRIVATE MESSAGING
    // -------------------------------------------------------------------------
    suspend fun fetchConversationsAndMessages(
        accessToken: String,
        myUserId: String = "",
    ): Result<List<SupabaseConversationBundle>> = withContext(Dispatchers.IO) {
        runCatching {
            val convArr = JSONArray(getRest(accessToken, "conversations?select=*&order=created_at.desc"))
            val partArr = JSONArray(
                getRest(accessToken, "conversation_participants?select=conversation_id,user_id,last_read_at")
            )
            val msgArr = JSONArray(getRest(accessToken, "messages?select=*&order=created_at.asc&limit=300"))

            val partsByConv = mutableMapOf<String, MutableList<String>>()
            val lastReadByConv = mutableMapOf<String, MutableMap<String, String>>()
            for (i in 0 until partArr.length()) {
                val p = partArr.getJSONObject(i)
                val convId = p.optString("conversation_id")
                val uid = p.optString("user_id")
                val lastRead = p.optString("last_read_at")
                partsByConv.getOrPut(convId) { mutableListOf() }.add(uid)
                if (lastRead.isNotBlank() && lastRead != "null") {
                    lastReadByConv.getOrPut(convId) { mutableMapOf() }[uid] = lastRead
                }
            }

            val signedUrlCache = mutableMapOf<String, String>()
            val msgsByConv = mutableMapOf<String, MutableList<SupabaseMessageRow>>()
            for (i in 0 until msgArr.length()) {
                val parsed = SupabaseParsers.parseMessage(msgArr.getJSONObject(i))
                val resolvedUrl = resolveChatMediaUrlIfNeeded(accessToken, parsed.mediaUrl, signedUrlCache)
                val enriched = parsed.copy(
                    mediaUrl = resolvedUrl,
                    storagePath = parsed.mediaUrl?.takeIf { it.startsWith("am-chat-media/") },
                )
                msgsByConv.getOrPut(enriched.conversationId) { mutableListOf() }.add(enriched)
            }

            buildList {
                for (i in 0 until convArr.length()) {
                    val c = convArr.getJSONObject(i)
                    val id = c.optString("id")
                    val messages = msgsByConv[id].orEmpty()
                    val lastReadMap = lastReadByConv[id].orEmpty()
                    val unread = SupabaseParsers.computeUnreadCount(
                        messages = messages,
                        myUserId = myUserId,
                        myLastReadAtIso = lastReadMap[myUserId],
                    )
                    add(
                        SupabaseConversationBundle(
                            id = id,
                            title = c.optString("title", "Studio Chat"),
                            isGroup = c.optBoolean("is_group", false),
                            participantIds = partsByConv[id].orEmpty(),
                            participantLastReadAtIso = lastReadMap,
                            unreadCount = unread,
                            messages = messages,
                        )
                    )
                }
            }
        }
    }

    suspend fun createDirectConversation(
        accessToken: String,
        peerId: String,
        title: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("peer_id", peerId)
                .put("conv_title", title)
            val req = restBuilder(accessToken, "rpc/create_direct_conversation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val raw = executeRaw(req).trim().trim('"')
            require(raw.isNotBlank()) { "Failed to create conversation" }
            raw
        }
    }

    suspend fun createGroupConversation(
        accessToken: String,
        myId: String,
        title: String,
        memberIds: List<String>,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val convPayload = JSONObject()
                .put("title", title.trim().ifEmpty { "Studio Group" })
                .put("is_group", true)
                .put("created_by", myId)
            val convReq = restBuilder(accessToken, "conversations")
                .addHeader("Prefer", "return=representation")
                .post(convPayload.toString().toRequestBody(jsonMediaType))
                .build()
            val convId = JSONArray(executeRaw(convReq)).getJSONObject(0).getString("id")

            val uniqueMembers = (listOf(myId) + memberIds).distinct()
            val participantsPayload = JSONArray().apply {
                uniqueMembers.forEach { uid ->
                    put(JSONObject().put("conversation_id", convId).put("user_id", uid))
                }
            }
            val partReq = restBuilder(accessToken, "conversation_participants")
                .post(participantsPayload.toString().toRequestBody(jsonMediaType))
                .build()
            executeRaw(partReq)
            convId
        }
    }

    suspend fun sendMessage(
        accessToken: String,
        conversationId: String,
        senderId: String,
        body: String,
        isVoice: Boolean,
        voiceDurationSec: Int,
        mediaUrl: String? = null,
        mediaType: String = if (isVoice) "voice" else "text",
    ): Result<SupabaseMessageRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("conversation_id", conversationId)
                put("sender_id", senderId)
                put("body", body.trim().take(2000).ifEmpty { "Message" })
                put("is_voice", isVoice)
                put("voice_duration_sec", voiceDurationSec)
                put("media_type", mediaType)
                if (!mediaUrl.isNullOrBlank()) {
                    put("media_url", mediaUrl)
                }
            }
            val req = restBuilder(accessToken, "messages")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(req))
            SupabaseParsers.parseMessage(arr.getJSONObject(0))
        }
    }

    suspend fun markConversationRead(
        accessToken: String,
        conversationId: String,
        userId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("last_read_at", SupabaseParsers.isoNowUtc())
            val req = restBuilder(
                accessToken,
                "conversation_participants?conversation_id=eq.${enc(conversationId)}&user_id=eq.${enc(userId)}"
            ).patch(payload.toString().toRequestBody(jsonMediaType)).build()
            executeRaw(req)
            Unit
        }
    }

    suspend fun deleteMessage(
        accessToken: String,
        messageId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = restBuilder(accessToken, "messages?id=eq.${enc(messageId)}")
                .delete()
                .build()
            executeRaw(req)
            Unit
        }
    }

    suspend fun deleteChatMediaObject(
        accessToken: String,
        storageRefOrPath: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPath = storageRefOrPath.removePrefix("am-chat-media/").trimStart('/')
            require(cleanPath.isNotBlank()) { "Empty chat storage path" }
            val req = Request.Builder()
                .url("$storageBaseUrl/object/am-chat-media/$cleanPath")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            executeRaw(req)
            Unit
        }
    }

    suspend fun submitReport(
        accessToken: String,
        reporterId: String,
        targetType: String,
        targetId: String,
        targetLabel: String,
        reason: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("reporter_id", reporterId)
                .put("target_type", targetType)
                .put("target_id", targetId)
                .put("target_label", targetLabel)
                .put("reason", reason.trim().take(500))
            val req = restBuilder(accessToken, "reports")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            executeRaw(req)
            Unit
        }
    }

    // -------------------------------------------------------------------------
    // SUPABASE STORAGE MEDIA UPLOAD & SIGNED PRIVATE CHAT URLS
    // -------------------------------------------------------------------------
    suspend fun uploadChatMedia(
        context: Context,
        accessToken: String,
        conversationId: String,
        userId: String,
        uriString: String,
        isVoice: Boolean,
        isVideoHint: Boolean = false,
    ): Result<ChatMediaUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (uriString.startsWith("https://")) {
                return@runCatching ChatMediaUploadResult(storageRef = uriString, signedUrl = uriString)
            }
            val uri = Uri.parse(uriString)
            val detectedMime = context.contentResolver.getType(uri)
            val isActuallyVideo = !isVoice && (
                (detectedMime?.startsWith("video/", ignoreCase = true) == true) ||
                    isVideoHint ||
                    uriString.lowercase().let { it.endsWith(".mp4") || it.endsWith(".mov") || it.endsWith(".webm") }
                )
            val mimeType = when {
                isVoice -> "audio/mp4"
                !detectedMime.isNullOrBlank() -> detectedMime
                isActuallyVideo -> "video/mp4"
                else -> "image/jpeg"
            }
            val maxSize = if (isActuallyVideo) 50 * 1024 * 1024 else 25 * 1024 * 1024
            val bytes = readUriBytes(context, uri, maxBytes = maxSize)
            val ext = when {
                isVoice -> "m4a"
                mimeType.contains("quicktime") -> "mov"
                mimeType.contains("webm") -> "webm"
                mimeType.contains("mp4") || isActuallyVideo -> "mp4"
                mimeType.contains("png") -> "png"
                mimeType.contains("webp") -> "webp"
                else -> "jpg"
            }
            val objectPath = "$conversationId/$userId/${UUID.randomUUID()}.$ext"
            val uploadUrl = "$storageBaseUrl/object/am-chat-media/$objectPath"
            val req = Request.Builder()
                .url(uploadUrl)
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("x-upsert", "true")
                .post(bytes.toRequestBody(mimeType.toMediaType()))
                .build()
            executeRaw(req)

            val signed = createSignedUrl(accessToken, "am-chat-media", objectPath).getOrThrow()
            ChatMediaUploadResult(
                storageRef = "am-chat-media/$objectPath",
                signedUrl = signed,
            )
        }
    }

    suspend fun resolveChatMediaUrl(accessToken: String, storedRefOrUrl: String?): String? = withContext(Dispatchers.IO) {
        resolveChatMediaUrlIfNeeded(accessToken, storedRefOrUrl, mutableMapOf())
    }

    suspend fun createSignedUrl(
        accessToken: String,
        bucket: String,
        objectPath: String,
        expiresInSec: Int = 86_400,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPath = objectPath.removePrefix("$bucket/").trimStart('/')
            val payload = JSONObject().put("expiresIn", expiresInSec)
            val req = Request.Builder()
                .url("$storageBaseUrl/object/sign/$bucket/$cleanPath")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val json = JSONObject(executeRaw(req))
            val rawSigned = json.optString("signedURL").ifBlank { json.optString("signedUrl") }
            require(rawSigned.isNotBlank()) { "Signed URL missing from Supabase Storage response" }
            formatSignedUrl(rawSigned)
        }
    }

    private suspend fun resolveChatMediaUrlIfNeeded(
        accessToken: String,
        storedRefOrUrl: String?,
        cache: MutableMap<String, String>,
    ): String? {
        if (storedRefOrUrl.isNullOrBlank()) return null
        if (storedRefOrUrl.startsWith("https://") || storedRefOrUrl.startsWith("http://") || storedRefOrUrl.startsWith("file://")) {
            return storedRefOrUrl
        }
        if (storedRefOrUrl.startsWith("am-chat-media/")) {
            return cache.getOrPut(storedRefOrUrl) {
                createSignedUrl(accessToken, "am-chat-media", storedRefOrUrl).getOrElse { storedRefOrUrl }
            }
        }
        return storedRefOrUrl
    }

    private fun formatSignedUrl(rawSigned: String): String {
        return when {
            rawSigned.startsWith("http://") || rawSigned.startsWith("https://") -> rawSigned
            rawSigned.startsWith("/storage/v1/") -> "$baseUrl$rawSigned"
            rawSigned.startsWith("/object/") -> "$storageBaseUrl$rawSigned"
            rawSigned.startsWith("/") -> "$storageBaseUrl$rawSigned"
            else -> "$storageBaseUrl/$rawSigned"
        }
    }

    suspend fun uploadMediaFromUri(
        context: Context,
        accessToken: String,
        userId: String,
        bucket: String,
        uriString: String,
        isVideoHint: Boolean,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (uriString.startsWith("https://")) return@runCatching uriString
            val uri = Uri.parse(uriString)
            val detectedMime = context.contentResolver.getType(uri)
            val isActuallyVideo = detectedMime?.startsWith("video/") ?: isVideoHint
            val mimeType = detectedMime ?: if (isActuallyVideo) "video/mp4" else "image/jpeg"
            if (bucket == "am-avatars") {
                require(mimeType.lowercase() in setOf("image/jpeg", "image/jpg", "image/png", "image/webp")) {
                    "Profile picture must be a JPG, PNG, or WebP image."
                }
            }
            val ext = when {
                mimeType.contains("png") -> "png"
                mimeType.contains("webp") -> "webp"
                mimeType.contains("quicktime") -> "mov"
                mimeType.contains("webm") -> "webm"
                mimeType.contains("mp4") || isActuallyVideo -> "mp4"
                else -> "jpg"
            }
            val maxSize = when {
                bucket == "am-avatars" -> 5 * 1024 * 1024
                isActuallyVideo -> 50 * 1024 * 1024
                else -> 25 * 1024 * 1024
            }
            val bytes = readUriBytes(context, uri, maxBytes = maxSize)

            val objectPath = "$userId/${UUID.randomUUID()}.$ext"
            val uploadUrl = "$storageBaseUrl/object/$bucket/$objectPath"
            val req = Request.Builder()
                .url(uploadUrl)
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("x-upsert", "true")
                .post(bytes.toRequestBody(mimeType.toMediaType()))
                .build()
            executeRaw(req)
            "$storageBaseUrl/object/public/$bucket/$objectPath"
        }
    }

    // -------------------------------------------------------------------------
    // MUSIC PLATFORM (TRACKS, PLAYLISTS, FAVORITES, RECENTLY PLAYED, STORAGE)
    // -------------------------------------------------------------------------
    suspend fun fetchMusicTracks(accessToken: String): Result<List<SupabaseMusicTrackRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "music_tracks?select=*&order=created_at.desc&limit=100"))
            buildList {
                for (i in 0 until arr.length()) {
                    add(SupabaseParsers.parseMusicTrack(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun createMusicTrack(
        accessToken: String,
        uploaderId: String,
        title: String,
        artistName: String,
        albumName: String,
        category: String,
        description: String,
        bpm: Int,
        durationSec: Int,
        audioUrl: String,
        artworkUrl: String?,
        audioStoragePath: String?,
        artworkStoragePath: String?,
        licenseType: String,
        isRightsConfirmed: Boolean,
        releaseYear: Int = 2026,
        lyrics: String = "",
    ): Result<SupabaseMusicTrackRow> = withContext(Dispatchers.IO) {
        runCatching {
            require(isRightsConfirmed) { "Creator rights confirmation is required before publishing audio." }
            val cleanLyrics = lyrics.trim().take(4000)
            fun buildPayload(includeLyrics: Boolean) = JSONObject().apply {
                put("uploader_id", uploaderId)
                put("title", title.trim().take(100))
                put("artist_name", artistName.trim().take(80))
                put("album_name", albumName.trim().take(80).ifEmpty { "Singles" })
                put("category", category.trim().take(40))
                put("description", description.trim().take(500))
                put("bpm", bpm.coerceIn(40, 240))
                put("duration_sec", durationSec.coerceIn(1, 3600))
                put("audio_url", audioUrl)
                if (!artworkUrl.isNullOrBlank()) put("artwork_url", artworkUrl)
                if (!audioStoragePath.isNullOrBlank()) put("audio_storage_path", audioStoragePath)
                if (!artworkStoragePath.isNullOrBlank()) put("artwork_storage_path", artworkStoragePath)
                put("license_type", licenseType)
                put("is_rights_confirmed", true)
                put("release_year", releaseYear)
                if (includeLyrics && cleanLyrics.isNotEmpty()) put("lyrics", cleanLyrics)
            }
            val raw = runCatching {
                val req = restBuilder(accessToken, "music_tracks")
                    .addHeader("Prefer", "return=representation")
                    .post(buildPayload(includeLyrics = true).toString().toRequestBody(jsonMediaType))
                    .build()
                executeRaw(req)
            }.getOrElse { err ->
                if (cleanLyrics.isNotEmpty() && err.message?.contains("lyrics", ignoreCase = true) == true) {
                    val req = restBuilder(accessToken, "music_tracks")
                        .addHeader("Prefer", "return=representation")
                        .post(buildPayload(includeLyrics = false).toString().toRequestBody(jsonMediaType))
                        .build()
                    executeRaw(req)
                } else {
                    throw err
                }
            }
            val arr = JSONArray(raw)
            SupabaseParsers.parseMusicTrack(arr.getJSONObject(0))
        }
    }

    suspend fun updateMusicTrack(
        accessToken: String,
        trackId: String,
        title: String,
        artistName: String,
        albumName: String,
        category: String,
        description: String,
        bpm: Int,
        lyrics: String = "",
    ): Result<SupabaseMusicTrackRow> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanLyrics = lyrics.trim().take(4000)
            fun buildPayload(includeLyrics: Boolean) = JSONObject().apply {
                put("title", title.trim().take(100))
                put("artist_name", artistName.trim().take(80))
                put("album_name", albumName.trim().take(80).ifEmpty { "Singles" })
                put("category", category.trim().take(40))
                put("description", description.trim().take(500))
                put("bpm", bpm.coerceIn(40, 240))
                put("is_rights_confirmed", true)
                if (includeLyrics) put("lyrics", cleanLyrics)
                put("updated_at", SupabaseParsers.isoNowUtc())
            }
            val raw = runCatching {
                val req = restBuilder(accessToken, "music_tracks?id=eq.${enc(trackId)}")
                    .addHeader("Prefer", "return=representation")
                    .patch(buildPayload(includeLyrics = true).toString().toRequestBody(jsonMediaType))
                    .build()
                executeRaw(req)
            }.getOrElse { err ->
                if (err.message?.contains("lyrics", ignoreCase = true) == true) {
                    val req = restBuilder(accessToken, "music_tracks?id=eq.${enc(trackId)}")
                        .addHeader("Prefer", "return=representation")
                        .patch(buildPayload(includeLyrics = false).toString().toRequestBody(jsonMediaType))
                        .build()
                    executeRaw(req)
                } else {
                    throw err
                }
            }
            val arr = JSONArray(raw)
            SupabaseParsers.parseMusicTrack(arr.getJSONObject(0))
        }
    }

    suspend fun deleteMusicTrack(accessToken: String, trackId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = restBuilder(accessToken, "music_tracks?id=eq.${enc(trackId)}").delete().build()
            executeRaw(req)
            Unit
        }
    }

    suspend fun incrementMusicPlay(accessToken: String, trackId: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("target_track_id", trackId)
            val req = restBuilder(accessToken, "rpc/increment_music_play")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            executeRaw(req).trim().toIntOrNull() ?: 0
        }
    }

    suspend fun fetchMusicFavorites(accessToken: String, userId: String): Result<Set<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "music_favorites?select=track_id&user_id=eq.${enc(userId)}"))
            buildSet {
                for (i in 0 until arr.length()) {
                    val tid = arr.getJSONObject(i).optString("track_id")
                    if (tid.isNotBlank()) add(tid)
                }
            }
        }
    }

    suspend fun setMusicFavorite(
        accessToken: String,
        userId: String,
        trackId: String,
        isFavorite: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (isFavorite) {
                val payload = JSONObject().put("user_id", userId).put("track_id", trackId)
                val req = restBuilder(accessToken, "music_favorites?on_conflict=user_id,track_id")
                    .addHeader("Prefer", "resolution=ignore-duplicates")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                executeRaw(req)
            } else {
                val req = restBuilder(
                    accessToken,
                    "music_favorites?user_id=eq.${enc(userId)}&track_id=eq.${enc(trackId)}"
                ).delete().build()
                executeRaw(req)
            }
            Unit
        }
    }

    suspend fun fetchRecentlyPlayed(accessToken: String, userId: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(
                getRest(accessToken, "music_recently_played?select=track_id&user_id=eq.${enc(userId)}&order=played_at.desc&limit=40")
            )
            val seen = linkedSetOf<String>()
            for (i in 0 until arr.length()) {
                val tid = arr.getJSONObject(i).optString("track_id")
                if (tid.isNotBlank()) seen.add(tid)
            }
            seen.toList().take(20)
        }
    }

    suspend fun recordRecentlyPlayed(
        accessToken: String,
        userId: String,
        trackId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("user_id", userId)
                .put("track_id", trackId)
                .put("played_at", SupabaseParsers.isoNowUtc())
            val req = restBuilder(accessToken, "music_recently_played")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            executeRaw(req)
            Unit
        }
    }

    suspend fun clearRecentlyPlayed(
        accessToken: String,
        userId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = restBuilder(accessToken, "music_recently_played?user_id=eq.${enc(userId)}")
                .delete()
                .build()
            executeRaw(req)
            Unit
        }
    }

    suspend fun fetchUserSettings(
        accessToken: String,
        userId: String,
    ): Result<SupabaseUserSettingsRow?> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(getRest(accessToken, "user_settings?select=*&user_id=eq.${enc(userId)}&limit=1"))
            if (arr.length() == 0) null else SupabaseParsers.parseUserSettings(arr.getJSONObject(0))
        }
    }

    suspend fun upsertUserSettings(
        accessToken: String,
        userId: String,
        darkTheme: Boolean,
        defaultPlaybackSpeed: Float,
        autoplayNext: Boolean,
        highQualityAudio: Boolean,
        saveListeningHistory: Boolean,
        showOnlineStatus: Boolean,
        notifyLikesComments: Boolean,
        notifyFollowers: Boolean,
        notifyMessagesCalls: Boolean,
    ): Result<SupabaseUserSettingsRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("user_id", userId)
                .put("dark_theme", darkTheme)
                .put("default_playback_speed", defaultPlaybackSpeed.coerceIn(0.75f, 1.5f).toDouble())
                .put("autoplay_next", autoplayNext)
                .put("high_quality_audio", highQualityAudio)
                .put("save_listening_history", saveListeningHistory)
                .put("show_online_status", showOnlineStatus)
                .put("notify_likes_comments", notifyLikesComments)
                .put("notify_followers", notifyFollowers)
                .put("notify_messages_calls", notifyMessagesCalls)
                .put("updated_at", SupabaseParsers.isoNowUtc())
            val req = restBuilder(accessToken, "user_settings?on_conflict=user_id")
                .addHeader("Prefer", "resolution=merge-duplicates,return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(req))
            SupabaseParsers.parseUserSettings(arr.getJSONObject(0))
        }
    }

    suspend fun fetchMusicPlaylists(accessToken: String): Result<List<SupabaseMusicPlaylistRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val plArr = JSONArray(getRest(accessToken, "music_playlists?select=*&order=created_at.desc"))
            val ptArr = JSONArray(
                getRest(accessToken, "music_playlist_tracks?select=playlist_id,track_id,position&order=position.asc,added_at.asc")
            )
            val tracksByPlaylist = mutableMapOf<String, MutableList<String>>()
            for (i in 0 until ptArr.length()) {
                val item = ptArr.getJSONObject(i)
                val pid = item.optString("playlist_id")
                val tid = item.optString("track_id")
                if (pid.isNotBlank() && tid.isNotBlank()) {
                    tracksByPlaylist.getOrPut(pid) { mutableListOf() }.add(tid)
                }
            }
            buildList {
                for (i in 0 until plArr.length()) {
                    val base = SupabaseParsers.parseMusicPlaylist(plArr.getJSONObject(i))
                    add(base.copy(trackIds = tracksByPlaylist[base.id].orEmpty()))
                }
            }
        }
    }

    suspend fun createMusicPlaylist(
        accessToken: String,
        ownerId: String,
        title: String,
        description: String,
    ): Result<SupabaseMusicPlaylistRow> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("owner_id", ownerId)
                .put("title", title.trim().take(80).ifEmpty { "AM Studio Mix" })
                .put("description", description.trim().take(300))
                .put("is_public", false)
            val req = restBuilder(accessToken, "music_playlists")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val arr = JSONArray(executeRaw(req))
            SupabaseParsers.parseMusicPlaylist(arr.getJSONObject(0))
        }
    }

    suspend fun deleteMusicPlaylist(accessToken: String, playlistId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = restBuilder(accessToken, "music_playlists?id=eq.${enc(playlistId)}").delete().build()
            executeRaw(req)
            Unit
        }
    }

    suspend fun setPlaylistTrack(
        accessToken: String,
        playlistId: String,
        trackId: String,
        add: Boolean,
        position: Int = 0,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (add) {
                val payload = JSONObject()
                    .put("playlist_id", playlistId)
                    .put("track_id", trackId)
                    .put("position", position)
                val req = restBuilder(accessToken, "music_playlist_tracks?on_conflict=playlist_id,track_id")
                    .addHeader("Prefer", "resolution=ignore-duplicates")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                executeRaw(req)
            } else {
                val req = restBuilder(
                    accessToken,
                    "music_playlist_tracks?playlist_id=eq.${enc(playlistId)}&track_id=eq.${enc(trackId)}"
                ).delete().build()
                executeRaw(req)
            }
            Unit
        }
    }

    suspend fun uploadMusicAsset(
        context: Context,
        accessToken: String,
        userId: String,
        bucket: String,
        uriString: String,
        isAudio: Boolean,
    ): Result<MusicAssetUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (uriString.startsWith("https://")) {
                return@runCatching MusicAssetUploadResult(storagePath = "", publicUrl = uriString)
            }
            val meta = inspectContentFile(context, uriString)
            val maxSize = if (isAudio) 30 * 1024 * 1024 else 10 * 1024 * 1024
            val uri = Uri.parse(uriString)
            val bytes = readUriBytes(context, uri, maxBytes = maxSize)
            val rawMime = meta.mimeType?.lowercase()
            val ext = when {
                isAudio && (rawMime?.contains("wav") == true || meta.fileName?.endsWith(".wav", true) == true) -> "wav"
                isAudio && (rawMime?.contains("mp4") == true || rawMime?.contains("m4a") == true || meta.fileName?.endsWith(".m4a", true) == true) -> "m4a"
                isAudio && (rawMime?.contains("ogg") == true || meta.fileName?.endsWith(".ogg", true) == true) -> "ogg"
                isAudio && (rawMime?.contains("flac") == true || meta.fileName?.endsWith(".flac", true) == true) -> "flac"
                isAudio && (rawMime?.contains("aac") == true || meta.fileName?.endsWith(".aac", true) == true) -> "aac"
                isAudio -> "mp3"
                rawMime?.contains("png") == true -> "png"
                rawMime?.contains("webp") == true -> "webp"
                else -> "jpg"
            }
            val contentType = rawMime ?: if (isAudio) "audio/mpeg" else "image/jpeg"
            val objectPath = "$userId/${UUID.randomUUID()}.$ext"
            val uploadUrl = "$storageBaseUrl/object/$bucket/$objectPath"
            val req = Request.Builder()
                .url(uploadUrl)
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("x-upsert", "true")
                .post(bytes.toRequestBody(contentType.toMediaType()))
                .build()
            executeRaw(req)
            MusicAssetUploadResult(
                storagePath = objectPath,
                publicUrl = "$storageBaseUrl/object/public/$bucket/$objectPath",
            )
        }
    }

    suspend fun deleteStorageObject(
        accessToken: String,
        bucket: String,
        objectPath: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = objectPath.removePrefix("$bucket/").trimStart('/')
            if (clean.isBlank()) return@runCatching
            val req = Request.Builder()
                .url("$storageBaseUrl/object/$bucket/$clean")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            executeRaw(req)
            Unit
        }
    }

    fun inspectContentFile(context: Context, uriString: String): ContentFileMetadata {
        val uri = Uri.parse(uriString)
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val f = File(uri.path!!)
            return ContentFileMetadata(
                fileName = f.name,
                mimeType = context.contentResolver.getType(uri),
                sizeBytes = if (f.exists()) f.length() else -1L,
            )
        }
        var name: String? = null
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        }
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        return ContentFileMetadata(fileName = name, mimeType = mime, sizeBytes = size)
    }

    private fun readUriBytes(context: Context, uri: Uri, maxBytes: Int): ByteArray {
        val stream = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            File(uri.path!!).inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        } ?: error("Unable to read selected media file")

        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                require(total <= maxBytes) { "Media exceeds ${maxBytes / (1024 * 1024)} MB upload limit" }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        }
    }

    // -------------------------------------------------------------------------
    // HELPERS
    // -------------------------------------------------------------------------
    internal fun getRest(accessToken: String, path: String): String {
        val req = restBuilder(accessToken, path).get().build()
        return executeRaw(req)
    }

    internal fun restBuilder(accessToken: String, path: String): Request.Builder {
        return Request.Builder()
            .url("$restBaseUrl/$path")
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Content-Type", "application/json")
    }

    internal fun executeRaw(request: Request): String {
        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val parsedErr = runCatching {
                    val obj = JSONObject(raw)
                    obj.optString("msg")
                        .ifBlank { obj.optString("error_description") }
                        .ifBlank { obj.optString("message") }
                        .ifBlank { obj.optString("error") }
                }.getOrNull()
                throw IllegalStateException(
                    AuthValidator.mapFriendlyAuthError(parsedErr)
                        .takeIf { !parsedErr.isNullOrBlank() }
                        ?: "Supabase error (${response.code})"
                )
            }
            return raw
        }
    }

    private fun formatHandle(raw: String, fallbackName: String): String =
        AuthValidator.normalizeHandle(raw, fallbackName)

    internal fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    companion object {
        const val AUTH_REDIRECT_URI = "amstudio://auth-callback"
    }
}
