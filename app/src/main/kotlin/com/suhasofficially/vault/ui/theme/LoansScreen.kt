package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Loan
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoansScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = MaterialTheme.colorScheme.primary

    var showAddSheet by remember { mutableStateOf(false) }
    var selectedLoanForDetail by remember { mutableStateOf<Loan?>(null) }
    var showConfetti by remember { mutableStateOf(false) }

    val activeLoans = loans.filter { it.isActive }
    val lent = activeLoans.filter { it.direction == "lent" }
    val borrowed = activeLoans - lent.toSet()
    val totalRemaining = borrowed.sumOf { it.remainingAmount }
    val totalEMI = borrowed.sumOf { it.emiAmount }

    val backgroundColor = MaterialTheme.colorScheme.background
    val textColor = if (isDarkMode) Color.White else Color.Black

    // Detect loan completion for confetti
    var lastActiveLoanIds by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(loans) {
        val currentActiveLoanIds = loans.filter { it.isActive }.map { it.id }.toSet()
        if (lastActiveLoanIds != null && lastActiveLoanIds!!.size > currentActiveLoanIds.size) {
            // Check if it was a completion (and not a deletion)
            val completedLoanId = (lastActiveLoanIds!! - currentActiveLoanIds).firstOrNull()
            val completedLoan = loans.find { it.id == completedLoanId }
            if (completedLoan != null && !completedLoan.isActive && completedLoan.remainingAmount <= 0) {
                showConfetti = true
            }
        }
        lastActiveLoanIds = currentActiveLoanIds
    }

    LaunchedEffect(showConfetti) {
        if (showConfetti) {
            delay(3000)
            showConfetti = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = backgroundColor,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            stringResource(R.string.loans_appbar_title),
                            style = ScreenTitle,
                            color = textColor
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                                tint = textColor
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showAddSheet = true }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.loan_add_cd), tint = accentColor)
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = backgroundColor
                    ),
                    windowInsets = WindowInsets(top = 0.dp)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                PlanningPageHeader(
                    label = stringResource(R.string.loans_header_label),
                    title = stringResource(R.string.loans_header_title),
                    isDarkMode = isDarkMode
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Header Summary
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SummaryItem(stringResource(R.string.loans_summary_active), activeLoans.size.toString(), isDarkMode)
                            SummaryItem(stringResource(R.string.loans_summary_total_emi), formatCurrency(totalEMI, currencySymbol), isDarkMode, accentColor)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(stringResource(R.string.loans_summary_total_remaining), color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        Text(stringResource(R.string.loan_borrowed))
                        Text(formatCurrency(totalRemaining, currencySymbol), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                        if (lent.isNotEmpty()) Text(stringResource(R.string.loan_lent) + " · " +
                            formatCurrency(lent.sumOf { it.remainingAmount }, currencySymbol).text)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(top = 16.dp, bottom = com.suhasofficially.vault.ui.LocalListBottomPadding.current),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(loans) { loan ->
                        LoanCard(
                            loan = loan,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            onClick = { selectedLoanForDetail = loan }
                        )
                    }
                }
            }
        }
        
        if (showConfetti) {
            ConfettiAnimation()
        }
    }

    if (showAddSheet) {
        AddLoanBottomSheet(
            accounts = accounts,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { showAddSheet = false },
            onSave = { name, bank, total, remaining, emi, rate, start, end, day, type, accId, note, reminder, direction, method ->
                viewModel.addLoan(name, bank, total, remaining, emi, rate, start, end, day, type, accId, note, reminder, direction, method)
                showAddSheet = false
            }
        )
    }

    if (selectedLoanForDetail != null) {
        LoanDetailScreen(
            loan = loans.find { it.id == selectedLoanForDetail?.id } ?: selectedLoanForDetail!!,
            viewModel = viewModel,
            onDismiss = { selectedLoanForDetail = null }
        )
    }
}

@Composable
fun LoanCard(
    loan: Loan,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    // Corrected progress: (Total - Remaining) / Total
    val paidAmount = (loan.totalAmount - loan.remainingAmount).coerceAtLeast(0.0)
    val targetProgress = if (loan.totalAmount > 0) (paidAmount / loan.totalAmount).toFloat().coerceIn(0f, 1f) else 0f
    
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 1000),
        label = vaultText(VaultRes.string.ui_loanprogress)
    )
    
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = when (loan.type.lowercase()) {
                    "home" -> Icons.Default.Home
                    "car" -> Icons.Default.DirectionsCar
                    "personal" -> Icons.Default.Person
                    "education" -> Icons.Default.School
                    else -> Icons.Default.AccountBalance
                }
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(if (loan.direction == "lent") R.string.loan_lent else R.string.loan_borrowed),
                        style = MaterialTheme.typography.labelSmall)
                    Text(loan.name, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                    Text(loan.bankName, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                if (!loan.isActive) {
                    Surface(color = Color(0xFF4CAF50).copy(alpha = 0.1f), shape = RoundedCornerShape(4.dp)) {
                        Text(stringResource(R.string.loans_card_paid_badge), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), color = Color(0xFF4CAF50), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = buildAnnotatedString {
                        append(formatCurrency(loan.remainingAmount, currencySymbol))
                        append(" ")
                        append(stringResource(R.string.loans_card_remaining))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDarkMode) Color.White else Color.Black
                )
                Text(stringResource(R.string.loans_card_paid_percent, (targetProgress * 100).roundToInt()), style = MaterialTheme.typography.bodySmall, color = if (targetProgress >= 1f) Color(0xFF4CAF50) else accentColor)
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = if (targetProgress >= 1f) Color(0xFF4CAF50) else accentColor,
                trackColor = if (isDarkMode) Color.DarkGray else Color.LightGray
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(R.string.loans_card_emi), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text(formatCurrency(loan.emiAmount, currencySymbol), fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.loans_card_due_date), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text(stringResource(R.string.loans_card_every_month, loan.dayOfMonth.toString(), VaultDateUtils.getDaySuffix(loan.dayOfMonth)), fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(
                onClick = onClick,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(stringResource(R.string.loans_action_view_history), color = accentColor)
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = accentColor)
            }
        }
    }
}

@Composable
private fun SummaryItem(label: String, value: String, isDarkMode: Boolean, valueColor: Color? = null) {
    SummaryItem(label, AnnotatedString(value), isDarkMode, valueColor)
}

@Composable
private fun SummaryItem(label: String, value: AnnotatedString, isDarkMode: Boolean, valueColor: Color? = null) {
    Column {
        Text(label, color = Color.Gray, style = MaterialTheme.typography.labelSmall)
        Text(value, fontWeight = FontWeight.Bold, color = valueColor ?: (if (isDarkMode) Color.White else Color.Black))
    }
}
