package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Loan
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailScreen(
    loan: Loan,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val savingsGoals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColorState by viewModel.accentColor.collectAsState()
    
    val accentColor = if (accentColorState == LimeGreen) DarkLimeGreen else accentColorState

    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteWarning by remember { mutableStateOf(false) }

    val loanTransactions = transactions.filter { it.loanId == loan.id }.sortedByDescending { it.date.toLongOrNull() ?: 0L }
    val totalPaid = loanTransactions.sumOf { it.amount }
    
    val targetProgress = if (loan.totalAmount > 0) {
        ((loan.totalAmount - loan.remainingAmount) / loan.totalAmount).toFloat().coerceIn(0f, 1f)
    } else 0f
    
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 1000),
        label = vaultText(VaultRes.string.ui_loandetailprogress)
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = if (isDarkMode) VaultBackground else Color(0xFFF5F5F5),
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.loan_detail_title), color = if (isDarkMode) Color.White else Color.Black) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = if (isDarkMode) Color.White else Color.Black)
                        }
                    },
                    actions = {
                        IconButton(onClick = { showEditSheet = true }) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.common_edit), tint = if (isDarkMode) Color.White else Color.Black)
                        }
                        IconButton(onClick = { showDeleteWarning = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.common_delete), tint = Color.Red)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier.padding(paddingValues).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    // Loan Summary Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(loan.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(loan.bankName, color = Color.Gray)
                            
                            Spacer(modifier = Modifier.height(24.dp))
                            
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(stringResource(R.string.loan_detail_remaining), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    Text(formatCurrency(loan.remainingAmount, currencySymbol), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = accentColor)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(stringResource(R.string.loan_detail_paid_so_far), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    Text(formatCurrency(totalPaid, currencySymbol), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)),
                                color = if (targetProgress >= 1f) Color(0xFF4CAF50) else accentColor,
                                trackColor = if (isDarkMode) Color.DarkGray else Color.LightGray
                            )
                            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.loan_detail_paid_percent, (targetProgress * 100).roundToInt()), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                Text(stringResource(R.string.loan_detail_total, formatCurrency(loan.totalAmount, currencySymbol)), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            }
                        }
                    }
                }

                item {
                    // Loan Details Grid
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            DetailRow(stringResource(R.string.loan_detail_emi_amount), formatCurrency(loan.emiAmount, currencySymbol))
                            DetailRow(stringResource(R.string.loan_detail_interest_rate), stringResource(R.string.loan_detail_interest_rate_value, loan.interestRate.toString()))
                            DetailRow(stringResource(R.string.loan_detail_start_date), loan.startDate)
                            DetailRow(stringResource(R.string.loan_detail_end_date), loan.endDate)
                            DetailRow(stringResource(R.string.loan_detail_due_day), stringResource(R.string.loan_detail_due_day_value, loan.dayOfMonth.toString(), VaultDateUtils.getDaySuffix(loan.dayOfMonth)))
                            val account = accounts.find { it.id == loan.accountId }
                            DetailRow(stringResource(R.string.loan_detail_linked_account), account?.let { "${it.icon} ${it.name}" } ?: stringResource(R.string.common_unknown))
                            if (loan.note.isNotEmpty()) {
                                DetailRow(stringResource(R.string.loan_detail_note), loan.note)
                            }
                        }
                    }
                }

                item { LoanPanel(loan, viewModel, accounts, currencySymbol) }

                item {
                    Text(
                        stringResource(R.string.loan_detail_payment_history),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                if (loanTransactions.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.loan_detail_history_empty), color = Color.Gray)
                        }
                    }
                } else {
                    items(loanTransactions) { tx ->
                        PaymentSplit(tx, currencySymbol)
                        val category = categories.find { it.name == tx.category }
                        val account = accounts.find { it.id == tx.accountId }
                        val goal = savingsGoals.find { it.id == tx.linkedGoalId }
                        TransactionListItem(
                            transaction = tx,
                            category = category,
                            account = account,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            loan = loan,
                            goal = goal,
                            onClick = { /* Show transaction details if needed */ }
                        )
                    }
                }
            }
        }
    }

    if (showDeleteWarning) {
        AlertDialog(
            onDismissRequest = { showDeleteWarning = false },
            title = { Text(stringResource(R.string.loan_detail_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.loan_detail_delete_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteLoan(loan)
                        showDeleteWarning = false
                        onDismiss()
                    }
                ) {
                    Text(stringResource(R.string.common_delete), color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteWarning = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
            titleContentColor = if (isDarkMode) Color.White else Color.Black,
            textContentColor = if (isDarkMode) Color.LightGray else Color.DarkGray
        )
    }

    if (showEditSheet) {
        AddLoanBottomSheet(
            accounts = accounts,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            loanToEdit = loan,
            onDismiss = { showEditSheet = false },
            onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }, // Not used for edit
            onUpdate = { updatedLoan ->
                viewModel.updateLoan(updatedLoan, loan)
                showEditSheet = false
                onDismiss() // Close details and return to list to see updates
            }
        )
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    DetailRow(label, AnnotatedString(value))
}

@Composable
fun DetailRow(label: String, value: AnnotatedString) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
    }
}
