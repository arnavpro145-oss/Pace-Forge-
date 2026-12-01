package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.MapEnginePreference
import com.example.domain.MapVisualStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.paceForgeDataStore by preferencesDataStore(name = "paceforge_settings")

data class AppSettings(
    val mapStyle: MapVisualStyle = MapVisualStyle.DARK_ATHLETIC,
    val mapEngine: MapEnginePreference = MapEnginePreference.AUTO,
    val audioCuesEnabled: Boolean = true,
    val aiAssistantEnabled: Boolean = true,
    val screenWakeLockEnabled: Boolean = true
)

class UserPreferencesStore(private val context: Context) {
    private object Keys {
        val MAP_STYLE = stringPreferencesKey("map_style")
        val MAP_ENGINE = stringPreferencesKey("map_engine")
        val AUDIO_CUES_ENABLED = booleanPreferencesKey("audio_cues_enabled")
        val AI_ASSISTANT_ENABLED = booleanPreferencesKey("ai_assistant_enabled")
        val SCREEN_WAKE_LOCK = booleanPreferencesKey("screen_wake_lock")
    }

    val settingsFlow: Flow<AppSettings> = context.paceForgeDataStore.data.map { prefs ->
        AppSettings(
            mapStyle = MapVisualStyle.fromRaw(prefs[Keys.MAP_STYLE]),
            mapEngine = MapEnginePreference.fromRaw(prefs[Keys.MAP_ENGINE]),
            audioCuesEnabled = prefs[Keys.AUDIO_CUES_ENABLED] ?: true,
            aiAssistantEnabled = prefs[Keys.AI_ASSISTANT_ENABLED] ?: true,
            screenWakeLockEnabled = prefs[Keys.SCREEN_WAKE_LOCK] ?: true
        )
    }

    suspend fun setMapStyle(style: MapVisualStyle) {
        context.paceForgeDataStore.edit { it[Keys.MAP_STYLE] = style.name }
    }

    suspend fun setMapEngine(engine: MapEnginePreference) {
        context.paceForgeDataStore.edit { it[Keys.MAP_ENGINE] = engine.name }
    }

    suspend fun setAudioCuesEnabled(enabled: Boolean) {
        context.paceForgeDataStore.edit { it[Keys.AUDIO_CUES_ENABLED] = enabled }
    }

    suspend fun setAiAssistantEnabled(enabled: Boolean) {
        context.paceForgeDataStore.edit { it[Keys.AI_ASSISTANT_ENABLED] = enabled }
    }

    suspend fun setScreenWakeLockEnabled(enabled: Boolean) {
        context.paceForgeDataStore.edit { it[Keys.SCREEN_WAKE_LOCK] = enabled }
    }
}
