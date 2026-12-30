package com.offlineai.app.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "offline_ai_prefs")

data class UserPreferences(
    val isDarkTheme: Boolean = true,
    val outputFontSizeSp: Float = 17f
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val OUTPUT_FONT_SIZE = floatPreferencesKey("output_font_size_sp")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            outputFontSizeSp = (prefs[Keys.OUTPUT_FONT_SIZE] ?: 17f).coerceIn(13f, 26f)
        )
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK_THEME] = isDark }
    }

    suspend fun setOutputFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.OUTPUT_FONT_SIZE] = sizeSp.coerceIn(13f, 26f) }
    }
}
