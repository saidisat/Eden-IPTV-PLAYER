package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.AppThemeColor

val LocalEdenAccent = staticCompositionLocalOf { EdenRedAccent }

private fun buildDarkColorScheme(accent: EdenAccentPalette): ColorScheme = darkColorScheme(
    primary = accent.primary,
    onPrimary = Color.White,
    primaryContainer = accent.container,
    onPrimaryContainer = accent.onContainer,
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

private fun buildLightColorScheme(themeColor: AppThemeColor): ColorScheme {
    val (primary, container, onContainer) = when (themeColor) {
        AppThemeColor.RED -> Triple(EdenLightCrimson, Color(0xFFFFDADE), Color(0xFF5F0710))
        AppThemeColor.BLUE -> Triple(EdenLightBlue, Color(0xFFDBEAFE), Color(0xFF1E3A8A))
        AppThemeColor.GREEN -> Triple(EdenLightGreen, Color(0xFFDCFCE7), Color(0xFF14532D))
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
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
}

val EdenShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun accentForThemeColor(themeColor: AppThemeColor): EdenAccentPalette = when (themeColor) {
    AppThemeColor.RED -> EdenRedAccent
    AppThemeColor.BLUE -> EdenBlueAccent
    AppThemeColor.GREEN -> EdenGreenAccent
}

@Composable
fun EdenIptvTheme(
    darkTheme: Boolean = true,
    themeColor: AppThemeColor = AppThemeColor.RED,
    content: @Composable () -> Unit
) {
    val accent = accentForThemeColor(themeColor)
    val colorScheme = if (darkTheme) {
        buildDarkColorScheme(accent)
    } else {
        buildLightColorScheme(themeColor)
    }

    CompositionLocalProvider(LocalEdenAccent provides accent) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EdenTypography,
            shapes = EdenShapes,
            content = content
        )
    }
}
