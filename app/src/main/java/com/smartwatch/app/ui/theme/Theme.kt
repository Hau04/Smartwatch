package com.smartwatch.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ── Shared accents ──
val AccentAmber = Color(0xFFF5C518)   // Baseus yellow
val AccentOrange = Color(0xFFFF9F0A)
val AccentViolet = Color(0xFF8B5CF6)
val AccentBlue = Color(0xFF3B82F6)
val AccentGreen = Color(0xFF22C55E)
val AccentRed = Color(0xFFFF3B30)
val GradientYellow = Color(0xFFF9E39A)
val GradientBlue = Color(0xFFD3EAF8)

// ── LIGHT / khaki (Baseus companion reference) ──
val Bg0 = Color(0xFFF4F2ED)
val Bg1 = Color(0xFFFFFFFF)
val Bg2 = Color(0xFFFAF8F3)
val Surface2 = Color(0xFFF0EDE6)
val TextPrimary = Color(0xFF16161A)
val TextMuted = Color(0xFF6E6E76)
val AccentCyan = Color(0xFF0B3D91)

// ── DARK ──
val DarkBg0 = Color(0xFF05060A)
val DarkBg1 = Color(0xFF12121A)
val DarkBg2 = Color(0xFF16161F)
val DarkSurface2 = Color(0xFF1B1B28)
val DarkTextPrimary = Color(0xFFFFFFFF)
val DarkTextMuted = Color(0xFF9AA0B4)
val DarkAccentCyan = Color(0xFF22D3EE)
val DarkGradientYellow = Color(0xFF2A2414)
val DarkGradientBlue = Color(0xFF0E1620)

private val LightScheme = lightColorScheme(
    primary = AccentAmber,
    onPrimary = Color(0xFF16161A),
    secondary = AccentCyan,
    onSecondary = Color.White,
    tertiary = AccentOrange,
    background = Bg0,
    onBackground = TextPrimary,
    surface = Bg1,
    onSurface = TextPrimary,
    surfaceVariant = Bg2,
    onSurfaceVariant = TextMuted,
    error = AccentRed,
    onError = Color.White,
)

private val DarkScheme = darkColorScheme(
    primary = AccentAmber,
    onPrimary = Color(0xFF16161A),
    secondary = DarkAccentCyan,
    onSecondary = DarkBg0,
    tertiary = AccentOrange,
    background = DarkBg0,
    onBackground = DarkTextPrimary,
    surface = DarkBg1,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkBg2,
    onSurfaceVariant = DarkTextMuted,
    error = AccentRed,
    onError = Color.White,
)

/** True when the app is using the dark palette (system or forced). */
object ThemeColors {
    @Composable
    fun isDark(): Boolean = isSystemInDarkTheme()
}

@Composable
fun SmartwatchTheme(content: @Composable () -> Unit) {
    // Follow system: dark if system is dark, else Baseus light/khaki
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        content = content,
    )
}
