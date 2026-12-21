package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.data.model.reportEntry
import com.suhasofficially.vault.data.model.spending
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.ui.theme.*

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.suhasofficially.vault.R
import com.suhasofficially.vault.BuildConfig
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.TransactionDetailBottomSheet
import com.suhasofficially.vault.ui.EditTransactionBottomSheet
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.ThemeMode
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.components.XAxis
import android.graphics.drawable.GradientDrawable
import androidx.compose.ui.graphics.toArgb
import java.time.LocalDate

enum class SettingsScreenType { NONE, MANAGE_ACCOUNTS, SETTINGS, PERSONALISATION, BACKUP, LANGUAGE, CURRENCY, CATEGORIES, PROFILE_EDIT, ADD_ACCOUNT, EDIT_ACCOUNT, BACKUP_HISTORY, NOTIFICATIONS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    entrance: State<Float> = rememberHomeEntrance(visible = true),
    onNavigateToStats: () -> Unit = {},
    onNavigateToBudget: () -> Unit = {},
    onNavigateToBills: () -> Unit = {},
    onNavigateToRecurring: () -> Unit = {},
    externalSettingsScreen: SettingsScreenType = SettingsScreenType.NONE,
    onSettingsScreenChange: (SettingsScreenType) -> Unit = {},
    hasPlayedBudgetStatusAnimation: Boolean = false,
    onBudgetStatusAnimationPlayed: () -> Unit = {},
    widgetTransactionType: String? = null,
    onWidgetTransactionRequestHandled: () -> Unit = {},
    noSpendDates: Set<LocalDate> = emptySet(),
    onMarkNoSpendToday: () -> Unit = {}
) {
    val context = LocalContext.current
    val allAccounts by viewModel.accounts.collectAsStateWithLifecycle()
    val accounts = remember(allAccounts) { allAccounts.filterNot { it.isArchived } }
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val transactions = ledger.transactions
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val budget by viewModel.budgetSnapshot.collectAsStateWithLifecycle()
    val upcomingRecurring by viewModel.upcomingRecurring.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val userPhoto by viewModel.userPhoto.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()
    val listState = rememberLazyListState()
    val showAddButton by remember(listState, accounts.isNotEmpty()) {
        // Only float the shortcut once the inline actions have scrolled out of view.
        val actionIndex = if (accounts.isEmpty()) 1 else 2
        derivedStateOf { listState.firstVisibleItemIndex > actionIndex }
    }

    val monthlyBudget by viewModel.monthlyBudget.collectAsState()

    var showWalletsSheet by remember { mutableStateOf(false) }
    var showBudgetOverviewSheet by remember { mutableStateOf(false) }
    var showSetBudgetLimitsSheet by remember { mutableStateOf(false) }
    var showCategoryBudgetsSheet by remember { mutableStateOf(false) }

    var showTxDialog by rememberSaveable { mutableStateOf(false) }
    var showStreakDetails by remember { mutableStateOf(false) }
    var txTypeForDialog by rememberSaveable { mutableStateOf("expense") }
    val streakDays = remember(ledger, noSpendDates) {
        ledger.currentStreak(noSpendDates)
    }
    LaunchedEffect(widgetTransactionType) {
        widgetTransactionType?.let { type ->
            txTypeForDialog = type
            showTxDialog = true
            onWidgetTransactionRequestHandled()
        }
    }

    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showEditTxSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }
    var transactionToDuplicate by remember { mutableStateOf<VaultTransaction?>(null) }

    val totalBalance = remember(allAccounts) { allAccounts.sumOf { it.balance } }

    // Theme-based primary color (already darkened for Light mode in VaultTheme)
    val currentAccent = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

    val budgetSummary = budget.summary
    val budgetLeftPct = if (budgetSummary.totalBudget > 0) (((budgetSummary.totalBudget - budgetSummary.totalSpent) / budgetSummary.totalBudget) * 100).roundToInt().coerceIn(0, 100) else 100

    val unpaidUpcomingBills = budget.unpaidBills

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Box(Modifier.padding(horizontal = 16.dp).homeEntrance(entrance, HomePart.HEADER)) {
                    VaultPageHeader("", showLogo = true) {
                        val days = streakDays
                        val streakDescription = vaultText(VaultRes.string.display_view_streak_days, days)
                        Box(
                            Modifier.heightIn(min = 48.dp).clip(CircleShape)
                                .clickable(role = Role.Button) { showStreakDetails = true }
                                .semantics { contentDescription = streakDescription },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                Modifier.background(MaterialTheme.colorScheme.surface, CircleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.LocalFireDepartment, null, Modifier.size(17.dp),
                                    tint = if (isDarkMode) VaultWarningAmber else Color(0xFF935000)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(days.toString(), color = textColor, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { onSettingsScreenChange(SettingsScreenType.MANAGE_ACCOUNTS) }) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(currentAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                if (userPhoto.isNotEmpty()) {
                                    AsyncImage(
                                        model = userPhoto, contentDescription = vaultText(VaultRes.string.ui_profile_and_settings),
                                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(Icons.Default.Person, vaultText(VaultRes.string.ui_profile_and_settings), tint = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                if (showAddButton) FloatingActionButton(
                    onClick = {
                        txTypeForDialog = "expense"
                        showTxDialog = true
                    },
                    containerColor = currentAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(bottom = BottomNavigationFabClearance, end = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = vaultText(VaultRes.string.ui_add_transaction))
                }
            }
        ) { paddingValues ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = com.suhasofficially.vault.ui.LocalListBottomPadding.current)
            ) {
                item(key = "balance") {
                    Column(Modifier.fillMaxWidth().homeEntrance(entrance, HomePart.BALANCE)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                vaultText(VaultRes.string.ui_net_worth), Modifier.weight(1f), color = secondaryText,
                                style = MaterialTheme.typography.labelMedium, letterSpacing = 1.2.sp
                            )
                            IconButton(
                                onClick = { viewModel.toggleBalanceVisibility() },
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = textColor.copy(alpha = 0.06f),
                                    contentColor = secondaryText
                                )
                            ) {
                                Icon(
                                    if (isBalanceVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    if (isBalanceVisible) vaultText(VaultRes.string.extra_hide_balances) else vaultText(VaultRes.string.extra_show_balances),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        FittedAmount(
                            formatCurrency(
                                totalBalance, currencySymbol, isVisible = isBalanceVisible,
                                decimalColor = textColor, decimalAlpha = 0.65f
                            ),
                            44.sp, textColor
                        )
                        val highlight = SpanStyle(color = currentAccent, fontWeight = FontWeight.Bold)
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                Modifier.heightIn(min = 48.dp)
                                    .clickable(role = Role.Button) { showWalletsSheet = true },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    buildAnnotatedString {
                                        withStyle(highlight) { append(accounts.size.toString()) }
                                        append(if (accounts.size == 1) " Wallet" else " Wallets")
                                    },
                                    style = MaterialTheme.typography.bodyMedium, color = textColor
                                )
                                VaultChevron()
                            }
                            Text("·", color = secondaryText)
                            Row(
                                Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) {
                                    if (budgetSummary.totalBudget > 0) showBudgetOverviewSheet = true
                                    else showSetBudgetLimitsSheet = true
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val setBudgetLabel = vaultText(VaultRes.string.extra_set_budget)
                                val overBudgetLabel = vaultText(VaultRes.string.extra_over_budget)
                                val leftLabel = vaultText(VaultRes.string.ui_budget_left)
                                val budgetLabel = buildAnnotatedString {
                                    when {
                                        budgetSummary.totalBudget <= 0 -> withStyle(highlight) { append(setBudgetLabel) }
                                        budgetSummary.isOver -> append(overBudgetLabel)
                                        else -> {
                                            withStyle(highlight) { append("$budgetLeftPct%") }
                                            append(" " + leftLabel)
                                        }
                                    }
                                }
                                Text(
                                    budgetLabel, Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (budgetSummary.isOver) MaterialTheme.colorScheme.error else textColor
                                )
                                VaultChevron()
                            }
                        }
                    }
                }

                if (accounts.isNotEmpty()) {
                    item(key = "accounts") {
                        val pager = rememberPagerState { accounts.size }
                        Column(
                            Modifier.fillMaxWidth().homeEntrance(entrance, HomePart.CARD).padding(bottom = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            HorizontalPager(
                                state = pager,
                                modifier = Modifier.widthIn(max = 412.dp).fillMaxWidth(),
                                pageSpacing = 16.dp,
                                key = { accounts[it].id }
                            ) { page ->
                                AccountCard(
                                    account = accounts[page],
                                    isBalanceVisible = isBalanceVisible,
                                    currencySymbol = currencySymbol,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { showWalletsSheet = true }
                                )
                            }
                            if (accounts.size > 1) {
                                CardPosition(pager.currentPage, accounts.size)
                            }
                        }
                    }
                }

                item(key = "actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth().homeEntrance(entrance, HomePart.ACTIONS).padding(bottom = 20.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top
                    ) {
                        QuickAction(
                            icon = Icons.AutoMirrored.Filled.CallMade,
                            label = stringResource(R.string.home_action_expense),
                            accentColor = MaterialTheme.colorScheme.error,
                            onClick = {
                                txTypeForDialog = "expense"
                                showTxDialog = true
                            }
                        )

                        QuickAction(
                            icon = Icons.AutoMirrored.Filled.CallReceived,
                            label = stringResource(R.string.home_action_income),
                            accentColor = if (isDarkMode) currentAccent else LightIncome,
                            onClick = {
                                txTypeForDialog = "income"
                                showTxDialog = true
                            }
                        )

                        QuickAction(
                            icon = Icons.Default.SwapHoriz,
                            label = stringResource(R.string.home_action_transfer),
                            accentColor = MaterialTheme.colorScheme.transferColor,
                            onClick = {
                                txTypeForDialog = "transfer"
                                showTxDialog = true
                            }
                        )
                    }
                }

                item {
                    val isMarkedNoSpend = ledger.today in noSpendDates
                    val hasExpenseToday = ledger.today in ledger.expenseDates
                    val noSpendAccent = if (isDarkMode) VaultWarningAmber else Color(0xFF935000)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .homeEntrance(entrance, HomePart.DETAILS)
                            .clickable(enabled = !isMarkedNoSpend && !hasExpenseToday) {
                                onMarkNoSpendToday()
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isMarkedNoSpend) noSpendAccent.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isMarkedNoSpend) noSpendAccent.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (isMarkedNoSpend) Icons.Default.CheckCircle else Icons.Default.Savings,
                                contentDescription = null,
                                tint = noSpendAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(
                                    when {
                                        isMarkedNoSpend -> vaultText(VaultRes.string.extra_no_spend_day_logged)
                                        hasExpenseToday -> vaultText(VaultRes.string.extra_expense_recorded_today)
                                        else -> vaultText(VaultRes.string.extra_no_spend_today)
                                    },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    when {
                                        isMarkedNoSpend -> vaultText(VaultRes.string.extra_saved_to_your_activity_calendar)
                                        hasExpenseToday -> vaultText(VaultRes.string.extra_today_already_counts_toward_your_streak)
                                        else -> vaultText(VaultRes.string.extra_mark_today_and_keep_your_streak_alive)
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (!isMarkedNoSpend && !hasExpenseToday) {
                                Text(vaultText(VaultRes.string.ui_mark), color = noSpendAccent, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                // Spending Overview
                item {
                    Box(Modifier.homeEntrance(entrance, HomePart.DETAILS).padding(bottom = 24.dp)) {
                        SpendingOverviewCard(ledger, currencySymbol, isBalanceVisible, isDarkMode, currentAccent, onClick = onNavigateToStats)
                    }
                }

                // New Sections: Bills, Recurring, Budget
                if (unpaidUpcomingBills.isNotEmpty()) {
                    item {
                        UpcomingBillsSection(
                            bills = unpaidUpcomingBills,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = currentAccent,
                            onSeeAllClick = onNavigateToBills,
                            onBillClick = { onNavigateToBills() }
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                if (upcomingRecurring.isNotEmpty()) {
                    item {
                        UpcomingRecurringSection(
                            recurring = upcomingRecurring,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = currentAccent,
                            onSeeAllClick = onNavigateToRecurring
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                item {
                    BudgetStatusCard(
                        budgets = budgets,
                        budget = budget,
                        categories = categories,
                        currencySymbol = currencySymbol,
                        isDarkMode = isDarkMode,
                        accentColor = currentAccent,
                        onSeeAllClick = onNavigateToBudget,
                        hasPlayedAnimation = hasPlayedBudgetStatusAnimation,
                        onAnimationPlayed = onBudgetStatusAnimationPlayed
                    )
                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }
    }

    if (showStreakDetails) {
        StreakDetailsDialog(
            transactions = transactions,
            onDismiss = { showStreakDetails = false },
            userName = userName,
            userPhoto = userPhoto,
            currencySymbol = currencySymbol,
            noSpendDates = noSpendDates,
            onMarkNoSpendToday = onMarkNoSpendToday
        )
    }

    if (showTxDialog) {
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = allAccounts,
            initialType = txTypeForDialog,
            onDismiss = { showTxDialog = false },
            onAdd = { id, name, description, amount, type, category, accId, date, linkedGoalId, loanId, debtId, receiptImagePath, principal ->
                viewModel.addTransaction(name, description, amount, type, category, accId, date, linkedGoalId = linkedGoalId, loanId = loanId, debtId = debtId, receiptImagePath = receiptImagePath, id = id, principal = principal)
                showTxDialog = false
            }
        )
    }

    if (selectedTransaction != null) {
        val debts by viewModel.debts.collectAsStateWithLifecycle()
        val loans by viewModel.loans.collectAsStateWithLifecycle()
        val savingsGoals by viewModel.savingsGoals.collectAsStateWithLifecycle()
        TransactionDetailBottomSheet(
            transaction = selectedTransaction!!,
            category = categories.find { it.name == selectedTransaction?.category },
            account = allAccounts.find { it.id == selectedTransaction?.accountId },
            debt = debts.find { it.id == selectedTransaction?.debtId },
            loan = loans.find { it.id == selectedTransaction?.loanId },
            goal = savingsGoals.find { it.id == selectedTransaction?.linkedGoalId },
            currencySymbol = currencySymbol,
            accentColor = currentAccent,
            onDismiss = { selectedTransaction = null },
            onDelete = {
                viewModel.deleteTransaction(it)
                Toast.makeText(context, context.getString(VaultRes.string.ui_transaction_deleted), Toast.LENGTH_SHORT).show()
                selectedTransaction = null
            },
            onEdit = {
                transactionToEdit = it
                showEditTxSheet = true
                selectedTransaction = null
            },
            onAttachReceipt = { tx, newPath ->
                viewModel.updateTransactionReceipt(tx, newPath)
            },
            onRemoveReceipt = { tx ->
                viewModel.updateTransactionReceipt(tx, null)
            },
            viewModel = viewModel,
            accounts = allAccounts,
            onDuplicate = { tx ->
                transactionToDuplicate = tx.copy(
                    id = UUID.randomUUID().toString(),
                    date = System.currentTimeMillis().toString()
                )
                selectedTransaction = null
            }
        )
    }

    if (transactionToDuplicate != null) {
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = allAccounts,
            transaction = transactionToDuplicate,
            initialDateMillis = System.currentTimeMillis(),
            onDismiss = { transactionToDuplicate = null },
            onAdd = { id, name, description, amount, type, category, accId, date, linkedGoalId, loanId, debtId, receiptImagePath, principal ->
                viewModel.addTransaction(
                    name = name,
                    description = description,
                    amount = amount,
                    type = type,
                    category = category,
                    accountId = accId,
                    date = date,
                    linkedGoalId = linkedGoalId,
                    loanId = loanId,
                    debtId = debtId,
                    receiptImagePath = receiptImagePath,
                    id = id, principal = principal
                )
                transactionToDuplicate = null
                Toast.makeText(context, context.getString(VaultRes.string.ui_transaction_duplicated), Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showEditTxSheet && transactionToEdit != null) {
        EditTransactionBottomSheet(
            viewModel = viewModel,
            transaction = transactionToEdit!!,
            onDismiss = {
                showEditTxSheet = false
                transactionToEdit = null
            },
            onSave = { updatedTx ->
                viewModel.updateTransaction(updatedTx)
                Toast.makeText(context, context.getString(VaultRes.string.ui_transaction_updated), Toast.LENGTH_SHORT).show()
                showEditTxSheet = false
                transactionToEdit = null
            }
        )
    }

    var managingWallets by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (managingWallets) ManageWallets(viewModel) { managingWallets = false }
    if (showWalletsSheet) {
        WalletsBottomSheet(
            accounts = accounts,
            currencySymbol = currencySymbol,
            isBalanceVisible = isBalanceVisible,
            onDismiss = { showWalletsSheet = false },
            onManageWallets = {
                showWalletsSheet = false
                managingWallets = true
            }
        )
    }

    if (showBudgetOverviewSheet) {
        BudgetOverviewBottomSheet(
            viewModel = viewModel,
            monthlyBudget = monthlyBudget,
            transactions = transactions,
            currencySymbol = currencySymbol,
            onDismiss = { showBudgetOverviewSheet = false },
            onAdjustLimits = {
                showBudgetOverviewSheet = false
                showSetBudgetLimitsSheet = true
            },
            onCategoryBudgetsClick = {
                showBudgetOverviewSheet = false
                showCategoryBudgetsSheet = true
            }
        )
    }

    if (showSetBudgetLimitsSheet) {
        SetBudgetLimitsBottomSheet(
            viewModel = viewModel,
            monthlyBudget = monthlyBudget,
            budgets = budgets,
            currencySymbol = currencySymbol,
            onDismiss = { showSetBudgetLimitsSheet = false },
            onOpenCategoryBudgets = {
                showSetBudgetLimitsSheet = false
                showCategoryBudgetsSheet = true
            }
        )
    }

    if (showCategoryBudgetsSheet) {
        CategoryBudgetsBottomSheet(
            viewModel = viewModel,
            categories = categories,
            budgets = budgets,
            currencySymbol = currencySymbol,
            onDismiss = { showCategoryBudgetsSheet = false }
        )
    }
}

fun groupTransactionsByDate(transactions: List<VaultTransaction>): Map<String, List<VaultTransaction>> {
    val grouped = mutableMapOf<String, MutableList<VaultTransaction>>()

    transactions.forEach { tx ->
        val header = VaultDateUtils.formatDateHeader(tx.date)

        if (!grouped.containsKey(header)) {
            grouped[header] = mutableListOf()
        }
        grouped[header]?.add(tx)
    }
    return grouped
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageProfileScreen(
    userName: String,
    userPhoto: String,
    accentColor: Color,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onProfileEditClick: () -> Unit,
    onCategoriesClick: () -> Unit,
    onPersonalisationClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onBackupClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onCurrencyClick: () -> Unit,
    onFeedbackClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val isDarkMode = textColor.luminance() > 0.5f
    val currentAccent = MaterialTheme.colorScheme.primary
    val placeholderColor = if (isDarkMode) VaultSurfaceElevated else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    var managing by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (managing) ManageWallets(viewModel) { managing = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vaultText(VaultRes.string.ui_manage_profile), style = MaterialTheme.typography.titleLarge, color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(placeholderColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (userPhoto.isNotEmpty()) {
                        AsyncImage(
                            model = userPhoto,
                            contentDescription = vaultText(VaultRes.string.ui_profile),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(70.dp),
                            tint = textColor.copy(alpha = 0.4f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = if (userName.isBlank()) vaultText(VaultRes.string.screen_your_profile) else vaultText(VaultRes.string.screen_hi, userName),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onProfileEditClick,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isDarkMode) VaultSurfaceElevated else Color.Transparent
                    )
                ) {
                    Text(vaultText(VaultRes.string.ui_manage_your_profile), color = textColor)
                }
                Spacer(modifier = Modifier.height(32.dp))

                BeginnerGuideLink()
                Spacer(Modifier.height(16.dp))
                SettingsSection(title = vaultText(VaultRes.string.ui_preferences_and_tools), accentColor = currentAccent) {
                    SettingsDetailItemInGroup(Icons.Default.AccountBalanceWallet, vaultText(VaultRes.string.wallet_manage),
                        vaultText(VaultRes.string.wallet_manage_hint), onClick = { managing = true })
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Category, vaultText(VaultRes.string.display_categories), vaultText(VaultRes.string.display_manage_income_and_expense_categories), onClick = onCategoriesClick)
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Palette, vaultText(VaultRes.string.display_personalisation), vaultText(VaultRes.string.display_themes_and_colors), onClick = onPersonalisationClick)
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Notifications, vaultText(VaultRes.string.display_notifications_reminders), vaultText(VaultRes.string.display_daily_review_and_bill_alerts), onClick = onNotificationsClick)
                    SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = textColor.copy(alpha = 0.7f))
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(vaultText(VaultRes.string.ui_app_lock), color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(vaultText(VaultRes.string.ui_biometric_device_lock), style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.5f))
                            }
                        }
                        Switch(
                            checked = isBiometricEnabled,
                            onCheckedChange = { viewModel.toggleBiometric(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Backup, vaultText(VaultRes.string.display_backup_restore), vaultText(VaultRes.string.display_import_or_export_your_data), onClick = onBackupClick)
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Language, vaultText(VaultRes.string.display_currency), vaultText(VaultRes.string.display_change_currency_symbol), onClick = onCurrencyClick)
                    SettingsDivider()
                    LanguagePreference(onLanguageClick)
                }

                Spacer(modifier = Modifier.height(16.dp))

                SettingsSection(title = vaultText(VaultRes.string.ui_support_and_sharing), accentColor = currentAccent) {
                    DocumentLink(VaultDocument.PRIVACY, Icons.Default.Shield, vaultText(VaultRes.string.screen_how_vault_handles_your_data))
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Feedback, vaultText(VaultRes.string.display_feedback_beta), vaultText(VaultRes.string.display_send_us_your_feedback), onClick = onFeedbackClick)
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Share, vaultText(VaultRes.string.display_share_vault), vaultText(VaultRes.string.display_spread_the_word), onClick = onShareClick)
                }

                Spacer(modifier = Modifier.height(16.dp))

                AboutVault(currentAccent)

                Spacer(modifier = Modifier.height(32.dp))
                DeveloperInfo(currentAccent)
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun BeginnerGuideLink() {
    Box(Modifier.padding(horizontal = 20.dp)) {
        VaultPanel {
            DocumentLink(VaultDocument.GUIDE, Icons.Default.MenuBook, vaultText(VaultRes.string.screen_step_by_step_help_offline_pdf))
        }
    }
}

@Composable
private fun AboutVault(accentColor: Color) {
    SettingsSection(title = vaultText(VaultRes.string.ui_about_vault), accentColor = accentColor) {
        UpdatePreference()
        SettingsDivider()
        DocumentLink(VaultDocument.CHANGELOG, Icons.AutoMirrored.Filled.EventNote, vaultText(VaultRes.string.screen_what_s_new_in_vault))
        SettingsDivider()
        SettingsDetailSimpleItem(Icons.Default.Info, vaultText(VaultRes.string.screen_version), BuildConfig.VERSION_NAME)
        SettingsDivider()
        SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.Article, vaultText(VaultRes.string.screen_build_number), BuildConfig.VERSION_CODE.toString())
    }
}

@Composable
fun DeveloperInfo(accentColor: Color) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.vault_),
            contentDescription = null,
            modifier = Modifier.size(120.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            vaultText(VaultRes.string.ui_vault_alt),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
        Text(
            vaultText(VaultRes.string.ui_designed_and_developed_by),
            style = MaterialTheme.typography.bodyMedium,
            color = textColor.copy(alpha = 0.6f)
        )
        Text(
            vaultText(VaultRes.string.ui_suhas_kuthnikar),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditScreen(
    userName: String,
    userPhoto: String,
    accentColor: Color,
    onBack: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(userName) }
    var photoUri by remember { mutableStateOf(userPhoto) }
    val context = LocalContext.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val isDarkMode = textColor.luminance() > 0.5f
    val currentAccent = MaterialTheme.colorScheme.primary

    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { e.printStackTrace() }
            photoUri = it.toString()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vaultText(VaultRes.string.ui_edit_profile), color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = textColor)
                    }
                },
                actions = {
                    TextButton(onClick = { onSave(name, photoUri) }) {
                        Text(vaultText(VaultRes.string.ui_save_alt), fontWeight = FontWeight.Bold, color = currentAccent)
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.padding(paddingValues).padding(16.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    .clickable { photoLauncher.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (photoUri.isNotEmpty()) {
                    AsyncImage(
                        model = photoUri,
                        contentDescription = vaultText(VaultRes.string.ui_profile),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.AddAPhoto,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = textColor.copy(alpha = 0.4f)
                    )
                }
            }
            Text(vaultText(VaultRes.string.ui_tap_to_change_photo), fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 8.dp))

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(vaultText(VaultRes.string.ui_name)) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = currentAccent,
                    focusedLabelColor = currentAccent,
                    unfocusedTextColor = textColor,
                    focusedTextColor = textColor
                )
            )
        }
    }
}

@Composable
fun ManageItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val bgColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = textColor)
            Spacer(modifier = Modifier.width(16.dp))
            Text(label, color = textColor, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDetailsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    accentColor: Color,
    onPersonalisationClick: () -> Unit,
    onBackupClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onCurrencyClick: () -> Unit,
    onFeedbackClick: () -> Unit,
    onNotificationsClick: () -> Unit = {},
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = MaterialTheme.colorScheme.primary
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vaultText(VaultRes.string.ui_settings), style = MaterialTheme.typography.titleLarge, color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
        ) {
            // Group 1: Preferences & Tools
            BeginnerGuideLink()
            Spacer(Modifier.height(16.dp))
            SettingsSection(title = vaultText(VaultRes.string.ui_preferences_and_tools), accentColor = currentAccent) {
                SettingsDetailItemInGroup(Icons.Default.Palette, vaultText(VaultRes.string.display_personalisation), vaultText(VaultRes.string.display_themes_and_colors), onClick = onPersonalisationClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Notifications, vaultText(VaultRes.string.display_notifications_reminders), vaultText(VaultRes.string.display_daily_review_and_bill_alerts), onClick = onNotificationsClick)
                SettingsDivider()

                // App Lock Row in Group
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = textColor.copy(alpha = 0.7f))
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(vaultText(VaultRes.string.ui_app_lock), color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(vaultText(VaultRes.string.ui_biometric_device_lock), style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.4f))
                        }
                    }
                    Switch(
                        checked = isBiometricEnabled,
                        onCheckedChange = { viewModel.toggleBiometric(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = currentAccent,
                            uncheckedThumbColor = Color.Gray,
                            uncheckedTrackColor = textColor.copy(alpha = 0.1f)
                        )
                    )
                }
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Backup, vaultText(VaultRes.string.display_backup_restore), vaultText(VaultRes.string.display_import_or_export_your_data), onClick = onBackupClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Language, vaultText(VaultRes.string.display_currency), vaultText(VaultRes.string.display_change_currency_symbol), onClick = onCurrencyClick)
                    SettingsDivider()
                    LanguagePreference(onLanguageClick)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Group 2: Support & Sharing
            SettingsSection(title = vaultText(VaultRes.string.ui_support_and_sharing), accentColor = currentAccent) {
                DocumentLink(VaultDocument.PRIVACY, Icons.Default.Shield, vaultText(VaultRes.string.screen_how_vault_handles_your_data))
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Feedback, vaultText(VaultRes.string.display_feedback_beta), vaultText(VaultRes.string.display_send_us_your_feedback_alt), onClick = onFeedbackClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Share, vaultText(VaultRes.string.display_share_vault), vaultText(VaultRes.string.display_spread_the_word), onClick = {})
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Group 3: About App
            AboutVault(currentAccent)

            Spacer(modifier = Modifier.height(32.dp))

            // Developer Details Section
            DeveloperInfo(currentAccent)
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    accentColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text(
            title, style = MaterialTheme.typography.titleSmall,
            color = accentColor, modifier = Modifier.padding(bottom = 10.dp)
        )
        VaultPanel(content = content)
    }
}

@Composable
fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    )
}

@Composable
fun SettingsDetailItemInGroup(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = textColor.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (description.isNotEmpty()) {
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        VaultChevron()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = MaterialTheme.colorScheme.primary

    val isDailyReminderEnabled by viewModel.isDailyReminderEnabled.collectAsState()
    val reminderTime by viewModel.reminderTime.collectAsState()
    val isBillReminderEnabled by viewModel.isBillReminderEnabled.collectAsState()
    val defaultReminderOffset by viewModel.defaultReminderOffset.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vaultText(VaultRes.string.ui_notifications), color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Daily transaction reminder
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(vaultText(VaultRes.string.ui_daily_transaction_reminder), color = textColor, style = MaterialTheme.typography.bodyLarge)
                            Text(vaultText(VaultRes.string.ui_get_a_reminder_every_day_to_review), color = textColor.copy(alpha = 0.5f), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = isDailyReminderEnabled,
                            onCheckedChange = { viewModel.setDailyReminderEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Reminder time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(vaultText(VaultRes.string.ui_reminder_time), color = textColor, style = MaterialTheme.typography.bodyLarge)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(textColor.copy(alpha = 0.05f))
                                .clickable {
                                    val parts = reminderTime.split(":")
                                    TimePickerDialog(context, { _, h, m ->
                                        viewModel.setReminderTime(String.format("%02d:%02d", h, m))
                                    }, parts[0].toInt(), parts[1].toInt(), true).show()
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(reminderTime, color = textColor)
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp), color = textColor.copy(alpha = 0.1f))

                    // Bill reminders
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(vaultText(VaultRes.string.ui_bill_reminders), color = textColor, style = MaterialTheme.typography.bodyLarge)
                            Text(vaultText(VaultRes.string.ui_get_notified_before_bills_are_due), color = textColor.copy(alpha = 0.5f), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = isBillReminderEnabled,
                            onCheckedChange = { viewModel.setBillReminderEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(vaultText(VaultRes.string.ui_default_reminder_offsets), color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val offsets = listOf(0, 1, 3, 7).map { days ->
                            (if (days == 0) stringResource(VaultRes.string.same_day)
                            else androidx.compose.ui.res.pluralStringResource(VaultRes.plurals.days_before, days, days)) to days
                        }
                        offsets.forEach { (label, value) ->
                            val isSelected = defaultReminderOffset == value
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (isSelected) currentAccent else textColor.copy(alpha = 0.05f))
                                    .clickable { viewModel.setDefaultReminderOffset(value) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) (currentAccent.contrastingText()) else textColor.copy(alpha = 0.6f),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp), color = textColor.copy(alpha = 0.1f))

                    NotificationControls()
                }
            }
        }
    }
}

@Composable
fun SettingsDetailItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (description.isNotEmpty()) {
                    Text(description, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun SettingsDetailSimpleItem(
    icon: ImageVector,
    title: String,
    value: String = "",
    onClick: (() -> Unit)? = null
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = textColor.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.width(16.dp))
            Text(title, color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        if (value.isNotEmpty()) {
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalisationScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val themeMode by viewModel.themeMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

//    val colors = listOf(
//        LimeGreen, Color(0xFFFF5252), Color(0xFF448AFF),
//        Color(0xFFFFD740), Color(0xFF263238), Color(0xFFFE752F),
//        Color(0xFF00C853), Color(0xFF2962FF), Color(0xFF00B8D4), // Cyan
//        Color(0xFFFFAB00), Color(0xFF6C63FF),
//        )

    val colors = listOf(
        LimeGreen,         // Lime
        Color(0xFFFE752F), // Orange
        Color(0xFF448AFF), // Blue

        Color(0xFF6C63FF), // Purple
        Color(0xFF00B8D4), // Cyan
        Color(0xFFFFD740), // Yellow

        Color(0xFF00C853), // Emerald
        Color(0xFFFF5252), // Red
        Color(0xFFFFAB00), // Amber

        Color(0xFF9E9E9E), // Gray
        Color(0xFF607D8B), // Steel
        Color(0xFF263238), // Monochrome
    )

    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = MaterialTheme.colorScheme.primary

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vaultText(VaultRes.string.ui_personalisation), color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).padding(16.dp)) {
            Text(vaultText(VaultRes.string.ui_theme), style = MaterialTheme.typography.labelSmall, color = currentAccent)
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, textColor.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeOptionItem(
                    icon = Icons.Default.Smartphone,
                    label = vaultText(VaultRes.string.ui_follow_system),
                    isSelected = themeMode == ThemeMode.SYSTEM,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) }
                )
                ThemeOptionItem(
                    icon = Icons.Default.WbSunny,
                    label = vaultText(VaultRes.string.ui_light),
                    isSelected = themeMode == ThemeMode.LIGHT,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) }
                )
                ThemeOptionItem(
                    icon = Icons.Default.Brightness2,
                    label = vaultText(VaultRes.string.ui_dark),
                    isSelected = themeMode == ThemeMode.DARK,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setThemeMode(ThemeMode.DARK) }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(vaultText(VaultRes.string.ui_accent_color_alt), style = MaterialTheme.typography.labelSmall, color = currentAccent)
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val chunkedColors = colors.chunked(3)
                chunkedColors.forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowColors.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.5f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(color)
                                    .clickable { viewModel.setAccentColor(color) }
                                    .border(
                                        width = 3.dp,
                                        color = if (accentColor == color) (if (accentColor.luminance() > 0.5f && MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White) else Color.Transparent,
                                        shape = RoundedCornerShape(16.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (accentColor == color) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = color.contrastingText())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeOptionItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) textColor.copy(alpha = 0.05f) else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.4f),
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.4f),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun CardPosition(index: Int, count: Int) {
    val current = index.coerceIn(0, count - 1) + 1
    val positionText = vaultText(VaultRes.string.display_account_of, current, count)
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.padding(top = 10.dp).semantics {
            contentDescription = positionText
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (count <= 9) {
            repeat(count) { item ->
                val active = item + 1 == current
                Spacer(
                    Modifier.size(if (active) 18.dp else 6.dp, 6.dp)
                        .background(if (active) colors.primary else colors.onSurface.copy(alpha = 0.25f), CircleShape)
                )
            }
        } else {
            Text("$current / $count", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun RowScope.QuickAction(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier.size(64.dp)
                .background(accentColor.copy(alpha = 0.13f), CircleShape)
                .border(1.dp, accentColor.copy(alpha = 0.36f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, Modifier.size(28.dp), tint = accentColor)
        }
        Text(
            label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun OverviewHeader(period: String, onPeriodChange: (String) -> Unit, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp)
                .clickable(onClickLabel = vaultText(VaultRes.string.extra_see_stats), role = Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                vaultText(VaultRes.string.ui_overview), Modifier.weight(1f, fill = false), color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp
            )
            VaultChevron()
        }
        // The visible pill is small, but each tab keeps a 48 dp touch target.
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.matchParentSize().padding(vertical = 8.dp)
                    .background(colors.background.copy(alpha = 0.35f), CircleShape)
                    .border(1.dp, colors.outlineVariant, CircleShape)
            )
            Row(Modifier.selectableGroup()) {
                listOf("W" to vaultText(VaultRes.string.screen_days), "M" to vaultText(VaultRes.string.screen_month), "Y" to vaultText(VaultRes.string.screen_year)).forEach { (key, label) ->
                    val active = period == key
                    Box(
                        Modifier.size(48.dp).selectable(active, role = Role.Tab) { onPeriodChange(key) }
                            .semantics { contentDescription = label },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier.width(44.dp).heightIn(min = 28.dp)
                                .background(if (active) colors.primary else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                key, color = if (active) colors.onPrimary else colors.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddAccountCard(onClick: () -> Unit) {
    val textColor = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .width(80.dp)
            .height(160.dp)
            .padding(vertical = 4.dp)
            .drawBehind {
                val stroke = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                )
                drawRoundRect(
                    color = textColor.copy(alpha = 0.2f),
                    style = stroke,
                    cornerRadius = CornerRadius(24.dp.toPx())
                )
            }
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = textColor.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                vaultText(VaultRes.string.ui_add_alt),
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
fun QuickActionItem(
    icon: ImageVector,
    label: String,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val bgColor = if (isDarkMode) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f) else Color(0xFFF0F0F0)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(iconColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
internal fun SpendingOverviewCard(
    ledger: LedgerIndex,
    currencySymbol: String,
    isBalanceVisible: Boolean,
    isDarkMode: Boolean,
    accentColor: Color,
    onClick: () -> Unit = {}
) {
    var selectedTimeFrame by rememberSaveable { mutableStateOf("W") }

    val series = ledger.overview(selectedTimeFrame)
    val totalExpense = series.totalExpense
    val totalIncome = series.totalIncome
    val currentAccent = accentColor

    VaultPanel {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            OverviewHeader(selectedTimeFrame, { selectedTimeFrame = it }, onClick)
            Spacer(Modifier.height(8.dp))

            // Line Chart
            OverviewTrendChart(series, ledger.today, isDarkMode, selectedTimeFrame, currentAccent, currencySymbol, visible = isBalanceVisible)

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        vaultText(VaultRes.string.ui_total_spent_alt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    MoneyText(
                        currencySymbol = currencySymbol,
                        amount = totalExpense,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.error,
                        isVisible = isBalanceVisible
                    )
                }

                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        vaultText(VaultRes.string.ui_total_income),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    MoneyText(
                        currencySymbol = currencySymbol,
                        amount = totalIncome,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.incomeColor,
                        isVisible = isBalanceVisible
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionLineChart(transactions: List<VaultTransaction>, isDarkMode: Boolean, currencySymbol: String, timeFrame: String, accentColor: Color) {
    val labels = mutableListOf<String>()
    val incomeEntries = mutableListOf<Entry>()
    val expenseEntries = mutableListOf<Entry>()
    val currentAccent = accentColor

    when (timeFrame) {
        "W" -> {
            val df = SimpleDateFormat("EEE", Locale.getDefault())
            for (i in 6 downTo 0) {
                val date = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -i) }
                labels.add(df.format(date.time))

                val start = Calendar.getInstance().apply { time = date.time; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                val end = Calendar.getInstance().apply { time = date.time; set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999) }.timeInMillis

                val dayTxs = transactions.filter { (it.date.toLongOrNull() ?: 0L) in start..end }
                incomeEntries.add(Entry((6 - i).toFloat(), dayTxs.mapNotNull { it.reportEntry() }.filter { it.type == "income" }.sumOf { it.amount }.toFloat()))
                expenseEntries.add(Entry((6 - i).toFloat(), dayTxs.mapNotNull { it.reportEntry() }.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()))
            }
        }
        "M" -> {
            // Group by Week numbers for the month (last 4 weeks)
            for (i in 0..3) {
                labels.add("Week ${i + 1}")

                val start = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -(3 - i) * 7 - 6)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis

                val end = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -(3 - i) * 7)
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }.timeInMillis

                val weekTxs = transactions.filter { (it.date.toLongOrNull() ?: 0L) in start..end }
                incomeEntries.add(Entry(i.toFloat(), weekTxs.mapNotNull { it.reportEntry() }.filter { it.type == "income" }.sumOf { it.amount }.toFloat()))
                expenseEntries.add(Entry(i.toFloat(), weekTxs.mapNotNull { it.reportEntry() }.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()))
            }
        }
        "Y" -> {
            val df = SimpleDateFormat("MMM", Locale.getDefault())
            for (i in 11 downTo 0) {
                val date = Calendar.getInstance().apply { add(Calendar.MONTH, -i) }
                labels.add(df.format(date.time))

                val start = Calendar.getInstance().apply {
                    time = date.time
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis

                val end = Calendar.getInstance().apply {
                    time = date.time
                    set(Calendar.DAY_OF_MONTH, this.getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }.timeInMillis

                val monthTxs = transactions.filter { (it.date.toLongOrNull() ?: 0L) in start..end }
                incomeEntries.add(Entry((11 - i).toFloat(), monthTxs.mapNotNull { it.reportEntry() }.filter { it.type == "income" }.sumOf { it.amount }.toFloat()))
                expenseEntries.add(Entry((11 - i).toFloat(), monthTxs.mapNotNull { it.reportEntry() }.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()))
            }
        }
    }

    val accentHex = String.format("#%06X", (0xFFFFFF and currentAccent.toArgb()))

    AndroidView(
        factory = { ctx ->
            LineChart(ctx).apply {
                description.isEnabled = false
                legend.isEnabled = false
                setTouchEnabled(true)
                setPinchZoom(false)
                setDrawGridBackground(false)
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    setDrawGridLines(false)
                    setDrawAxisLine(false)
                    granularity = 1f
                }
                axisLeft.apply {
                    setDrawGridLines(true)
                    setDrawAxisLine(false)
                    gridColor = if (isDarkMode) android.graphics.Color.parseColor("#1AFFFFFF") else android.graphics.Color.parseColor("#1A000000")
                    textColor = if (isDarkMode) android.graphics.Color.GRAY else android.graphics.Color.DKGRAY
                    setLabelCount(5, true)
                    valueFormatter = object : ValueFormatter() {
                        override fun getFormattedValue(value: Float): String {
                            return if (value >= 1000) "${currencySymbol}${String.format("%.1fk", value/1000)}" else "$currencySymbol${value.toInt()}"
                        }
                    }
                }
                axisRight.isEnabled = false
                setExtraOffsets(0f, 0f, 0f, 10f)
            }
        },
        update = { chart ->
            val incomeDataSet = LineDataSet(incomeEntries, "Income").apply {
                color = android.graphics.Color.parseColor(accentHex)
                setCircleColor(android.graphics.Color.parseColor(accentHex))
                lineWidth = 2.5f
                circleRadius = 3.5f
                setDrawCircleHole(false)
                valueTextSize = 0f
                setDrawFilled(true)
                mode = LineDataSet.Mode.HORIZONTAL_BEZIER
                fillDrawable = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(android.graphics.Color.parseColor("#4D" + accentHex.removePrefix("#")), android.graphics.Color.TRANSPARENT)
                )
            }

            val expenseDataSet = LineDataSet(expenseEntries, "Expense").apply {
                color = android.graphics.Color.parseColor("#FF5252")
                setCircleColor(android.graphics.Color.parseColor("#FF5252"))
                lineWidth = 2.5f
                circleRadius = 3.5f
                setDrawCircleHole(false)
                valueTextSize = 0f
                setDrawFilled(false)
                mode = LineDataSet.Mode.HORIZONTAL_BEZIER
            }

            // FIX: Update xAxis formatter in update{}
            // so it refreshes when timeFrame changes
            chart.xAxis.apply {
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float): String {
                        return labels.getOrNull(value.toInt()) ?: ""
                    }
                }
                labelCount = labels.size
                axisMinimum = -0.5f
                axisMaximum = labels.size - 0.5f
                textColor = if (isDarkMode) android.graphics.Color.GRAY else android.graphics.Color.DKGRAY
            }

            chart.data = LineData(incomeDataSet, expenseDataSet)
            chart.notifyDataSetChanged()
            chart.invalidate()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    )
}
