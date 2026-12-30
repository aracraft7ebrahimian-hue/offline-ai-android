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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.offlineai.app.core.storage.ShardyThemeMode

@Immutable
data class OfflineAiExtendedColors(
    val themeMode: ShardyThemeMode,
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

private val NavyDarkColors = darkColorScheme(
    primary = BrandCyan,
    onPrimary = Color(0xFF031520),
    primaryContainer = Color(0xFF0E3A54),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF061B3A),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = BrandViolet,
    onTertiary = Color(0xFF1B0633),
    tertiaryContainer = Color(0xFF3B1764),
    onTertiaryContainer = Color(0xFFF3E8FF),
    background = NavyBackground,
    onBackground = NavyTextPrimary,
    surface = NavySurface,
    onSurface = NavyTextPrimary,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = NavyTextSecondary,
    surfaceContainerLowest = NavySurfaceLowest,
    surfaceContainerLow = NavySurfaceLow,
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavySurfaceElevated,
    surfaceContainerHighest = NavySurfaceHighlight,
    outline = NavyBorder,
    outlineVariant = Color(0xFF1F2D59),
    error = Color(0xFFF87171),
    onError = Color(0xFF3B0606),
    errorContainer = Color(0xFF5A1620),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val AmoledDarkColors = darkColorScheme(
    primary = BrandCyan,
    onPrimary = Color(0xFF031520),
    primaryContainer = Color(0xFF0B3247),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = AmoledAccentGlow,
    onSecondary = Color(0xFF1D0736),
    secondaryContainer = Color(0xFF341657),
    onSecondaryContainer = Color(0xFFF3E8FF),
    tertiary = BrandMagenta,
    onTertiary = Color(0xFF2E0538),
    tertiaryContainer = Color(0xFF4A1154),
    onTertiaryContainer = Color(0xFFFAE8FF),
    background = AmoledBackground,
    onBackground = AmoledTextPrimary,
    surface = AmoledSurface,
    onSurface = AmoledTextPrimary,
    surfaceVariant = AmoledSurfaceElevated,
    onSurfaceVariant = AmoledTextSecondary,
    surfaceContainerLowest = AmoledSurfaceLowest,
    surfaceContainerLow = AmoledSurfaceLow,
    surfaceContainer = AmoledSurface,
    surfaceContainerHigh = AmoledSurfaceElevated,
    surfaceContainerHighest = AmoledSurfaceHighlight,
    outline = AmoledBorder,
    outlineVariant = Color(0xFF231D3B),
    error = Color(0xFFF87171),
    onError = Color(0xFF3B0606),
    errorContainer = Color(0xFF52131B),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val CleanLightColors = lightColorScheme(
    primary = CleanLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = BrandBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Color(0xFF7E22CE),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF3E8FF),
    onTertiaryContainer = Color(0xFF3B0764),
    background = CleanLightBackground,
    onBackground = CleanLightTextPrimary,
    surface = CleanLightSurface,
    onSurface = CleanLightTextPrimary,
    surfaceVariant = CleanLightSurfaceElevated,
    onSurfaceVariant = CleanLightTextSecondary,
    surfaceContainerLowest = CleanLightSurfaceLowest,
    surfaceContainerLow = CleanLightSurfaceLow,
    surfaceContainer = CleanLightSurface,
    surfaceContainerHigh = CleanLightSurfaceElevated,
    surfaceContainerHighest = CleanLightSurfaceHighlight,
    outline = CleanLightBorder,
    outlineVariant = Color(0xFFD5E3EE),
    error = StatusErrorDarkText,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val WarmCreamColors = lightColorScheme(
    primary = CreamPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEFE2FF),
    onPrimaryContainer = Color(0xFF3B0764),
    secondary = BrandBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = CleanLightPrimary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF083344),
    background = CreamBackground,
    onBackground = CreamTextPrimary,
    surface = CreamSurface,
    onSurface = CreamTextPrimary,
    surfaceVariant = CreamSurfaceElevated,
    onSurfaceVariant = CreamTextSecondary,
    surfaceContainerLowest = CreamSurfaceLowest,
    surfaceContainerLow = CreamSurfaceLow,
    surfaceContainer = CreamSurface,
    surfaceContainerHigh = CreamSurfaceElevated,
    surfaceContainerHighest = CreamSurfaceHighlight,
    outline = CreamBorder,
    outlineVariant = Color(0xFFDFD3C2),
    error = StatusErrorDarkText,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

/**
 * Calm dark Aurora backdrop for Navy & AMOLED dark themes (DESIGN.md),
 * and clean minimal backdrop for White & Warm Cream light themes.
 */
@Composable
fun ShardyAuroraBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val extended = LocalExtendedColors.current
    val bg = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
    ) {
        if (extended.isDark) {
            val auroraAlpha = if (extended.themeMode == ShardyThemeMode.AMOLED_DARK) 0.14f else 0.22f
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BrandCyan.copy(alpha = auroraAlpha), Color.Transparent),
                        center = Offset(w * 0.85f, h * 0.08f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.85f, h * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BrandBlue.copy(alpha = auroraAlpha * 0.9f), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.26f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.15f, h * 0.26f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BrandViolet.copy(alpha = auroraAlpha * 0.85f), Color.Transparent),
                        center = Offset(w * 0.78f, h * 0.62f),
                        radius = w * 0.70f
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.78f, h * 0.62f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BrandMagenta.copy(alpha = auroraAlpha * 0.55f), Color.Transparent),
                        center = Offset(w * 0.20f, h * 0.88f),
                        radius = w * 0.55f
                    ),
                    radius = w * 0.55f,
                    center = Offset(w * 0.20f, h * 0.88f)
                )
            }
        }
        content()
    }
}

@Composable
fun OfflineAiTheme(
    themeMode: ShardyThemeMode = ShardyThemeMode.NAVY_DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ShardyThemeMode.NAVY_DARK -> NavyDarkColors
        ShardyThemeMode.AMOLED_DARK -> AmoledDarkColors
        ShardyThemeMode.CLEAN_LIGHT -> CleanLightColors
        ShardyThemeMode.WARM_CREAM -> WarmCreamColors
    }

    val extended = when (themeMode) {
        ShardyThemeMode.NAVY_DARK -> OfflineAiExtendedColors(
            themeMode = themeMode,
            cardBorder = NavyBorder,
            surfaceElevated = NavySurfaceElevated,
            surfaceHighlight = NavySurfaceHighlight,
            textMuted = NavyTextMuted,
            accentStart = BrandCyan,
            accentEnd = BrandViolet,
            glassFill = Color(0x88141C3C),
            glassBorder = Color(0x5522D3EE),
            statusSuccessText = Color(0xFF34D399),
            statusWarningText = Color(0xFFFBBF24),
            statusErrorText = Color(0xFFF87171),
            isDark = true
        )
        ShardyThemeMode.AMOLED_DARK -> OfflineAiExtendedColors(
            themeMode = themeMode,
            cardBorder = AmoledBorder,
            surfaceElevated = AmoledSurfaceElevated,
            surfaceHighlight = AmoledSurfaceHighlight,
            textMuted = AmoledTextMuted,
            accentStart = BrandCyan,
            accentEnd = BrandMagenta,
            glassFill = Color(0x99110F1E),
            glassBorder = Color(0x55A855F7),
            statusSuccessText = Color(0xFF34D399),
            statusWarningText = Color(0xFFFBBF24),
            statusErrorText = Color(0xFFF87171),
            isDark = true
        )
        ShardyThemeMode.CLEAN_LIGHT -> OfflineAiExtendedColors(
            themeMode = themeMode,
            cardBorder = CleanLightBorder,
            surfaceElevated = CleanLightSurfaceElevated,
            surfaceHighlight = CleanLightSurfaceHighlight,
            textMuted = CleanLightTextMuted,
            accentStart = CleanLightPrimary,
            accentEnd = BrandBlue,
            glassFill = CleanLightSurfaceLow,
            glassBorder = CleanLightBorder,
            statusSuccessText = StatusSuccessDarkText,
            statusWarningText = StatusWarningDarkText,
            statusErrorText = StatusErrorDarkText,
            isDark = false
        )
        ShardyThemeMode.WARM_CREAM -> OfflineAiExtendedColors(
            themeMode = themeMode,
            cardBorder = CreamBorder,
            surfaceElevated = CreamSurfaceElevated,
            surfaceHighlight = CreamSurfaceHighlight,
            textMuted = CreamTextMuted,
            accentStart = CreamPrimary,
            accentEnd = BrandBlue,
            glassFill = CreamSurfaceLow,
            glassBorder = CreamBorder,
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
