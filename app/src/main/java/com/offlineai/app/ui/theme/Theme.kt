package com.offlineai.app.ui.theme

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.i18n.LocalShardyStrings
import com.offlineai.app.core.i18n.ShardyStringCatalog
import com.offlineai.app.core.storage.ActionControlShape
import com.offlineai.app.core.storage.BentoCornerStyle
import com.offlineai.app.core.storage.BentoDensityMode
import com.offlineai.app.core.storage.GlassMaterialMode
import com.offlineai.app.core.storage.ShardyColorPalette
import com.offlineai.app.core.storage.ShardyDesignStyle
import com.offlineai.app.core.storage.ShardyThemeMode
import com.offlineai.app.core.storage.ShardyUiLanguage

/**
 * Distinct, WCAG-accessible section accent colors (zero monotonous green).
 */
@Immutable
data class ShardySectionAccents(
    val voice: Color,
    val chat: Color,
    val translate: Color,
    val ocr: Color,
    val agent: Color,
    val skin: Color,
    val tts: Color,
    val monitor: Color
)

@Immutable
data class OfflineAiExtendedColors(
    val themeMode: ShardyThemeMode,
    val colorPalette: ShardyColorPalette = ShardyColorPalette.CYAN,
    val designStyle: ShardyDesignStyle = ShardyDesignStyle.LIQUID_GLASS,
    val glassMaterial: GlassMaterialMode = GlassMaterialMode.TRANSPARENT,
    val actionControlShape: ActionControlShape = ActionControlShape.BUTTON,
    val bentoCornerStyle: BentoCornerStyle = BentoCornerStyle.ROUND,
    val bentoDensityMode: BentoDensityMode = BentoDensityMode.COMFORTABLE,
    val isLowRamDevice: Boolean = false,
    val cardBorder: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val textMuted: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val glassFill: Color,
    val glassChrome: Color,
    val glassBorder: Color,
    val glassRimHi: Color,
    val glassRimLo: Color,
    val statusSuccessText: Color,
    val statusWarningText: Color,
    val statusErrorText: Color,
    val sections: ShardySectionAccents,
    val isDark: Boolean
) {
    val accentBrush: Brush
        get() = Brush.horizontalGradient(listOf(accentStart, accentEnd))

    val cardCornerDp: Dp
        get() = when (designStyle) {
            ShardyDesignStyle.LIQUID_GLASS -> 26.dp
            ShardyDesignStyle.BENTO -> bentoCornerStyle.radiusDp.dp
            ShardyDesignStyle.PIXEL -> 24.dp
            ShardyDesignStyle.CLASSIC -> 14.dp
        }

    val cardSpacingDp: Dp
        get() = when (designStyle) {
            ShardyDesignStyle.BENTO -> if (bentoDensityMode == BentoDensityMode.COMPACT) 8.dp else 12.dp
            ShardyDesignStyle.CLASSIC -> 10.dp
            else -> 12.dp
        }

    /** ZedSecure-derived glass surface tone adapting to Transparent vs Frosted + low-RAM mode. */
    fun cardContainerColor(fallback: Color): Color = when (designStyle) {
        ShardyDesignStyle.LIQUID_GLASS -> glassFill
        else -> fallback
    }
}

private val DarkSectionAccents = ShardySectionAccents(
    voice = Color(0xFF22D3EE),     // Cyan
    chat = Color(0xFF818CF8),      // Indigo
    translate = Color(0xFF60A5FA), // Blue
    ocr = Color(0xFFFBBF24),       // Gold/Amber
    agent = Color(0xFFC084FC),     // Purple
    skin = Color(0xFF34D399),      // Emerald
    tts = Color(0xFFF472B6),       // Rose/Pink
    monitor = Color(0xFF2DD4BF)    // Teal
)

private val LightSectionAccents = ShardySectionAccents(
    voice = Color(0xFF0E7490),     // Deep Cyan (>5.3:1 on white)
    chat = Color(0xFF4338CA),      // Deep Indigo (>8.5:1)
    translate = Color(0xFF1D4ED8), // Deep Blue (>6.7:1)
    ocr = Color(0xFFB45309),       // Deep Amber (>5.0:1)
    agent = Color(0xFF7E22CE),     // Deep Purple (>6.9:1)
    skin = Color(0xFF047857),      // Deep Emerald (>5.5:1)
    tts = Color(0xFFBE185D),       // Deep Rose (>6.0:1)
    monitor = Color(0xFF0F766E)    // Deep Teal (>5.4:1)
)

val LocalExtendedColors = staticCompositionLocalOf {
    OfflineAiExtendedColors(
        themeMode = ShardyThemeMode.NAVY_DARK,
        colorPalette = ShardyColorPalette.CYAN,
        cardBorder = NavyBorder,
        surfaceElevated = NavySurfaceElevated,
        surfaceHighlight = NavySurfaceHighlight,
        textMuted = NavyTextMuted,
        accentStart = BrandCyan,
        accentEnd = BrandViolet,
        glassFill = Color(0x6622283A),
        glassChrome = Color(0x88181E2E),
        glassBorder = Color(0x66FFFFFF),
        glassRimHi = Color(0x88FFFFFF),
        glassRimLo = Color(0x33FFFFFF),
        statusSuccessText = StatusSuccess,
        statusWarningText = StatusWarning,
        statusErrorText = StatusError,
        sections = DarkSectionAccents,
        isDark = true
    )
}

fun detectLowRamDevice(context: Context): Boolean = runCatching {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    if (am.isLowRamDevice) return true
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    mi.totalMem in 1L..(4_500_000_000L)
}.getOrDefault(false)

private fun buildShardyColorScheme(
    themeMode: ShardyThemeMode,
    palette: ShardyColorPalette,
    designStyle: ShardyDesignStyle
) = if (themeMode.isDark) {
    val pureBlack = themeMode == ShardyThemeMode.AMOLED_DARK || palette.isPureBlackDark
    val primary = Color(palette.darkPrimaryArgb)
    val secondary = Color(palette.darkSecondaryArgb)
    val tertiary = Color(palette.darkTertiaryArgb)
    val baseBg = when {
        pureBlack -> Color(0xFF000000)
        designStyle == ShardyDesignStyle.LIQUID_GLASS -> lerp(Color(palette.darkBgArgb), Color(0xFF05070D), 0.45f)
        designStyle == ShardyDesignStyle.PIXEL -> lerp(Color(palette.darkBgArgb), Color(0xFF10131A), 0.40f)
        designStyle == ShardyDesignStyle.CLASSIC -> Color(0xFF0E1117)
        else -> Color(palette.darkBgArgb)
    }
    val surfaceLowest = if (pureBlack) Color(0xFF000000) else lerp(baseBg, Color.Black, 0.28f)
    val surfaceLow = if (pureBlack) Color(0xFF0B0B10) else lerp(baseBg, Color.White, 0.045f)
    val surface = if (pureBlack) Color(0xFF111118) else lerp(baseBg, Color.White, 0.085f)
    val surfaceHigh = if (pureBlack) Color(0xFF191922) else lerp(baseBg, Color.White, 0.135f)
    val surfaceHighest = if (pureBlack) Color(0xFF23232F) else lerp(baseBg, Color.White, 0.185f)
    val outline = if (pureBlack) lerp(Color(0xFF2E2E3B), primary, 0.24f) else lerp(surfaceHighest, primary, 0.24f)
    val outlineVariant = if (pureBlack) Color(0xFF20202A) else lerp(surfaceHigh, primary, 0.14f)

    darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF060A11),
        primaryContainer = lerp(baseBg, primary, 0.26f),
        onPrimaryContainer = lerp(Color.White, primary, 0.18f),
        secondary = secondary,
        onSecondary = Color(0xFF080C14),
        secondaryContainer = lerp(baseBg, secondary, 0.24f),
        onSecondaryContainer = lerp(Color.White, secondary, 0.16f),
        tertiary = tertiary,
        onTertiary = Color(0xFF0F0618),
        tertiaryContainer = lerp(baseBg, tertiary, 0.24f),
        onTertiaryContainer = lerp(Color.White, tertiary, 0.16f),
        background = baseBg,
        onBackground = Color(0xFFF6F8FF),
        surface = surface,
        onSurface = Color(0xFFF6F8FF),
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = Color(0xFFC7D1E3),
        surfaceContainerLowest = surfaceLowest,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest,
        outline = outline,
        outlineVariant = outlineVariant,
        error = Color(0xFFF87171),
        onError = Color(0xFF3B0606),
        errorContainer = Color(0xFF5A1620),
        onErrorContainer = Color(0xFFFEE2E2)
    )
} else {
    val warm = themeMode == ShardyThemeMode.WARM_CREAM
    val primary = Color(palette.lightPrimaryArgb)
    val secondary = Color(palette.lightSecondaryArgb)
    val tertiary = Color(palette.darkTertiaryArgb).let { lerp(it, Color(0xFF1E1B4B), 0.35f) }
    val rawLightBg = Color(palette.lightBgArgb)
    val baseBg = when {
        warm -> lerp(CreamBackground, rawLightBg, 0.35f)
        designStyle == ShardyDesignStyle.LIQUID_GLASS -> lerp(Color(0xFFF2F3F8), primary, 0.04f)
        designStyle == ShardyDesignStyle.CLASSIC -> Color(0xFFF7F8FA)
        else -> rawLightBg
    }
    val surfaceLowest = if (warm) Color(0xFFFFFDF9) else Color.White
    val surfaceLow = lerp(baseBg, primary, 0.032f)
    val surface = if (designStyle == ShardyDesignStyle.LIQUID_GLASS) Color.White else lerp(baseBg, primary, 0.06f)
    val surfaceHigh = lerp(baseBg, primary, 0.095f)
    val surfaceHighest = lerp(baseBg, primary, 0.145f)
    val outline = lerp(Color(0xFFC2CCD8), primary, 0.24f)
    val outlineVariant = lerp(Color(0xFFD6DFE8), primary, 0.15f)

    lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = lerp(Color.White, primary, 0.14f),
        onPrimaryContainer = lerp(Color(0xFF0A0F1A), primary, 0.35f),
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = lerp(Color.White, secondary, 0.14f),
        onSecondaryContainer = lerp(Color(0xFF0A0F1A), secondary, 0.35f),
        tertiary = tertiary,
        onTertiary = Color.White,
        tertiaryContainer = lerp(Color.White, tertiary, 0.14f),
        onTertiaryContainer = lerp(Color(0xFF120A24), tertiary, 0.35f),
        background = baseBg,
        onBackground = Color(0xFF0B1324),
        surface = surface,
        onSurface = Color(0xFF0B1324),
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = Color(0xFF334155),
        surfaceContainerLowest = surfaceLowest,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest,
        outline = outline,
        outlineVariant = outlineVariant,
        error = StatusErrorDarkText,
        onError = Color.White,
        errorContainer = Color(0xFFFEE2E2),
        onErrorContainer = Color(0xFF7F1D1D)
    )
}

/**
 * ZedSecure-inspired adaptive backdrop:
 * - Liquid Glass: rich layered ambient glow behind transparent/frosted glass (auto-lightened on ≤4GB RAM)
 * - Bento / Pixel / Classic: tailored atmospheric or crisp studio background.
 */
@Composable
fun ShardyAuroraBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val extended = LocalExtendedColors.current
    val bg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
    ) {
        val drawGlow = !extended.colorPalette.isPureBlackDark &&
            extended.designStyle != ShardyDesignStyle.CLASSIC &&
            (extended.isDark || extended.designStyle == ShardyDesignStyle.LIQUID_GLASS)

        if (drawGlow) {
            val baseAlpha = when {
                extended.designStyle == ShardyDesignStyle.LIQUID_GLASS && extended.isDark ->
                    if (extended.isLowRamDevice) 0.18f else 0.30f
                extended.designStyle == ShardyDesignStyle.LIQUID_GLASS && !extended.isDark ->
                    if (extended.isLowRamDevice) 0.12f else 0.22f
                extended.themeMode == ShardyThemeMode.AMOLED_DARK -> 0.10f
                else -> 0.20f
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = baseAlpha), Color.Transparent),
                        center = Offset(w * 0.84f, h * 0.08f),
                        radius = w * 0.74f
                    ),
                    radius = w * 0.74f,
                    center = Offset(w * 0.84f, h * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = baseAlpha * 0.82f), Color.Transparent),
                        center = Offset(w * 0.14f, h * 0.32f),
                        radius = w * 0.66f
                    ),
                    radius = w * 0.66f,
                    center = Offset(w * 0.14f, h * 0.32f)
                )
                if (!extended.isLowRamDevice) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(tertiary.copy(alpha = baseAlpha * 0.72f), Color.Transparent),
                            center = Offset(w * 0.76f, h * 0.68f),
                            radius = w * 0.70f
                        ),
                        radius = w * 0.70f,
                        center = Offset(w * 0.76f, h * 0.68f)
                    )
                }
            }
        }
        content()
    }
}

@Composable
fun OfflineAiTheme(
    themeMode: ShardyThemeMode = ShardyThemeMode.NAVY_DARK,
    colorPalette: ShardyColorPalette = ShardyColorPalette.CYAN,
    designStyle: ShardyDesignStyle = ShardyDesignStyle.LIQUID_GLASS,
    glassMaterial: GlassMaterialMode = GlassMaterialMode.TRANSPARENT,
    actionControlShape: ActionControlShape = ActionControlShape.BUTTON,
    bentoCornerStyle: BentoCornerStyle = BentoCornerStyle.ROUND,
    bentoDensityMode: BentoDensityMode = BentoDensityMode.COMFORTABLE,
    uiLanguage: ShardyUiLanguage = ShardyUiLanguage.FA,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isLowRam = remember(context) { detectLowRamDevice(context) }
    val colorScheme = buildShardyColorScheme(themeMode, colorPalette, designStyle)
    val strings = ShardyStringCatalog.forLanguage(uiLanguage)
    val frosted = glassMaterial == GlassMaterialMode.FROSTED || isLowRam

    // ZedSecure GlassPalette.of(dark, prefs) derived translucent / frosted fill tokens
    val glassFill = when {
        themeMode.isDark && frosted -> colorScheme.surface.copy(alpha = 0.88f)
        themeMode.isDark -> colorScheme.surface.copy(alpha = 0.56f)
        frosted -> Color.White.copy(alpha = 0.90f)
        else -> Color.White.copy(alpha = 0.66f)
    }
    val glassChrome = when {
        themeMode.isDark && frosted -> colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
        themeMode.isDark -> colorScheme.surfaceContainerHigh.copy(alpha = 0.68f)
        frosted -> Color.White.copy(alpha = 0.94f)
        else -> Color.White.copy(alpha = 0.74f)
    }

    val extended = if (themeMode.isDark) {
        OfflineAiExtendedColors(
            themeMode = themeMode,
            colorPalette = colorPalette,
            designStyle = designStyle,
            glassMaterial = glassMaterial,
            actionControlShape = actionControlShape,
            bentoCornerStyle = bentoCornerStyle,
            bentoDensityMode = bentoDensityMode,
            isLowRamDevice = isLowRam,
            cardBorder = if (designStyle == ShardyDesignStyle.LIQUID_GLASS) Color(0x40FFFFFF) else colorScheme.outline,
            surfaceElevated = colorScheme.surfaceContainerHigh,
            surfaceHighlight = colorScheme.surfaceContainerHighest,
            textMuted = Color(0xFFAAB8D0),
            accentStart = colorScheme.primary,
            accentEnd = colorScheme.tertiary,
            glassFill = glassFill,
            glassChrome = glassChrome,
            glassBorder = Color(0x4DFFFFFF),
            glassRimHi = Color(0x8AFFFFFF),
            glassRimLo = Color(0x28FFFFFF),
            statusSuccessText = Color(0xFF34D399),
            statusWarningText = Color(0xFFFBBF24),
            statusErrorText = Color(0xFFF87171),
            sections = DarkSectionAccents,
            isDark = true
        )
    } else {
        OfflineAiExtendedColors(
            themeMode = themeMode,
            colorPalette = colorPalette,
            designStyle = designStyle,
            glassMaterial = glassMaterial,
            actionControlShape = actionControlShape,
            bentoCornerStyle = bentoCornerStyle,
            bentoDensityMode = bentoDensityMode,
            isLowRamDevice = isLowRam,
            cardBorder = if (designStyle == ShardyDesignStyle.LIQUID_GLASS) Color(0x360F172A) else colorScheme.outline,
            surfaceElevated = colorScheme.surfaceContainerHigh,
            surfaceHighlight = colorScheme.surfaceContainerHighest,
            textMuted = Color(0xFF475569),
            accentStart = colorScheme.primary,
            accentEnd = colorScheme.secondary,
            glassFill = glassFill,
            glassChrome = glassChrome,
            glassBorder = Color(0xB8FFFFFF),
            glassRimHi = Color.White,
            glassRimLo = Color(0x300F172A),
            statusSuccessText = StatusSuccessDarkText,
            statusWarningText = StatusWarningDarkText,
            statusErrorText = StatusErrorDarkText,
            sections = LightSectionAccents,
            isDark = false
        )
    }

    val typography = remember(uiLanguage) {
        if (uiLanguage == ShardyUiLanguage.EN) {
            OfflineAiTypography.copy(
                displaySmall = OfflineAiTypography.displaySmall.copy(fontFamily = FontFamily.SansSerif),
                headlineLarge = OfflineAiTypography.headlineLarge.copy(fontFamily = FontFamily.SansSerif),
                headlineMedium = OfflineAiTypography.headlineMedium.copy(fontFamily = FontFamily.SansSerif),
                headlineSmall = OfflineAiTypography.headlineSmall.copy(fontFamily = FontFamily.SansSerif),
                titleLarge = OfflineAiTypography.titleLarge.copy(fontFamily = FontFamily.SansSerif),
                titleMedium = OfflineAiTypography.titleMedium.copy(fontFamily = FontFamily.SansSerif),
                titleSmall = OfflineAiTypography.titleSmall.copy(fontFamily = FontFamily.SansSerif),
                bodyLarge = OfflineAiTypography.bodyLarge.copy(fontFamily = FontFamily.SansSerif),
                bodyMedium = OfflineAiTypography.bodyMedium.copy(fontFamily = FontFamily.SansSerif),
                bodySmall = OfflineAiTypography.bodySmall.copy(fontFamily = FontFamily.SansSerif),
                labelLarge = OfflineAiTypography.labelLarge.copy(fontFamily = FontFamily.SansSerif),
                labelMedium = OfflineAiTypography.labelMedium.copy(fontFamily = FontFamily.SansSerif),
                labelSmall = OfflineAiTypography.labelSmall.copy(fontFamily = FontFamily.SansSerif)
            )
        } else {
            OfflineAiTypography
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides strings.layoutDirection,
        LocalShardyStrings provides strings,
        LocalExtendedColors provides extended
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
