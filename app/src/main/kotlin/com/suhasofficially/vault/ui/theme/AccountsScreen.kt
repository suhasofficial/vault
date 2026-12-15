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
    val budgetCycleStartDay by viewModel.budgetCycleStartDay.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState(initial = "₹")

    var showArchiveScreen by remember { mutableStateOf(false) }

    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    var showDateTransactionsSheet by remember { mutableStateOf(false) }
    var clickedDateForSheet by remember { mutableStateOf<LocalDate?>(null) }

    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showEditTxSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }
    var transactionToDuplicate by remember { mutableStateOf<VaultTransaction?>(null) }

    // Dynamic Accent: use LimeGreen in dark mode (or user's accent), LightAccent in light mode
    val currentAccent = if (!isDarkMode && accentColor == LimeGreen) LightAccent else accentColor
    val backgroundColor = if (isDarkMode) VaultBackground else LightBg
    val surfaceColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val textSecondary = if (isDarkMode) Color(0xFF8E8E93) else LightTextSecondary
    val borderColor = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFFE5E7EB)

    val totalBalance = accounts.sumOf { it.balance }

    // Transactions for the clicked calendar date
    val dayTransactions = remember(transactions, selectedDate) {
        transactions.filter { tx ->
            val dateMillis = tx.date.toLongOrNull()
            if (dateMillis != null) {
                java.time.Instant.ofEpochMilli(dateMillis)
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDate() == selectedDate
            } else {
                runCatching { LocalDate.parse(tx.date) == selectedDate }.getOrDefault(false)
            }
        }.sortedByDescending { it.date.toLongOrNull() ?: 0L }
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
        containerColor = backgroundColor
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 120.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ledger",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = textColor
                )
            }

            // CALENDAR SECTION CARD
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Month Header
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
                                        fontSize = 18.sp
                                    ),
                                    color = currentAccent
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = currentMonth.year.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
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
                            color = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFFF3F4F6),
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

                    Spacer(modifier = Modifier.height(16.dp))

                    // Weekday Headers (Mon Tue Wed Thu Fri Sat Sun)
                    val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        weekdays.forEach { day ->
                            Text(
                                text = day,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Calendar Grid
                    val daysInMonth = currentMonth.lengthOfMonth()
                    val firstDayOfWeek = (currentMonth.atDay(1).dayOfWeek.value - 1) % 7 // Monday = 0
                    val prevMonth = currentMonth.minusMonths(1)
                    val prevMonthDays = prevMonth.lengthOfMonth()

                    val totalCells = ((firstDayOfWeek + daysInMonth + 6) / 7) * 7
                    val numRows = totalCells / 7

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (row in 0 until numRows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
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
                                    val dateTransactions = transactions.filter { tx ->
                                        val millis = tx.date.toLongOrNull()
                                        if (millis != null) {
                                            java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == dateForCell
                                        } else runCatching { LocalDate.parse(tx.date) == dateForCell }.getOrDefault(false)
                                    }
                                    val billDue = YearMonth.from(dateForCell) == currentMonth &&
                                        upcomingBills.any { it.isActive && !isBillPaidForCurrentMonth(it, transactions, budgetCycleStartDay) && it.dayOfMonth == dateForCell.dayOfMonth }
                                    val markerColor = when {
                                        billDue -> VaultWarningAmber
                                        dateTransactions.any { it.type.equals("expense", true) } -> VaultExpense
                                        dateTransactions.any { it.type.equals("income", true) } -> VaultIncome
                                        else -> Color.Transparent
                                    }

                                    val tileBg = when {
                                        isSelected -> currentAccent
                                        isCurrentMonth -> if (isDarkMode) Color(0xFF1C1C20) else Color(0xFFF0F1F5)
                                        else -> Color.Transparent
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.5.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(tileBg)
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
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = dayNumber.toString(),
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else if (isCurrentMonth) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isSelected) Color.Black else if (isCurrentMonth) textColor else textSecondary.copy(alpha = 0.35f)
                                            )
                                            if (markerColor != Color.Transparent) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Box(
                                                    Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) Color.Black else markerColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            SectionHeader(
                title = "Transactions",
                actionText = "See all",
                onAction = { showArchiveScreen = true }
            )
            Text(
                text = when (selectedDate) {
                    LocalDate.now() -> "Today"
                    LocalDate.now().minusDays(1) -> "Yesterday"
                    else -> selectedDate.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
                },
                style = MaterialTheme.typography.bodySmall,
                color = textSecondary
            )
            if (dayTransactions.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = currentAccent, modifier = Modifier.size(48.dp))
                    Text("No transactions on this date", style = MaterialTheme.typography.titleSmall, color = textColor)
                    Text("Choose another day or add a transaction.", style = MaterialTheme.typography.bodySmall, color = textSecondary)
                }
            } else {
                dayTransactions.forEach { transaction ->
                    TransactionListItem(
                        transaction = transaction,
                        category = categories.firstOrNull { it.name == transaction.category },
                        accountName = accounts.firstOrNull { it.id == transaction.accountId }?.name ?: "Account",
                        currencySymbol = currencySymbol,
                        isDarkMode = isDarkMode,
                        isBalanceVisible = isBalanceVisible,
                        accentColor = currentAccent,
                        onClick = { selectedTransaction = transaction }
                    )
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp)
                ) {
                    items(accounts, key = { it.id }) { account ->
                        AccountCard(
                            account = account,
                            isBalanceVisible = isBalanceVisible,
                            currencySymbol = currencySymbol,
                            modifier = Modifier.width(172.dp),
                            compact = true,
                            onClick = { onNavigateToEditAccount(account.id) }
                        )
                    }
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
                        color = if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6),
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
            },
            onAttachReceipt = { tx, newPath ->
                viewModel.updateTransactionReceipt(tx, newPath)
            },
            onRemoveReceipt = { tx ->
                viewModel.updateTransactionReceipt(tx, null)
            },
            onDuplicate = { tx ->
                transactionToDuplicate = tx.copy(
                    id = UUID.randomUUID().toString(),
                    date = System.currentTimeMillis().toString()
                )
                selectedTransaction = null
            },
            viewModel = viewModel,
            accounts = accounts
        )
    }

    if (transactionToDuplicate != null) {
        val accounts by viewModel.accounts.collectAsState(initial = emptyList())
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
