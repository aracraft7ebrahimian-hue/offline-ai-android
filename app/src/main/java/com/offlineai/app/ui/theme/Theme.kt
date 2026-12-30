package com.offlineai.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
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
        accentStart = BrandTurquoise,
        accentEnd = BrandViolet,
        isDark = true
    )
}

private val NavyDarkColors = darkColorScheme(
    primary = BrandCyan,
    onPrimary = Color(0xFF04131D),
    primaryContainer = Color(0xFF0D3B52),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = BrandViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2D1E5F),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = BrandTurquoise,
    onTertiary = Color(0xFF04221E),
    background = NavyBackground,
    onBackground = NavyTextPrimary,
    surface = NavySurface,
    onSurface = NavyTextPrimary,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = NavyTextSecondary,
    outline = NavyBorder,
    error = StatusError,
    onError = Color.White
)

private val AmoledDarkColors = darkColorScheme(
    primary = AmoledAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A1645),
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = AmoledAccentGlow,
    onSecondary = Color(0xFF1A092E),
    secondaryContainer = Color(0xFF23163B),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = BrandTurquoise,
    onTertiary = Color(0xFF04221E),
    background = AmoledBackground,
    onBackground = AmoledTextPrimary,
    surface = AmoledSurface,
    onSurface = AmoledTextPrimary,
    surfaceVariant = AmoledSurfaceElevated,
    onSurfaceVariant = AmoledTextSecondary,
    outline = AmoledBorder,
    error = StatusError,
    onError = Color.White
)

private val CleanLightColors = lightColorScheme(
    primary = CleanLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = BrandPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF2E1065),
    tertiary = Color(0xFF0D9488),
    onTertiary = Color.White,
    background = CleanLightBackground,
    onBackground = CleanLightTextPrimary,
    surface = CleanLightSurface,
    onSurface = CleanLightTextPrimary,
    surfaceVariant = CleanLightSurfaceElevated,
    onSurfaceVariant = CleanLightTextSecondary,
    outline = CleanLightBorder,
    error = StatusError,
    onError = Color.White
)

private val WarmCreamColors = lightColorScheme(
    primary = CreamPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = CreamAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF5E8FF),
    onSecondaryContainer = Color(0xFF3B0764),
    tertiary = Color(0xFF0891B2),
    onTertiary = Color.White,
    background = CreamBackground,
    onBackground = CreamTextPrimary,
    surface = CreamSurface,
    onSurface = CreamTextPrimary,
    surfaceVariant = CreamSurfaceElevated,
    onSurfaceVariant = CreamTextSecondary,
    outline = CreamBorder,
    error = StatusError,
    onError = Color.White
)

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
            accentStart = BrandTurquoise,
            accentEnd = BrandViolet,
            isDark = true
        )
        ShardyThemeMode.AMOLED_DARK -> OfflineAiExtendedColors(
            themeMode = themeMode,
            cardBorder = AmoledBorder,
            surfaceElevated = AmoledSurfaceElevated,
            surfaceHighlight = AmoledSurfaceHighlight,
            textMuted = AmoledTextMuted,
            accentStart = AmoledAccentGlow,
            accentEnd = BrandPurple,
            isDark = true
        )
        ShardyThemeMode.CLEAN_LIGHT -> OfflineAiExtendedColors(
            themeMode = themeMode,
            cardBorder = CleanLightBorder,
            surfaceElevated = CleanLightSurfaceElevated,
            surfaceHighlight = CleanLightSurfaceHighlight,
            textMuted = CleanLightTextMuted,
            accentStart = Color(0xFF06B6D4),
            accentEnd = Color(0xFF0891B2),
            isDark = false
        )
        ShardyThemeMode.WARM_CREAM -> OfflineAiExtendedColors(
            themeMode = themeMode,
            cardBorder = CreamBorder,
            surfaceElevated = CreamSurfaceElevated,
            surfaceHighlight = CreamSurfaceHighlight,
            textMuted = CreamTextMuted,
            accentStart = Color(0xFF9333EA),
            accentEnd = Color(0xFF7C3AED),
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
