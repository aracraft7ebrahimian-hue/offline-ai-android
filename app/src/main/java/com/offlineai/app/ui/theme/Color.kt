package com.offlineai.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Brand gradient: Turquoise -> Cyan -> Violet/Purple
val BrandTurquoise = Color(0xFF14F1D9)
val BrandCyan = Color(0xFF06B6D4)
val BrandViolet = Color(0xFF8B5CF6)
val BrandPurple = Color(0xFF7C3AED)

val BrandGradientHorizontal = Brush.horizontalGradient(
    colors = listOf(BrandTurquoise, BrandCyan, BrandViolet)
)

val BrandGradientDiagonal = Brush.linearGradient(
    colors = listOf(BrandTurquoise, BrandCyan, BrandViolet)
)

// Dark Theme Palette (Default)
val DarkBackground = Color(0xFF090D16)
val DarkSurface = Color(0xFF111827)
val DarkSurfaceElevated = Color(0xFF182235)
val DarkSurfaceHighlight = Color(0xFF212E47)
val DarkBorder = Color(0xFF26334D)
val DarkTextPrimary = Color(0xFFF3F6FC)
val DarkTextSecondary = Color(0xFF9AA8C2)
val DarkTextMuted = Color(0xFF6B7A96)

// Light Theme Palette
val LightBackground = Color(0xFFF5F7FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFEDF2FA)
val LightSurfaceHighlight = Color(0xFFE2E9F5)
val LightBorder = Color(0xFFD6DFEE)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF475569)
val LightTextMuted = Color(0xFF64748B)

// Semantic Colors
val StatusSuccess = Color(0xFF10B981)
val StatusWarning = Color(0xFFF59E0B)
val StatusError = Color(0xFFEF4444)
val RecordCrimson = Color(0xFFF43F5E)
