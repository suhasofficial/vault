package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PlanningCardStyle {
    val cardCornerRadius = 24.dp
    val cardShape = RoundedCornerShape(cardCornerRadius)

    @Composable
    fun cardBackground(isDarkMode: Boolean) =
        if (isDarkMode) VaultSurfaceElevated else Color.White

    @Composable
    fun cardBorderColor(isDarkMode: Boolean) =
        if (isDarkMode) VaultBorder else Color(0xFFE5E7EB)

    val cardBorderWidth = 1.dp

    @Composable
    fun cardElevation(isDarkMode: Boolean) = 0.dp

    val cardTitleSize = 18.sp
    val cardTitleWeight = FontWeight.SemiBold
    val cardSubtitleSize = 12.sp

    @Composable
    fun cardTitleColor(isDarkMode: Boolean) =
        if (isDarkMode) Color.White else Color(0xFF111827)

    @Composable
    fun cardSubtitleColor(isDarkMode: Boolean) =
        if (isDarkMode) Color.White.copy(alpha = 0.60f) else Color(0xFF6B7280)

    val progressBarHeight = 6.dp
    val progressBarRadius = RoundedCornerShape(99.dp)

    @Composable
    fun progressBarTrack(isDarkMode: Boolean) =
        if (isDarkMode) VaultBorder else Color.Black.copy(alpha = 0.08f)

    val amountSize = 16.sp
    val amountWeight = FontWeight.Bold
    val cardPadding = 16.dp
    val cardInternalSpacing = 10.dp

    @Composable
    fun primaryButtonColors(accentColor: Color) =
        ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)

    val primaryButtonShape = RoundedCornerShape(16.dp)
    val primaryButtonHeight = 48.dp

    @Composable
    fun secondaryButtonColors(isDarkMode: Boolean) =
        ButtonDefaults.buttonColors(
            containerColor = if (isDarkMode) VaultSurface else Color(0xFFF3F4F6),
            contentColor = if (isDarkMode) Color.White else Color(0xFF374151)
        )

    val secondaryButtonShape = RoundedCornerShape(16.dp)
    val secondaryButtonHeight = 48.dp
    val badgeShape = RoundedCornerShape(99.dp)
    val badgePaddingH = 8.dp
    val badgePaddingV = 3.dp
    val badgeTextSize = 11.sp
    val iconCircleSize = 36.dp
}
