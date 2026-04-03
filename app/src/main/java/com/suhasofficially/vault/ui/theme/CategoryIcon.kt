package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun CategoryIcon(
    iconId: String,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    backgroundColors: Color = Color(0xFF1a1a1a),
    size: Dp = 40.dp
) {
    val vector = IconMapper.getIconById(iconId)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundColors),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = vector,
            contentDescription = null,
            modifier = Modifier.size(size * 0.6f),
            tint = tint
        )
    }
}
