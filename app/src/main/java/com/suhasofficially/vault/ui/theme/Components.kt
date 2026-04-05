package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency

@Composable
fun TransactionListItem(
    transaction: VaultTransaction,
    category: Category?,
    account: Account?,
    currencySymbol: String,
    isDarkMode: Boolean,
    isVisible: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        color = Color.Transparent,
        onClick = onClick ?: {}
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                CategoryIcon(
                    iconId = category?.icon ?: "miscellaneous",
                    categoryColor = category?.color,
                    size = 48.dp,
                    backgroundColors = if (isDarkMode) Color(0xFF1A1A1A) else Color(0xFFF5F5F5)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        transaction.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkMode) Color.White else Color.Black
                    )
                    Text(
                        account?.name ?: "Unknown",
                        style = MaterialTheme.typography.bodySmall,
                        color = (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.6f)
                    )
                }
            }

            val amountText = formatCurrency(transaction.amount, currencySymbol, if (transaction.type == "expense") "-" else "+", isVisible = isVisible)

            Text(
                text = amountText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = if (transaction.type == "expense") RedBalance else LimeGreen,
            )
        }
    }
}

@Composable
fun DateHeader(label: String, color: Color) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider(color = color.copy(alpha = 0.1f), thickness = 0.5.dp)
    }
}
