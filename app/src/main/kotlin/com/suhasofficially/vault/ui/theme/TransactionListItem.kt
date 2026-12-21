package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import com.suhasofficially.vault.data.model.*

@Composable
fun TransactionListItem(
    transaction: VaultTransaction,
    category: Category?,
    accountName: String,
    currencySymbol: String,
    isDarkMode: Boolean,
    isBalanceVisible: Boolean,
    debt: Debt? = null,
    loan: Loan? = null,
    goal: SavingsGoal? = null,
    accentColor: Color = LimeGreen,
    onClick: () -> Unit
) {
    val amountColor = when (transaction.type.lowercase()) {
        "income" -> MaterialTheme.colorScheme.incomeColor
        "expense" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.transferColor
    }

    val cardBg = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(0.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category Icon logic
            val iconId = when {
                goal != null -> goal.emoji
                loan != null || transaction.category.equals("Loan", ignoreCase = true) -> "bank"
                debt != null -> if (debt.isBank) "bank" else "person"
                transaction.category.equals("Transfer", ignoreCase = true) -> "transfer"
                transaction.category.equals("Savings", ignoreCase = true) -> "savings"
                else -> category?.icon ?: "miscellaneous"
            }
            
            val catColor = when {
                transaction.category.equals("Transfer", ignoreCase = true) -> "#18FFFF"
                transaction.category.equals("Loan", ignoreCase = true) -> "#00E5FF"
                transaction.category.equals("Savings", ignoreCase = true) -> "#7C4DFF"
                else -> category?.color
            }
            
            val parsedColor = try {
                if (catColor != null) Color(android.graphics.Color.parseColor(catColor))
                else accentColor
            } catch (e: Exception) {
                accentColor
            }

            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(parsedColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    CategoryIcon(
                        iconId = iconId,
                        categoryColor = catColor,
                        size = 48.dp,
                        backgroundColors = Color.Transparent
                    )
                }

                // Receipt Indicator
                if (transaction.receiptImagePath != null) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(if (isDarkMode) Color.Black else Color.White)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = vaultText(VaultRes.string.ui_receipt_attached_alt),
                            tint = accentColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Name and Account
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = if (isDarkMode) Color.White else Color.Black
                )
                Text(
                    text = accountName,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Amount
            val signedAmount = when (transaction.type.lowercase()) {
                "expense" -> -transaction.amount
                "income" -> transaction.amount
                else -> transaction.amount
            }
            MoneyText(
                currencySymbol = currencySymbol,
                amount = signedAmount,
                fontSize = 15.sp,
                color = amountColor,
                showSign = transaction.type.equals("expense", true) || transaction.type.equals("income", true),
                isVisible = isBalanceVisible
            )
        }
    }
}
