package com.suhasofficially.vault.ui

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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

    val backgroundColor = MaterialTheme.colorScheme.background
    val textColor = if (isDarkMode) Color.White else LightTextPrimary

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(R.string.bills_appbar_title),
                        style = ScreenTitle,
                        color = textColor
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = vaultText(VaultRes.string.ui_back),
                            tint = textColor
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { billToEdit = null; showAddBill = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = vaultText(VaultRes.string.ui_add_bill), tint = currentAccent)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = backgroundColor
                ),
                windowInsets = WindowInsets(top = 0.dp)
            )
        },
        containerColor = backgroundColor
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            PlanningPageHeader(
                label = stringResource(R.string.bills_header_label),
                title = stringResource(R.string.bills_header_title),
                isDarkMode = isDarkMode,
                accentColor = currentAccent
            )
            Spacer(modifier = Modifier.height(24.dp))

            if (bills.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = Color.Gray.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(vaultText(VaultRes.string.ui_no_bills_added_yet), color = Color.Gray)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 120.dp)
                ) {
                    items(bills, key = { it.id }) { bill ->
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
    val today = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    
    val statusText = when {
        isPaid -> "Paid ✓"
        bill.dayOfMonth == today -> "Due Today"
        bill.dayOfMonth < today -> "Overdue"
        bill.dayOfMonth <= today + 3 -> "Due Soon"
        else -> "Upcoming"
    }
    
    val statusColor = when {
        isPaid -> LimeGreen
        statusText == "Overdue" -> Color.Red
        statusText == "Due Today" -> Color(0xFFFF9800)
        statusText == "Due Soon" -> Color(0xFFFFC107)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(PlanningCardStyle.iconCircleSize)
                            .clip(CircleShape)
                            .background(if (isPaid) LimeGreen.copy(alpha = 0.15f) else accentColor.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPaid) Icons.Default.CheckCircle else Icons.Default.Receipt,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = if (isPaid) LimeGreen else accentColor
                        )
                    }
                    Spacer(modifier = Modifier.width(PlanningCardStyle.cardInternalSpacing))
                    Column {
                        Text(
                            text = bill.name,
                            fontSize = PlanningCardStyle.cardTitleSize,
                            fontWeight = PlanningCardStyle.cardTitleWeight,
                            color = PlanningCardStyle.cardTitleColor(isDarkMode)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isPaid) "Paid for this month ✓" else "Due ${bill.dayOfMonth}th month",
                                fontSize = PlanningCardStyle.cardSubtitleSize,
                                color = if (isPaid) LimeGreen else PlanningCardStyle.cardSubtitleColor(isDarkMode)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = statusColor.copy(alpha = 0.1f),
                                shape = PlanningCardStyle.badgeShape
                            ) {
                                Text(
                                    text = statusText,
                                    modifier = Modifier.padding(
                                        horizontal = PlanningCardStyle.badgePaddingH,
                                        vertical = PlanningCardStyle.badgePaddingV
                                    ),
                                    fontSize = PlanningCardStyle.badgeTextSize,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatCurrency(bill.amount, currencySymbol),
                        fontSize = PlanningCardStyle.amountSize,
                        fontWeight = PlanningCardStyle.amountWeight,
                        color = if (isPaid) LimeGreen else accentColor
                    )
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = vaultText(VaultRes.string.ui_edit),
                            modifier = Modifier.size(16.dp),
                            tint = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            if (isPaid) {
                OutlinedButton(
                    onClick = onTogglePaid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PlanningCardStyle.primaryButtonHeight),
                    shape = PlanningCardStyle.primaryButtonShape,
                    border = BorderStroke(1.dp, LimeGreen.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LimeGreen)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp), tint = LimeGreen)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(vaultText(VaultRes.string.ui_paid_for_this_month), fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Button(
                    onClick = onPay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PlanningCardStyle.primaryButtonHeight),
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
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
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
