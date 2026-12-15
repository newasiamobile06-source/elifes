package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ElifesDarkColorScheme = darkColorScheme(
    primary = ElifesPurpleDark,
    onPrimary = Color(0xFF0E0B33),
    primaryContainer = ElifesPurpleContainerDark,
    onPrimaryContainer = Color(0xFFECE9FE),
    secondary = ElifesElectricBlueDark,
    onSecondary = Color(0xFF071A42),
    secondaryContainer = ElifesBlueContainerDark,
    onSecondaryContainer = Color(0xFFE1ECFF),
    tertiary = ElifesSuccessGreenDark,
    onTertiary = Color(0xFF042F22),
    tertiaryContainer = ElifesGreenContainerDark,
    onTertiaryContainer = Color(0xFFD9F7EE),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    error = ErrorRedDark,
    onError = Color(0xFF450A0A)
)

private val ElifesLightColorScheme = lightColorScheme(
    primary = ElifesPurple,
    onPrimary = Color.White,
    primaryContainer = ElifesPurpleContainerLight,
    onPrimaryContainer = Color(0xFF21186A),
    secondary = ElifesElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = ElifesBlueContainerLight,
    onSecondaryContainer = Color(0xFF0B255E),
    tertiary = ElifesSuccessGreen,
    onTertiary = Color.White,
    tertiaryContainer = ElifesGreenContainerLight,
    onTertiaryContainer = Color(0xFF063A2B),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    error = ErrorRed,
    onError = Color.White
)

val ElifesShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ElifesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ElifesDarkColorScheme else ElifesLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = VerveTypography,
        shapes = ElifesShapes,
        content = content
    )
}

@Composable
fun VerveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    ElifesTheme(darkTheme = darkTheme, content = content)
}
