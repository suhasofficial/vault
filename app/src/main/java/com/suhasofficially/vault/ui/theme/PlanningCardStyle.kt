package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PlanningCardStyle {

    // Card shape
    val cardCornerRadius = 16.dp
    val cardShape = RoundedCornerShape(16.dp)

    // Card colors
    @Composable
    fun cardBackground(isDarkMode: Boolean) =
        if (isDarkMode) Color(0xFF1A1A1A)
        else Color.White

    @Composable
    fun cardBorderColor(isDarkMode: Boolean) =
        if (isDarkMode) Color.White.copy(0.08f)
        else Color(0xFFE5E7EB)

    val cardBorderWidth = 1.dp // Using border for definition instead of shadow

    @Composable
    fun cardElevation(isDarkMode: Boolean) = 0.dp // Clean flat look like Google Photos

    // Typography
    val cardTitleSize = 15.sp
    val cardTitleWeight = FontWeight.SemiBold
    val cardSubtitleSize = 12.sp

    @Composable
    fun cardTitleColor(isDarkMode: Boolean) =
        if (isDarkMode) Color.White
        else Color(0xFF111827)

    @Composable
    fun cardSubtitleColor(isDarkMode: Boolean) =
        if (isDarkMode) Color(0xFF9CA3AF)
        else Color(0xFF6B7280)

    // Progress bar
    val progressBarHeight = 6.dp
    val progressBarRadius = RoundedCornerShape(99.dp)

    @Composable
    fun progressBarTrack(isDarkMode: Boolean) =
        if (isDarkMode) Color.White.copy(0.08f)
        else Color.Black.copy(0.08f)

    // Amount text
    val amountSize = 16.sp
    val amountWeight = FontWeight.Bold

    // Card padding
    val cardPadding = 14.dp
    val cardInternalSpacing = 10.dp

    // Primary action button
    @Composable
    fun primaryButtonColors(accentColor: Color) =
        ButtonDefaults.buttonColors(
            containerColor = accentColor,
            contentColor = Color.Black
        )
    val primaryButtonShape = RoundedCornerShape(10.dp)
    val primaryButtonHeight = 40.dp

    // Secondary action button
    @Composable
    fun secondaryButtonColors(isDarkMode: Boolean) =
        ButtonDefaults.buttonColors(
            containerColor = if (isDarkMode)
                Color(0xFF2A2A2A)
            else Color(0xFFF3F4F6),
            contentColor = if (isDarkMode)
                Color.White
            else Color(0xFF374151)
        )
    val secondaryButtonShape = RoundedCornerShape(10.dp)
    val secondaryButtonHeight = 40.dp

    // Status badge
    val badgeShape = RoundedCornerShape(99.dp)
    val badgePaddingH = 8.dp
    val badgePaddingV = 3.dp
    val badgeTextSize = 11.sp

    // Icon circle on cards
    val iconCircleSize = 36.dp
}
