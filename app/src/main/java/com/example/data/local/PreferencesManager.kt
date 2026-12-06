package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.edenDataStore: DataStore<Preferences> by preferencesDataStore(name = "eden_settings")

enum class BufferPreset(val label: String, val minBufferMs: Int, val maxBufferMs: Int) {
    FAST_ZAP("Fast Channel Switch", 5_000, 15_000),
    BALANCED("Balanced (Recommended)", 15_000, 50_000),
    HIGH_STABILITY("High Stability", 30_000, 90_000)
}

data class UserSettings(
    val darkTheme: Boolean = true,
    val preferredXtreamOutput: String = "m3u8",
    val defaultUserAgent: String = "EDEN-IPTV/1.0 (Android)",
    val bufferPreset: BufferPreset = BufferPreset.BALANCED,
    val autoPlayNextEpisode: Boolean = true
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val XTREAM_OUTPUT = stringPreferencesKey("xtream_output")
        val USER_AGENT = stringPreferencesKey("user_agent")
        val BUFFER_PRESET = stringPreferencesKey("buffer_preset")
        val AUTO_NEXT_EPISODE = booleanPreferencesKey("auto_next_episode")
    }

    val settingsFlow: Flow<UserSettings> = context.edenDataStore.data.map { prefs ->
        val bufferName = prefs[Keys.BUFFER_PRESET] ?: BufferPreset.BALANCED.name
        val bufferPreset = runCatching { BufferPreset.valueOf(bufferName) }
            .getOrDefault(BufferPreset.BALANCED)

        UserSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            preferredXtreamOutput = prefs[Keys.XTREAM_OUTPUT] ?: "m3u8",
            defaultUserAgent = prefs[Keys.USER_AGENT] ?: "EDEN-IPTV/1.0 (Android)",
            bufferPreset = bufferPreset,
            autoPlayNextEpisode = prefs[Keys.AUTO_NEXT_EPISODE] ?: true
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.edenDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setPreferredXtreamOutput(format: String) {
        context.edenDataStore.edit { it[Keys.XTREAM_OUTPUT] = format }
    }

    suspend fun setDefaultUserAgent(userAgent: String) {
        context.edenDataStore.edit {
            it[Keys.USER_AGENT] = userAgent.ifBlank { "EDEN-IPTV/1.0 (Android)" }
        }
    }

    suspend fun setBufferPreset(preset: BufferPreset) {
        context.edenDataStore.edit { it[Keys.BUFFER_PRESET] = preset.name }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.edenDataStore.edit { it[Keys.AUTO_NEXT_EPISODE] = enabled }
    }
}
