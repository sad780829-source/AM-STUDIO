package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.UserSettings
import kotlinx.coroutines.flow.first

private val Context.userSettingsDataStore by preferencesDataStore(name = "am_studio_user_settings")

class UserSettingsStore(private val context: Context) {

    private val keyDarkTheme = booleanPreferencesKey("dark_theme")
    private val keyDefaultSpeed = floatPreferencesKey("default_playback_speed")
    private val keyAutoplayNext = booleanPreferencesKey("autoplay_next")
    private val keyHighQualityAudio = booleanPreferencesKey("high_quality_audio")
    private val keySaveHistory = booleanPreferencesKey("save_listening_history")
    private val keyShowOnlineStatus = booleanPreferencesKey("show_online_status")
    private val keyNotifyLikes = booleanPreferencesKey("notify_likes_comments")
    private val keyNotifyFollowers = booleanPreferencesKey("notify_followers")
    private val keyNotifyMessages = booleanPreferencesKey("notify_messages_calls")

    suspend fun readSettings(): UserSettings {
        val prefs = context.userSettingsDataStore.data.first()
        return UserSettings(
            darkTheme = prefs[keyDarkTheme] ?: true,
            defaultPlaybackSpeed = (prefs[keyDefaultSpeed] ?: 1.0f).coerceIn(0.75f, 1.5f),
            autoplayNext = prefs[keyAutoplayNext] ?: true,
            highQualityAudio = prefs[keyHighQualityAudio] ?: true,
            saveListeningHistory = prefs[keySaveHistory] ?: true,
            showOnlineStatus = prefs[keyShowOnlineStatus] ?: true,
            notifyLikesComments = prefs[keyNotifyLikes] ?: true,
            notifyFollowers = prefs[keyNotifyFollowers] ?: true,
            notifyMessagesCalls = prefs[keyNotifyMessages] ?: true,
        )
    }

    suspend fun saveSettings(settings: UserSettings) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[keyDarkTheme] = settings.darkTheme
            prefs[keyDefaultSpeed] = settings.defaultPlaybackSpeed.coerceIn(0.75f, 1.5f)
            prefs[keyAutoplayNext] = settings.autoplayNext
            prefs[keyHighQualityAudio] = settings.highQualityAudio
            prefs[keySaveHistory] = settings.saveListeningHistory
            prefs[keyShowOnlineStatus] = settings.showOnlineStatus
            prefs[keyNotifyLikes] = settings.notifyLikesComments
            prefs[keyNotifyFollowers] = settings.notifyFollowers
            prefs[keyNotifyMessages] = settings.notifyMessagesCalls
        }
    }
}
