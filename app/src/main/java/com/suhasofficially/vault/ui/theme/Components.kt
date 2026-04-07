package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.formatCurrency

@Composable
fun TransactionListItem(
    transaction: VaultTransaction,
    category: Category?,
    account: Account?,
    currencySymbol: String,
    isDarkMode: Boolean,
    isVisible: Boolean = true,
    debt: Debt? = null,
    loan: Loan? = null,
    goal: SavingsGoal? = null,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
        onClick = onClick ?: {}
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    val iconId = when {
                        goal != null -> goal.emoji
                        loan != null -> "bank"
                        debt != null -> if (debt.isBank) "bank" else "person"
                        transaction.category == "Transfer" -> "transfer"
                        else -> category?.icon ?: "miscellaneous"
                    }
                    
                    val categoryColor = when {
                        transaction.category == "Transfer" -> "#18FFFF"
                        else -> category?.color
                    }

                    CategoryIcon(
                        iconId = iconId,
                        categoryColor = categoryColor,
                        size = 44.dp,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            transaction.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkMode) Color.White else LightTextPrimary
                        )
                        Text(
                            account?.name ?: "Unknown",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isDarkMode) Color.White.copy(alpha = 0.6f) else LightTextSecondary
                        )
                    }
                }

                val amountColor = if (transaction.type == "expense") {
                    if (isDarkMode) RedBalance else LightExpense
                } else if (transaction.type == "income") {
                    if (isDarkMode) LimeGreen else LightIncome
                } else {
                    if (isDarkMode) Color(0xFF18FFFF) else LightTransfer
                }

                val amountText = formatCurrency(transaction.amount, currencySymbol, if (transaction.type == "expense") "-" else "+", isVisible = isVisible)

                Text(
                    text = amountText,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = amountColor,
                )
            }
            if (!isDarkMode) {
                HorizontalDivider(
                    color = LightDivider,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 60.dp)
                )
            }
        }
    }
}

@Composable
fun DateHeader(label: String, color: Color) {
    val isDarkMode = isSystemInDarkTheme()
    Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (isDarkMode) {
            HorizontalDivider(color = color.copy(alpha = 0.1f), thickness = 0.5.dp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerModal(
    onDateSelected: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState()

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onDateSelected(datePickerState.selectedDateMillis)
                onDismiss()
            }) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}
