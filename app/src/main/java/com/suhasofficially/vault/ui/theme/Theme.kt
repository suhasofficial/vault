package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private fun darkColorScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = if (accent.luminance() > 0.5f) Color.Black else Color.White,
    primaryContainer = accent.copy(alpha = 0.2f),
    onPrimaryContainer = accent,
    background = Color.Black,
    surface = DarkGrey,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color.Gray,
    surfaceVariant = Color(0xFF1A1A1A),
    secondary = CardGrey,
    onSecondary = Color.White,
    tertiary = LimeGreen,
    onTertiary = Color.Black,
    error = RedBalance,
    onError = Color.White
)

private fun lightColorScheme(accent: Color): ColorScheme {
    // Darken the accent color for light theme to ensure good contrast on white background
    val adjustedAccent = if (accent.luminance() > 0.3f) {
        Color(
            red = (accent.red * 0.4f),
            green = (accent.green * 0.4f),
            blue = (accent.blue * 0.4f),
            alpha = accent.alpha
        )
    } else {
        accent
    }

    return lightColorScheme(
        primary = adjustedAccent,
        onPrimary = Color.White,
        primaryContainer = adjustedAccent.copy(alpha = 0.1f),
        onPrimaryContainer = adjustedAccent,
        background = Color.White,
        surface = Color(0xFFFDFDFD),
        onBackground = Color.Black,
        onSurface = Color.Black,
        onSurfaceVariant = Color(0xFF505050),
        surfaceVariant = Color(0xFFF0F0F0),
        secondary = Color(0xFFEEEEEE),
        onSecondary = Color.Black,
        tertiary = Color(0xFF1B5E20), // Dark Green for Income in Light Mode
        onTertiary = Color.White,
        error = Color(0xFFB71C1C), // Dark Red for Expense in Light Mode
        onError = Color.White
    )
}

@Composable
fun VaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColor: Color = LimeGreen,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) darkColorScheme(accentColor) else lightColorScheme(accentColor)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
