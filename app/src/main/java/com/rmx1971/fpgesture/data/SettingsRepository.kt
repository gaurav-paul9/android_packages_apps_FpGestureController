package com.rmx1971.fpgesture.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fp_gesture_settings")

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val settingsKey = stringPreferencesKey("settings_json")

    val settingsFlow: Flow<FpGestureSettings> = context.dataStore.data.map { prefs ->
        val raw = prefs[settingsKey]
        if (raw.isNullOrBlank()) {
            FpGestureSettings()
        } else {
            runCatching { json.decodeFromString<FpGestureSettings>(raw) }
                .getOrElse { FpGestureSettings() }
        }
    }

    suspend fun update(transform: (FpGestureSettings) -> FpGestureSettings) {
        context.dataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let {
                runCatching { json.decodeFromString<FpGestureSettings>(it) }.getOrNull()
            } ?: FpGestureSettings()
            prefs[settingsKey] = json.encodeToString(transform(current))
        }
    }

    suspend fun resetToDefaults() {
        context.dataStore.edit { prefs ->
            prefs[settingsKey] = json.encodeToString(FpGestureSettings())
        }
    }
}
