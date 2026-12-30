package com.offlineai.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Official Shardy Brand Palette (DESIGN.md)
val BrandCyan = Color(0xFF22D3EE)
val BrandTurquoise = BrandCyan
val BrandBlue = Color(0xFF2563EB)
val BrandViolet = Color(0xFFA855F7)
val BrandMagenta = Color(0xFFD946EF)
val BrandPurple = Color(0xFF7C3AED)

val BrandGradientHorizontal = Brush.horizontalGradient(
    colors = listOf(BrandCyan, BrandBlue, BrandViolet)
)

val BrandGradientDiagonal = Brush.linearGradient(
    colors = listOf(BrandCyan, BrandBlue, BrandViolet, BrandMagenta)
)

// Dark Variant 1: Navy Aurora (#0B1026) — 5 M3 surface container tiers + 4.5:1+ contrast
val NavyBackground = Color(0xFF0B1026)
val NavySurfaceLowest = Color(0xFF070B1C)
val NavySurfaceLow = Color(0xFF101733)
val NavySurface = Color(0xFF141C3C)
val NavySurfaceElevated = Color(0xFF1C264E)
val NavySurfaceHighlight = Color(0xFF253263)
val NavyBorder = Color(0xFF2C3D75)
val NavyTextPrimary = Color(0xFFF4F7FF)
val NavyTextSecondary = Color(0xFFBDCBE6)
val NavyTextMuted = Color(0xFF9BAFD6) // >7:1 contrast on #141C3C

// Dark Variant 2: Pure Black AMOLED (#000000) — 5 M3 surface container tiers + 4.5:1+ contrast
val AmoledBackground = Color(0xFF000000)
val AmoledSurfaceLowest = Color(0xFF000000)
val AmoledSurfaceLow = Color(0xFF0B0A14)
val AmoledSurface = Color(0xFF110F1E)
val AmoledSurfaceElevated = Color(0xFF1A162E)
val AmoledSurfaceHighlight = Color(0xFF241F3D)
val AmoledBorder = Color(0xFF332B52)
val AmoledAccent = Color(0xFFA855F7)
val AmoledAccentGlow = Color(0xFFC084FC)
val AmoledTextPrimary = Color(0xFFF8F6FF)
val AmoledTextSecondary = Color(0xFFC6BFE0)
val AmoledTextMuted = Color(0xFFA398C4) // >6.8:1 contrast on #110F1E

// Light Variant 1: Clean White (#FFFFFF) — 5 M3 surface container tiers + 4.5:1+ contrast
val CleanLightBackground = Color(0xFFFFFFFF)
val CleanLightSurfaceLowest = Color(0xFFFFFFFF)
val CleanLightSurfaceLow = Color(0xFFF5F9FC)
val CleanLightSurface = Color(0xFFF0F6FA)
val CleanLightSurfaceElevated = Color(0xFFE4EFF6)
val CleanLightSurfaceHighlight = Color(0xFFD6E6F0)
val CleanLightBorder = Color(0xFFC2D6E6)
val CleanLightPrimary = Color(0xFF0E7490) // 5.4:1 contrast on white
val CleanLightTextPrimary = Color(0xFF0A1324)
val CleanLightTextSecondary = Color(0xFF334459)
val CleanLightTextMuted = Color(0xFF465B73) // >6.1:1 contrast on #F0F6FA

// Light Variant 2: Warm Cream (#FAF6EE) — 5 M3 surface container tiers + 4.5:1+ contrast
val CreamBackground = Color(0xFFFAF6EE)
val CreamSurfaceLowest = Color(0xFFFFFDF9)
val CreamSurfaceLow = Color(0xFFF5EFE4)
val CreamSurface = Color(0xFFEFE7D9)
val CreamSurfaceElevated = Color(0xFFE7DCCB)
val CreamSurfaceHighlight = Color(0xFFDDD0BC)
val CreamBorder = Color(0xFFCFC0AA)
val CreamPrimary = Color(0xFF7E22CE) // 6.3:1 contrast on cream
val CreamAccent = Color(0xFF9333EA)
val CreamTextPrimary = Color(0xFF1F172A)
val CreamTextSecondary = Color(0xFF443754)
val CreamTextMuted = Color(0xFF564869) // >6.1:1 contrast on #EFE7D9

// Semantic Status Colors (accessible on both dark & light containers)
val StatusSuccess = Color(0xFF10B981)
val StatusSuccessDarkText = Color(0xFF047857)
val StatusWarning = Color(0xFFF59E0B)
val StatusWarningDarkText = Color(0xFFB45309)
val StatusError = Color(0xFFEF4444)
val StatusErrorDarkText = Color(0xFFB91C1C)
val RecordCrimson = Color(0xFFF43F5E)
