package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.clickable
import com.suhasofficially.vault.ui.TransactionDatePickerBottomSheet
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

val BottomNavigationFabClearance = 128.dp

@Composable
fun TransactionListItem(
    transaction: VaultTransaction,
    category: Category?,
    account: Account?,
    currencySymbol: String,
    isDarkMode: Boolean, // Kept for logic but favor theme colors
    isVisible: Boolean = true,
    debt: Debt? = null,
    loan: Loan? = null,
    goal: SavingsGoal? = null,
    onClick: (() -> Unit)? = null
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val subTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
    ) {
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
                        color = textColor
                    )
                    Text(
                        account?.name ?: "Unknown",
                        style = MaterialTheme.typography.bodySmall,
                        color = subTextColor
                    )
                }
            }

            val amountColor = if (transaction.type == "expense") {
                MaterialTheme.colorScheme.error
            } else if (transaction.type == "income") {
                MaterialTheme.colorScheme.tertiary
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
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 60.dp)
        )
    }
}

@Composable
fun DateHeader(label: String, color: Color) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp)) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerModal(
    onDateSelected: (Long?) -> Unit,
    onDismiss: () -> Unit,
    initial: java.time.LocalDate = java.time.LocalDate.now()
) {
    val zone = java.time.ZoneId.systemDefault()
    // Existing plan editors exchange UTC midnight, while the transaction picker uses local instants.
    TransactionDatePickerBottomSheet(
        initial.atStartOfDay(zone).toInstant().toEpochMilli(),
        MaterialTheme.colorScheme.background.luminance() < .5f,
        MaterialTheme.colorScheme.primary, onDismiss
    ) { millis ->
        val day = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        onDateSelected(day.toEpochDay() * 86_400_000L)
        onDismiss()
    }
}
