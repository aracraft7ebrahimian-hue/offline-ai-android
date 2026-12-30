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
import com.offlineai.app.floating.FloatingDeliveryMode
import com.offlineai.app.floating.FloatingDockSide
import com.offlineai.app.floating.FloatingVisibilityMode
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
        titleFa = "تاریک عمیق",
        subtitleFa = "هاله رنگی ملایم",
        isDark = true
    ),
    AMOLED_DARK(
        id = "amoled_dark",
        titleFa = "مشکی AMOLED",
        subtitleFa = "پس‌زمینه کاملاً مشکی",
        isDark = true
    ),
    CLEAN_LIGHT(
        id = "clean_light",
        titleFa = "سفید تمیز",
        subtitleFa = "شفاف و خوانا",
        isDark = false
    ),
    WARM_CREAM(
        id = "warm_cream",
        titleFa = "کرمی گرم",
        subtitleFa = "نرم و آرام برای چشم",
        isDark = false
    );

    companion object {
        fun fromId(id: String?): ShardyThemeMode =
            entries.find { it.id == id } ?: NAVY_DARK
    }
}

/**
 * 6 curated Shardy Color Palettes that tint primary accent, surfaces/backgrounds,
 * aurora glow, AND the Wispr Flow floating voice icon & recording bar simultaneously.
 */
enum class ShardyColorPalette(
    val id: String,
    val titleFa: String,
    val darkPrimaryArgb: Long,
    val darkSecondaryArgb: Long,
    val darkTertiaryArgb: Long,
    val lightPrimaryArgb: Long,
    val lightSecondaryArgb: Long,
    val darkBgArgb: Long,
    val lightBgArgb: Long,
    val swatchHex: Long,
    val floatingAccentStartHex: Int,
    val floatingAccentEndHex: Int,
    val floatingBarBgHex: Int,
    val isPureBlackDark: Boolean = false
) {
    CYAN(
        id = "cyan",
        titleFa = "فیروزه‌ای",
        darkPrimaryArgb = 0xFF22D3EE,
        darkSecondaryArgb = 0xFF60A5FA,
        darkTertiaryArgb = 0xFFA855F7,
        lightPrimaryArgb = 0xFF0E7490,
        lightSecondaryArgb = 0xFF2563EB,
        darkBgArgb = 0xFF0B1026,
        lightBgArgb = 0xFFFFFFFF,
        swatchHex = 0xFF22D3EE,
        floatingAccentStartHex = 0xFF00E5C4.toInt(),
        floatingAccentEndHex = 0xFF22D3EE.toInt(),
        floatingBarBgHex = 0xF50B162C.toInt()
    ),
    VIOLET(
        id = "violet",
        titleFa = "بنفش",
        darkPrimaryArgb = 0xFFC084FC,
        darkSecondaryArgb = 0xFFA855F7,
        darkTertiaryArgb = 0xFFF472B6,
        lightPrimaryArgb = 0xFF7E22CE,
        lightSecondaryArgb = 0xFF6D28D9,
        darkBgArgb = 0xFF130B26,
        lightBgArgb = 0xFFFAF6FF,
        swatchHex = 0xFFA855F7,
        floatingAccentStartHex = 0xFFA855F7.toInt(),
        floatingAccentEndHex = 0xFFD946EF.toInt(),
        floatingBarBgHex = 0xF5170D2E.toInt()
    ),
    GOLD(
        id = "gold",
        titleFa = "طلایی",
        darkPrimaryArgb = 0xFFFBBF24,
        darkSecondaryArgb = 0xFFF59E0B,
        darkTertiaryArgb = 0xFFFB7185,
        lightPrimaryArgb = 0xFF9A4A06,
        lightSecondaryArgb = 0xFFB45309,
        darkBgArgb = 0xFF181207,
        lightBgArgb = 0xFFFFFBF2,
        swatchHex = 0xFFF59E0B,
        floatingAccentStartHex = 0xFFFBBF24.toInt(),
        floatingAccentEndHex = 0xFFF59E0B.toInt(),
        floatingBarBgHex = 0xF51E1508.toInt()
    ),
    EMERALD(
        id = "emerald",
        titleFa = "سبز",
        darkPrimaryArgb = 0xFF34D399,
        darkSecondaryArgb = 0xFF10B981,
        darkTertiaryArgb = 0xFF22D3EE,
        lightPrimaryArgb = 0xFF047857,
        lightSecondaryArgb = 0xFF059669,
        darkBgArgb = 0xFF071A14,
        lightBgArgb = 0xFFF2FBF7,
        swatchHex = 0xFF10B981,
        floatingAccentStartHex = 0xFF34D399.toInt(),
        floatingAccentEndHex = 0xFF10B981.toInt(),
        floatingBarBgHex = 0xF5081F18.toInt()
    ),
    ROSE(
        id = "rose",
        titleFa = "صورتی",
        darkPrimaryArgb = 0xFFF472B6,
        darkSecondaryArgb = 0xFFEC4899,
        darkTertiaryArgb = 0xFFC084FC,
        lightPrimaryArgb = 0xFFBE185D,
        lightSecondaryArgb = 0xFFDB2777,
        darkBgArgb = 0xFF1E0B16,
        lightBgArgb = 0xFFFFF5F9,
        swatchHex = 0xFFEC4899,
        floatingAccentStartHex = 0xFFF472B6.toInt(),
        floatingAccentEndHex = 0xFFEC4899.toInt(),
        floatingBarBgHex = 0xF5240D1B.toInt()
    ),
    PURE_BLACK(
        id = "pure_black",
        titleFa = "مشکی خالص",
        darkPrimaryArgb = 0xFF22D3EE,
        darkSecondaryArgb = 0xFFC084FC,
        darkTertiaryArgb = 0xFFE2E8F0,
        lightPrimaryArgb = 0xFF18181B,
        lightSecondaryArgb = 0xFF3F3F46,
        darkBgArgb = 0xFF000000,
        lightBgArgb = 0xFFFFFFFF,
        swatchHex = 0xFF09090B,
        floatingAccentStartHex = 0xFFE2E8F0.toInt(),
        floatingAccentEndHex = 0xFF94A3B8.toInt(),
        floatingBarBgHex = 0xFA000000.toInt(),
        isPureBlackDark = true
    );

    companion object {
        fun fromId(id: String?): ShardyColorPalette =
            entries.find { it.id == id } ?: CYAN
    }
}

data class UserPreferences(
    val themeMode: ShardyThemeMode = ShardyThemeMode.NAVY_DARK,
    val colorPalette: ShardyColorPalette = ShardyColorPalette.CYAN,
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
        val COLOR_PALETTE = stringPreferencesKey("shardy_color_palette")
        val LEGACY_IS_DARK = booleanPreferencesKey("is_dark_theme")
        val OUTPUT_FONT_SIZE = floatPreferencesKey("output_font_size_sp")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val ONLINE_PRIVACY_ACK = booleanPreferencesKey("online_privacy_acknowledged")

        val FLOATING_SIZE_DP = intPreferencesKey("floating_size_dp_v2")
        val FLOATING_OPACITY = floatPreferencesKey("floating_opacity")
        val FLOATING_DOCK_SIDE = stringPreferencesKey("floating_dock_side")
        val FLOATING_VISIBILITY_MODE = stringPreferencesKey("floating_visibility_mode")
        val FLOATING_SILENCE_AUTO_STOP = booleanPreferencesKey("floating_silence_auto_stop")
        val FLOATING_SILENCE_SEC = intPreferencesKey("floating_silence_sec")
        val FLOATING_AUTO_COPY = booleanPreferencesKey("floating_auto_copy")
        val FLOATING_DELIVERY_MODE = stringPreferencesKey("floating_delivery_mode")
        val FLOATING_BUBBLE_FONT_SP = floatPreferencesKey("floating_bubble_font_sp")
        val FLOATING_SMART_CLEANUP = booleanPreferencesKey("floating_smart_cleanup")
        val FLOATING_TONE_ADAPT = booleanPreferencesKey("floating_tone_adapt")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val storedMode = prefs[Keys.THEME_MODE]
        val resolvedMode = if (storedMode != null) {
            ShardyThemeMode.fromId(storedMode)
        } else {
            val legacyDark = prefs[Keys.LEGACY_IS_DARK] ?: true
            if (legacyDark) ShardyThemeMode.NAVY_DARK else ShardyThemeMode.CLEAN_LIGHT
        }
        val palette = ShardyColorPalette.fromId(prefs[Keys.COLOR_PALETTE])
        UserPreferences(
            themeMode = resolvedMode,
            colorPalette = palette,
            outputFontSizeSp = (prefs[Keys.OUTPUT_FONT_SIZE] ?: 17f).coerceIn(13f, 26f),
            ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            onlinePrivacyAcknowledged = prefs[Keys.ONLINE_PRIVACY_ACK] ?: false,
            floatingSettings = FloatingBubbleSettings(
                sizeDp = (prefs[Keys.FLOATING_SIZE_DP] ?: FloatingBubbleSettings.DEFAULT_SIZE_DP)
                    .coerceIn(FloatingBubbleSettings.MIN_SIZE_DP, FloatingBubbleSettings.MAX_SIZE_DP),
                opacity = (prefs[Keys.FLOATING_OPACITY] ?: 0.94f).coerceIn(0.45f, 1.0f),
                dockSide = FloatingDockSide.fromId(prefs[Keys.FLOATING_DOCK_SIDE]),
                visibilityMode = FloatingVisibilityMode.fromId(prefs[Keys.FLOATING_VISIBILITY_MODE]),
                silenceAutoStopEnabled = prefs[Keys.FLOATING_SILENCE_AUTO_STOP] ?: false,
                silenceTimeoutSec = (prefs[Keys.FLOATING_SILENCE_SEC] ?: 3).coerceIn(2, 6),
                autoCopyEnabled = prefs[Keys.FLOATING_AUTO_COPY] ?: true,
                deliveryMode = FloatingDeliveryMode.fromId(prefs[Keys.FLOATING_DELIVERY_MODE]),
                bubbleFontSizeSp = (prefs[Keys.FLOATING_BUBBLE_FONT_SP] ?: 14f).coerceIn(12f, 20f),
                smartCleanupEnabled = prefs[Keys.FLOATING_SMART_CLEANUP] ?: true,
                toneAdaptEnabled = prefs[Keys.FLOATING_TONE_ADAPT] ?: true
            )
        )
    }

    suspend fun setThemeMode(mode: ShardyThemeMode) {
        context.dataStore.edit {
            it[Keys.THEME_MODE] = mode.id
            it[Keys.LEGACY_IS_DARK] = mode.isDark
        }
        context.getSharedPreferences("shardy_widget_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("theme_mode", mode.id)
            .apply()
    }

    suspend fun setColorPalette(palette: ShardyColorPalette) {
        context.dataStore.edit {
            it[Keys.COLOR_PALETTE] = palette.id
            // Selecting Pure Black while in Dark mode also aligns AMOLED dark surface
            if (palette == ShardyColorPalette.PURE_BLACK) {
                val cur = ShardyThemeMode.fromId(it[Keys.THEME_MODE])
                if (cur.isDark) {
                    it[Keys.THEME_MODE] = ShardyThemeMode.AMOLED_DARK.id
                }
            }
        }
        context.getSharedPreferences("shardy_widget_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("color_palette", palette.id)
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
        context.dataStore.edit {
            it[Keys.FLOATING_SIZE_DP] = sizeDp.coerceIn(
                FloatingBubbleSettings.MIN_SIZE_DP,
                FloatingBubbleSettings.MAX_SIZE_DP
            )
        }
    }

    suspend fun setFloatingOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.FLOATING_OPACITY] = opacity.coerceIn(0.45f, 1.0f) }
    }

    suspend fun setFloatingDockSide(side: FloatingDockSide) {
        context.dataStore.edit { it[Keys.FLOATING_DOCK_SIDE] = side.id }
    }

    suspend fun setFloatingVisibilityMode(mode: FloatingVisibilityMode) {
        context.dataStore.edit { it[Keys.FLOATING_VISIBILITY_MODE] = mode.id }
    }

    suspend fun setFloatingSilenceAutoStop(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOATING_SILENCE_AUTO_STOP] = enabled }
    }

    suspend fun setFloatingSilenceSec(seconds: Int) {
        context.dataStore.edit { it[Keys.FLOATING_SILENCE_SEC] = seconds.coerceIn(2, 6) }
    }

    suspend fun setFloatingAutoCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOATING_AUTO_COPY] = enabled }
    }

    suspend fun setFloatingDeliveryMode(mode: FloatingDeliveryMode) {
        context.dataStore.edit { it[Keys.FLOATING_DELIVERY_MODE] = mode.id }
    }

    suspend fun setFloatingBubbleFontSp(sizeSp: Float) {
        context.dataStore.edit { it[Keys.FLOATING_BUBBLE_FONT_SP] = sizeSp.coerceIn(12f, 20f) }
    }

    suspend fun setFloatingSmartCleanup(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOATING_SMART_CLEANUP] = enabled }
    }

    suspend fun setFloatingToneAdapt(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOATING_TONE_ADAPT] = enabled }
    }
}
