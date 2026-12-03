package com.suhasofficially.vault.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private fun darkColorScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = if (accent.luminance() > 0.5f) Color.Black else Color.White,
    primaryContainer = accent.copy(alpha = 0.2f),
    onPrimaryContainer = accent,
    background = VaultBackground,
    surface = VaultSurface,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color.White.copy(alpha = 0.60f),
    surfaceVariant = VaultSurfaceElevated,
    secondary = VaultSurfaceElevated,
    onSecondary = Color.White,
    outline = VaultBorder,
    outlineVariant = VaultBorder,
    tertiary = accent,
    onTertiary = if (accent.luminance() > 0.5f) Color.Black else Color.White,
    error = RedBalance,
    onError = Color.White
)

private fun lightColorScheme(accent: Color): ColorScheme {
    // For the default LimeGreen, use a darker version in Light Mode for contrast.
    // For custom colors, we use them directly.
    val effectiveAccent = if (accent == LimeGreen) Color(0xFF7AB800) else accent
    
    return lightColorScheme(
        primary = effectiveAccent,
        onPrimary = if (effectiveAccent.luminance() > 0.5f) Color.Black else Color.White,
        primaryContainer = effectiveAccent.copy(alpha = 0.1f),
        onPrimaryContainer = effectiveAccent,
        background = LightBg,
        surface = LightSurface,
        onBackground = LightTextPrimary,
        onSurface = LightTextPrimary,
        onSurfaceVariant = LightTextSecondary,
        surfaceVariant = LightSurface,
        secondary = LightTextSecondary,
        onSecondary = Color.White,
        tertiary = effectiveAccent,
        onTertiary = if (effectiveAccent.luminance() > 0.5f) Color.Black else Color.White,
        error = LightExpense,
        onError = Color.White,
        outline = LightBorder,
        outlineVariant = LightDivider
    )
}

@Composable
fun VaultTheme(
    darkTheme: Boolean = true,
    accentColor: Color = LimeGreen,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(accentColor)
    } else {
        lightColorScheme(accentColor)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = VaultShapes,
        content = content
    )
}
