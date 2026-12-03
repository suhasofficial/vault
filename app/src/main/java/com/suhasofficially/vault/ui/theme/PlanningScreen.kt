package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.data.model.Loan
import com.suhasofficially.vault.ui.formatCurrency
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

    val budgetBadgeText = if (budgets.isEmpty()) 
        stringResource(R.string.planning_card_budget_no_budgets) 
    else 
        stringResource(R.string.planning_card_budget_used_of, formatCurrency(totalSpent, currencySymbol), formatCurrency(totalBudget, currencySymbol))
        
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
                            title = { },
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
                            .padding(horizontal = 20.dp),
                        contentPadding = PaddingValues(bottom = 120.dp)
                    ) {
                        item {
                            PlanningPageHeader(
                                label = stringResource(R.string.planning_label),
                                title = stringResource(R.string.planning_title),
                                isDarkMode = isDarkMode
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = stringResource(R.string.planning_card_budget_title),
                                subtitle = stringResource(R.string.planning_card_budget_subtitle),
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
                                title = stringResource(R.string.planning_card_bills_title),
                                subtitle = stringResource(R.string.planning_card_bills_subtitle),
                                badgeText = stringResource(R.string.planning_active_count, upcomingBillsCount),
                                accentColor = currentAccent,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.BILLS }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.Autorenew,
                                title = stringResource(R.string.planning_card_recurring_title),
                                subtitle = stringResource(R.string.planning_card_recurring_subtitle),
                                badgeText = stringResource(R.string.planning_active_count, activeRecurringCount),
                                accentColor = currentAccent,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.RECURRING }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.TrackChanges,
                                title = stringResource(R.string.planning_card_goals_title),
                                subtitle = stringResource(R.string.planning_card_goals_subtitle),
                                badgeText = stringResource(R.string.planning_active_count, activeGoalsCount),
                                accentColor = currentAccent,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.GOALS }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            val debtSubtitle = if (netDebt >= 0) 
                                stringResource(R.string.debt_subtitle_they_owe, currencySymbol, String.format(Locale.getDefault(), "%.0f", netDebt))
                            else 
                                stringResource(R.string.debt_subtitle_you_owe, currencySymbol, String.format(Locale.getDefault(), "%.0f", -netDebt))
                                
                            PlanningCard(
                                icon = Icons.Default.Handshake,
                                title = stringResource(R.string.planning_card_debt_title),
                                subtitle = debtSubtitle,
                                badgeText = stringResource(R.string.planning_card_debt_outstanding, formatCurrency(totalLent + totalBorrowed, currencySymbol)),
                                accentColor = currentAccent,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.DEBT }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = Icons.Default.AccountBalance,
                                title = stringResource(R.string.planning_card_loans_title),
                                subtitle = stringResource(R.string.planning_card_loans_subtitle),
                                badgeText = stringResource(R.string.planning_active_count, activeLoansCount),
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
    val cardColor = if (isDarkMode) MaterialTheme.colorScheme.surfaceVariant else accentColor.copy(alpha = 0.05f)
    val borderColor = if (isDarkMode) accentColor.copy(alpha = 0.3f) else accentColor.copy(alpha = 0.25f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(BorderStroke(1.2.dp, borderColor), RoundedCornerShape(20.dp))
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
            
            Spacer(modifier = Modifier.width(12.dp))
            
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
