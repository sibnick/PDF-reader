package com.example.pdf_reader.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    companion object {
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val WINDOW_WIDTH = floatPreferencesKey("window_width")
        val WINDOW_HEIGHT = floatPreferencesKey("window_height")
    }

    val overlayOpacity: Flow<Float> = context.dataStore.data.map { preferences ->
        preferences[OVERLAY_OPACITY] ?: 1.0f
    }

    val nightMode: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[NIGHT_MODE] ?: false
    }

    suspend fun updateOpacity(opacity: Float) {
        context.dataStore.edit { preferences ->
            preferences[OVERLAY_OPACITY] = opacity
        }
    }

    suspend fun updateNightMode(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[NIGHT_MODE] = enabled
        }
    }
}
