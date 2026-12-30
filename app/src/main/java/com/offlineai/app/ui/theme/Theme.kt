package com.offlineai.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

@Immutable
data class OfflineAiExtendedColors(
    val cardBorder: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val textMuted: Color,
    val isDark: Boolean
)

val LocalExtendedColors = staticCompositionLocalOf {
    OfflineAiExtendedColors(
        cardBorder = DarkBorder,
        surfaceElevated = DarkSurfaceElevated,
        surfaceHighlight = DarkSurfaceHighlight,
        textMuted = DarkTextMuted,
        isDark = true
    )
}

private val DarkColors = darkColorScheme(
    primary = BrandCyan,
    onPrimary = Color(0xFF06131D),
    primaryContainer = Color(0xFF0E3A4C),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = BrandViolet,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF2E1E5C),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = BrandTurquoise,
    onTertiary = Color(0xFF04221E),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = StatusError,
    onError = Color.White
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0891B2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = BrandPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF2E1065),
    tertiary = Color(0xFF0D9488),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = StatusError,
    onError = Color.White
)

@Composable
fun OfflineAiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extended = if (darkTheme) {
        OfflineAiExtendedColors(
            cardBorder = DarkBorder,
            surfaceElevated = DarkSurfaceElevated,
            surfaceHighlight = DarkSurfaceHighlight,
            textMuted = DarkTextMuted,
            isDark = true
        )
    } else {
        OfflineAiExtendedColors(
            cardBorder = LightBorder,
            surfaceElevated = LightSurfaceElevated,
            surfaceHighlight = LightSurfaceHighlight,
            textMuted = LightTextMuted,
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
