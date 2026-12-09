package com.suhasofficially.vault.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object CardGradientUtils {
    fun getCardGradient(colorHex: String): Brush {
        val baseColor = try {
            Color(android.graphics.Color.parseColor(colorHex))
        } catch (e: Exception) {
            Color(0xFF1A73E8) // Default Blue
        }
        
        // Create darker variant for gradient end
        val darkColor = baseColor.copy(
            red = baseColor.red * 0.6f,
            green = baseColor.green * 0.6f,
            blue = baseColor.blue * 0.6f
        )
        
        return Brush.linearGradient(
            colors = listOf(baseColor, darkColor),
            start = Offset(0f, 0f),
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    }
}
