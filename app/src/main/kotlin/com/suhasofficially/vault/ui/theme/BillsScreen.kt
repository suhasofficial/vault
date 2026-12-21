package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Bill
import com.suhasofficially.vault.ui.formatCurrency
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val snapshot by viewModel.budgetSnapshot.collectAsStateWithLifecycle()

    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currentAccent = MaterialTheme.colorScheme.primary
    
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    
    var showAddBill by remember { mutableStateOf(false) }
    var billToEdit by remember { mutableStateOf<Bill?>(null) }
    var showDeleteConfirm by remember { mutableStateOf<Bill?>(null) }
    var showPayConfirm by remember { mutableStateOf<Bill?>(null) }

    var filter by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val today = java.time.LocalDate.now()
    val visible = remember(bills, filter, snapshot.paidBillIds, today) {
        bills.filter { filter == 0 || (it.id in snapshot.paidBillIds) == (filter == 2) }
            .sortedBy { it.nextDue(today) ?: java.time.LocalDate.MAX }
    }
    SchedulePage(
        title = R.string.bills_appbar_title, label = R.string.bills_header_label,
        subtitle = R.string.bills_header_title,
        addLabel = R.string.ui_add_bill, dark = isDarkMode,
        tabs = listOf(R.string.ui_all, R.string.filter_unpaid, R.string.debt_card_paid),
        filter = filter, select = { filter = it }, emptyIcon = Icons.Default.ReceiptLong,
        emptyMessage = when {
            bills.isEmpty() -> R.string.bills_empty
            visible.isEmpty() -> R.string.filter_none
            else -> null
        },
        back = onBack, add = { filter = 0; billToEdit = null; showAddBill = true }
    ) {
        items(visible, key = { it.id }) { bill ->
            BillItem(
                bill = bill,
                isPaid = bill.id in snapshot.paidBillIds,
                currencySymbol = currencySymbol,
                isDarkMode = isDarkMode,
                accentColor = currentAccent,
                onEdit = {
                    billToEdit = bill
                    showAddBill = true
                },
                onDelete = { showDeleteConfirm = bill },
                onPay = { showPayConfirm = bill },
                onTogglePaid = { viewModel.toggleBillPaidStatus(bill) }
            )
        }
    }

    if (showAddBill) {
        AddBillBottomSheet(
            viewModel = viewModel,
            bill = billToEdit,
            onDismiss = {
                showAddBill = false
                billToEdit = null
            }
        )
    }

    showDeleteConfirm?.let { bill ->
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = null },
            title = { Text(vaultText(VaultRes.string.ui_delete_bill)) },
            text = { Text(vaultText(VaultRes.string.display_are_you_sure_you_want_to_delete, bill.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBill(bill)
                        showDeleteConfirm = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                ) { Text(vaultText(VaultRes.string.ui_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = null }) { Text(vaultText(VaultRes.string.ui_cancel)) }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White
        )
    }

    showPayConfirm?.let { bill ->
        PayBillDialog(
            bill = bill,
            viewModel = viewModel,
            isDarkMode = isDarkMode,
            onDismiss = { showPayConfirm = null },
            onConfirm = { accountId ->
                viewModel.markBillAsPaid(bill, accountId)
                showPayConfirm = null
            }
        )
    }

}

@Composable
fun BillItem(
    bill: Bill,
    isPaid: Boolean,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPay: () -> Unit,
    onTogglePaid: () -> Unit
) {
    val today = java.time.LocalDate.now()
    val days = bill.daysToDue(today)
    val statusText = stringResource(when {
        isPaid -> R.string.bill_paid_now
        days == Long.MAX_VALUE -> R.string.rule_ended
        days < 0 -> R.string.bill_late
        days == 0L -> R.string.bill_today_label
        days <= 3 -> R.string.bill_soon_label
        else -> R.string.bill_future
    })
    val statusColor = when {
        isPaid -> accentColor
        days < 0 -> MaterialTheme.colorScheme.error
        days == 0L -> if (isDarkMode) Color(0xFFFF9800) else Color(0xFF924000)
        days <= 3 -> if (isDarkMode) Color(0xFFFFC107) else Color(0xFF825500)
        else -> accentColor
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = PlanningCardStyle.cardElevation(isDarkMode),
                shape = PlanningCardStyle.cardShape
            ),
        shape = PlanningCardStyle.cardShape,
        colors = CardDefaults.cardColors(containerColor = PlanningCardStyle.cardBackground(isDarkMode)),
        border = BorderStroke(PlanningCardStyle.cardBorderWidth, PlanningCardStyle.cardBorderColor(isDarkMode))
    ) {
        Column(modifier = Modifier.padding(PlanningCardStyle.cardPadding)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(PlanningCardStyle.iconCircleSize).clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    Icon(if (isPaid) Icons.Default.CheckCircle else Icons.Default.Receipt, null,
                        Modifier.size(20.dp), tint = accentColor)
                }
                Spacer(Modifier.width(PlanningCardStyle.cardInternalSpacing))
                Column(Modifier.weight(1f)) {
                    Text(bill.name, fontSize = PlanningCardStyle.cardTitleSize,
                        fontWeight = PlanningCardStyle.cardTitleWeight, color = PlanningCardStyle.cardTitleColor(isDarkMode))
                    Text(formatCurrency(bill.amount, currencySymbol), fontSize = PlanningCardStyle.amountSize,
                        fontWeight = PlanningCardStyle.amountWeight, color = accentColor)
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, stringResource(R.string.ui_edit), Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = PlanningCardStyle.cardBorderColor(isDarkMode))
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(billDateLabel(bill), Modifier.weight(1f), fontSize = PlanningCardStyle.cardSubtitleSize,
                    color = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                Spacer(Modifier.width(8.dp))
                Surface(color = statusColor.copy(alpha = 0.12f), shape = PlanningCardStyle.badgeShape) {
                    Text(statusText, Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = PlanningCardStyle.badgeTextSize, color = statusColor, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            
            if (isPaid) {
                OutlinedButton(
                    onClick = onTogglePaid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = PlanningCardStyle.primaryButtonShape,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp), tint = accentColor)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.bill_reopen), fontWeight = FontWeight.Bold)
                    }
                }
            } else if (days != Long.MAX_VALUE) {
                Button(
                    onClick = onPay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = PlanningCardStyle.primaryButtonShape,
                    colors = PlanningCardStyle.primaryButtonColors(accentColor)
                ) {
                    Text(vaultText(VaultRes.string.ui_mark_as_paid), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun PayBillDialog(
    bill: Bill,
    viewModel: MainViewModel,
    isDarkMode: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val accounts by viewModel.activeAccounts.collectAsStateWithLifecycle()
    var selectedAccountId by remember { mutableStateOf("") }
    val isDarkModeState by viewModel.isDarkMode.collectAsState()
    val paymentCurrency by viewModel.currencySymbol.collectAsState()
    val currentAccent = MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(vaultText(VaultRes.string.ui_confirm_payment)) },
        text = {
            Column {
                Text(vaultText(VaultRes.string.display_select_account_to_pay_formatcurrency_bill_amount, bill.name, formatCurrency(bill.amount, paymentCurrency).text))
                Spacer(modifier = Modifier.height(16.dp))
                accounts.forEach { account ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedAccountId = account.id }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedAccountId == account.id,
                            onClick = { selectedAccountId = account.id },
                            colors = RadioButtonDefaults.colors(selectedColor = currentAccent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(vaultText(VaultRes.string.display_formatcurrency_account_balance, account.name, formatCurrency(account.balance, paymentCurrency).text), color = if (isDarkMode) Color.White else Color.Black)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (selectedAccountId.isNotEmpty()) onConfirm(selectedAccountId) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = currentAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) { Text(vaultText(VaultRes.string.ui_add_transaction), fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(vaultText(VaultRes.string.ui_cancel), color = if (isDarkMode) Color.White else Color.Black) }
        },
        containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    )
}
