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

private val LightColorSchemeBase = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightTextPrimary,
    primaryContainer = LightAccentContainer,
    onPrimaryContainer = LightAccent,
    background = LightBg,
    surface = LightSurface,
    onBackground = LightTextPrimary,
    onSurface = LightTextPrimary,
    onSurfaceVariant = LightTextSecondary,
    surfaceVariant = LightSurface,
    secondary = LightTextSecondary,
    onSecondary = Color.White,
    tertiary = LightIncome,
    onTertiary = Color.White,
    error = LightExpense,
    onError = Color.White,
    outline = LightBorder,
    outlineVariant = LightDivider
)

@Composable
fun VaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColor: Color = LimeGreen,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(accentColor)
    } else {
        val primary = if (accentColor == LimeGreen) LightAccent else accentColor
        LightColorSchemeBase.copy(
            primary = primary,
            onPrimaryContainer = primary,
            primaryContainer = primary.copy(alpha = 0.1f)
        )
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
        content = content
    )
}
