package com.suhasofficially.vault.ui.theme

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.data.model.Loan
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.Calendar
import java.util.Locale

enum class PlanningFeature { MAIN, BILLS, RECURRING, GOALS, DEBT, DEBT_DETAIL, LOANS, ADD_DEBT, EDIT_DEBT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanningScreen(
    viewModel: MainViewModel,
    onNavigateToBudget: () -> Unit = {},
    initialFeature: PlanningFeature = PlanningFeature.MAIN
) {
    var currentFeature by remember { mutableStateOf(initialFeature) }
    var selectedDebtId by remember { mutableStateOf<String?>(null) }
    var selectedLoanForDetail by remember { mutableStateOf<Loan?>(null) }
    
    LaunchedEffect(initialFeature) {
        currentFeature = initialFeature
    }

    val isDarkMode by viewModel.isDarkMode.collectAsState()
    
    val budgets by viewModel.budgets.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val bills by viewModel.bills.collectAsState(initial = emptyList())
    val recurring by viewModel.recurringTransactions.collectAsState(initial = emptyList())
    val goals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    val currentAccent = MaterialTheme.colorScheme.primary
    val backgroundColor = MaterialTheme.colorScheme.background

    val calendar = Calendar.getInstance()
    val currentYear = calendar.get(Calendar.YEAR)
    val currentMonth = calendar.get(Calendar.MONTH)

    val monthStart = Calendar.getInstance().apply {
        set(currentYear, currentMonth, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val monthEnd = Calendar.getInstance().apply {
        set(currentYear, currentMonth, calendar.getActualMaximum(Calendar.DAY_OF_MONTH), 23, 59, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    val totalBudget = budgets.sumOf { it.limit }
    val totalSpent = transactions.filter {
        val txDate = it.date.toLongOrNull() ?: 0L
        it.type == "expense" && txDate in monthStart..monthEnd
    }.sumOf { it.amount }

    val budgetBadgeText = if (budgets.isEmpty()) "No budgets set" else "$currencySymbol${String.format(Locale.getDefault(), "%.0f", totalSpent)} used of $currencySymbol${String.format(Locale.getDefault(), "%.0f", totalBudget)}"
    val budgetBadgeColor = if (totalSpent > totalBudget && budgets.isNotEmpty()) (if (isDarkMode) Color.Red else LightExpense) else currentAccent

    val upcomingBillsCount = bills.filter { it.isActive }.size
    val activeRecurringCount = recurring.filter { it.isActive }.size
    val activeGoalsCount = goals.filter { !it.isCompleted }.size
    val activeLoansCount = loans.filter { it.isActive }.size
    
    val totalLent = debts.filter { !it.isSettled && it.type == "lent" }.sumOf { calculateCurrentDebtTotal(it) }
    val totalBorrowed = debts.filter { !it.isSettled && it.type == "borrowed" }.sumOf { calculateCurrentDebtTotal(it) }
    val netDebt = totalLent - totalBorrowed

    BackHandler(enabled = currentFeature != PlanningFeature.MAIN || selectedLoanForDetail != null) {
        if (selectedLoanForDetail != null) {
            selectedLoanForDetail = null
        } else {
            currentFeature = when (currentFeature) {
                PlanningFeature.DEBT_DETAIL -> PlanningFeature.DEBT
                PlanningFeature.ADD_DEBT -> PlanningFeature.DEBT
                PlanningFeature.EDIT_DEBT -> PlanningFeature.DEBT_DETAIL
                else -> PlanningFeature.MAIN
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(backgroundColor)) {
        when (currentFeature) {
            PlanningFeature.MAIN -> {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    "PLANNING",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = currentAccent,
                                    letterSpacing = 2.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = Color.Transparent
                            ),
                            windowInsets = WindowInsets(top = 0.dp)
                        )
                    }
                ) { padding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(horizontal = 16.dp)
                    ) {
                        item {
                            Text(
                                "Bills, Goals & More",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(32.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = "Budget",
                                subtitle = "Track monthly spending",
                                badgeText = budgetBadgeText,
                                accentColor = budgetBadgeColor,
                                isDarkMode = isDarkMode,
                                onClick = onNavigateToBudget
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.NotificationsActive,
                                title = "Bills & Reminders",
                                subtitle = "Never miss a due date",
                                badgeText = "$upcomingBillsCount active",
                                accentColor = currentAccent,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.BILLS }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.Autorenew,
                                title = "Recurring Transactions",
                                subtitle = "Auto add repeating transactions",
                                badgeText = "$activeRecurringCount active",
                                accentColor = currentAccent,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.RECURRING }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.TrackChanges,
                                title = "Savings Goals",
                                subtitle = "Track your financial targets",
                                badgeText = "$activeGoalsCount active",
                                accentColor = currentAccent,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.GOALS }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.Handshake,
                                title = "Debt Tracker",
                                subtitle = if (netDebt >= 0) "They owe you $currencySymbol${String.format(Locale.getDefault(), "%.0f", netDebt)}" else "You owe $currencySymbol${String.format(Locale.getDefault(), "%.0f", -netDebt)}",
                                badgeText = "$currencySymbol${String.format(Locale.getDefault(), "%.0f", totalLent + totalBorrowed)} outstanding",
                                accentColor = currentAccent,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.DEBT }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.AccountBalance,
                                title = "Loans",
                                subtitle = "Track your EMI payments",
                                badgeText = "$activeLoansCount active",
                                accentColor = currentAccent,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.LOANS }
                            )
                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }
                }
            }
            PlanningFeature.BILLS -> {
                BillsScreen(viewModel, onBack = { currentFeature = PlanningFeature.MAIN })
            }
            PlanningFeature.RECURRING -> {
                RecurringScreen(viewModel, onBack = { currentFeature = PlanningFeature.MAIN })
            }
            PlanningFeature.GOALS -> {
                GoalsScreen(viewModel, onBack = { currentFeature = PlanningFeature.MAIN })
            }
            PlanningFeature.DEBT -> {
                DebtScreen(
                    viewModel = viewModel, 
                    onBack = { currentFeature = PlanningFeature.MAIN },
                    onNavigateToDetail = { id -> 
                        selectedDebtId = id
                        currentFeature = PlanningFeature.DEBT_DETAIL
                    },
                    onNavigateToAddDebt = {
                        currentFeature = PlanningFeature.ADD_DEBT
                    }
                )
            }
            PlanningFeature.DEBT_DETAIL -> {
                selectedDebtId?.let { id ->
                    DebtDetailScreen(
                        debtId = id,
                        viewModel = viewModel,
                        onBack = { currentFeature = PlanningFeature.DEBT },
                        onEdit = { debtId -> 
                            selectedDebtId = debtId
                            currentFeature = PlanningFeature.EDIT_DEBT
                        }
                    )
                }
            }
            PlanningFeature.ADD_DEBT -> {
                AddDebtScreen(
                    viewModel = viewModel,
                    onBack = { currentFeature = PlanningFeature.DEBT }
                )
            }
            PlanningFeature.EDIT_DEBT -> {
                AddDebtScreen(
                    viewModel = viewModel,
                    debtId = selectedDebtId,
                    onBack = { currentFeature = PlanningFeature.DEBT_DETAIL }
                )
            }
            PlanningFeature.LOANS -> {
                LoansScreen(
                    viewModel = viewModel,
                    onBack = { currentFeature = PlanningFeature.MAIN }
                )
            }
        }
    }
}

@Composable
fun PlanningCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    accentColor: Color,
    isDarkMode: Boolean,
    onClick: () -> Unit
) {
    val cardColor = MaterialTheme.colorScheme.surfaceVariant
    val borderColor = if (isDarkMode) accentColor.copy(alpha = 0.3f) else Color.Transparent

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!isDarkMode) Modifier.shadow(2.dp, RoundedCornerShape(20.dp)) else Modifier)
            .clip(RoundedCornerShape(20.dp))
            .border(BorderStroke(0.5.dp, borderColor), RoundedCornerShape(20.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = cardColor
        )
    ) {
        Row(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = accentColor
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Surface(
                    color = accentColor.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Icon(
                Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}
