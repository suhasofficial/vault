package com.suhasofficially.vault.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.net.toUri
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.widget.StreakWidgetProvider
import com.suhasofficially.vault.widget.WidgetLaunchRequest
import kotlinx.coroutines.flow.collectLatest

private data class VaultBottomNavItem(
    val label: String,
    val icon: ImageVector
)

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    widgetLaunchRequest: WidgetLaunchRequest? = null,
    onWidgetRequestHandled: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showStreakDetails by remember { mutableStateOf(false) }
    var hasPlayedBudgetStatusAnimation by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val accentColor = colors.primary

    val userName by viewModel.userName.collectAsState()
    val userPhoto by viewModel.userPhoto.collectAsState()
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val monthlyBudget by viewModel.monthlyBudget.collectAsState()
    var completedTransaction by remember { mutableStateOf<com.suhasofficially.vault.data.model.VaultTransaction?>(null) }
    val latestAccounts = rememberUpdatedState(accounts)
    val latestTransactions = rememberUpdatedState(transactions)
    val latestCurrency = rememberUpdatedState(currencySymbol)
    val latestMonthlyBudget = rememberUpdatedState(monthlyBudget)
    val context = LocalContext.current
    var noSpendDates by remember(context) { mutableStateOf(NoSpendDayStore.read(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val balancesVisible by viewModel.isBalanceVisible.collectAsState()
    val lockEnabled by viewModel.isBiometricEnabled.collectAsState()
    LaunchedEffect(accounts, currencySymbol, balancesVisible, lockEnabled) {
        StreakWidgetProvider.requestQuickRefresh(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                noSpendDates = NoSpendDayStore.read(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(transactions) {
        val expenseDates = transactions
            .filter { it.type == "expense" }
            .mapNotNull(::transactionLocalDate)
            .toSet()
        noSpendDates = NoSpendDayStore.clearDates(context, expenseDates)
        StreakWidgetProvider.requestRefresh(context)
    }
    LaunchedEffect(widgetLaunchRequest) {
        val request = widgetLaunchRequest ?: return@LaunchedEffect
        selectedTab = 0
        if (request.showStreaks) {
            showStreakDetails = true
            onWidgetRequestHandled()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.transactionSavedEvent.collectLatest { transaction ->
            completedTransaction = transaction
            val now = java.time.LocalDate.now()
            val monthStart = now.withDayOfMonth(1)
            val monthExpenses = latestTransactions.value.filterNot { it.id == transaction.id }.filter { tx ->
                tx.type == "expense" && tx.date.toLongOrNull()?.let { millis ->
                    val date = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                    date >= monthStart && date <= now
                } == true
            }.sumOf { it.amount } + if (transaction.type == "expense" && transaction.date.toLongOrNull()?.let { millis ->
                val date = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                date >= monthStart && date <= now
            } == true) transaction.amount else 0.0
            val leftThisMonth = (latestMonthlyBudget.value - monthExpenses).coerceAtLeast(0.0)
            val accountName = latestAccounts.value.firstOrNull { it.id == transaction.accountId }?.name ?: "Vault"
            postTransactionNotification(context, transaction, accountName, latestCurrency.value, leftThisMonth)
        }
    }

    var exceededCategory by remember { mutableStateOf<String?>(null) }

    // Navigation state for full-screen settings overlays
    var currentSettingsScreen by remember { mutableStateOf(SettingsScreenType.NONE) }
    var accountIdToEdit by remember { mutableStateOf<String?>(null) }
    
    // Navigation state for inner screens
    var showBudgetInternal by remember { mutableStateOf(false) }
    var planningFeature by remember { mutableStateOf(PlanningFeature.MAIN) }

    LaunchedEffect(Unit) {
        viewModel.budgetExceededEvent.collectLatest { category ->
            exceededCategory = category
        }
    }

    // Global BackHandler for settings navigation, internal navigation, and tab navigation
    BackHandler(enabled = completedTransaction != null || currentSettingsScreen != SettingsScreenType.NONE || showBudgetInternal || selectedTab != 0) {
        if (completedTransaction != null) {
            completedTransaction = null
        } else if (currentSettingsScreen != SettingsScreenType.NONE) {
            currentSettingsScreen = when (currentSettingsScreen) {
                SettingsScreenType.SETTINGS -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.PROFILE_EDIT -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.PERSONALISATION -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.NOTIFICATIONS -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.BACKUP -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.BACKUP_HISTORY -> SettingsScreenType.BACKUP
                SettingsScreenType.CURRENCY -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.PRIVACY_POLICY -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.CHANGELOG -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.CATEGORIES -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.MANAGE_ACCOUNTS -> SettingsScreenType.NONE
                SettingsScreenType.ADD_ACCOUNT -> SettingsScreenType.NONE
                SettingsScreenType.EDIT_ACCOUNT -> SettingsScreenType.NONE
                else -> SettingsScreenType.NONE
            }
        } else if (showBudgetInternal) {
            showBudgetInternal = false
        } else if (selectedTab != 0) {
            selectedTab = 0
        }
    }

    // Determine if bottom bar should be visible (hidden when in settings screens)
    val showBottomBar = currentSettingsScreen == SettingsScreenType.NONE

    val navItems = remember {
        listOf(
            VaultBottomNavItem("Home", Icons.Default.Home),
            VaultBottomNavItem("Ledger", Icons.Default.AccountBalanceWallet),
            VaultBottomNavItem("Stats", Icons.Default.PieChart),
            VaultBottomNavItem("Plan", Icons.Default.TrackChanges)
        )
    }
    var planRootKey by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            if (showBottomBar) {
                Surface(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    shape = CircleShape,
                    color = if (colors.background == VaultBackground) {
                        Color(0xFF18171D).copy(alpha = 0.82f)
                    } else colors.surface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Row(Modifier.fillMaxWidth().selectableGroup().padding(4.dp)) {
                        navItems.forEachIndexed { index, item ->
                            val selected = selectedTab == index
                            val tint by animateColorAsState(
                                if (selected) colors.onPrimary else colors.onSurface,
                                label = "Navigation content"
                            )
                            val fill by animateColorAsState(
                                if (selected) colors.primary else Color.Transparent,
                                label = "Navigation background"
                            )
                            Column(
                                modifier = Modifier.weight(1f).clip(CircleShape)
                                    .background(fill)
                                    .selectable(selected, role = Role.Tab) {
                                        if (selected && index == 3) planRootKey++
                                        selectedTab = index
                                        showBudgetInternal = false
                                        planningFeature = PlanningFeature.MAIN
                                    }
                                    .heightIn(min = 56.dp).padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                            ) {
                                Icon(item.icon, null, Modifier.size(22.dp), tint = tint)
                                Text(
                                    item.label, style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold, color = tint, textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        val contentTopPadding = if (showBottomBar) padding.calculateTopPadding() else 0.dp
        val consumedInsets = if (showBottomBar) padding else PaddingValues(0.dp)
        Box(
            modifier = Modifier
                .padding(top = contentTopPadding)
                .consumeWindowInsets(consumedInsets)
        ) {
            // Main Content
            when (selectedTab) {
                0 -> HomeScreen(
                    viewModel = viewModel,
                    onNavigateToStats = { selectedTab = 2 },
                    onNavigateToBudget = {
                        selectedTab = 3
                        showBudgetInternal = true
                    },
                    onNavigateToBills = {
                        selectedTab = 3
                        showBudgetInternal = false
                        planningFeature = PlanningFeature.BILLS
                    },
                    onNavigateToRecurring = {
                        selectedTab = 3
                        showBudgetInternal = false
                        planningFeature = PlanningFeature.RECURRING
                    },
                    externalSettingsScreen = currentSettingsScreen,
                    onSettingsScreenChange = { currentSettingsScreen = it },
                    hasPlayedBudgetStatusAnimation = hasPlayedBudgetStatusAnimation,
                    onBudgetStatusAnimationPlayed = { hasPlayedBudgetStatusAnimation = true },
                    widgetTransactionType = widgetLaunchRequest?.transactionType,
                    onWidgetTransactionRequestHandled = onWidgetRequestHandled,
                    noSpendDates = noSpendDates,
                    onMarkNoSpendToday = {
                        noSpendDates = NoSpendDayStore.markToday(context)
                        StreakWidgetProvider.requestRefresh(context)
                    }
                )
                1 -> AccountsScreen(
                    viewModel = viewModel,
                    onNavigateToAddAccount = { currentSettingsScreen = SettingsScreenType.ADD_ACCOUNT },
                    onNavigateToEditAccount = { id ->
                        accountIdToEdit = id
                        currentSettingsScreen = SettingsScreenType.EDIT_ACCOUNT
                    }
                )
                2 -> StatsScreen(viewModel, onBack = { selectedTab = 0 })
                3 -> {
                    if (showBudgetInternal) {
                        BudgetScreen(
                            viewModel = viewModel,
                            onBack = { showBudgetInternal = false }
                        )
                    } else {
                        key(planRootKey) {
                            PlanningScreen(
                                viewModel = viewModel,
                                onNavigateToBudget = {
                                    planningFeature = PlanningFeature.MAIN
                                    showBudgetInternal = true
                                },
                                initialFeature = planningFeature
                            )
                        }
                    }
                }
            }

            // Settings Overlay (Google Photos style - covers bottom nav)
            if (currentSettingsScreen != SettingsScreenType.NONE) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (currentSettingsScreen) {
                        SettingsScreenType.MANAGE_ACCOUNTS -> ManageProfileScreen(
                            userName = userName,
                            userPhoto = userPhoto,
                            accentColor = accentColor,
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.NONE },
                            onProfileEditClick = { currentSettingsScreen = SettingsScreenType.PROFILE_EDIT },
                            onCategoriesClick = { currentSettingsScreen = SettingsScreenType.CATEGORIES },
                            onPersonalisationClick = { currentSettingsScreen = SettingsScreenType.PERSONALISATION },
                            onNotificationsClick = { currentSettingsScreen = SettingsScreenType.NOTIFICATIONS },
                            onBackupClick = { currentSettingsScreen = SettingsScreenType.BACKUP },
                            onCurrencyClick = { currentSettingsScreen = SettingsScreenType.CURRENCY },
                            onPrivacyPolicyClick = { currentSettingsScreen = SettingsScreenType.PRIVACY_POLICY },
                            onChangelogClick = { currentSettingsScreen = SettingsScreenType.CHANGELOG },
                            onFeedbackClick = {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = "mailto:suhaskuthnikar0p@gmail.com".toUri()
                                    putExtra(Intent.EXTRA_SUBJECT, "Vault Feedback")
                                }
                                context.startActivity(intent)
                            },
                            onShareClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Check out Vault, my personal finance tracker!")
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Vault"))
                            }
                        )
                        SettingsScreenType.SETTINGS -> SettingsDetailsScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS },
                            accentColor = accentColor,
                            onPersonalisationClick = { currentSettingsScreen = SettingsScreenType.PERSONALISATION },
                            onNotificationsClick = { currentSettingsScreen = SettingsScreenType.NOTIFICATIONS },
                            onBackupClick = { currentSettingsScreen = SettingsScreenType.BACKUP },
                            onCurrencyClick = { currentSettingsScreen = SettingsScreenType.CURRENCY },
                            onPrivacyPolicyClick = { currentSettingsScreen = SettingsScreenType.PRIVACY_POLICY },
                            onChangelogClick = { currentSettingsScreen = SettingsScreenType.CHANGELOG },
                            onFeedbackClick = {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = "mailto:suhaskuthnikar0p@gmail.com".toUri()
                                    putExtra(Intent.EXTRA_SUBJECT, "Vault Feedback")
                                }
                                context.startActivity(intent)
                            }
                        )
                        SettingsScreenType.PROFILE_EDIT -> ProfileEditScreen(
                            userName = userName,
                            userPhoto = userPhoto,
                            accentColor = accentColor,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS },
                            onSave = { name, photo ->
                                viewModel.updateProfile(name, photo)
                                currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS
                            }
                        )
                        SettingsScreenType.PERSONALISATION -> PersonalisationScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS }
                        )
                        SettingsScreenType.NOTIFICATIONS -> NotificationsSettingsScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS }
                        )
                        SettingsScreenType.BACKUP -> DataBackupScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS },
                            onNavigateToHistory = { currentSettingsScreen = SettingsScreenType.BACKUP_HISTORY }
                        )
                        SettingsScreenType.BACKUP_HISTORY -> BackupHistoryScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.BACKUP }
                        )
                        SettingsScreenType.CURRENCY -> CurrencyPickerScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS }
                        )
                        SettingsScreenType.PRIVACY_POLICY -> PrivacyPolicyScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS }
                        )
                        SettingsScreenType.CHANGELOG -> ChangelogScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS }
                        )
                        SettingsScreenType.CATEGORIES -> CategoriesManagementScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS }
                        )
                        SettingsScreenType.ADD_ACCOUNT -> AddAccountScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.NONE }
                        )
                        SettingsScreenType.EDIT_ACCOUNT -> {
                            accountIdToEdit?.let { id ->
                                EditAccountScreen(
                                    accountId = id,
                                    viewModel = viewModel,
                                    onBack = { currentSettingsScreen = SettingsScreenType.NONE }
                                )
                            }
                        }
                        else -> {}
                    }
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
            onMarkNoSpendToday = {
                noSpendDates = NoSpendDayStore.markToday(context)
                StreakWidgetProvider.requestRefresh(context)
            }
        )
    }
    completedTransaction?.let { transaction ->
        val now = java.time.LocalDate.now()
        val monthStart = now.withDayOfMonth(1)
        val completionTransactions = transactions.filterNot { it.id == transaction.id } + transaction
        val todaySpent = completionTransactions.filter { tx ->
            tx.type == "expense" && tx.date.toLongOrNull()?.let { millis ->
                java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == now
            } == true
        }.sumOf { it.amount }
        val monthSpent = completionTransactions.filter { tx ->
            tx.type == "expense" && tx.date.toLongOrNull()?.let { millis ->
                val date = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                date >= monthStart && date <= now
            } == true
        }.sumOf { it.amount }
        val dailyLimit = if (monthlyBudget > 0) monthlyBudget / now.lengthOfMonth() else 0.0
        TransactionSuccessScreen(
            transaction = transaction,
            accountName = accounts.firstOrNull { it.id == transaction.accountId }?.name ?: "Vault",
            currencySymbol = currencySymbol,
            amountLeftToday = (dailyLimit - todaySpent).coerceAtLeast(0.0),
            amountLeftThisMonth = (monthlyBudget - monthSpent).coerceAtLeast(0.0),
            onContinue = { completedTransaction = null }
        )
    }
    }
}
