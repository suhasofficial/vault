package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    isDarkMode: Boolean = true,
    tintColor: Color? = null,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val backgroundColor = if (isDarkMode) {
        Brush.verticalGradient(
            colors = listOf(
                (tintColor?.copy(alpha = 0.34f) ?: Color(0xFF252525).copy(alpha = 0.82f)),
                (tintColor?.copy(alpha = 0.18f) ?: Color(0xFF151515).copy(alpha = 0.94f))
            )
        )
    } else {
        // Light mode - higher opacity to "fill the color" while maintaining frosted glass look
        Brush.verticalGradient(
            colors = listOf(
                (tintColor?.copy(alpha = 0.9f) ?: Color.White.copy(alpha = 0.95f)),
                (tintColor?.copy(alpha = 0.75f) ?: Color.White.copy(alpha = 0.8f))
            )
        )
    }

    val borderColor = if (isDarkMode) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                BorderGrey.copy(alpha = 0.9f)
            )
        )
    } else {
        // Bright white border for frosted look in light mode
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.8f),
                Color.White.copy(alpha = 0.4f)
            )
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(backgroundColor)
            .border(
                width = 1.2.dp,
                brush = borderColor,
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        // Glass shine effect at the top
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDarkMode) 0.08f else 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier.padding(padding),
            content = content
        )
    }
}
