package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.formatAmountAnnotated
import com.suhasofficially.vault.ui.TransactionDetailBottomSheet
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import com.suhasofficially.vault.ui.EditTransactionBottomSheet
import com.suhasofficially.vault.ui.AddAccountScreen
import com.suhasofficially.vault.ui.EditAccountScreen
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.ThemeMode
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import kotlinx.coroutines.delay
import java.time.LocalDate

enum class SettingsScreenType { NONE, MANAGE_ACCOUNTS, SETTINGS, PERSONALISATION, BACKUP, CURRENCY, CATEGORIES, PROFILE_EDIT, ADD_ACCOUNT, EDIT_ACCOUNT, BACKUP_HISTORY, NOTIFICATIONS, PRIVACY_POLICY, CHANGELOG }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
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
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val budgets by viewModel.budgets.collectAsState(initial = emptyList())
    val upcomingBills by viewModel.upcomingBills.collectAsState(initial = emptyList())
    val upcomingRecurring by viewModel.upcomingRecurring.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val savingsGoals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val userPhoto by viewModel.userPhoto.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()
    var animateNetWorthDigits by remember { mutableStateOf(false) }
    LaunchedEffect(animateNetWorthDigits, isBalanceVisible) {
        if (animateNetWorthDigits) {
            delay(700)
            animateNetWorthDigits = false
        }
    }

    val monthlyBudget by viewModel.monthlyBudget.collectAsState()

    var showWalletsSheet by remember { mutableStateOf(false) }
    var showBudgetOverviewSheet by remember { mutableStateOf(false) }
    var showSetBudgetLimitsSheet by remember { mutableStateOf(false) }
    var showCategoryBudgetsSheet by remember { mutableStateOf(false) }

    var showTxDialog by remember { mutableStateOf(false) }
    var showStreakDetails by remember { mutableStateOf(false) }
    var txTypeForDialog by remember { mutableStateOf("expense") }
    val streakSummary = remember(transactions, noSpendDates) {
        calculateStreakSummary(transactions, noSpendDates = noSpendDates)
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

    val totalBalance = remember(accounts) { accounts.sumOf { it.balance } }

    // Theme-based primary color (already darkened for Light mode in VaultTheme)
    val currentAccent = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryText = Color(0xFF8E8E93)

    // Cache the monthly transaction scan; only recalculate when transactions or month change.
    val currentCalendar = Calendar.getInstance()
    val calendarYear = currentCalendar.get(Calendar.YEAR)
    val calendarMonth = currentCalendar.get(Calendar.MONTH)
    val monthSpent = remember(transactions, calendarYear, calendarMonth) {
        val monthStart = (currentCalendar.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val monthEnd = (currentCalendar.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        transactions.sumOf { tx ->
            val timestamp = tx.date.toLongOrNull() ?: 0L
            if (tx.type == "expense" && timestamp in monthStart..monthEnd) tx.amount else 0.0
        }
    }
    val budgetLeftPct = if (monthlyBudget > 0) (((monthlyBudget - monthSpent) / monthlyBudget) * 100).roundToInt().coerceIn(0, 100) else 100

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            "VAULT",
                            style = MaterialTheme.typography.labelSmall,
                            color = currentAccent
                        )
                    },
                    navigationIcon = {
                        Image(
                            painter = painterResource(id = R.drawable.vault_),
                            contentDescription = "Logo",
                            modifier = Modifier
                                .size(70.dp)
                                .padding(start = 12.dp)
                        )
                    },
                    actions = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { showStreakDetails = true },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = Color(0xFFFF9D32),
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        streakSummary.currentStreak.toString(),
                                        color = textColor,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            IconButton(onClick = { onSettingsScreenChange(SettingsScreenType.MANAGE_ACCOUNTS) }) {
                            Box(
                                modifier = Modifier.size(32.dp).clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (userPhoto.isNotEmpty()) {
                                    AsyncImage(
                                        model = userPhoto,
                                        contentDescription = "Profile",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(currentAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    windowInsets = WindowInsets(top = 0.dp)
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        txTypeForDialog = "expense"
                        showTxDialog = true
                    },
                    containerColor = currentAccent,
                    contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(bottom = BottomNavigationFabClearance, end = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Transaction")
                }
            }
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 120.dp)
            ) {
                // Net Worth Section
                item {
                    Spacer(modifier = Modifier.height(4.dp))

                    // Monospace uppercase label & Eye toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "NET WORTH",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = secondaryText,
                            letterSpacing = 1.sp
                        )

                        IconButton(
                            onClick = {
                                animateNetWorthDigits = true
                                viewModel.toggleBalanceVisibility()
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(textColor.copy(alpha = 0.05f))
                        ) {
                            Icon(
                                imageVector = if (isBalanceVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle Visibility",
                                tint = secondaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val netWorthText = remember(totalBalance, isBalanceVisible, currencySymbol) {
                        formatAmountAnnotated(
                            amount = totalBalance,
                            currencySymbol = currencySymbol,
                            isVisible = isBalanceVisible,
                            integerFontSize = 52.sp,
                            integerFontWeight = FontWeight.ExtraBold,
                            integerColor = textColor,
                            decimalFontSize = 24.sp,
                            decimalFontWeight = FontWeight.SemiBold,
                            decimalAlpha = 0.45f
                        ).text
                    }
                    val decimalStart = netWorthText.lastIndexOf('.')
                    Row(verticalAlignment = Alignment.Bottom) {
                        netWorthText.forEachIndexed { index, character ->
                            val isDecimal = decimalStart >= 0 && index > decimalStart
                            AnimatedContent(
                                targetState = character,
                                transitionSpec = {
                                    if (animateNetWorthDigits) {
                                        (slideInVertically(
                                            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
                                        ) { height -> height } + fadeIn(animationSpec = tween(180))) togetherWith
                                            (slideOutVertically(
                                                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
                                            ) { height -> -height } + fadeOut(animationSpec = tween(180))) using null
                                    } else {
                                        EnterTransition.None togetherWith ExitTransition.None using null
                                    }
                                },
                                contentKey = { index to it },
                                label = "netWorthDigit$index"
                            ) { digit ->
                                Text(
                                    text = digit.toString(),
                                    modifier = Modifier.alignByBaseline(),
                                    style = TextStyle(
                                        fontFamily = FontFamily.Default,
                                        fontSize = if (isDecimal) 24.sp else 52.sp,
                                        fontWeight = if (isDecimal) FontWeight.SemiBold else FontWeight.ExtraBold,
                                        color = if (isDecimal) textColor.copy(alpha = 0.45f) else textColor,
                                        letterSpacing = if (isDecimal) 0.sp else (-1.5).sp,
                                        lineHeight = 52.sp,
                                        fontFeatureSettings = "tnum",
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Summary Row (Clickable: [N] Wallets  >  •  [X]% budget left  >)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 24.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showWalletsSheet = true }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Text(
                                text = "${accounts.size}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = LimeGreen
                            )
                            Text(
                                text = " Wallets ",
                                fontSize = 14.sp,
                                color = textColor
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = null,
                                tint = secondaryText,
                                modifier = Modifier.size(11.dp)
                            )
                        }

                        Text(
                            text = "  •  ",
                            fontSize = 14.sp,
                            color = secondaryText,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showBudgetOverviewSheet = true }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Text(
                                text = "$budgetLeftPct%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = LimeGreen
                            )
                            Text(
                                text = " budget left ",
                                fontSize = 14.sp,
                                color = textColor
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = null,
                                tint = secondaryText,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }

                // Accounts Carousel (260dp x 160dp Glassmorphic Cards)
                if (accounts.isNotEmpty()) {
                    item {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(start = 0.dp, end = 24.dp, top = 0.dp, bottom = 0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(accounts, key = { it.id }) { account ->
                                AccountCard(
                                    account = account,
                                    isBalanceVisible = isBalanceVisible,
                                    currencySymbol = currencySymbol,
                                    modifier = Modifier.width(280.dp),
                                    onClick = { showWalletsSheet = true }
                                )
                            }
                        }
                    }
                }

                // Quick Actions (3 Circular Buttons: Expense, Income, Transfer)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomeCircularActionButton(
                            icon = Icons.Default.CallMade,
                            label = stringResource(R.string.home_action_expense),
                            accentColor = if (isDarkMode) RedBalance else LightExpense,
                            onClick = {
                                txTypeForDialog = "expense"
                                showTxDialog = true
                            }
                        )

                        HomeCircularActionButton(
                            icon = Icons.Default.CallReceived,
                            label = stringResource(R.string.home_action_income),
                            accentColor = LimeGreen,
                            onClick = {
                                txTypeForDialog = "income"
                                showTxDialog = true
                            }
                        )

                        HomeCircularActionButton(
                            icon = Icons.Default.SwapHoriz,
                            label = stringResource(R.string.home_action_transfer),
                            accentColor = Color(0xFF18FFFF),
                            onClick = {
                                txTypeForDialog = "transfer"
                                showTxDialog = true
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    val today = LocalDate.now()
                    val isMarkedNoSpend = today in noSpendDates
                    val hasExpenseToday = remember(transactions, today) {
                        transactions.any { it.type == "expense" && transactionLocalDate(it) == today }
                    }
                    val noSpendAccent = Color(0xFFFF9D32)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .clickable(enabled = !isMarkedNoSpend && !hasExpenseToday) {
                                onMarkNoSpendToday()
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isMarkedNoSpend) noSpendAccent.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (isMarkedNoSpend) noSpendAccent.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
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
                                        isMarkedNoSpend -> "No-spend day logged"
                                        hasExpenseToday -> "Expense recorded today"
                                        else -> "No spend today"
                                    },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    when {
                                        isMarkedNoSpend -> "Your activity grid is marked in orange"
                                        hasExpenseToday -> "A no-spend day is unavailable today"
                                        else -> "Mark today and keep your streak alive"
                                    },
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (!isMarkedNoSpend && !hasExpenseToday) {
                                Text("MARK", color = noSpendAccent, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                // Spending Overview
                item {
                    SpendingOverviewCard(transactions, currencySymbol, isBalanceVisible, isDarkMode, currentAccent, onClick = onNavigateToStats)
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // New Sections: Bills, Recurring, Budget
                if (upcomingBills.isNotEmpty()) {
                    item {
                        UpcomingBillsSection(
                            bills = upcomingBills,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = currentAccent,
                            onSeeAllClick = onNavigateToBills,
                            onBillClick = { /* Can add direct bill action here if needed */ }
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
                        transactions = transactions,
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
            accounts = accounts,
            initialType = txTypeForDialog,
            onDismiss = { showTxDialog = false },
            onAdd = { id, name, description, amount, type, category, accId, date, linkedGoalId, loanId, debtId, receiptImagePath ->
                viewModel.addTransaction(name, description, amount, type, category, accId, date, linkedGoalId = linkedGoalId, loanId = loanId, debtId = debtId, receiptImagePath = receiptImagePath, id = id)
                showTxDialog = false
            }
        )
    }

    if (selectedTransaction != null) {
        TransactionDetailBottomSheet(
            transaction = selectedTransaction!!,
            category = categories.find { it.name == selectedTransaction?.category },
            account = accounts.find { it.id == selectedTransaction?.accountId },
            debt = debts.find { it.id == selectedTransaction?.debtId },
            loan = loans.find { it.id == selectedTransaction?.loanId },
            goal = savingsGoals.find { it.id == selectedTransaction?.linkedGoalId },
            currencySymbol = currencySymbol,
            accentColor = currentAccent,
            onDismiss = { selectedTransaction = null },
            onDelete = {
                viewModel.deleteTransaction(it)
                Toast.makeText(context, "Transaction deleted", Toast.LENGTH_SHORT).show()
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
            accounts = accounts,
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
            accounts = accounts,
            transaction = transactionToDuplicate,
            initialDateMillis = System.currentTimeMillis(),
            onDismiss = { transactionToDuplicate = null },
            onAdd = { id, name, description, amount, type, category, accId, date, linkedGoalId, loanId, debtId, receiptImagePath ->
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
                    id = id
                )
                transactionToDuplicate = null
                Toast.makeText(context, "Transaction duplicated ✓", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(context, "Transaction updated ✓", Toast.LENGTH_SHORT).show()
                showEditTxSheet = false
                transactionToEdit = null
            }
        )
    }

    if (showWalletsSheet) {
        WalletsBottomSheet(
            accounts = accounts,
            currencySymbol = currencySymbol,
            isBalanceVisible = isBalanceVisible,
            onDismiss = { showWalletsSheet = false },
            onManageWallets = {
                showWalletsSheet = false
                onSettingsScreenChange(SettingsScreenType.MANAGE_ACCOUNTS)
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
    onCurrencyClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onChangelogClick: () -> Unit,
    onFeedbackClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val isDarkMode = textColor.luminance() > 0.5f
    val currentAccent = MaterialTheme.colorScheme.primary
    val placeholderColor = if (isDarkMode) VaultSurfaceElevated else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Manage profile", style = MaterialTheme.typography.titleLarge, color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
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
                            contentDescription = "Profile",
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
                    text = "Hi, ${userName.ifEmpty { "Suhas" }}!",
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
                    Text("Manage your profile", color = textColor)
                }
                Spacer(modifier = Modifier.height(32.dp))

                SettingsSection(title = "PREFERENCES & TOOLS", accentColor = currentAccent) {
                    SettingsDetailItemInGroup(Icons.Default.Category, "Categories", "Manage income and expense categories", onClick = onCategoriesClick)
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Palette, "Personalisation", "Themes and colors", onClick = onPersonalisationClick)
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Notifications, "Notifications & Reminders", "Daily review and bill alerts", onClick = onNotificationsClick)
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
                                Text("App Lock", color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text("Biometric & Device Lock", style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.5f))
                            }
                        }
                        Switch(
                            checked = isBiometricEnabled,
                            onCheckedChange = { viewModel.toggleBiometric(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Backup, "Backup & Restore", "Import or export your data", onClick = onBackupClick)
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Language, "Currency", "Change currency symbol", onClick = onCurrencyClick)
                }

                Spacer(modifier = Modifier.height(16.dp))

                SettingsSection(title = "SUPPORT & SHARING", accentColor = currentAccent) {
                    SettingsDetailItemInGroup(Icons.Default.Shield, "Privacy & Policy", "App information and version", onClick = onPrivacyPolicyClick)
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Feedback, "Feedback & Beta", "Send us your feedback", onClick = onFeedbackClick)
                    SettingsDivider()
                    SettingsDetailItemInGroup(Icons.Default.Share, "Share Vault", "Spread the word", onClick = onShareClick)
                }

                Spacer(modifier = Modifier.height(16.dp))

                SettingsSection(title = "ABOUT VAULT", accentColor = currentAccent) {
                    SettingsDetailItemInGroup(Icons.AutoMirrored.Filled.EventNote, "Changelog", "", onClick = onChangelogClick)
                    SettingsDivider()
                    SettingsDetailSimpleItem(Icons.Default.Info, "Version", "v2026.04.161")
                    SettingsDivider()
                    SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.Article, "Build Number", "202604161")
                }

                Spacer(modifier = Modifier.height(32.dp))
                DeveloperInfo(currentAccent)
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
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
            "Vault",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
        Text(
            "Designed and Developed by",
            style = MaterialTheme.typography.bodyMedium,
            color = textColor.copy(alpha = 0.6f)
        )
        Text(
            "Suhas Kuthnikar",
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
                title = { Text("Edit Profile", color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                actions = {
                    TextButton(onClick = { onSave(name, photoUri) }) {
                        Text("SAVE", fontWeight = FontWeight.Bold, color = currentAccent)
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
                        contentDescription = "Profile",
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
            Text("Tap to change photo", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 8.dp))

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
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
    onCurrencyClick: () -> Unit,
    onFeedbackClick: () -> Unit,
    onNotificationsClick: () -> Unit = {},
    onPrivacyPolicyClick: () -> Unit = {},
    onChangelogClick: () -> Unit = {}
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = MaterialTheme.colorScheme.primary
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.titleLarge, color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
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
            SettingsSection(title = "PREFERENCES & TOOLS", accentColor = currentAccent) {
                SettingsDetailItemInGroup(Icons.Default.Palette, "Personalisation", "Themes and colors", onClick = onPersonalisationClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Notifications, "Notifications & Reminders", "Daily review and bill alerts", onClick = onNotificationsClick)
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
                            Text("App Lock", color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("Biometric & Device Lock", style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.4f))
                        }
                    }
                    Switch(
                        checked = isBiometricEnabled,
                        onCheckedChange = { viewModel.toggleBiometric(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = currentAccent,
                            uncheckedThumbColor = Color.Gray,
                            uncheckedTrackColor = textColor.copy(alpha = 0.1f)
                        )
                    )
                }
                SettingsDivider()

                SettingsDetailItemInGroup(Icons.Default.Backup, "Backup & Restore", "Import or export your data", onClick = onBackupClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Language, "Currency", "Change currency symbol", onClick = onCurrencyClick)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Group 2: Support & Sharing
            SettingsSection(title = "SUPPORT & SHARING", accentColor = currentAccent) {
                SettingsDetailItemInGroup(Icons.Default.Shield, "Privacy & Policy", "App information and version", onClick = onPrivacyPolicyClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Feedback, "Feedback & Beta", "Send us your feedback!", onClick = onFeedbackClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Share, "Share Vault", "Spread the word", onClick = {})
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Group 3: About App
            SettingsSection(title = "ABOUT VAULT", accentColor = currentAccent) {
                SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.EventNote, "Changelog", onClick = onChangelogClick)
                SettingsDivider()
                SettingsDetailSimpleItem(Icons.Default.Info, "Version", "v2026.04.161")
                SettingsDivider()
                SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.Article, "Build Number", "202604161")
            }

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
    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val glassBrush = if (isDarkMode) {
        Brush.verticalGradient(listOf(Color(0xFF2B2A30), VaultSurfaceElevated))
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF1F3F6).copy(alpha = 0.98f))
        )
    }
    val glassBorder = if (isDarkMode) VaultBorder else Color(0xFFD9DDE3)

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, glassBorder),
            shadowElevation = if (isDarkMode) 8.dp else 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(glassBrush),
                content = content
            )
        }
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
                Text(description, color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
            }
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = textColor.copy(alpha = 0.3f), modifier = Modifier.size(12.dp))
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
    val isNotificationSoundEnabled by viewModel.isNotificationSoundEnabled.collectAsState()
    val isNotificationVibrateEnabled by viewModel.isNotificationVibrateEnabled.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications", color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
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
                            Text("Daily transaction reminder", color = textColor, style = MaterialTheme.typography.bodyLarge)
                            Text("Get a reminder every day to review or record your transactions.", color = textColor.copy(alpha = 0.5f), style = MaterialTheme.typography.bodySmall)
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
                        Text("Reminder time", color = textColor, style = MaterialTheme.typography.bodyLarge)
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
                            Text("Bill reminders", color = textColor, style = MaterialTheme.typography.bodyLarge)
                            Text("Get notified before bills are due.", color = textColor.copy(alpha = 0.5f), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = isBillReminderEnabled,
                            onCheckedChange = { viewModel.setBillReminderEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Default reminder offsets", color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val offsets = listOf("Day-of" to 0, "1 day before" to 1, "3 days before" to 3, "7 days before" to 7)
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
                                    color = if (isSelected) (if (currentAccent.luminance() > 0.5f) Color.Black else Color.White) else textColor.copy(alpha = 0.6f),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp), color = textColor.copy(alpha = 0.1f))

                    // Sound
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sound", color = textColor, style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = isNotificationSoundEnabled,
                            onCheckedChange = { viewModel.setNotificationSoundEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Vibrate
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Vibrate", color = textColor, style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = isNotificationVibrateEnabled,
                            onCheckedChange = { viewModel.setNotificationVibrateEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }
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
            Text(value, color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.bodyMedium)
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
                title = { Text("Personalisation", color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).padding(16.dp)) {
            Text("THEME", style = MaterialTheme.typography.labelSmall, color = currentAccent)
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
                    label = "Follow System",
                    isSelected = themeMode == ThemeMode.SYSTEM,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) }
                )
                ThemeOptionItem(
                    icon = Icons.Default.WbSunny,
                    label = "Light",
                    isSelected = themeMode == ThemeMode.LIGHT,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) }
                )
                ThemeOptionItem(
                    icon = Icons.Default.Brightness2,
                    label = "Dark",
                    isSelected = themeMode == ThemeMode.DARK,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setThemeMode(ThemeMode.DARK) }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text("ACCENT COLOR", style = MaterialTheme.typography.labelSmall, color = currentAccent)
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
                                    Icon(Icons.Default.Check, contentDescription = null, tint = if (color.luminance() > 0.5f) Color.Black else Color.White)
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
fun HomeCircularActionButton(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1.0f,
        animationSpec = tween(durationMillis = 100),
        label = "circularBtnScale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .size(68.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.15f))
                .border(1.dp, accentColor.copy(alpha = 0.35f), CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesManagementScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = MaterialTheme.colorScheme.primary

    var categoryToEdit by remember { mutableStateOf<Category?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf("Income") }

    val filteredCategories = remember(categories, selectedTab) {
        when (selectedTab) {
            "Income" -> categories.filter { it.type == "income" }
            "Expense" -> categories.filter { it.type == "expense" }
            else -> categories
        }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(Color.Transparent)) {
                TopAppBar(
                    title = { Text("Categories", color = textColor) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )

                // Filter Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(textColor.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf("Income", "Expense")
                    tabs.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val activeColor = when (tab) {
                            "Income" -> Color(0xFF4CAF50)
                            "Expense" -> Color(0xFFF44336)
                            else -> currentAccent
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) activeColor.copy(alpha = 0.25f) else Color.Transparent)
                                .clickable { selectedTab = tab }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) activeColor else textColor.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = currentAccent,
                contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Category")
            }
        }
    ) { paddingValues ->
        LazyColumn(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            items(filteredCategories) { category ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = textColor.copy(alpha = 0.05f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val iconColor = try {
                                Color(android.graphics.Color.parseColor(category.color))
                            } catch (e: Exception) {
                                accentColor
                            }
                            CategoryIcon(
                                iconId = category.icon,
                                size = 40.dp,
                                backgroundColors = iconColor.copy(alpha = 0.2f),
                                categoryColor = category.color
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(category.name, color = textColor, style = MaterialTheme.typography.bodyLarge)
                                Text(category.type.replaceFirstChar { it.uppercase() }, color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row {
                            IconButton(onClick = { categoryToEdit = category }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = textColor.copy(alpha = 0.5f))
                            }
                            IconButton(onClick = { viewModel.deleteCategory(category) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RedBalance.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCategoryDialog(
            onDismiss = { showAddDialog = false },
            onSave = {
                viewModel.addCategory(it.name, it.icon, it.type, it.color)
                showAddDialog = false
            }
        )
    }

    if (categoryToEdit != null) {
        AddCategoryDialog(
            category = categoryToEdit,
            onDismiss = { categoryToEdit = null },
            onSave = {
                viewModel.updateCategory(it)
                categoryToEdit = null
            }
        )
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
                "Add",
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
fun SpendingOverviewCard(
    transactions: List<VaultTransaction>,
    currencySymbol: String,
    isBalanceVisible: Boolean,
    isDarkMode: Boolean,
    accentColor: Color,
    onClick: () -> Unit = {}
) {
    var selectedTimeFrame by remember { mutableStateOf("W") }

    val filteredTransactions = remember(transactions, selectedTimeFrame) {
        val today = java.time.LocalDate.now()
        transactions.filter { tx ->
            val date = tx.date.toLongOrNull()?.let {
                runCatching { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }.getOrNull()
            } ?: return@filter false
            when (selectedTimeFrame) {
                "W" -> date >= today.minusDays(6) && date <= today
                "M" -> java.time.YearMonth.from(date) == java.time.YearMonth.from(today)
                "Y" -> date.year == today.year
                else -> false
            }
        }
    }

    val (totalExpense, totalIncome) = remember(filteredTransactions) {
        var expense = 0.0
        var income = 0.0
        filteredTransactions.forEach { transaction ->
            when (transaction.type) {
                "expense" -> expense += transaction.amount
                "income" -> income += transaction.amount
            }
        }
        expense to income
    }
    val currentAccent = MaterialTheme.colorScheme.primary

    GlassCard(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        isDarkMode = isDarkMode
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Overview",
                    modifier = Modifier.weight(1f)
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                        .padding(2.dp)
                ) {
                    listOf("W", "M", "Y").forEach { time ->
                        val isSelected = selectedTimeFrame == time
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isSelected) currentAccent else Color.Transparent)
                                .clickable { selectedTimeFrame = time }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                time,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) (if (currentAccent.luminance() > 0.5f) Color.Black else Color.White) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Line Chart
            OverviewTrendChart(transactions, isDarkMode, selectedTimeFrame, currentAccent, currencySymbol)

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "Total Spent",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    MoneyText(
                        amount = totalExpense,
                        fontSize = 18.sp,
                        color = VaultExpense,
                        isVisible = isBalanceVisible
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "Total Income",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    MoneyText(
                        amount = totalIncome,
                        fontSize = 18.sp,
                        color = VaultIncome,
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
                incomeEntries.add(Entry((6 - i).toFloat(), dayTxs.filter { it.type == "income" }.sumOf { it.amount }.toFloat()))
                expenseEntries.add(Entry((6 - i).toFloat(), dayTxs.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()))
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
                incomeEntries.add(Entry(i.toFloat(), weekTxs.filter { it.type == "income" }.sumOf { it.amount }.toFloat()))
                expenseEntries.add(Entry(i.toFloat(), weekTxs.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()))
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
                incomeEntries.add(Entry((11 - i).toFloat(), monthTxs.filter { it.type == "income" }.sumOf { it.amount }.toFloat()))
                expenseEntries.add(Entry((11 - i).toFloat(), monthTxs.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()))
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
