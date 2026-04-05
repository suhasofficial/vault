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
    categoryColor: String? = null,
    tint: Color = Color.White,
    backgroundColors: Color = Color(0xFF1a1a1a),
    size: Dp = 40.dp
) {
    val vector = IconMapper.getIconById(iconId)
    val isKnownId = iconId.isNotEmpty() && IconMapper.icons.any { it.id == iconId }
    val isEmoji = !isKnownId && iconId.isNotEmpty() && iconId.any { it.code > 127 || it.isSurrogate() }

    val finalTint: Color
    val finalBg: Color

    if (categoryColor != null) {
        val parsedColor = try {
            Color(android.graphics.Color.parseColor(categoryColor))
        } catch (e: Exception) {
            Color(0xFFC6FF00)
        }
        finalTint = parsedColor
        finalBg = parsedColor.copy(alpha = 0.2f)
    } else {
        finalTint = tint
        finalBg = backgroundColors
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(finalBg),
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
                tint = finalTint
            )
        }
    }
}
