package com.routepilot.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val label: String) {
    FOLLOW_SYSTEM("Follow System"),
    LIGHT("Light"),
    DARK("Dark")
}

private val LightColorScheme = lightColorScheme(
    primary = PilotBlue,
    onPrimary = Color.White,
    primaryContainer = PilotBlueContainer,
    onPrimaryContainer = PilotBlueDark,
    secondary = OptimizeOrange,
    onSecondary = Color.White,
    tertiary = ActionGreen,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceSecondary,
    outline = LightDivider,
    error = SkipRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = PilotBlue,
    onPrimary = Color.White,
    primaryContainer = PilotBlueDark,
    onPrimaryContainer = Color.White,
    secondary = OptimizeOrange,
    onSecondary = Color.White,
    tertiary = ActionGreen,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceSecondary,
    outline = DarkDivider,
    error = SkipRed,
    onError = Color.White
)

@Composable
fun RoutePilotTheme(
    themeMode: AppThemeMode = AppThemeMode.FOLLOW_SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.FOLLOW_SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RoutePilotTypography,
        content = content
    )
}
