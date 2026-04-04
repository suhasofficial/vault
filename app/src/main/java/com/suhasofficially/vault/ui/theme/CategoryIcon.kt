package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CategoryIcon(
    iconId: String,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    backgroundColors: Color = Color(0xFF1a1a1a),
    size: Dp = 40.dp
) {
    val vector = IconMapper.getIconById(iconId)
    val isKnownId = iconId.isNotEmpty() && IconMapper.icons.any { it.id == iconId }
    // Emoji detection: if it's not a known ID and contains non-ascii or surrogate pairs
    val isEmoji = !isKnownId && iconId.isNotEmpty() && iconId.any { it.code > 127 || it.isSurrogate() }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundColors),
        contentAlignment = Alignment.Center
    ) {
        if (isEmoji) {
            Text(
                text = iconId,
                fontSize = (size.value * 0.5f).sp
            )
        } else {
            Icon(
                imageVector = vector,
                contentDescription = null,
                modifier = Modifier.size(size * 0.6f),
                tint = tint
            )
        }
    }
}
