package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.HandoffPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bridge_preferences")

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val handoffPreference: HandoffPreference = HandoffPreference.SYSTEM_CHOOSER,
    val saveRecentHistory: Boolean = true
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HANDOFF_PREF = stringPreferencesKey("handoff_preference")
        val SAVE_RECENTS = booleanPreferencesKey("save_recent_history")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            handoffPreference = HandoffPreference.fromKey(prefs[Keys.HANDOFF_PREF]),
            saveRecentHistory = prefs[Keys.SAVE_RECENTS] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setHandoffPreference(preference: HandoffPreference) {
        context.dataStore.edit { it[Keys.HANDOFF_PREF] = preference.key }
    }

    suspend fun setSaveRecentHistory(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SAVE_RECENTS] = enabled }
    }
}
