package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun PlanningPageHeader(
    label: String,
    title: String,
    isDarkMode: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        // Use the passed accentColor, or a darker version for light mode if it's the default lime
        val labelColor = if (isDarkMode) accentColor else {
            if (accentColor == Color(0xFFC6FF00) || accentColor == LimeGreen) Color(0xFF4A7C00) else accentColor
        }
        
        Text(
            text = label.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            letterSpacing = 1.sp,
            fontSize = 11.sp
        )
        
        Spacer(modifier = Modifier.height(2.dp))
        
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkMode) Color.White else Color(0xFF111827)
            )
        )
    }
}
