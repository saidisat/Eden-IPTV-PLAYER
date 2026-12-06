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

const val DEFAULT_STREAM_USER_AGENT = "VLC/3.0.20 LibVLC/3.0.20"

enum class AppThemeColor(val label: String) {
    RED("Red"),
    BLUE("Blue"),
    GREEN("Green")
}

enum class PlayerEngine(val label: String) {
    EXOPLAYER("ExoPlayer"),
    VLC("VLC Intégré")
}

enum class BufferPreset(val label: String, val minBufferMs: Int, val maxBufferMs: Int) {
    FAST_ZAP("Fast Channel Switch", 5_000, 15_000),
    BALANCED("Balanced (Recommended)", 15_000, 50_000),
    HIGH_STABILITY("High Stability", 30_000, 90_000)
}

data class UserSettings(
    val darkTheme: Boolean = true,
    val themeColor: AppThemeColor = AppThemeColor.RED,
    val playerEngine: PlayerEngine = PlayerEngine.EXOPLAYER,
    val preferredXtreamOutput: String = "ts",
    val defaultUserAgent: String = DEFAULT_STREAM_USER_AGENT,
    val bufferPreset: BufferPreset = BufferPreset.BALANCED,
    val autoPlayNextEpisode: Boolean = true
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val THEME_COLOR = stringPreferencesKey("theme_color")
        val PLAYER_ENGINE = stringPreferencesKey("player_engine")
        val XTREAM_OUTPUT = stringPreferencesKey("xtream_output")
        val USER_AGENT = stringPreferencesKey("user_agent")
        val BUFFER_PRESET = stringPreferencesKey("buffer_preset")
        val AUTO_NEXT_EPISODE = booleanPreferencesKey("auto_next_episode")
    }

    val settingsFlow: Flow<UserSettings> = context.edenDataStore.data.map { prefs ->
        val bufferName = prefs[Keys.BUFFER_PRESET] ?: BufferPreset.BALANCED.name
        val bufferPreset = runCatching { BufferPreset.valueOf(bufferName) }
            .getOrDefault(BufferPreset.BALANCED)

        val themeName = prefs[Keys.THEME_COLOR] ?: AppThemeColor.RED.name
        val themeColor = runCatching { AppThemeColor.valueOf(themeName) }
            .getOrDefault(AppThemeColor.RED)

        val engineName = prefs[Keys.PLAYER_ENGINE] ?: PlayerEngine.EXOPLAYER.name
        val playerEngine = runCatching { PlayerEngine.valueOf(engineName) }
            .getOrDefault(PlayerEngine.EXOPLAYER)

        val savedUa = prefs[Keys.USER_AGENT]
        val resolvedUa = if (savedUa.isNullOrBlank() || savedUa.startsWith("EDEN-IPTV", ignoreCase = true)) {
            DEFAULT_STREAM_USER_AGENT
        } else {
            savedUa
        }

        UserSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            themeColor = themeColor,
            playerEngine = playerEngine,
            preferredXtreamOutput = prefs[Keys.XTREAM_OUTPUT] ?: "ts",
            defaultUserAgent = resolvedUa,
            bufferPreset = bufferPreset,
            autoPlayNextEpisode = prefs[Keys.AUTO_NEXT_EPISODE] ?: true
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.edenDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setThemeColor(color: AppThemeColor) {
        context.edenDataStore.edit { it[Keys.THEME_COLOR] = color.name }
    }

    suspend fun setPlayerEngine(engine: PlayerEngine) {
        context.edenDataStore.edit { it[Keys.PLAYER_ENGINE] = engine.name }
    }

    suspend fun setPreferredXtreamOutput(format: String) {
        context.edenDataStore.edit { it[Keys.XTREAM_OUTPUT] = format }
    }

    suspend fun setDefaultUserAgent(userAgent: String) {
        context.edenDataStore.edit {
            it[Keys.USER_AGENT] = userAgent.ifBlank { DEFAULT_STREAM_USER_AGENT }
        }
    }

    suspend fun setBufferPreset(preset: BufferPreset) {
        context.edenDataStore.edit { it[Keys.BUFFER_PRESET] = preset.name }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.edenDataStore.edit { it[Keys.AUTO_NEXT_EPISODE] = enabled }
    }
}
