package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

// As variantes surfaceContainer* precisam ser definidas: diálogos, menus e a barra
// inferior as utilizam, e o padrão do Material tem tom arroxeado.
private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnAccent,
    primaryContainer = DarkAccentSoft,
    onPrimaryContainer = DarkOnAccentSoft,
    inversePrimary = LightAccent,
    secondary = DarkInkMuted,
    onSecondary = DarkBackground,
    secondaryContainer = DarkAccentSoft,
    onSecondaryContainer = DarkOnAccentSoft,
    tertiary = DarkAccent,
    onTertiary = DarkOnAccent,
    tertiaryContainer = DarkAccentSoft,
    onTertiaryContainer = DarkOnAccentSoft,
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkInkMuted,
    surfaceTint = DarkSurface,
    surfaceDim = DarkBackground,
    surfaceBright = DarkSurfaceHigh,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceHigh,
    surfaceContainerHigh = DarkSurface,
    surfaceContainerHighest = DarkSurfaceHigh,
    inverseSurface = DarkInk,
    inverseOnSurface = DarkBackground,
    outline = DarkOutline,
    outlineVariant = DarkHairline,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorSoft,
    onErrorContainer = DarkOnErrorSoft
)

private val LightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnAccent,
    primaryContainer = LightAccentSoft,
    onPrimaryContainer = LightOnAccentSoft,
    inversePrimary = DarkAccent,
    secondary = LightInkMuted,
    onSecondary = LightSurface,
    secondaryContainer = LightAccentSoft,
    onSecondaryContainer = LightOnAccentSoft,
    tertiary = LightAccent,
    onTertiary = LightOnAccent,
    tertiaryContainer = LightAccentSoft,
    onTertiaryContainer = LightOnAccentSoft,
    background = LightBackground,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightInkMuted,
    surfaceTint = LightSurface,
    surfaceDim = LightSurfaceHigh,
    surfaceBright = LightSurface,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurface,
    surfaceContainerHighest = LightSurfaceHigh,
    inverseSurface = LightInk,
    inverseOnSurface = LightBackground,
    outline = LightOutline,
    outlineVariant = LightHairline,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorSoft,
    onErrorContainer = LightOnErrorSoft
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun FitTreinoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
