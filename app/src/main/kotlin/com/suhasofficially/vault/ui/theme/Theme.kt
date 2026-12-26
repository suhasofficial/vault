package com.suhasofficially.vault.ui.theme

import android.app.Activity
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Keep the chosen hue, adjusting it only when small text would be hard to read.
internal fun readableAccent(accent: Color, dark: Boolean): Color {
    val surface = if (dark) VaultSurfaceElevated else LightSurfaceElevated
    val target = if (dark) Color.White else Color.Black
    val background = surface.luminance() + 0.05f
    for (step in 0..20) {
        val candidate = if (step == 0) accent else lerp(accent, target, step / 20f)
        val foreground = candidate.luminance() + 0.05f
        if (maxOf(background, foreground) / minOf(background, foreground) >= 4.5f) return candidate
    }
    return target
}

internal fun Color.contrastingText() = if (luminance() > 0.179f) Color.Black else Color.White

private fun darkColorScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = accent.contrastingText(),
    primaryContainer = accent.copy(alpha = 0.2f),
    onPrimaryContainer = accent,
    background = VaultBackground,
    surface = VaultSurface,
    surfaceContainer = VaultSurface,
    surfaceContainerHigh = VaultSurfaceElevated,
    surfaceContainerHighest = VaultSurfaceElevated,
    surfaceContainerLow = VaultSurface,
    surfaceContainerLowest = VaultBackground,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = TextSecondary,
    surfaceVariant = VaultSurfaceElevated,
    secondary = VaultSurfaceElevated,
    onSecondary = Color.White,
    outline = VaultBorder,
    outlineVariant = VaultBorder,
    tertiary = accent,
    onTertiary = accent.contrastingText(),
    error = RedBalance,
    onError = RedBalance.contrastingText()
)

private fun lightColorScheme(accent: Color): ColorScheme {
    return lightColorScheme(
        primary = accent,
        onPrimary = accent.contrastingText(),
        primaryContainer = accent.copy(alpha = 0.1f),
        onPrimaryContainer = accent,
        background = LightBg,
        surface = LightSurface,
        surfaceContainer = LightSurface,
        surfaceContainerHigh = LightSurfaceElevated,
        surfaceContainerHighest = Color(0xFFE5E9EE),
        surfaceContainerLow = LightBg,
        surfaceContainerLowest = LightSurface,
        onBackground = LightTextPrimary,
        onSurface = LightTextPrimary,
        onSurfaceVariant = LightTextSecondary,
        surfaceVariant = LightSurface,
        secondary = LightTextSecondary,
        onSecondary = Color.White,
        tertiary = accent,
        onTertiary = accent.contrastingText(),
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
    val colorScheme = remember(darkTheme, accentColor) {
        val accent = readableAccent(accentColor, darkTheme)
        if (darkTheme) darkColorScheme(accent) else lightColorScheme(accent)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, darkTheme, colorScheme.background) {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.clearNavigationStrip()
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

@Suppress("DEPRECATION")
internal fun android.view.Window.clearNavigationStrip() {
    isNavigationBarContrastEnforced = false
    navigationBarColor = android.graphics.Color.TRANSPARENT
    navigationBarDividerColor = android.graphics.Color.TRANSPARENT
}

// A Compose dialog has its own window, independent of the activity.
@androidx.compose.runtime.Composable
internal fun ClearDialogNavigation() {
    val view = LocalView.current
    val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return
    val light = MaterialTheme.colorScheme.background.luminance() > .5f
    androidx.compose.runtime.SideEffect {
        window.clearNavigationStrip()
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = light
    }
}
