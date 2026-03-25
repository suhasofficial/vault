package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private fun darkColorScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = Color.Black,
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
    error = RedBalance
)

private fun lightColorScheme(accent: Color): ColorScheme {
    // If accent is too light, darken it significantly for light theme visibility
    val adjustedAccent = if (accent.luminance() > 0.5f) {
        // Darken more aggressively for better contrast on white background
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
        error = RedBalance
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
