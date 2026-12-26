package app.habittracker.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Quiet pine and grey-green surfaces, so the level colour of a tracker is the only loud thing on screen.
private val lightScheme =
    lightColorScheme(
        primary = Color(0xFF1F4D43),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF1F4D43),
        onPrimaryContainer = Color.White,
        secondaryContainer = Color(0xFFD5E5E0),
        onSecondaryContainer = Color(0xFF0E2A24),
        background = Color(0xFFF7F9F8),
        surface = Color(0xFFF7F9F8),
        onBackground = Color(0xFF17201E),
        onSurface = Color(0xFF17201E),
    )

private val darkScheme =
    darkColorScheme(
        primary = Color(0xFF9FD3C5),
        onPrimary = Color(0xFF06372E),
        primaryContainer = Color(0xFF9FD3C5),
        onPrimaryContainer = Color(0xFF06372E),
        secondaryContainer = Color(0xFF2B403B),
        onSecondaryContainer = Color(0xFFD5E5E0),
        background = Color(0xFF101413),
        surface = Color(0xFF101413),
        onBackground = Color(0xFFE3E8E6),
        onSurface = Color(0xFFE3E8E6),
    )

@Composable
fun HabitTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkScheme else lightScheme, content = content)
}
