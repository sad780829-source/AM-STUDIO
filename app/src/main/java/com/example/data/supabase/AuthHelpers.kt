package com.example.data.supabase

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.net.URLDecoder
import java.util.UUID

sealed interface ParsedAuthDeepLink {
    data class SessionTokens(
        val accessToken: String,
        val refreshToken: String,
        val type: String,
        val expiresAtEpochSec: Long = 0L,
    ) : ParsedAuthDeepLink

    data class OtpTokenHash(
        val tokenHash: String,
        val type: String,
    ) : ParsedAuthDeepLink

    data class Error(val message: String) : ParsedAuthDeepLink

    data object None : ParsedAuthDeepLink
}

object AuthDeepLinkBus {
    private val _links = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val links: SharedFlow<String> = _links.asSharedFlow()

    fun emit(uriString: String) {
        _links.tryEmit(uriString)
    }
}

object AuthDeepLinkParser {
    fun parse(uriString: String?): ParsedAuthDeepLink {
        if (uriString.isNullOrBlank()) return ParsedAuthDeepLink.None
        val trimmed = uriString.trim()
        if (!trimmed.startsWith("amstudio://auth-callback", ignoreCase = true) &&
            !trimmed.contains("access_token=") &&
            !trimmed.contains("token_hash=") &&
            !trimmed.contains("error_description=")
        ) {
            return ParsedAuthDeepLink.None
        }

        val queryPart = trimmed.substringAfter("?", "").substringBefore("#")
        val fragmentPart = trimmed.substringAfter("#", "")
        val params = linkedMapOf<String, String>()
        listOf(queryPart, fragmentPart).filter { it.isNotBlank() }.forEach { section ->
            section.split("&").forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    val key = decodeParam(pair.substring(0, idx))
                    val value = decodeParam(pair.substring(idx + 1))
                    if (key.isNotBlank()) params[key] = value
                }
            }
        }

        val err = params["error_description"] ?: params["error"]
        if (!err.isNullOrBlank()) {
            return ParsedAuthDeepLink.Error(err)
        }

        val accessToken = params["access_token"].orEmpty()
        val refreshToken = params["refresh_token"].orEmpty()
        val type = params["type"].orEmpty().lowercase()
        val expiresAt = params["expires_at"]?.toLongOrNull() ?: 0L
        if (accessToken.isNotBlank()) {
            return ParsedAuthDeepLink.SessionTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                type = type,
                expiresAtEpochSec = expiresAt,
            )
        }

        val tokenHash = params["token_hash"].orEmpty()
        if (tokenHash.isNotBlank()) {
            return ParsedAuthDeepLink.OtpTokenHash(
                tokenHash = tokenHash,
                type = type.ifBlank { "signup" },
            )
        }

        return ParsedAuthDeepLink.None
    }

    private fun decodeParam(raw: String): String {
        return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
    }
}

object AuthValidator {
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val handleBodyRegex = Regex("^[a-z0-9._]{2,39}$")

    fun validateEmail(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return "Email address is required."
        if (clean.length > 254 || !emailRegex.matches(clean)) {
            return "Enter a valid email address."
        }
        return null
    }

    fun validatePassword(password: String, confirmPassword: String? = null): String? {
        if (password.length < 6) return "Password must be at least 6 characters."
        if (password.length > 128) return "Password must be 128 characters or fewer."
        if (confirmPassword != null && password != confirmPassword) {
            return "Passwords do not match."
        }
        return null
    }

    fun validateDisplayName(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return "Display name is required."
        if (clean.length > 80) return "Display name must be 80 characters or fewer."
        return null
    }

    fun validateHandle(raw: String): String? {
        val clean = raw.trim().removePrefix("@").lowercase()
        if (clean.isEmpty()) return "Username is required."
        if (!handleBodyRegex.matches(clean)) {
            return "Username must be 2-39 characters using letters, numbers, dots, or underscores."
        }
        return null
    }

    fun validateBio(raw: String): String? {
        if (raw.trim().length > 300) return "Bio must be 300 characters or fewer."
        return null
    }

    fun normalizeHandle(raw: String, fallbackName: String = "creator"): String {
        val cleaned = raw.trim()
            .removePrefix("@")
            .replace(" ", ".")
            .lowercase()
            .replace(Regex("[^a-z0-9._]"), "")
        val fallback = fallbackName.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9._]"), ".")
            .trim('.')
            .ifBlank { "creator_${UUID.randomUUID().toString().take(4)}" }
        val body = (cleaned.ifBlank { fallback }).take(39)
        return if (body.length < 2) "@creator_${UUID.randomUUID().toString().take(4)}" else "@$body"
    }

    fun isEmailNotConfirmedError(message: String?): Boolean {
        if (message.isNullOrBlank()) return false
        val lower = message.lowercase()
        return lower.contains("email not confirmed") ||
            lower.contains("email_not_confirmed") ||
            lower.contains("not confirmed") ||
            lower.contains("verify your email")
    }

    fun mapFriendlyAuthError(rawMessage: String?): String {
        val msg = rawMessage?.trim().orEmpty()
        if (msg.isBlank()) return "Authentication failed. Please try again."
        val lower = msg.lowercase()
        return when {
            lower.contains("invalid login credentials") ->
                "Incorrect email or password."
            isEmailNotConfirmedError(msg) ->
                "Please verify your email before signing in. You can enter your verification code or resend the email below."
            lower.contains("user already registered") || lower.contains("already been registered") ->
                "An account with this email already exists. Try signing in or resetting your password."
            lower.contains("duplicate key") && lower.contains("handle") ->
                "That username is already taken. Please choose another."
            lower.contains("rate limit") || lower.contains("over_email_send_rate_limit") ->
                "Too many requests. Wait a moment before trying again."
            lower.contains("token has expired") || lower.contains("otp_expired") ->
                "Verification code expired or invalid. Request a new code."
            else -> msg
        }
    }
}
