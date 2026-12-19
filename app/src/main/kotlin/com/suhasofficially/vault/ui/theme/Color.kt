package com.suhasofficially.vault.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.core.graphics.toColorInt

// Keep user-selected colors independent of the app's light/dark accent adjustments.
internal fun String?.savedColorOr(fallback: Color): Color {
    val value = this?.trim()?.takeIf { it.isNotEmpty() } ?: return fallback
    return try {
        Color(value.toColorInt())
    } catch (_: IllegalArgumentException) {
        fallback
    }
}

// Legacy base and accent tokens retained for existing screens.
val LimeGreen = Color(0xFFC6FF00)
val RedBalance = Color(0xFFFF837C)

// Shared VAULT dark palette.
val VaultBackground = Color.Black
val VaultSurface = Color(0xFF2A292F)
val VaultSurfaceElevated = VaultSurface
val VaultNavigationSurface = VaultSurface
val VaultBorder = Color.White.copy(alpha = 0.10f)
val VaultExpense = RedBalance
val VaultIncome = LimeGreen
val VaultTransferCyan = Color(0xFF68DDDA)
val VaultWarningAmber = Color(0xFFFFB300)

val Black = VaultBackground
val DarkGrey = VaultBackground
val CardGrey = VaultSurfaceElevated
val BorderGrey = Color(0xFF262626)
val DarkLimeGreen = Color(0xFF496600)
val TextSecondary = Color(0xFFB3BBC8)
val White = Color(0xFFFFFFFF)

// Light mode tokens retained for existing light-theme screens.
val LightBg = Color(0xFFF3F5F7)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFEBEFF3)
val LightTextPrimary = Color(0xFF171B21)
val LightTextSecondary = Color(0xFF565F6D)
val LightTextTertiary = Color(0xFF606878)
val LightAccent = Color(0xFF496600)
val LightAccentContainer = Color(0xFFE8F5C8)
val LightIncome = Color(0xFF107146)
val LightExpense = Color(0xFFBD323C)
val LightTransfer = Color(0xFF006B73)
val LightBorder = Color(0x14000000)
val LightDivider = Color(0x0F000000)

val LightRedBg = Color(0xFFFEE2E2)
val LightGreenBg = Color(0xFFDCFCE7)
val LightBlueBg = Color(0xFFDBEAFE)

val VividOrange = Color(0xFFFF9100)
val DeepPink = Color(0xFFFF4081)
val ElectricViolet = Color(0xFF7C4DFF)
val SkyBlue = Color(0xFF00B0FF)
val EmeraldGreen = Color(0xFF00E676)
val GoldenYellow = Color(0xFFFFEA00)
val DeepOrange = Color(0xFFFF5722)
val Indigo = Color(0xFF3F51B5)
val Teal = Color(0xFF009688)
val BlueGrey = Color(0xFF607D8B)
val LightBlue = Color(0xFF03A9F4)

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)
val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)
