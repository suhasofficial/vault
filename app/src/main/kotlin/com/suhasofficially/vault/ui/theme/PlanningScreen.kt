package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.ui.theme.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Loan
import com.suhasofficially.vault.data.model.repaymentType
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlin.math.roundToInt

enum class PlanningFeature { MAIN, BILLS, RECURRING, GOALS, DEBT, DEBT_DETAIL, LOANS, ADD_DEBT, EDIT_DEBT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanningScreen(
    viewModel: MainViewModel,
    onNavigateToBudget: () -> Unit = {},
    onDebtEditor: (Boolean) -> Unit = {},
    initialFeature: PlanningFeature = PlanningFeature.MAIN
) {
    var currentFeature by remember { mutableStateOf(initialFeature) }
    var selectedDebtId by remember { mutableStateOf<String?>(null) }
    var selectedLoanForDetail by remember { mutableStateOf<Loan?>(null) }
    
    LaunchedEffect(initialFeature) {
        currentFeature = initialFeature
    }

    if (currentFeature == PlanningFeature.ADD_DEBT || currentFeature == PlanningFeature.EDIT_DEBT) {
        DisposableEffect(Unit) {
            onDebtEditor(true)
            onDispose { onDebtEditor(false) }
        }
    }

    val backgroundColor = MaterialTheme.colorScheme.background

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
                val visible by viewModel.isBalanceVisible.collectAsState()

                val budget by viewModel.budgetSnapshot.collectAsStateWithLifecycle()
                val recurring by viewModel.recurringTransactions.collectAsStateWithLifecycle()
                val goals by viewModel.savingsGoals.collectAsStateWithLifecycle()
                val debts by viewModel.debts.collectAsStateWithLifecycle()
                val loans by viewModel.loans.collectAsStateWithLifecycle()
                val currencySymbol by viewModel.currencySymbol.collectAsState()

                val currentAccent = MaterialTheme.colorScheme.primary

                val summary = budget.summary
                val totalBudget = summary.totalBudget
                val totalSpent = summary.totalSpent

                val budgetTint = if (summary.isOver) MaterialTheme.colorScheme.error else currentAccent
                val upcomingBillsCount = budget.unpaidBills.size
                val activeRecurringCount = remember(recurring) { recurring.count { it.isActive } }
                val activeGoalsCount = remember(goals) { goals.count { !it.isCompleted } }
                val activeLoans = remember(loans) { loans.filter { it.isActive && it.remainingAmount > 0 } }
                val activeDebts = remember(debts) { debts.filter { !it.isSettled && it.remainingAmount > 0 } }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp).elasticScroll(),
                    contentPadding = PaddingValues(bottom = com.suhasofficially.vault.ui.LocalListBottomPadding.current)
                ) {
                    item { VaultPageHeader(stringResource(R.string.planning_title)) }
                    item {
                        VaultPanel {
                            Column(
                                Modifier.fillMaxWidth().clickable(onClick = onNavigateToBudget).padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    VaultIconTile(Icons.Default.AccountBalanceWallet, budgetTint)
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text(vaultText(VaultRes.string.ui_monthly_budget_alt), style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            when {
                                                totalBudget <= 0 -> vaultText(VaultRes.string.extra_set_a_spending_limit)
                                                summary.isOver -> vaultText(VaultRes.string.extra_over_budget)
                                                else -> "${(summary.percentUsed * 100).roundToInt()}% used"
                                            },
                                            color = budgetTint,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                    VaultChevron()
                                }
                                if (totalBudget > 0) {
                                    LinearProgressIndicator(
                                        progress = { summary.percentUsed.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                        color = budgetTint,
                                        trackColor = MaterialTheme.colorScheme.outlineVariant
                                    )
                                    Text(
                                        stringResource(
                                            R.string.planning_card_budget_used_of,
                                            formatCurrency(totalSpent, currencySymbol, isVisible = visible).text,
                                            formatCurrency(totalBudget, currencySymbol, isVisible = visible).text
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    item {
                        PlanSection(vaultText(VaultRes.string.screen_schedule)) {
                            PlanRow(
                                Icons.Default.NotificationsActive, R.string.planning_card_bills_title,
                                if (upcomingBillsCount == 0) vaultText(VaultRes.string.screen_no_unpaid_bills) else vaultText(VaultRes.string.screen_unpaid, upcomingBillsCount)
                            ) { currentFeature = PlanningFeature.BILLS }
                            PlanRow(
                                Icons.Default.Repeat, R.string.planning_card_recurring_title,
                                stringResource(R.string.planning_active_count, activeRecurringCount)
                            ) { currentFeature = PlanningFeature.RECURRING }
                        }
                    }
                    item {
                        PlanSection(vaultText(VaultRes.string.screen_savings_and_debt)) {
                            PlanRow(
                                Icons.Default.Savings, R.string.planning_card_goals_title,
                                stringResource(R.string.planning_active_count, activeGoalsCount)
                            ) { currentFeature = PlanningFeature.GOALS }
                            PlanRow(
                                Icons.Default.Handshake, R.string.planning_card_debt_title,
                                when {
                                    activeDebts.isEmpty() -> vaultText(VaultRes.string.screen_no_open_debts)
                                    !visible -> vaultText(VaultRes.string.screen_balance_hidden)
                                    else -> paymentSummary(activeDebts, currencySymbol,
                                        { it.repaymentType }, { it.remainingAmount })
                                }
                            ) { currentFeature = PlanningFeature.DEBT }
                            PlanRow(
                                Icons.Default.AccountBalance, R.string.planning_card_loans_title,
                                if (!visible || activeLoans.isEmpty()) {
                                    stringResource(R.string.planning_active_count, activeLoans.size)
                                } else paymentSummary(activeLoans, currencySymbol,
                                    { it.repaymentType }, { it.remainingAmount })
                            ) { currentFeature = PlanningFeature.LOANS }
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
private fun PlanSection(title: String, rows: @Composable ColumnScope.() -> Unit) {
    Text(
        title, Modifier.padding(top = 22.dp, bottom = 10.dp),
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground
    )
    VaultPanel(content = rows)
}

// Equal balances on opposite sides still represent two open commitments.
@Composable
private fun <T> paymentSummary(
    entries: List<T>, currency: String, direction: (T) -> String, remaining: (T) -> Double
): String {
    val (borrowed, lent) = remember(entries) {
        val (outgoing, incoming) = entries.partition { direction(it) == "expense" }
        outgoing.sumOf(remaining) to incoming.sumOf(remaining)
    }
    return buildList {
        if (borrowed > 0) add(stringResource(R.string.loan_borrowed) + " · " + formatCurrency(borrowed, currency).text)
        if (lent > 0) add(stringResource(R.string.loan_lent) + " · " + formatCurrency(lent, currency).text)
    }.joinToString("\n")
}

@Composable
private fun PlanRow(icon: ImageVector, title: Int, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VaultIconTile(icon, MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        VaultChevron()
    }
}
