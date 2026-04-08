package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Category

@Composable
fun CategoryChip(
    category: Category,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val color = remember(category.color, isDarkMode) {
        try {
            val parsed = Color(android.graphics.Color.parseColor(category.color))
            // If color is too light in light mode or too dark in dark mode, adjust it? 
            // For now, just use it.
            parsed
        } catch (e: Exception) {
            if (isDarkMode) LimeGreen else Color(0xFF7AB800)
        }
    }
    
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (isSelected) 
                    color.copy(alpha = 0.15f)
                else 
                    Color.Transparent
            )
            .border(
                width = 1.dp,
                color = if (isSelected)
                    color
                else
                    if (isDarkMode) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.1f),
                shape = RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(
                horizontal = 12.dp, 
                vertical = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon circle
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(color.copy(0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = IconMapper.getIconById(category.icon),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = category.name,
            color = if (isSelected) color else (if (isDarkMode) Color.White else Color.Black),
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
