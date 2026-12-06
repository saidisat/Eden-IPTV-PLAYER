package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Cinema Obsidian Base Surfaces
val EdenObsidian = Color(0xFF07080B)
val EdenSlateSurface = Color(0xFF101217)
val EdenElevatedCard = Color(0xFF181B22)
val EdenHighestSurface = Color(0xFF232732)

// Crimson Red Theme
val EdenCrimson = Color(0xFFD91926)
val EdenCrimsonBright = Color(0xFFF23845)
val EdenCrimsonDeep = Color(0xFF7D0912)
val EdenCrimsonContainer = Color(0xFF4F0910)
val EdenOnCrimsonContainer = Color(0xFFFFDADF)

// Electric Blue Theme
val EdenRoyalBlue = Color(0xFF2563EB)
val EdenBlueBright = Color(0xFF3B82F6)
val EdenBlueDeep = Color(0xFF1E3A8A)
val EdenBlueContainer = Color(0xFF172554)
val EdenOnBlueContainer = Color(0xFFDBEAFE)

// Emerald Green Theme
val EdenEmeraldGreen = Color(0xFF16A34A)
val EdenGreenBright = Color(0xFF22C55E)
val EdenGreenDeep = Color(0xFF14532D)
val EdenGreenContainer = Color(0xFF052E16)
val EdenOnGreenContainer = Color(0xFFDCFCE7)

val EdenAmber = Color(0xFFF59E0B)
val EdenAmberContainer = Color(0xFF451A03)
val EdenOnAmberContainer = Color(0xFFFDE68A)

val EdenSteelSecondary = Color(0xFFC8D0DC)
val EdenSteelContainer = Color(0xFF282E3A)

val EdenTextPrimary = Color(0xFFF5F7FA)
val EdenTextSecondary = Color(0xFF9BA3B4)
val EdenOutline = Color(0xFF2F3542)
val EdenErrorRed = Color(0xFFEF4444)
val EdenErrorContainer = Color(0xFF7F1D1D)

// Light mode palette
val EdenLightBg = Color(0xFFF5F5F7)
val EdenLightSurface = Color(0xFFFFFFFF)
val EdenLightCard = Color(0xFFECEEF2)
val EdenLightCrimson = Color(0xFFC41420)
val EdenLightBlue = Color(0xFF1D4ED8)
val EdenLightGreen = Color(0xFF15803D)
val EdenLightOnBg = Color(0xFF101217)
val EdenLightSecondaryText = Color(0xFF4B5563)
val EdenLightOutline = Color(0xFFD1D5DB)

data class EdenAccentPalette(
    val primary: Color,
    val bright: Color,
    val deep: Color,
    val container: Color,
    val onContainer: Color
)

val EdenRedAccent = EdenAccentPalette(
    primary = EdenCrimson,
    bright = EdenCrimsonBright,
    deep = EdenCrimsonDeep,
    container = EdenCrimsonContainer,
    onContainer = EdenOnCrimsonContainer
)

val EdenBlueAccent = EdenAccentPalette(
    primary = EdenRoyalBlue,
    bright = EdenBlueBright,
    deep = EdenBlueDeep,
    container = EdenBlueContainer,
    onContainer = EdenOnBlueContainer
)

val EdenGreenAccent = EdenAccentPalette(
    primary = EdenEmeraldGreen,
    bright = EdenGreenBright,
    deep = EdenGreenDeep,
    container = EdenGreenContainer,
    onContainer = EdenOnGreenContainer
)
