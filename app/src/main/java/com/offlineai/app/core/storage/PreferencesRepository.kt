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
 * 4 selectable design architectures adapted from ZedSecure (CluvexStudio, AGPL-3.0) with Shardy identity.
 */
enum class ShardyDesignStyle(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val titleAr: String
) {
    LIQUID_GLASS("liquid_glass", "لیکویید گلس", "Liquid Glass", "الزجاج السائل"),
    BENTO("bento", "بنتو", "Bento", "بينتو"),
    PIXEL("pixel", "پیکسل", "Pixel", "بيكسل"),
    CLASSIC("classic", "قدیمی", "Classic", "كلاسيكي");

    fun label(lang: ShardyUiLanguage): String = when (lang) {
        ShardyUiLanguage.FA -> titleFa
        ShardyUiLanguage.EN -> titleEn
        ShardyUiLanguage.AR -> titleAr
    }

    companion object {
        fun fromId(id: String?): ShardyDesignStyle =
            entries.find { it.id == id } ?: LIQUID_GLASS
    }
}

/** Liquid Glass material options (only shown when Liquid Glass design is active). */
enum class GlassMaterialMode(val id: String, val titleFa: String, val titleEn: String, val titleAr: String) {
    TRANSPARENT("transparent", "شفاف", "Transparent", "شفاف"),
    FROSTED("frosted", "مات", "Frosted", "ضبابي");

    fun label(lang: ShardyUiLanguage): String = when (lang) {
        ShardyUiLanguage.FA -> titleFa
        ShardyUiLanguage.EN -> titleEn
        ShardyUiLanguage.AR -> titleAr
    }

    companion object {
        fun fromId(id: String?): GlassMaterialMode =
            entries.find { it.id == id } ?: TRANSPARENT
    }
}

/** Bento corner roundness (only shown when Bento design is active). */
enum class BentoCornerStyle(val id: String, val titleFa: String, val titleEn: String, val titleAr: String, val radiusDp: Int) {
    LEAF("leaf", "برگی", "Leaf", "ورقي", 28),
    ROUND("round", "گرد", "Round", "دائري", 24),
    SOFT("soft", "نرم", "Soft", "ناعم", 16);

    fun label(lang: ShardyUiLanguage): String = when (lang) {
        ShardyUiLanguage.FA -> titleFa
        ShardyUiLanguage.EN -> titleEn
        ShardyUiLanguage.AR -> titleAr
    }

    companion object {
        fun fromId(id: String?): BentoCornerStyle =
            entries.find { it.id == id } ?: ROUND
    }
}

/** Bento card spacing density (only shown when Bento design is active). */
enum class BentoDensityMode(val id: String, val titleFa: String, val titleEn: String, val titleAr: String) {
    COMFORTABLE("comfortable", "راحت", "Comfortable", "مريح"),
    COMPACT("compact", "فشرده", "Compact", "مضغوط");

    fun label(lang: ShardyUiLanguage): String = when (lang) {
        ShardyUiLanguage.FA -> titleFa
        ShardyUiLanguage.EN -> titleEn
        ShardyUiLanguage.AR -> titleAr
    }

    companion object {
        fun fromId(id: String?): BentoDensityMode =
            entries.find { it.id == id } ?: COMFORTABLE
    }
}

/** Selectable primary control shape across all designs (ZedSecure inspired). */
enum class ActionControlShape(val id: String, val titleFa: String, val titleEn: String, val titleAr: String) {
    BUTTON("button", "دکمه", "Button", "زر"),
    SWITCH("switch", "کلید", "Switch", "مفتاح"),
    SLIDER("slider", "کشویی", "Slider", "سحب");

    fun label(lang: ShardyUiLanguage): String = when (lang) {
        ShardyUiLanguage.FA -> titleFa
        ShardyUiLanguage.EN -> titleEn
        ShardyUiLanguage.AR -> titleAr
    }

    companion object {
        fun fromId(id: String?): ActionControlShape =
            entries.find { it.id == id } ?: BUTTON
    }
}

/** 3 UI languages with native names & automatic RTL/LTR direction. */
enum class ShardyUiLanguage(
    val id: String,
    val nativeName: String,
    val isRtl: Boolean
) {
    FA("fa", "فارسی", true),
    EN("en", "English", false),
    AR("ar", "العربية", true);

    companion object {
        fun fromId(id: String?): ShardyUiLanguage =
            entries.find { it.id == id } ?: FA
    }
}

enum class AsrExecutionMode(val id: String) {
    OFFLINE("offline"),
    ONLINE("online");

    companion object {
        fun fromId(id: String?): AsrExecutionMode =
            entries.find { it.id == id } ?: OFFLINE
    }
}

enum class OnlineSttProvider(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val titleAr: String,
    val defaultEndpoint: String,
    val defaultModel: String
) {
    GEMINI(
        id = "gemini",
        titleFa = "جمنای (Gemini)",
        titleEn = "Gemini",
        titleAr = "جيميني (Gemini)",
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash"
    ),
    OPENAI_COMPAT(
        id = "openai_compat",
        titleFa = "سازگار با OpenAI",
        titleEn = "OpenAI-Compatible",
        titleAr = "متوافق مع OpenAI",
        defaultEndpoint = "https://api.openai.com/v1",
        defaultModel = "whisper-1"
    );

    fun label(lang: ShardyUiLanguage): String = when (lang) {
        ShardyUiLanguage.FA -> titleFa
        ShardyUiLanguage.EN -> titleEn
        ShardyUiLanguage.AR -> titleAr
    }

    companion object {
        fun fromId(id: String?): OnlineSttProvider =
            entries.find { it.id == id } ?: GEMINI
    }
}

/**
 * 13 curated Accent Color Palettes (ZedSecure 12-tint palette + Shardy Pure Black AMOLED),
 * all verified ≥ 4.5:1 WCAG 2.1 contrast in Dark & Light modes, applied app-wide AND to the floating bubble.
 */
enum class ShardyColorPalette(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val titleAr: String,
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
        id = "cyan", titleFa = "فیروزه‌ای", titleEn = "Cyan", titleAr = "سماوي",
        darkPrimaryArgb = 0xFF22D3EE, darkSecondaryArgb = 0xFF60A5FA, darkTertiaryArgb = 0xFFA855F7,
        lightPrimaryArgb = 0xFF0E7490, lightSecondaryArgb = 0xFF2563EB,
        darkBgArgb = 0xFF0B1026, lightBgArgb = 0xFFFFFFFF, swatchHex = 0xFF22D3EE,
        floatingAccentStartHex = 0xFF00E5C4.toInt(), floatingAccentEndHex = 0xFF22D3EE.toInt(), floatingBarBgHex = 0xF50B162C.toInt()
    ),
    BLUE(
        id = "blue", titleFa = "آبی", titleEn = "Blue", titleAr = "أزرق",
        darkPrimaryArgb = 0xFF60A5FA, darkSecondaryArgb = 0xFF38BDF8, darkTertiaryArgb = 0xFF818CF8,
        lightPrimaryArgb = 0xFF1D4ED8, lightSecondaryArgb = 0xFF0284C7,
        darkBgArgb = 0xFF091229, lightBgArgb = 0xFFF5F9FF, swatchHex = 0xFF2563EB,
        floatingAccentStartHex = 0xFF3B82F6.toInt(), floatingAccentEndHex = 0xFF60A5FA.toInt(), floatingBarBgHex = 0xF50B1730.toInt()
    ),
    INDIGO(
        id = "indigo", titleFa = "نیلی", titleEn = "Indigo", titleAr = "نيلي",
        darkPrimaryArgb = 0xFF818CF8, darkSecondaryArgb = 0xFFA5B4FC, darkTertiaryArgb = 0xFFC084FC,
        lightPrimaryArgb = 0xFF4338CA, lightSecondaryArgb = 0xFF6D28D9,
        darkBgArgb = 0xFF0D0E26, lightBgArgb = 0xFFF7F7FF, swatchHex = 0xFF6366F1,
        floatingAccentStartHex = 0xFF6366F1.toInt(), floatingAccentEndHex = 0xFF818CF8.toInt(), floatingBarBgHex = 0xF511122E.toInt()
    ),
    VIOLET(
        id = "violet", titleFa = "بنفش", titleEn = "Violet", titleAr = "بنفسجي",
        darkPrimaryArgb = 0xFFC084FC, darkSecondaryArgb = 0xFFA855F7, darkTertiaryArgb = 0xFFF472B6,
        lightPrimaryArgb = 0xFF7E22CE, lightSecondaryArgb = 0xFF6D28D9,
        darkBgArgb = 0xFF130B26, lightBgArgb = 0xFFFAF6FF, swatchHex = 0xFFA855F7,
        floatingAccentStartHex = 0xFFA855F7.toInt(), floatingAccentEndHex = 0xFFD946EF.toInt(), floatingBarBgHex = 0xF5170D2E.toInt()
    ),
    ROSE(
        id = "rose", titleFa = "صورتی", titleEn = "Rose", titleAr = "وردي",
        darkPrimaryArgb = 0xFFF472B6, darkSecondaryArgb = 0xFFEC4899, darkTertiaryArgb = 0xFFC084FC,
        lightPrimaryArgb = 0xFFBE185D, lightSecondaryArgb = 0xFFDB2777,
        darkBgArgb = 0xFF1E0B16, lightBgArgb = 0xFFFFF5F9, swatchHex = 0xFFEC4899,
        floatingAccentStartHex = 0xFFF472B6.toInt(), floatingAccentEndHex = 0xFFEC4899.toInt(), floatingBarBgHex = 0xF5240D1B.toInt()
    ),
    RED(
        id = "red", titleFa = "قرمز", titleEn = "Crimson", titleAr = "قرمزي",
        darkPrimaryArgb = 0xFFF87171, darkSecondaryArgb = 0xFFFB7185, darkTertiaryArgb = 0xFFFBBF24,
        lightPrimaryArgb = 0xFFB91C1C, lightSecondaryArgb = 0xFFE11D48,
        darkBgArgb = 0xFF1F0B0E, lightBgArgb = 0xFFFFF6F6, swatchHex = 0xFFEF4444,
        floatingAccentStartHex = 0xFFFB7185.toInt(), floatingAccentEndHex = 0xFFF87171.toInt(), floatingBarBgHex = 0xF5240D10.toInt()
    ),
    ORANGE(
        id = "orange", titleFa = "نارنجی", titleEn = "Orange", titleAr = "برتقالي",
        darkPrimaryArgb = 0xFFFB923C, darkSecondaryArgb = 0xFFFBBF24, darkTertiaryArgb = 0xFFF472B6,
        lightPrimaryArgb = 0xFFC2410C, lightSecondaryArgb = 0xFFD97706,
        darkBgArgb = 0xFF1D1008, lightBgArgb = 0xFFFFF8F2, swatchHex = 0xFFF97316,
        floatingAccentStartHex = 0xFFFB923C.toInt(), floatingAccentEndHex = 0xFFF59E0B.toInt(), floatingBarBgHex = 0xF5221309.toInt()
    ),
    GOLD(
        id = "gold", titleFa = "طلایی", titleEn = "Gold", titleAr = "ذهبي",
        darkPrimaryArgb = 0xFFFBBF24, darkSecondaryArgb = 0xFFF59E0B, darkTertiaryArgb = 0xFFFB7185,
        lightPrimaryArgb = 0xFF9A4A06, lightSecondaryArgb = 0xFFB45309,
        darkBgArgb = 0xFF181207, lightBgArgb = 0xFFFFFBF2, swatchHex = 0xFFF59E0B,
        floatingAccentStartHex = 0xFFFBBF24.toInt(), floatingAccentEndHex = 0xFFF59E0B.toInt(), floatingBarBgHex = 0xF51E1508.toInt()
    ),
    EMERALD(
        id = "emerald", titleFa = "سبز", titleEn = "Emerald", titleAr = "زمردي",
        darkPrimaryArgb = 0xFF34D399, darkSecondaryArgb = 0xFF10B981, darkTertiaryArgb = 0xFF22D3EE,
        lightPrimaryArgb = 0xFF047857, lightSecondaryArgb = 0xFF059669,
        darkBgArgb = 0xFF071A14, lightBgArgb = 0xFFF2FBF7, swatchHex = 0xFF10B981,
        floatingAccentStartHex = 0xFF34D399.toInt(), floatingAccentEndHex = 0xFF10B981.toInt(), floatingBarBgHex = 0xF5081F18.toInt()
    ),
    MINT(
        id = "mint", titleFa = "نعنایی", titleEn = "Mint", titleAr = "نعناعي",
        darkPrimaryArgb = 0xFF2DD4BF, darkSecondaryArgb = 0xFF34D399, darkTertiaryArgb = 0xFF38BDF8,
        lightPrimaryArgb = 0xFF0F766E, lightSecondaryArgb = 0xFF047857,
        darkBgArgb = 0xFF071B1A, lightBgArgb = 0xFFF1FCFB, swatchHex = 0xFF14B8A6,
        floatingAccentStartHex = 0xFF2DD4BF.toInt(), floatingAccentEndHex = 0xFF34D399.toInt(), floatingBarBgHex = 0xF5082120.toInt()
    ),
    TEAL(
        id = "teal", titleFa = "سبزآبی", titleEn = "Teal", titleAr = "فيروزي داكن",
        darkPrimaryArgb = 0xFF38BDF8, darkSecondaryArgb = 0xFF2DD4BF, darkTertiaryArgb = 0xFF818CF8,
        lightPrimaryArgb = 0xFF0369A1, lightSecondaryArgb = 0xFF0F766E,
        darkBgArgb = 0xFF081724, lightBgArgb = 0xFFF2F9FF, swatchHex = 0xFF0EA5E9,
        floatingAccentStartHex = 0xFF0EA5E9.toInt(), floatingAccentEndHex = 0xFF2DD4BF.toInt(), floatingBarBgHex = 0xF50A1C2B.toInt()
    ),
    GRAPHITE(
        id = "graphite", titleFa = "ذغالی", titleEn = "Graphite", titleAr = "جرافيت",
        darkPrimaryArgb = 0xFFCBD5E1, darkSecondaryArgb = 0xFF94A3B8, darkTertiaryArgb = 0xFF38BDF8,
        lightPrimaryArgb = 0xFF334155, lightSecondaryArgb = 0xFF475569,
        darkBgArgb = 0xFF111318, lightBgArgb = 0xFFF8FAFC, swatchHex = 0xFF64748B,
        floatingAccentStartHex = 0xFFCBD5E1.toInt(), floatingAccentEndHex = 0xFF94A3B8.toInt(), floatingBarBgHex = 0xF5161920.toInt()
    ),
    PURE_BLACK(
        id = "pure_black", titleFa = "مشکی خالص", titleEn = "Pure Black", titleAr = "أسود نقي",
        darkPrimaryArgb = 0xFF22D3EE, darkSecondaryArgb = 0xFFC084FC, darkTertiaryArgb = 0xFFE2E8F0,
        lightPrimaryArgb = 0xFF18181B, lightSecondaryArgb = 0xFF3F3F46,
        darkBgArgb = 0xFF000000, lightBgArgb = 0xFFFFFFFF, swatchHex = 0xFF09090B,
        floatingAccentStartHex = 0xFFE2E8F0.toInt(), floatingAccentEndHex = 0xFF94A3B8.toInt(), floatingBarBgHex = 0xFA000000.toInt(),
        isPureBlackDark = true
    );

    fun label(lang: ShardyUiLanguage): String = when (lang) {
        ShardyUiLanguage.FA -> titleFa
        ShardyUiLanguage.EN -> titleEn
        ShardyUiLanguage.AR -> titleAr
    }

    companion object {
        fun fromId(id: String?): ShardyColorPalette =
            entries.find { it.id == id } ?: CYAN
    }
}

data class OnlineSttSettings(
    val mode: AsrExecutionMode = AsrExecutionMode.OFFLINE,
    val provider: OnlineSttProvider = OnlineSttProvider.GEMINI,
    val customEndpoint: String = "",
    val customModel: String = "",
    val privacyAcknowledged: Boolean = false
) {
    val effectiveEndpoint: String
        get() = customEndpoint.trim().ifBlank { provider.defaultEndpoint }.trimEnd('/')
    val effectiveModel: String
        get() = customModel.trim().ifBlank { provider.defaultModel }
}

data class UserPreferences(
    val themeMode: ShardyThemeMode = ShardyThemeMode.NAVY_DARK,
    val colorPalette: ShardyColorPalette = ShardyColorPalette.CYAN,
    val designStyle: ShardyDesignStyle = ShardyDesignStyle.LIQUID_GLASS,
    val glassMaterial: GlassMaterialMode = GlassMaterialMode.TRANSPARENT,
    val actionControlShape: ActionControlShape = ActionControlShape.BUTTON,
    val bentoCornerStyle: BentoCornerStyle = BentoCornerStyle.ROUND,
    val bentoDensityMode: BentoDensityMode = BentoDensityMode.COMFORTABLE,
    val uiLanguage: ShardyUiLanguage = ShardyUiLanguage.FA,
    val activeTtsLanguage: ShardyUiLanguage = ShardyUiLanguage.FA,
    val outputFontSizeSp: Float = 17f,
    val ttsSpeed: Float = 1.0f,
    val onlinePrivacyAcknowledged: Boolean = false,
    val floatingServiceEnabled: Boolean = false,
    val floatingSettings: FloatingBubbleSettings = FloatingBubbleSettings(),
    val onlineSttSettings: OnlineSttSettings = OnlineSttSettings()
) {
    val isDarkTheme: Boolean get() = themeMode.isDark
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("shardy_theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("shardy_color_palette")
        val DESIGN_STYLE = stringPreferencesKey("shardy_design_style")
        val GLASS_MATERIAL = stringPreferencesKey("shardy_glass_material")
        val ACTION_CONTROL_SHAPE = stringPreferencesKey("shardy_action_control_shape")
        val BENTO_CORNER_STYLE = stringPreferencesKey("shardy_bento_corner_style")
        val BENTO_DENSITY = stringPreferencesKey("shardy_bento_density")
        val UI_LANGUAGE = stringPreferencesKey("shardy_ui_language")
        val TTS_LANGUAGE = stringPreferencesKey("shardy_tts_language")
        val LEGACY_IS_DARK = booleanPreferencesKey("is_dark_theme")
        val OUTPUT_FONT_SIZE = floatPreferencesKey("output_font_size_sp")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val ONLINE_PRIVACY_ACK = booleanPreferencesKey("online_privacy_acknowledged")
        val FLOATING_SERVICE_ENABLED = booleanPreferencesKey("floating_service_enabled")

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

        val ONLINE_STT_MODE = stringPreferencesKey("online_stt_mode")
        val ONLINE_STT_PROVIDER = stringPreferencesKey("online_stt_provider")
        val ONLINE_STT_ENDPOINT = stringPreferencesKey("online_stt_endpoint")
        val ONLINE_STT_MODEL = stringPreferencesKey("online_stt_model")
        val ONLINE_STT_PRIVACY_ACK = booleanPreferencesKey("online_stt_privacy_ack")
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
            designStyle = ShardyDesignStyle.fromId(prefs[Keys.DESIGN_STYLE]),
            glassMaterial = GlassMaterialMode.fromId(prefs[Keys.GLASS_MATERIAL]),
            actionControlShape = ActionControlShape.fromId(prefs[Keys.ACTION_CONTROL_SHAPE]),
            bentoCornerStyle = BentoCornerStyle.fromId(prefs[Keys.BENTO_CORNER_STYLE]),
            bentoDensityMode = BentoDensityMode.fromId(prefs[Keys.BENTO_DENSITY]),
            uiLanguage = ShardyUiLanguage.fromId(prefs[Keys.UI_LANGUAGE]),
            activeTtsLanguage = ShardyUiLanguage.fromId(prefs[Keys.TTS_LANGUAGE]),
            outputFontSizeSp = (prefs[Keys.OUTPUT_FONT_SIZE] ?: 17f).coerceIn(13f, 26f),
            ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            onlinePrivacyAcknowledged = prefs[Keys.ONLINE_PRIVACY_ACK] ?: false,
            floatingServiceEnabled = prefs[Keys.FLOATING_SERVICE_ENABLED] ?: false,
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
            ),
            onlineSttSettings = OnlineSttSettings(
                mode = AsrExecutionMode.fromId(prefs[Keys.ONLINE_STT_MODE]),
                provider = OnlineSttProvider.fromId(prefs[Keys.ONLINE_STT_PROVIDER]),
                customEndpoint = prefs[Keys.ONLINE_STT_ENDPOINT].orEmpty(),
                customModel = prefs[Keys.ONLINE_STT_MODEL].orEmpty(),
                privacyAcknowledged = prefs[Keys.ONLINE_STT_PRIVACY_ACK] ?: false
            )
        )
    }

    suspend fun setThemeMode(mode: ShardyThemeMode) {
        context.dataStore.edit {
            it[Keys.THEME_MODE] = mode.id
            it[Keys.LEGACY_IS_DARK] = mode.isDark
        }
        context.getSharedPreferences("shardy_widget_prefs", Context.MODE_PRIVATE)
            .edit().putString("theme_mode", mode.id).apply()
    }

    suspend fun setColorPalette(palette: ShardyColorPalette) {
        context.dataStore.edit {
            it[Keys.COLOR_PALETTE] = palette.id
            if (palette == ShardyColorPalette.PURE_BLACK) {
                val cur = ShardyThemeMode.fromId(it[Keys.THEME_MODE])
                if (cur.isDark) {
                    it[Keys.THEME_MODE] = ShardyThemeMode.AMOLED_DARK.id
                }
            }
        }
        context.getSharedPreferences("shardy_widget_prefs", Context.MODE_PRIVATE)
            .edit().putString("color_palette", palette.id).apply()
    }

    suspend fun setDesignStyle(style: ShardyDesignStyle) {
        context.dataStore.edit { it[Keys.DESIGN_STYLE] = style.id }
    }

    suspend fun setGlassMaterial(mode: GlassMaterialMode) {
        context.dataStore.edit { it[Keys.GLASS_MATERIAL] = mode.id }
    }

    suspend fun setActionControlShape(shape: ActionControlShape) {
        context.dataStore.edit { it[Keys.ACTION_CONTROL_SHAPE] = shape.id }
    }

    suspend fun setBentoCornerStyle(style: BentoCornerStyle) {
        context.dataStore.edit { it[Keys.BENTO_CORNER_STYLE] = style.id }
    }

    suspend fun setBentoDensityMode(mode: BentoDensityMode) {
        context.dataStore.edit { it[Keys.BENTO_DENSITY] = mode.id }
    }

    suspend fun setUiLanguage(lang: ShardyUiLanguage) {
        context.dataStore.edit { it[Keys.UI_LANGUAGE] = lang.id }
    }

    suspend fun setActiveTtsLanguage(lang: ShardyUiLanguage) {
        context.dataStore.edit { it[Keys.TTS_LANGUAGE] = lang.id }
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

    suspend fun setFloatingServiceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOATING_SERVICE_ENABLED] = enabled }
        context.getSharedPreferences("shardy_boot_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("floating_enabled", enabled).apply()
    }

    fun isFloatingServiceEnabledSync(): Boolean =
        context.getSharedPreferences("shardy_boot_prefs", Context.MODE_PRIVATE)
            .getBoolean("floating_enabled", false)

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

    suspend fun setOnlineSttMode(mode: AsrExecutionMode) {
        context.dataStore.edit { it[Keys.ONLINE_STT_MODE] = mode.id }
    }

    suspend fun setOnlineSttProvider(provider: OnlineSttProvider) {
        context.dataStore.edit { it[Keys.ONLINE_STT_PROVIDER] = provider.id }
    }

    suspend fun setOnlineSttEndpoint(endpoint: String) {
        context.dataStore.edit { it[Keys.ONLINE_STT_ENDPOINT] = endpoint.trim() }
    }

    suspend fun setOnlineSttModel(model: String) {
        context.dataStore.edit { it[Keys.ONLINE_STT_MODEL] = model.trim() }
    }

    suspend fun setOnlineSttPrivacyAcknowledged(ack: Boolean) {
        context.dataStore.edit { it[Keys.ONLINE_STT_PRIVACY_ACK] = ack }
    }
}
