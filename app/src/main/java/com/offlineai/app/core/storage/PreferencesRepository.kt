package com.offlineai.app.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.offlineai.app.floating.FloatingBubbleSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "offline_ai_prefs")

enum class ShardyThemeMode(
    val id: String,
    val titleFa: String,
    val subtitleFa: String,
    val isDark: Boolean
) {
    NAVY_DARK(
        id = "navy_dark",
        titleFa = "دارک سرمه‌ای",
        subtitleFa = "پیش‌فرض با گرادیان فیروزه‌ای تا بنفش",
        isDark = true
    ),
    AMOLED_DARK(
        id = "amoled_dark",
        titleFa = "دارک مشکی AMOLED",
        subtitleFa = "مشکی خالص با نور بنفش ملایم",
        isDark = true
    ),
    CLEAN_LIGHT(
        id = "clean_light",
        titleFa = "روشن سفید تمیز",
        subtitleFa = "خوانا در نور روز با فیروزه‌ای",
        isDark = false
    ),
    WARM_CREAM(
        id = "warm_cream",
        titleFa = "روشن کرمی گرم",
        subtitleFa = "پس‌زمینه کرمی نرم با بنفش ملایم",
        isDark = false
    );

    companion object {
        fun fromId(id: String?): ShardyThemeMode =
            entries.find { it.id == id } ?: NAVY_DARK
    }
}

data class UserPreferences(
    val themeMode: ShardyThemeMode = ShardyThemeMode.NAVY_DARK,
    val outputFontSizeSp: Float = 17f,
    val ttsSpeed: Float = 1.0f,
    val onlinePrivacyAcknowledged: Boolean = false,
    val floatingSettings: FloatingBubbleSettings = FloatingBubbleSettings()
) {
    val isDarkTheme: Boolean get() = themeMode.isDark
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("shardy_theme_mode")
        val LEGACY_IS_DARK = booleanPreferencesKey("is_dark_theme")
        val OUTPUT_FONT_SIZE = floatPreferencesKey("output_font_size_sp")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val ONLINE_PRIVACY_ACK = booleanPreferencesKey("online_privacy_acknowledged")

        val FLOATING_SIZE_DP = intPreferencesKey("floating_size_dp")
        val FLOATING_OPACITY = floatPreferencesKey("floating_opacity")
        val FLOATING_SILENCE_SEC = intPreferencesKey("floating_silence_sec")
        val FLOATING_AUTO_COPY = booleanPreferencesKey("floating_auto_copy")
        val FLOATING_BUBBLE_FONT_SP = floatPreferencesKey("floating_bubble_font_sp")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val storedMode = prefs[Keys.THEME_MODE]
        val resolvedMode = if (storedMode != null) {
            ShardyThemeMode.fromId(storedMode)
        } else {
            val legacyDark = prefs[Keys.LEGACY_IS_DARK] ?: true
            if (legacyDark) ShardyThemeMode.NAVY_DARK else ShardyThemeMode.CLEAN_LIGHT
        }
        UserPreferences(
            themeMode = resolvedMode,
            outputFontSizeSp = (prefs[Keys.OUTPUT_FONT_SIZE] ?: 17f).coerceIn(13f, 26f),
            ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            onlinePrivacyAcknowledged = prefs[Keys.ONLINE_PRIVACY_ACK] ?: false,
            floatingSettings = FloatingBubbleSettings(
                sizeDp = (prefs[Keys.FLOATING_SIZE_DP] ?: 60).coerceIn(48, 76),
                opacity = (prefs[Keys.FLOATING_OPACITY] ?: 0.95f).coerceIn(0.45f, 1.0f),
                silenceTimeoutSec = (prefs[Keys.FLOATING_SILENCE_SEC] ?: 3).coerceIn(2, 6),
                autoCopyEnabled = prefs[Keys.FLOATING_AUTO_COPY] ?: true,
                bubbleFontSizeSp = (prefs[Keys.FLOATING_BUBBLE_FONT_SP] ?: 15f).coerceIn(13f, 22f)
            )
        )
    }

    suspend fun setThemeMode(mode: ShardyThemeMode) {
        context.dataStore.edit {
            it[Keys.THEME_MODE] = mode.id
            it[Keys.LEGACY_IS_DARK] = mode.isDark
        }
        // Mirror lightweight theme id for AppWidget RemoteViews immediate sync
        context.getSharedPreferences("shardy_widget_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("theme_mode", mode.id)
            .apply()
    }

    suspend fun setOutputFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.OUTPUT_FONT_SIZE] = sizeSp.coerceIn(13f, 26f) }
    }

    suspend fun setTtsSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.TTS_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setOnlinePrivacyAcknowledged(ack: Boolean) {
        context.dataStore.edit { it[Keys.ONLINE_PRIVACY_ACK] = ack }
    }

    suspend fun setFloatingSizeDp(sizeDp: Int) {
        context.dataStore.edit { it[Keys.FLOATING_SIZE_DP] = sizeDp.coerceIn(48, 76) }
    }

    suspend fun setFloatingOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.FLOATING_OPACITY] = opacity.coerceIn(0.45f, 1.0f) }
    }

    suspend fun setFloatingSilenceSec(seconds: Int) {
        context.dataStore.edit { it[Keys.FLOATING_SILENCE_SEC] = seconds.coerceIn(2, 6) }
    }

    suspend fun setFloatingAutoCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOATING_AUTO_COPY] = enabled }
    }

    suspend fun setFloatingBubbleFontSp(sizeSp: Float) {
        context.dataStore.edit { it[Keys.FLOATING_BUBBLE_FONT_SP] = sizeSp.coerceIn(13f, 22f) }
    }
}
