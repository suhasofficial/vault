package com.suhasofficially.vault.ui

import java.time.LocalDate
import kotlinx.coroutines.flow.collectLatest

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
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
import com.suhasofficially.vault.widget.WidgetPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant

internal val LocalListBottomPadding = compositionLocalOf { 120.dp }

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
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val monthlyBudget by viewModel.monthlyBudget.collectAsState()
    var completedTransaction by remember { mutableStateOf<com.suhasofficially.vault.data.model.VaultTransaction?>(null) }
    val latestAccounts = rememberUpdatedState(accounts)
    val latestLedger = rememberUpdatedState(ledger)
    val latestCurrency = rememberUpdatedState(currencySymbol)
    val latestMonthlyBudget = rememberUpdatedState(monthlyBudget)
    val context = LocalContext.current
    var noSpendDates by remember(context) { mutableStateOf(emptySet<LocalDate>()) }
    var markRevision by remember(context) { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(context) {
        val prefs = context.getSharedPreferences("vault_streaks", 0)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            markRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshLedgerDate()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(ledger.date) {
        withContext(Dispatchers.IO) { com.suhasofficially.vault.worker.RecurringTransactionWorker.checkNow(context) }
        val midnight = ledger.today.plusDays(1).atStartOfDay(ledger.date.zone).toInstant()
        delay(Duration.between(Instant.now(), midnight).toMillis().coerceAtLeast(1L) + 1L)
        viewModel.refreshLedgerDate()
    }
    LaunchedEffect(ledger, markRevision) {
        if (!viewModel.isLedgerLoaded(ledger)) return@LaunchedEffect
        val days = withContext(Dispatchers.IO) {
            NoSpendDayStore.clearDates(context, ledger.expenseDates)
        }
        noSpendDates = days
        withContext(Dispatchers.IO) {
            try {
                StreakWidgetProvider.publishHome(context, ledger, days)
            } catch (failure: RuntimeException) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                // The launcher may remove a widget between enumeration and update.
                android.util.Log.w("VaultWidgets", "Could not update the launcher widgets")
            }
        }
    }
    var languageParent by rememberSaveable { mutableStateOf(SettingsScreenType.MANAGE_ACCOUNTS) }
    var currentSettingsScreen by rememberSaveable { mutableStateOf(SettingsScreenType.NONE) }
    val homeEntrance = rememberHomeEntrance(
        selectedTab == 0 && currentSettingsScreen == SettingsScreenType.NONE && widgetLaunchRequest == null
    )
    var showBudgetInternal by remember { mutableStateOf(false) }
    var planningFeature by remember { mutableStateOf(PlanningFeature.MAIN) }
    var planRootKey by remember { mutableIntStateOf(0) }
    var statsRootKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(widgetLaunchRequest) {
        val request = widgetLaunchRequest ?: return@LaunchedEffect
        currentSettingsScreen = SettingsScreenType.NONE
        showStreakDetails = request.showStreaks
        val page = request.page ?: if (request.openBills) WidgetPage.BILLS else null
        showBudgetInternal = page == WidgetPage.BUDGET
        planningFeature = when (page) {
            WidgetPage.BILLS -> PlanningFeature.BILLS
            WidgetPage.GOALS -> PlanningFeature.GOALS
            else -> PlanningFeature.MAIN
        }
        selectedTab = when (page) {
            WidgetPage.OVERVIEW -> { statsRootKey++; 2 }
            null -> 0
            else -> { planRootKey++; 3 }
        }
        // Home consumes transaction shortcuts once its editor is mounted.
        if (request.transactionType == null) onWidgetRequestHandled()
    }

    val host = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(viewModel,host) {
        viewModel.transactionSavedEvent.collectLatest { transaction ->
            if (host.hasWindowFocus()) host.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
            completedTransaction = transaction
            val monthExpenses = latestLedger.value.spendingWith(transaction).month
            val leftThisMonth = (latestMonthlyBudget.value - monthExpenses).coerceAtLeast(0.0)
            val accountName = latestAccounts.value.firstOrNull { it.id == transaction.accountId }?.name ?: "Vault"
            postTransactionNotification(context, transaction, accountName, latestCurrency.value, leftThisMonth)
        }
    }

    var exceededCategory by remember { mutableStateOf<String?>(null) }

    // Navigation state for full-screen settings overlays
    var accountIdToEdit by rememberSaveable { mutableStateOf<String?>(null) }
    
    // Navigation state for inner screens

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
                SettingsScreenType.LANGUAGE -> languageParent
                SettingsScreenType.CURRENCY -> SettingsScreenType.MANAGE_ACCOUNTS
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
    var editingDebt by remember { mutableStateOf(false) }
    val showBottomBar = currentSettingsScreen == SettingsScreenType.NONE && !(selectedTab == 3 && editingDebt)

    val navItems = listOf(
            VaultBottomNavItem(vaultText(VaultRes.string.ui_home), Icons.Default.Home),
            VaultBottomNavItem(vaultText(VaultRes.string.ui_ledger), Icons.Default.AccountBalanceWallet),
            VaultBottomNavItem(vaultText(VaultRes.string.ui_stats), Icons.Default.PieChart),
            VaultBottomNavItem(vaultText(VaultRes.string.ui_plan), Icons.Default.TrackChanges)
        )

    Box(Modifier.fillMaxSize()) {
    val host = remember { androidx.compose.material3.SnackbarHostState() }
    val moved = vaultText(VaultRes.string.bin_moved)
    val undo = vaultText(VaultRes.string.bin_undo)
    LaunchedEffect(viewModel, moved, undo) {
        viewModel.undoEvents.collectLatest { id ->
            if (host.showSnackbar(moved, undo, duration = androidx.compose.material3.SnackbarDuration.Long)
                == androidx.compose.material3.SnackbarResult.ActionPerformed) viewModel.restoreEntry(id)
        }
    }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(host, Modifier.padding(bottom = 80.dp)) },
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
                                animationSpec = tween(145),
                                label = vaultText(VaultRes.string.ui_navigation_content)
                            )
                            val fill = animateColorAsState(
                                if (selected) colors.primary else colors.primary.copy(alpha = 0f),
                                animationSpec = tween(145),
                                label = vaultText(VaultRes.string.ui_navigation_background)
                            )
                            Column(
                                modifier = Modifier.weight(1f).clip(CircleShape)
                                    .drawBehind { drawRect(fill.value) }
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
                                Icon(item.icon, null, Modifier.size(22.dp).graphicsLayer {
                                    val focus = fill.value.alpha
                                    scaleX = 1f + .06f * focus
                                    scaleY = scaleX
                                    translationY = -1.dp.toPx() * focus
                                }, tint = tint)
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
            CompositionLocalProvider(LocalListBottomPadding provides (consumedInsets.calculateBottomPadding() + 20.dp)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    entrance = homeEntrance,
                    viewModel = viewModel,
                    onNavigateToStats = { selectedTab = 2 },
                    openPlan = {
                        planningFeature = it
                        showBudgetInternal = false
                        planRootKey++
                        selectedTab = 3
                    },
                    editWallet = {
                        accountIdToEdit = it
                        currentSettingsScreen = SettingsScreenType.EDIT_ACCOUNT
                    },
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
                2 -> key(statsRootKey) { StatsScreen(viewModel, onBack = { selectedTab = 0 }) }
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
                                onDebtEditor = { editingDebt = it },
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
                            onLanguageClick = { languageParent = currentSettingsScreen; currentSettingsScreen = SettingsScreenType.LANGUAGE },
                            onCurrencyClick = { currentSettingsScreen = SettingsScreenType.CURRENCY },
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
                            onLanguageClick = { languageParent = currentSettingsScreen; currentSettingsScreen = SettingsScreenType.LANGUAGE },
                            onCurrencyClick = { currentSettingsScreen = SettingsScreenType.CURRENCY },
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
                                viewModel.updateProfile(name, photo) {
                                    currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS
                                }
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
                        SettingsScreenType.LANGUAGE -> LanguageScreen { currentSettingsScreen = languageParent }
                        SettingsScreenType.CURRENCY -> CurrencyPickerScreen(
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
    }
    if (showStreakDetails) {
        StreakDetailsDialog(
            transactions = ledger.transactions,
            onDismiss = { showStreakDetails = false },
            userName = userName,
            userPhoto = userPhoto,
            currencySymbol = currencySymbol,
            noSpendDates = noSpendDates,
            onMarkNoSpendToday = {
                noSpendDates = NoSpendDayStore.markToday(context)
            }
        )
    }
    completedTransaction?.let { transaction ->
        val (todaySpent, monthSpent) = remember(ledger, transaction) { ledger.spendingWith(transaction) }
        val dailyLimit = if (monthlyBudget > 0) monthlyBudget / ledger.today.lengthOfMonth() else 0.0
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
