package dev.patronhubdevs.weather.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.patronhubdevs.weather.core.common.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F5FBF), onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF), onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFF565F71), background = Color(0xFFF7F9FC), onBackground = Color(0xFF191C20),
    surface = Color(0xFFF7F9FC), onSurface = Color(0xFF191C20), surfaceVariant = Color(0xFFE0E2EC), onSurfaceVariant = Color(0xFF44474F),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4FF), onPrimary = Color(0xFF002E69),
    primaryContainer = Color(0xFF00458F), onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFBEC6DC), background = Color(0xFF0F1520), onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF0F1520), onSurface = Color(0xFFE2E2E9), surfaceVariant = Color(0xFF44474F), onSurfaceVariant = Color(0xFFC4C6D0),
    error = Color(0xFFFFB4AB),
)

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun PatronWeatherTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isDarkTheme(themeMode)) DarkColors else LightColors, content = content)
}
