package com.example.data.supabase

import com.example.BuildConfig

data class ValidatedSupabaseConfig(
    val url: String,
    val clientKey: String,
    val keyKind: String,
    val isConfigured: Boolean,
    val rejectionReason: String? = null,
)

object SupabaseConfigParser {

    private val serviceRoleRegex = Regex("\"role\"\\s*:\\s*\"service_role\"", RegexOption.IGNORE_CASE)

    fun parse(rawUrl: String, rawPublishableKey: String, rawAnonKey: String): ValidatedSupabaseConfig {
        val cleanUrl = rawUrl.trim().trimEnd('/')
        val publishable = rawPublishableKey.trim()
        val anon = rawAnonKey.trim()

        val candidateKey: String
        val keyKind: String
        when {
            !isPlaceholder(publishable) && publishable.isNotEmpty() -> {
                candidateKey = publishable
                keyKind = if (publishable.startsWith("sb_publishable_")) "Publishable Key" else "Client Key"
            }
            !isPlaceholder(anon) && anon.isNotEmpty() -> {
                candidateKey = anon
                keyKind = "Anon Key"
            }
            else -> {
                candidateKey = ""
                keyKind = "Not Configured"
            }
        }

        if (cleanUrl.isEmpty() || isPlaceholder(cleanUrl)) {
            return ValidatedSupabaseConfig(
                url = cleanUrl,
                clientKey = "",
                keyKind = keyKind,
                isConfigured = false,
                rejectionReason = "SUPABASE_URL is not configured in AI Studio Secrets.",
            )
        }

        if (!cleanUrl.startsWith("https://")) {
            return ValidatedSupabaseConfig(
                url = cleanUrl,
                clientKey = "",
                keyKind = keyKind,
                isConfigured = false,
                rejectionReason = "SUPABASE_URL must use https://.",
            )
        }

        if (candidateKey.isEmpty()) {
            return ValidatedSupabaseConfig(
                url = cleanUrl,
                clientKey = "",
                keyKind = "Not Configured",
                isConfigured = false,
                rejectionReason = "SUPABASE_PUBLISHABLE_KEY (or SUPABASE_ANON_KEY) is not set in AI Studio Secrets.",
            )
        }

        if (isSecretKey(candidateKey)) {
            return ValidatedSupabaseConfig(
                url = cleanUrl,
                clientKey = "",
                keyKind = "Rejected Secret Key",
                isConfigured = false,
                rejectionReason = "Secret / service_role keys are blocked on Android clients. Use your Publishable Key instead.",
            )
        }

        if (candidateKey.length < 16) {
            return ValidatedSupabaseConfig(
                url = cleanUrl,
                clientKey = "",
                keyKind = keyKind,
                isConfigured = false,
                rejectionReason = "Supabase Publishable Key appears incomplete.",
            )
        }

        return ValidatedSupabaseConfig(
            url = cleanUrl,
            clientKey = candidateKey,
            keyKind = keyKind,
            isConfigured = true,
            rejectionReason = null,
        )
    }

    fun isSecretKey(key: String): Boolean {
        val trimmed = key.trim()
        if (trimmed.startsWith("sb_secret_", ignoreCase = true)) return true
        if (trimmed.contains("service_role", ignoreCase = true)) return true
        val parts = trimmed.split(".")
        if (parts.size == 3 && parts[0].startsWith("eyJ")) {
            val decoded = runCatching { decodeBase64Url(parts[1]) }.getOrNull().orEmpty()
            if (serviceRoleRegex.containsMatchIn(decoded)) return true
        }
        return false
    }

    private fun decodeBase64Url(input: String): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        var buffer = 0
        var bitsLeft = 0
        val bytes = ArrayList<Byte>(input.length * 3 / 4)
        for (ch in input) {
            if (ch == '=') break
            val val6 = alphabet.indexOf(ch)
            if (val6 < 0) continue
            buffer = (buffer shl 6) or val6
            bitsLeft += 6
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                bytes.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return String(bytes.toByteArray(), Charsets.UTF_8)
    }

    private fun isPlaceholder(value: String): Boolean {
        if (value.isBlank()) return true
        return value.contains("YOUR_PROJECT_ID", ignoreCase = true) ||
            value.contains("YOUR_SUPABASE_URL", ignoreCase = true) ||
            value.contains("YOUR_SUPABASE_PUBLISHABLE_KEY", ignoreCase = true) ||
            value.contains("YOUR_SUPABASE_ANON_KEY", ignoreCase = true)
    }
}

object SupabaseConfig {
    private val validated: ValidatedSupabaseConfig
        get() = SupabaseConfigParser.parse(
            rawUrl = BuildConfig.SUPABASE_URL,
            rawPublishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
            rawAnonKey = BuildConfig.SUPABASE_ANON_KEY,
        )

    val url: String
        get() = validated.url

    val clientKey: String
        get() = validated.clientKey

    val keyKind: String
        get() = validated.keyKind

    val rejectionReason: String?
        get() = validated.rejectionReason

    val isConfigured: Boolean
        get() = validated.isConfigured

    val authBaseUrl: String
        get() = "$url/auth/v1"

    val restBaseUrl: String
        get() = "$url/rest/v1"

    val storageBaseUrl: String
        get() = "$url/storage/v1"

    val realtimeWebSocketUrl: String
        get() {
            val wsHost = url.removePrefix("https://").removePrefix("http://")
            return "wss://$wsHost/realtime/v1/websocket?apikey=$clientKey&vsn=1.0.0"
        }
}
