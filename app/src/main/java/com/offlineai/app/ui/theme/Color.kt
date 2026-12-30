package com.offlineai.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Brand gradient: Turquoise -> Cyan -> Violet/Purple (aligned with Shardy official logo)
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

// Theme 1: Navy Dark (Default — matches #061532 Shardy logo background)
val NavyBackground = Color(0xFF061026)
val NavySurface = Color(0xFF0D1833)
val NavySurfaceElevated = Color(0xFF152345)
val NavySurfaceHighlight = Color(0xFF1E3059)
val NavyBorder = Color(0xFF233763)
val NavyTextPrimary = Color(0xFFF4F7FE)
val NavyTextSecondary = Color(0xFFA0B0CE)
val NavyTextMuted = Color(0xFF6D80A3)

// Theme 2: Pure Black AMOLED with soft purple glow
val AmoledBackground = Color(0xFF000000)
val AmoledSurface = Color(0xFF0A0A10)
val AmoledSurfaceElevated = Color(0xFF141220)
val AmoledSurfaceHighlight = Color(0xFF1F1B33)
val AmoledBorder = Color(0xFF2B2445)
val AmoledAccent = Color(0xFFA855F7)
val AmoledAccentGlow = Color(0xFFC084FC)
val AmoledTextPrimary = Color(0xFFF7F5FF)
val AmoledTextSecondary = Color(0xFFB3AAC9)
val AmoledTextMuted = Color(0xFF7D7496)

// Theme 3: Clean Crisp White with Turquoise (daylight legibility)
val CleanLightBackground = Color(0xFFF6F9FC)
val CleanLightSurface = Color(0xFFFFFFFF)
val CleanLightSurfaceElevated = Color(0xFFECF3F8)
val CleanLightSurfaceHighlight = Color(0xFFDCEAF3)
val CleanLightBorder = Color(0xFFCFDDE8)
val CleanLightPrimary = Color(0xFF0891B2)
val CleanLightTextPrimary = Color(0xFF0B1726)
val CleanLightTextSecondary = Color(0xFF425469)
val CleanLightTextMuted = Color(0xFF64788E)

// Theme 4: Warm Cream with Soft Purple
val CreamBackground = Color(0xFFFAF6F0)
val CreamSurface = Color(0xFFFFFDF9)
val CreamSurfaceElevated = Color(0xFFF3ECE2)
val CreamSurfaceHighlight = Color(0xFFE7DDD0)
val CreamBorder = Color(0xFFDDD1C2)
val CreamPrimary = Color(0xFF7C3AED)
val CreamAccent = Color(0xFF9333EA)
val CreamTextPrimary = Color(0xFF231B2E)
val CreamTextSecondary = Color(0xFF5A4E69)
val CreamTextMuted = Color(0xFF7F738E)

// Semantic Colors
val StatusSuccess = Color(0xFF10B981)
val StatusWarning = Color(0xFFF59E0B)
val StatusError = Color(0xFFEF4444)
val RecordCrimson = Color(0xFFF43F5E)
