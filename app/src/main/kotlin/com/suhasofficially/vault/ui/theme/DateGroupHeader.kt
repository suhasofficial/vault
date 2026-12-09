package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.ui.formatCurrency

@Composable
fun DateGroupHeader(
    dateLabel: String,
    dailyIncome: Double,
    dailyExpense: Double,
    currencySymbol: String,
    isDarkMode: Boolean,
    isVisible: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Date Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (isDarkMode) Color(0xFF1E1E1E) else Color(0xFFE8E8E8))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (isDarkMode) Color.White else Color(0xFF1E1E1E)
            )
        }

        // Summary on the right
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (dailyIncome > 0) {
                Text(
                    text = formatCurrency(dailyIncome, currencySymbol, prefix = "+", isVisible = isVisible),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDarkMode) Color(0xFF81C784) else Color(0xFF2E7D32)
                )
            }
            if (dailyExpense > 0) {
                Text(
                    text = formatCurrency(dailyExpense, currencySymbol, prefix = "-", isVisible = isVisible),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDarkMode) Color(0xFFE57373) else Color(0xFFC62828)
                )
            }
        }
    }
}
