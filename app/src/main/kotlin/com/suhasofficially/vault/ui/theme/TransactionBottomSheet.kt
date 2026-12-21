package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionBottomSheet(
    selectedDate: LocalDate,
    transactions: List<VaultTransaction>,
    categories: List<Category>,
    accounts: List<Account>,
    currencySymbol: String,
    isDarkMode: Boolean,
    isBalanceVisible: Boolean,
    onDismiss: () -> Unit,
    onTransactionClick: (VaultTransaction) -> Unit,
    onAddClick: (LocalDate) -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    val cardColor = if (isDarkMode) CardGrey else Color.White
    val textColor = if (isDarkMode) Color.White else Color.Black

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cardColor,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                
                TextButton(onClick = { onAddClick(selectedDate) }) {
                    Text(vaultText(VaultRes.string.ui_add_alt), color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        vaultText(VaultRes.string.ui_no_transactions_for_this_day),
                        color = if (isDarkMode) Color.Gray else Color.LightGray,
                        fontSize = 16.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(transactions) { tx ->
                        val category = categories.find { it.name == tx.category }
                        val account = accounts.find { it.id == tx.accountId }
                        
                        TransactionListItem(
                            transaction = tx,
                            category = category,
                            accountName = account?.name ?: "Unknown",
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            isBalanceVisible = isBalanceVisible,
                            onClick = { onTransactionClick(tx) }
                        )
                    }
                }
            }
        }
    }
}
