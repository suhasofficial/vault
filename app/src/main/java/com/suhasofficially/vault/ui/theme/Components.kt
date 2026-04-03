package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.ui.formatCurrency

@Composable
fun TransactionListItem(
    transaction: Transaction,
    category: Category?,
    account: Account?,
    currencySymbol: String,
    isDarkMode: Boolean,
    isVisible: Boolean = true
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIcon(
            iconId = category?.icon ?: "miscellaneous",
            size = 48.dp,
            backgroundColors = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                transaction.name,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                fontWeight = FontWeight.Medium
            )
            Text(
                "${category?.name ?: "Unknown"} • ${account?.name ?: "Unknown"}",
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.4f)
            )
        }
        Text(
            text = buildAnnotatedString {
                val prefix = if (transaction.type == "expense") "-" else "+"
                append(formatCurrency(transaction.amount, currencySymbol, prefix, isVisible = isVisible))
            },
            style = MaterialTheme.typography.bodyLarge,
            color = if (transaction.type == "expense") Color(0xFFFF5252) else Color(0xFFC6FF00), // Using hardcoded colors for now as they match the app's style
            fontWeight = FontWeight.Bold
        )
    }
}
