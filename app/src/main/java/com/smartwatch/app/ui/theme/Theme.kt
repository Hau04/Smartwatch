package com.smartwatch.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Dark Baseus-style palette (from ui-preview.html)
val Bg0 = Color(0xFF12121A)
val Bg1 = Color(0xFF1B1B28)
val Bg2 = Color(0xFF232331)
val Surface2 = Color(0xFF2A2A3A)
val TextPrimary = Color(0xFFCDD2E0)
val TextMuted = Color(0xFF9AA0B4)
val AccentCyan = Color(0xFF22D3EE)
val AccentAmber = Color(0xFFFFD60A)
val AccentOrange = Color(0xFFFF9F0A)
val AccentViolet = Color(0xFF8B5CF6)
val AccentBlue = Color(0xFF3B82F6)
val AccentGreen = Color(0xFF22C55E)
val AccentRed = Color(0xFFFF3B30)

private val DarkScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Bg0,
    secondary = AccentViolet,
    onSecondary = Bg0,
    tertiary = AccentAmber,
    background = Bg0,
    onBackground = TextPrimary,
    surface = Bg1,
    onSurface = TextPrimary,
    surfaceVariant = Bg2,
    onSurfaceVariant = TextMuted,
    error = AccentRed,
    onError = Color.White,
)

@Composable
fun SmartwatchTheme(content: @Composable () -> Unit) {
    // Always dark — Baseus-style product requirement
    MaterialTheme(colorScheme = DarkScheme, content = content)
}
