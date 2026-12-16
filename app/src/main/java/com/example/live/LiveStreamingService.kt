package com.example.live

import com.example.BuildConfig
import com.example.data.supabase.SupabaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

object LiveKitEndpointResolver {
    fun resolveTokenEndpoint(
        configuredEndpoint: String = BuildConfig.LIVEKIT_TOKEN_ENDPOINT,
        supabaseUrl: String = SupabaseConfig.url,
    ): String {
        val clean = configuredEndpoint.trim()
        if (clean.startsWith("https://") && !clean.contains("YOUR_LIVEKIT")) {
            return clean
        }
        return if (supabaseUrl.startsWith("https://")) {
            "$supabaseUrl/functions/v1/livekit-token"
        } else {
            ""
        }
    }

    fun resolvePaymentEndpoint(
        configuredEndpoint: String = BuildConfig.PAYMENT_PROCESSOR_ENDPOINT,
        supabaseUrl: String = SupabaseConfig.url,
    ): String {
        val clean = configuredEndpoint.trim()
        if (clean.startsWith("https://") && !clean.contains("YOUR_PAYMENT")) {
            return clean
        }
        return if (supabaseUrl.startsWith("https://")) {
            "$supabaseUrl/functions/v1/payment-processor"
        } else {
            ""
        }
    }

    fun resolveLiveKitWsUrl(configuredUrl: String = BuildConfig.LIVEKIT_URL): String {
        val clean = configuredUrl.trim()
        return if (clean.startsWith("wss://") && !clean.contains("YOUR_LIVEKIT")) clean else ""
    }
}

data class LiveStreamTokenResponse(
    val livekitUrl: String,
    val roomName: String,
    val role: String,
    val hasValidToken: Boolean,
    val statusDetail: String,
)

class LiveStreamingService(
    private val httpClient: OkHttpClient,
    private val tokenEndpointProvider: () -> String = { LiveKitEndpointResolver.resolveTokenEndpoint() },
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun requestStreamAccessToken(
        accessToken: String,
        streamId: String,
        roomName: String,
    ): LiveStreamTokenResponse = withContext(Dispatchers.IO) {
        val endpoint = tokenEndpointProvider()
        if (endpoint.isBlank() || accessToken.isBlank()) {
            return@withContext LiveStreamTokenResponse(
                livekitUrl = LiveKitEndpointResolver.resolveLiveKitWsUrl(),
                roomName = roomName,
                role = "viewer",
                hasValidToken = false,
                statusDetail = "LiveKit Edge Function endpoint not configured; using Supabase Realtime chat & viewer presence.",
            )
        }

        val bodyJson = JSONObject()
            .put("stream_id", streamId)
            .put("room_name", roomName)
            .toString()

        val req = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toRequestBody(jsonMedia))
            .build()

        runCatching {
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (res.isSuccessful && json != null && json.optString("token").isNotBlank()) {
                    LiveStreamTokenResponse(
                        livekitUrl = json.optString("livekit_url"),
                        roomName = json.optString("room_name", roomName),
                        role = json.optString("role", "viewer"),
                        hasValidToken = true,
                        statusDetail = "Server-signed LiveKit token active (${json.optString("role")}).",
                    )
                } else {
                    val err = json?.optString("error").orEmpty().ifBlank { "HTTP ${res.code}" }
                    LiveStreamTokenResponse(
                        livekitUrl = LiveKitEndpointResolver.resolveLiveKitWsUrl(),
                        roomName = roomName,
                        role = "viewer",
                        hasValidToken = false,
                        statusDetail = "LiveKit media server pending secret setup: $err",
                    )
                }
            }
        }.getOrElse { ex ->
            LiveStreamTokenResponse(
                livekitUrl = LiveKitEndpointResolver.resolveLiveKitWsUrl(),
                roomName = roomName,
                role = "viewer",
                hasValidToken = false,
                statusDetail = "LiveKit token unavailable (${ex.message ?: "network error"}).",
            )
        }
    }
}
