package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val EdenDarkColorScheme = darkColorScheme(
    primary = EdenCrimson,
    onPrimary = Color.White,
    primaryContainer = EdenCrimsonContainer,
    onPrimaryContainer = EdenOnCrimsonContainer,
    secondary = EdenSteelSecondary,
    onSecondary = Color(0xFF111318),
    secondaryContainer = EdenSteelContainer,
    onSecondaryContainer = Color(0xFFE5EAF2),
    tertiary = EdenAmber,
    onTertiary = Color(0xFF271400),
    tertiaryContainer = EdenAmberContainer,
    onTertiaryContainer = EdenOnAmberContainer,
    background = EdenObsidian,
    onBackground = EdenTextPrimary,
    surface = EdenSlateSurface,
    onSurface = EdenTextPrimary,
    surfaceVariant = EdenElevatedCard,
    onSurfaceVariant = EdenTextSecondary,
    surfaceContainerLow = EdenSlateSurface,
    surfaceContainer = EdenElevatedCard,
    surfaceContainerHigh = EdenHighestSurface,
    outline = EdenOutline,
    outlineVariant = Color(0xFF222631),
    error = EdenErrorRed,
    onError = Color.White,
    errorContainer = EdenErrorContainer,
    onErrorContainer = Color(0xFFFEE2E2)
)

private val EdenLightColorScheme = lightColorScheme(
    primary = EdenLightCrimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADE),
    onPrimaryContainer = Color(0xFF5F0710),
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF1E293B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = EdenLightBg,
    onBackground = EdenLightOnBg,
    surface = EdenLightSurface,
    onSurface = EdenLightOnBg,
    surfaceVariant = EdenLightCard,
    onSurfaceVariant = EdenLightSecondaryText,
    surfaceContainerLow = EdenLightSurface,
    surfaceContainer = EdenLightCard,
    surfaceContainerHigh = Color(0xFFE1E4EA),
    outline = EdenLightOutline,
    error = Color(0xFFDC2626),
    onError = Color.White
)

val EdenShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EdenIptvTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) EdenDarkColorScheme else EdenLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = EdenTypography,
        shapes = EdenShapes,
        content = content
    )
}
