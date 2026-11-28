package com.suhasofficially.vault.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    viewModel: MainViewModel,
    onNavigateToAddAccount: () -> Unit = {},
    onNavigateToEditAccount: (String) -> Unit = {}
) {
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val savingsGoals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val upcomingBills by viewModel.upcomingBills.collectAsState(initial = emptyList())
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState(initial = "₹")

    var showArchiveScreen by remember { mutableStateOf(false) }
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var showAddRecurringSheet by remember { mutableStateOf(false) }

    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    var showDateTransactionsSheet by remember { mutableStateOf(false) }
    var clickedDateForSheet by remember { mutableStateOf<LocalDate?>(null) }

    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showEditTxSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }

    // Dynamic Accent: use LimeGreen in dark mode (or user's accent), LightAccent in light mode
    val currentAccent = if (!isDarkMode && accentColor == LimeGreen) LightAccent else accentColor
    val backgroundColor = if (isDarkMode) Color.Black else LightBg
    val surfaceColor = if (isDarkMode) Color(0xFF141416) else Color.White
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val textSecondary = if (isDarkMode) Color(0xFF8E8E93) else LightTextSecondary
    val borderColor = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFFE5E7EB)

    val totalBalance = accounts.sumOf { it.balance }

    // Transactions for the clicked calendar date
    val dayTransactions = remember(transactions, clickedDateForSheet) {
        if (clickedDateForSheet == null) emptyList() else {
            transactions.filter { tx ->
                val dateMillis = tx.date.toLongOrNull()
                if (dateMillis != null) {
                    java.time.Instant.ofEpochMilli(dateMillis)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toLocalDate() == clickedDateForSheet
                } else {
                    try {
                        java.time.LocalDate.parse(tx.date) == clickedDateForSheet
                    } catch (e: Exception) {
                        false
                    }
                }
            }.sortedByDescending { it.date.toLongOrNull() ?: 0L }
        }
    }

    val dayTotalExpense = remember(dayTransactions) {
        dayTransactions.filter { it.type == "expense" }.sumOf { it.amount }
    }

    val relativeText = remember(clickedDateForSheet) {
        if (clickedDateForSheet == null) "" else {
            val today = LocalDate.now()
            val diff = java.time.temporal.ChronoUnit.DAYS.between(clickedDateForSheet, today)
            when {
                diff == 0L -> "Today"
                diff == 1L -> "1 day ago"
                diff > 1L -> "$diff days ago"
                diff == -1L -> "Tomorrow"
                diff < -1L -> "In ${-diff} days"
                else -> ""
            }
        }
    }

    val formattedFullDate = remember(clickedDateForSheet) {
        if (clickedDateForSheet == null) "" else {
            val formatter = java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault())
            clickedDateForSheet!!.format(formatter)
        }
    }

    // If archive screen is active, display it over Ledger
    if (showArchiveScreen) {
        BackHandler { showArchiveScreen = false }
        TransactionArchiveScreen(
            viewModel = viewModel,
            onBack = { showArchiveScreen = false }
        )
        return
    }

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ledger",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp
                    ),
                    color = textColor
                )

                // Pro badge chip
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF261D08),
                    border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "👑 7-Days Trial ⇡",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            // CALENDAR SECTION
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = currentMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            ),
                            color = currentAccent // LimeGreen accent instead of blue
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = currentMonth.year.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            ),
                            color = textColor
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (upcomingBills.isEmpty()) "No upcoming bills" else "${upcomingBills.size} upcoming bills",
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                }

                // < Today > Control Pill
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isDarkMode) Color(0xFF161618) else Color(0xFFF3F4F6),
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        IconButton(
                            onClick = { currentMonth = currentMonth.minusMonths(1) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous Month",
                                tint = textColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Today",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor,
                            modifier = Modifier
                                .clickable {
                                    currentMonth = YearMonth.now()
                                    selectedDate = LocalDate.now()
                                    clickedDateForSheet = LocalDate.now()
                                    showDateTransactionsSheet = true
                                }
                                .padding(horizontal = 6.dp)
                        )
                        IconButton(
                            onClick = { currentMonth = currentMonth.plusMonths(1) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next Month",
                                tint = textColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Weekday Headers (M T W T F S S)
            val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Calendar Grid
            val daysInMonth = currentMonth.lengthOfMonth()
            val firstDayOfWeek = (currentMonth.atDay(1).dayOfWeek.value - 1) % 7 // Monday = 0
            val prevMonth = currentMonth.minusMonths(1)
            val prevMonthDays = prevMonth.lengthOfMonth()

            val totalCells = ((firstDayOfWeek + daysInMonth + 6) / 7) * 7

            Column(modifier = Modifier.fillMaxWidth()) {
                val numRows = totalCells / 7
                for (row in 0 until numRows) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNumber: Int
                            val isCurrentMonth: Boolean
                            val dateForCell: LocalDate

                            if (cellIndex < firstDayOfWeek) {
                                dayNumber = prevMonthDays - (firstDayOfWeek - cellIndex - 1)
                                isCurrentMonth = false
                                dateForCell = prevMonth.atDay(dayNumber)
                            } else if (cellIndex < firstDayOfWeek + daysInMonth) {
                                dayNumber = cellIndex - firstDayOfWeek + 1
                                isCurrentMonth = true
                                dateForCell = currentMonth.atDay(dayNumber)
                            } else {
                                dayNumber = cellIndex - (firstDayOfWeek + daysInMonth) + 1
                                isCurrentMonth = false
                                dateForCell = currentMonth.plusMonths(1).atDay(dayNumber)
                            }

                            val isSelected = isCurrentMonth && dateForCell == selectedDate

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clickable {
                                        selectedDate = dateForCell
                                        clickedDateForSheet = dateForCell
                                        showDateTransactionsSheet = true
                                        if (!isCurrentMonth) {
                                            currentMonth = YearMonth.from(dateForCell)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) currentAccent.copy(alpha = 0.22f) else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dayNumber.toString(),
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) currentAccent else if (isCurrentMonth) textColor else textSecondary.copy(alpha = 0.35f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // WALLETS SECTION
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Wallets",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Total ${formatCurrency(totalBalance, currencySymbol = currencySymbol, isVisible = isBalanceVisible)} >",
                        fontSize = 13.sp,
                        color = textSecondary,
                        modifier = Modifier.clickable { viewModel.toggleBalanceVisibility() }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "+ Add",
                        color = currentAccent, // LimeGreen accent instead of blue
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable {
                                onNavigateToAddAccount()
                            }
                            .padding(vertical = 4.dp, horizontal = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Wallets Horizontal Scroll
            if (accounts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = surfaceColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(95.dp)
                        .clickable { onNavigateToAddAccount() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+ Add your first wallet or bank account", color = textSecondary, fontSize = 14.sp)
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(accounts) { account ->
                        val cardGradient = CardGradientUtils.getCardGradient(account.color)
                        val accountTypeBadge = when {
                            account.category.contains("credit", ignoreCase = true) || account.type.contains("credit", ignoreCase = true) -> "CREDIT CARD"
                            account.category.contains("debit", ignoreCase = true) -> "DEBIT CARD"
                            account.category.contains("wallet", ignoreCase = true) || account.type.contains("wallet", ignoreCase = true) || account.name.contains("wallet", ignoreCase = true) -> "E-WALLET"
                            account.category.contains("cash", ignoreCase = true) || account.type.contains("cash", ignoreCase = true) || account.name.contains("cash", ignoreCase = true) -> "CASH"
                            account.category.contains("bank", ignoreCase = true) || account.name.contains("bank", ignoreCase = true) || account.type.contains("bank", ignoreCase = true) -> "BANK"
                            account.category.isNotEmpty() -> account.category.uppercase()
                            else -> "BANK"
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .width(175.dp)
                                .height(105.dp)
                                .clickable { onNavigateToEditAccount(account.id) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(cardGradient)
                                    .padding(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // Top Row: Icon & Badge
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AccountIcon(
                                                iconId = account.icon,
                                                size = 20.dp,
                                                tint = Color.White,
                                                backgroundColor = Color.Transparent
                                            )
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = accountTypeBadge,
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    // Bottom Column: Name & Balance
                                    Column {
                                        Text(
                                            text = account.name,
                                            color = Color.White.copy(alpha = 0.9f),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = formatCurrency(account.balance, currencySymbol = currencySymbol, isVisible = isBalanceVisible).toString(),
                                            color = Color.White,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // SUBSCRIPTIONS SECTION
            Text(
                text = "Subscriptions",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                ),
                color = textColor
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Dotted Button: "+ Add Subscription"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .drawBehind {
                        drawRoundRect(
                            color = borderColor,
                            cornerRadius = CornerRadius(20.dp.toPx()),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                            )
                        )
                    }
                    .clickable { showAddRecurringSheet = true },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Add Subscription",
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // VIEW TRANSACTION ARCHIVE CARD
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = surfaceColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showArchiveScreen = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(currentAccent.copy(alpha = 0.18f)), // LimeGreen accent instead of blue
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Archive",
                            tint = currentAccent, // LimeGreen accent instead of blue
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "View Transaction Archive",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = textColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "See all your past transactions and logs",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = textSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Navigate",
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(90.dp)) // padding for bottom bar
        }
    }

    // DATE TRANSACTIONS BOTTOM SHEET
    if (showDateTransactionsSheet && clickedDateForSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { showDateTransactionsSheet = false },
            containerColor = surfaceColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 36.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formattedFullDate,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = textColor
                        )
                        if (relativeText.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = relativeText,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = textSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = { showDateTransactionsSheet = false },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            tint = textColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // TOTAL SPENT
                Text(
                    text = "TOTAL SPENT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$currencySymbol${String.format(Locale.US, "%,.2f", dayTotalExpense)}",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp
                    ),
                    color = textColor
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Transactions List
                if (dayTransactions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No transactions on this date",
                            color = textSecondary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isDarkMode) Color(0xFF1A1A1D) else Color(0xFFF3F4F6),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            dayTransactions.forEachIndexed { index, tx ->
                                val category = categories.find { it.name == tx.category }
                                val account = accounts.find { it.id == tx.accountId }

                                val (txColor, amountPrefix) = when (tx.type.lowercase()) {
                                    "income" -> Pair(if (isDarkMode) LimeGreen else LightIncome, "+")
                                    "transfer" -> Pair(if (isDarkMode) Color(0xFF18FFFF) else LightTransfer, "")
                                    else -> Pair(if (isDarkMode) RedBalance else LightExpense, "")
                                }
                                val amountDisplay = "$amountPrefix$currencySymbol${String.format(Locale.US, "%,.2f", tx.amount)}"

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedTransaction = tx
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryIcon(
                                        iconId = category?.icon ?: "receipt",
                                        size = 38.dp,
                                        backgroundColors = txColor.copy(alpha = 0.15f),
                                        tint = txColor
                                    )

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.name.ifEmpty { tx.category },
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 15.sp
                                            ),
                                            color = textColor
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${account?.name ?: "SBI"} • ${tx.category}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = textSecondary
                                        )
                                    }

                                    // Amount colored according to type (green for income, red for expense, cyan for transfer)
                                    Text(
                                        text = amountDisplay,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        ),
                                        color = txColor
                                    )
                                }

                                if (index < dayTransactions.size - 1) {
                                    HorizontalDivider(
                                        color = borderColor,
                                        thickness = 0.6.dp,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Recurring / Subscription Bottom Sheet
    if (showAddRecurringSheet) {
        AddRecurringBottomSheet(
            viewModel = viewModel,
            onDismiss = { showAddRecurringSheet = false }
        )
    }

    // Add Account Dialog
    if (showAddAccountDialog) {
        AddAccountDialog(
            onDismiss = { showAddAccountDialog = false },
            onAdd = { name, type, balance, icon, color, category, accountNum, limit, billingDate, dueDate ->
                viewModel.addAccount(
                    name = name,
                    type = type,
                    balance = balance,
                    icon = icon,
                    color = color,
                    category = category,
                    accountNumber = accountNum,
                    creditLimit = limit,
                    billingDate = billingDate,
                    dueDate = dueDate
                )
                showAddAccountDialog = false
            }
        )
    }

    // Transaction Details Bottom Sheet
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
                selectedTransaction = null
            },
            onEdit = {
                transactionToEdit = it
                showEditTxSheet = true
                selectedTransaction = null
            }
        )
    }

    // Edit Transaction Bottom Sheet
    if (showEditTxSheet && transactionToEdit != null) {
        EditTransactionBottomSheet(
            viewModel = viewModel,
            transaction = transactionToEdit!!,
            onDismiss = {
                showEditTxSheet = false
                transactionToEdit = null
            },
            onSave = { updated ->
                viewModel.updateTransaction(updated)
                showEditTxSheet = false
                transactionToEdit = null
            }
        )
    }
}
