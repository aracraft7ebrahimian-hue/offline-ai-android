package com.offlineai.app.ui.theme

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.offlineai.app.core.storage.ShardyColorPalette
import com.offlineai.app.core.storage.ShardyThemeMode

@Immutable
data class OfflineAiExtendedColors(
    val themeMode: ShardyThemeMode,
    val colorPalette: ShardyColorPalette = ShardyColorPalette.CYAN,
    val cardBorder: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val textMuted: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val glassFill: Color,
    val glassBorder: Color,
    val statusSuccessText: Color,
    val statusWarningText: Color,
    val statusErrorText: Color,
    val isDark: Boolean
) {
    val accentBrush: Brush
        get() = Brush.horizontalGradient(listOf(accentStart, accentEnd))
}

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
        glassFill = Color(0x66141C3C),
        glassBorder = Color(0x5522D3EE),
        statusSuccessText = StatusSuccess,
        statusWarningText = StatusWarning,
        statusErrorText = StatusError,
        isDark = true
    )
}

private fun buildShardyColorScheme(
    themeMode: ShardyThemeMode,
    palette: ShardyColorPalette
) = if (themeMode.isDark) {
    val pureBlack = themeMode == ShardyThemeMode.AMOLED_DARK || palette.isPureBlackDark
    val primary = Color(palette.darkPrimaryArgb)
    val secondary = Color(palette.darkSecondaryArgb)
    val tertiary = Color(palette.darkTertiaryArgb)
    val baseBg = if (pureBlack) Color(0xFF000000) else Color(palette.darkBgArgb)
    val surfaceLowest = if (pureBlack) Color(0xFF000000) else lerp(baseBg, Color.Black, 0.28f)
    val surfaceLow = if (pureBlack) Color(0xFF0A0A0F) else lerp(baseBg, Color.White, 0.045f)
    val surface = if (pureBlack) Color(0xFF101018) else lerp(baseBg, Color.White, 0.08f)
    val surfaceHigh = if (pureBlack) Color(0xFF181822) else lerp(baseBg, Color.White, 0.13f)
    val surfaceHighest = if (pureBlack) Color(0xFF22222F) else lerp(baseBg, Color.White, 0.18f)
    val outline = if (pureBlack) lerp(Color(0xFF2B2B38), primary, 0.22f) else lerp(surfaceHighest, primary, 0.24f)
    val outlineVariant = if (pureBlack) Color(0xFF1E1E28) else lerp(surfaceHigh, primary, 0.14f)

    darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF070B12),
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
        onSurfaceVariant = Color(0xFFC4CEE0),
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
    val baseBg = if (warm) lerp(CreamBackground, rawLightBg, 0.35f) else rawLightBg
    val surfaceLowest = if (warm) Color(0xFFFFFDF9) else Color.White
    val surfaceLow = lerp(baseBg, primary, 0.035f)
    val surface = lerp(baseBg, primary, 0.065f)
    val surfaceHigh = lerp(baseBg, primary, 0.105f)
    val surfaceHighest = lerp(baseBg, primary, 0.15f)
    val outline = lerp(Color(0xFFC4CDD8), primary, 0.24f)
    val outlineVariant = lerp(Color(0xFFD8E0E9), primary, 0.15f)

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
 * Calm dark Aurora backdrop tinted with the user's active ShardyColorPalette,
 * true pitch-black for PURE_BLACK / AMOLED dark, and clean minimal backdrop for light modes.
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
        if (extended.isDark && !extended.colorPalette.isPureBlackDark) {
            val auroraAlpha = if (extended.themeMode == ShardyThemeMode.AMOLED_DARK) 0.11f else 0.21f
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = auroraAlpha), Color.Transparent),
                        center = Offset(w * 0.85f, h * 0.08f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.85f, h * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = auroraAlpha * 0.85f), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.26f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.15f, h * 0.26f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiary.copy(alpha = auroraAlpha * 0.80f), Color.Transparent),
                        center = Offset(w * 0.78f, h * 0.62f),
                        radius = w * 0.70f
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.78f, h * 0.62f)
                )
            }
        }
        content()
    }
}

@Composable
fun OfflineAiTheme(
    themeMode: ShardyThemeMode = ShardyThemeMode.NAVY_DARK,
    colorPalette: ShardyColorPalette = ShardyColorPalette.CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme = buildShardyColorScheme(themeMode, colorPalette)

    val extended = if (themeMode.isDark) {
        OfflineAiExtendedColors(
            themeMode = themeMode,
            colorPalette = colorPalette,
            cardBorder = colorScheme.outline,
            surfaceElevated = colorScheme.surfaceContainerHigh,
            surfaceHighlight = colorScheme.surfaceContainerHighest,
            textMuted = Color(0xFFA6B4CC),
            accentStart = colorScheme.primary,
            accentEnd = colorScheme.tertiary,
            glassFill = colorScheme.surface.copy(alpha = 0.88f),
            glassBorder = colorScheme.primary.copy(alpha = 0.38f),
            statusSuccessText = Color(0xFF34D399),
            statusWarningText = Color(0xFFFBBF24),
            statusErrorText = Color(0xFFF87171),
            isDark = true
        )
    } else {
        OfflineAiExtendedColors(
            themeMode = themeMode,
            colorPalette = colorPalette,
            cardBorder = colorScheme.outline,
            surfaceElevated = colorScheme.surfaceContainerHigh,
            surfaceHighlight = colorScheme.surfaceContainerHighest,
            textMuted = Color(0xFF475569),
            accentStart = colorScheme.primary,
            accentEnd = colorScheme.secondary,
            glassFill = colorScheme.surfaceContainerLow,
            glassBorder = colorScheme.outline,
            statusSuccessText = StatusSuccessDarkText,
            statusWarningText = StatusWarningDarkText,
            statusErrorText = StatusErrorDarkText,
            isDark = false
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalExtendedColors provides extended
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OfflineAiTypography,
            content = content
        )
    }
}
