package com.example.data.supabase

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.supabaseDataStore by preferencesDataStore(name = "am_studio_supabase_session")

data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val emailConfirmedAt: String? = null,
    val expiresAtEpochSec: Long = 0L,
) {
    val isEmailVerified: Boolean
        get() = !emailConfirmedAt.isNullOrBlank()
}

class SupabaseSessionStore(private val context: Context) {

    private val keyAccessToken = stringPreferencesKey("access_token")
    private val keyRefreshToken = stringPreferencesKey("refresh_token")
    private val keyUserId = stringPreferencesKey("user_id")
    private val keyEmail = stringPreferencesKey("email")
    private val keyEmailConfirmedAt = stringPreferencesKey("email_confirmed_at")
    private val keyExpiresAt = longPreferencesKey("expires_at_epoch_sec")
    private val keyRememberSession = booleanPreferencesKey("remember_session")

    suspend fun isRememberSessionEnabled(): Boolean {
        val prefs = context.supabaseDataStore.data.first()
        return prefs[keyRememberSession] ?: true
    }

    suspend fun setRememberSession(remember: Boolean) {
        context.supabaseDataStore.edit { prefs ->
            prefs[keyRememberSession] = remember
            if (!remember) {
                prefs.remove(keyAccessToken)
                prefs.remove(keyRefreshToken)
                prefs.remove(keyUserId)
                prefs.remove(keyEmail)
                prefs.remove(keyEmailConfirmedAt)
                prefs.remove(keyExpiresAt)
            }
        }
    }

    suspend fun saveSession(session: SupabaseSession, remember: Boolean = true) {
        context.supabaseDataStore.edit { prefs ->
            prefs[keyRememberSession] = remember
            if (remember) {
                prefs[keyAccessToken] = session.accessToken
                prefs[keyRefreshToken] = session.refreshToken
                prefs[keyUserId] = session.userId
                prefs[keyEmail] = session.email
                if (!session.emailConfirmedAt.isNullOrBlank()) {
                    prefs[keyEmailConfirmedAt] = session.emailConfirmedAt
                } else {
                    prefs.remove(keyEmailConfirmedAt)
                }
                prefs[keyExpiresAt] = session.expiresAtEpochSec
            } else {
                prefs.remove(keyAccessToken)
                prefs.remove(keyRefreshToken)
                prefs.remove(keyUserId)
                prefs.remove(keyEmail)
                prefs.remove(keyEmailConfirmedAt)
                prefs.remove(keyExpiresAt)
            }
        }
    }

    suspend fun readSession(): SupabaseSession? {
        val prefs = context.supabaseDataStore.data.first()
        val remember = prefs[keyRememberSession] ?: true
        if (!remember) return null
        val accessToken = prefs[keyAccessToken] ?: return null
        val refreshToken = prefs[keyRefreshToken].orEmpty()
        val userId = prefs[keyUserId] ?: return null
        val email = prefs[keyEmail].orEmpty()
        if (accessToken.isBlank() || userId.isBlank()) return null
        return SupabaseSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            userId = userId,
            email = email,
            emailConfirmedAt = prefs[keyEmailConfirmedAt],
            expiresAtEpochSec = prefs[keyExpiresAt] ?: 0L,
        )
    }

    suspend fun clear(preserveRememberChoice: Boolean = true) {
        context.supabaseDataStore.edit { prefs ->
            val remember = prefs[keyRememberSession] ?: true
            prefs.clear()
            if (preserveRememberChoice) {
                prefs[keyRememberSession] = remember
            }
        }
    }
}
