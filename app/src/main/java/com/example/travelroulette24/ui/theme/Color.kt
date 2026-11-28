package com.example.travelroulette24.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalIsColorblindMode = staticCompositionLocalOf { false }

val OceanPrimary = Color(0xFF0F52BA)
val OceanOnPrimary = Color(0xFFFFFFFF)
val OceanPrimaryContainer = Color(0xFFDCE5FD)
val OceanOnPrimaryContainer = Color(0xFF001B3F)

val CoralSecondary = Color(0xFFFF5722)
val CoralOnSecondary = Color(0xFFFFFFFF)
val CoralSecondaryContainer = Color(0xFFFFDBCF)
val CoralOnSecondaryContainer = Color(0xFF380D00)

val EmeraldTertiary = Color(0xFF0D9488)
val EmeraldOnTertiary = Color(0xFFFFFFFF)
val EmeraldTertiaryContainer = Color(0xFFCCFBF1)
val EmeraldOnTertiaryContainer = Color(0xFF00201D)

val DarkSurface = Color(0xFF0F172A)
val DarkSurfaceVariant = Color(0xFF1E293B)
val LightSurface = Color(0xFFF8FAFC)
val LightSurfaceVariant = Color(0xFFF1F5F9)

// Okabe-Ito Colorblind-Safe Palette (Deuteranopia, Protanopia, Tritanopia friendly)
val OkabeBlue = Color(0xFF0072B2)          // Primary
val OkabeOnBlue = Color(0xFFFFFFFF)
val OkabeSkyBlueContainer = Color(0xFFD6EEFA)
val OkabeOnSkyBlueContainer = Color(0xFF002438)

val OkabeOrange = Color(0xFFC87A00)        // Secondary (darkened slightly for WCAG AA white/dark contrast)
val OkabeOnOrange = Color(0xFFFFFFFF)
val OkabeYellowContainer = Color(0xFFFDF3CC)
val OkabeOnYellowContainer = Color(0xFF2E1E00)

val OkabeBluishGreen = Color(0xFF009E73)   // Tertiary
val OkabeOnBluishGreen = Color(0xFFFFFFFF)
val OkabeBluishGreenContainer = Color(0xFFD0F5EA)
val OkabeOnBluishGreenContainer = Color(0xFF00291D)

val OkabeVermillion = Color(0xFFD55E00)    // Error / Alert (distinct from green for red-green colorblindness)
val OkabeOnVermillion = Color(0xFFFFFFFF)
val OkabeVermillionContainer = Color(0xFFFFE0CC)
val OkabeOnVermillionContainer = Color(0xFF3D1700)

val OkabePurpleOutline = Color(0xFFCC79A7)
val OkabeSurface = Color(0xFFFAFAFA)
val OkabeSurfaceVariant = Color(0xFFEDF2F7)
val OkabeOnSurface = Color(0xFF111827)
val OkabeOnSurfaceVariant = Color(0xFF374151)