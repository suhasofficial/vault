package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.data.model.reportEntry
import com.suhasofficially.vault.data.model.spending
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.YearMonth
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import java.time.format.DateTimeFormatter
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    viewModel: MainViewModel,
    onNavigateToAddAccount: () -> Unit = {},
    onNavigateToEditAccount: (String) -> Unit = {}
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val savingsGoals by viewModel.savingsGoals.collectAsStateWithLifecycle()
    val budget by viewModel.budgetSnapshot.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    var showArchiveScreen by remember { mutableStateOf(false) }

    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    var showDateTransactionsSheet by remember { mutableStateOf(false) }
    var clickedDateForSheet by remember { mutableStateOf<LocalDate?>(null) }

    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showEditTxSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }
    var transactionToDuplicate by remember { mutableStateOf<VaultTransaction?>(null) }

    val colors = MaterialTheme.colorScheme
    val currentAccent = colors.primary
    val backgroundColor = colors.background
    val surfaceColor = colors.surface
    val textColor = colors.onSurface
    val textSecondary = colors.onSurfaceVariant
    val borderColor = colors.outlineVariant
    val calendarFormat = remember(Locale.getDefault()) { DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault()) }
    val transactionsByDay = ledger.byDay
    val unpaidBills = budget.unpaidBills
    val allBills by viewModel.bills.collectAsStateWithLifecycle()
    val dueDays = remember(budget, currentMonth, allBills) {
        allBills.filter { it.firstDue != null || it.id !in budget.paidBillIds }
            .flatMap { it.calendarDates(currentMonth, java.time.LocalDate.now()) }.toSet()
    }
    val totalBalance = accounts.sumOf { it.balance }

    // Transactions for the clicked calendar date
    val dayTransactions = remember(ledger, selectedDate) {
        transactionsByDay[selectedDate].orEmpty().sortedByDescending { it.date.toLongOrNull() ?: 0L }
    }

    val dayTotalExpense = remember(dayTransactions) {
        dayTransactions.sumOf { it.spending }
    }

    val relativeText = clickedDateForSheet?.let {
        val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), it)
        android.icu.text.RelativeDateTimeFormatter.getInstance().format(
            days.toDouble(), android.icu.text.RelativeDateTimeFormatter.RelativeDateTimeUnit.DAY)
    }.orEmpty()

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
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = com.suhasofficially.vault.ui.LocalListBottomPadding.current)
        ) {
            item(key = "calendar") {
                VaultPageHeader("Ledger") {
                    IconButton(onClick = { showArchiveScreen = true }) {
                        Icon(Icons.Default.Search, vaultText(VaultRes.string.ui_search_transactions), tint = textColor)
                    }
                }

                VaultPanel {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        LedgerMonthHeader(
                            month = currentMonth,
                            unpaidCount = unpaidBills.size,
                            onMonthChange = { month ->
                                currentMonth = month
                                selectedDate = month.atDay(selectedDate.dayOfMonth.coerceAtMost(month.lengthOfMonth()))
                            },
                            onToday = {
                                selectedDate = LocalDate.now()
                                currentMonth = YearMonth.from(selectedDate)
                            }
                        )
                        Spacer(Modifier.height(12.dp))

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
                        val firstDay = currentMonth.atDay(1)
                        val offset = firstDay.dayOfWeek.value - 1
                        val gridStart = firstDay.minusDays(offset.toLong())
                        val numRows = (offset + currentMonth.lengthOfMonth() + 6) / 7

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
                                        val dateForCell = gridStart.plusDays((row * 7 + col).toLong())
                                        val isCurrentMonth = YearMonth.from(dateForCell) == currentMonth
                                        val isSelected = dateForCell == selectedDate
                                        val dateTransactions = transactionsByDay[dateForCell].orEmpty()
                                        val billDue = isCurrentMonth && dateForCell in dueDays
                                        val markerColor = when {
                                            billDue -> if (isDarkMode) VaultWarningAmber else Color(0xFF935000)
                                            dateTransactions.any { it.type.equals("expense", true) } -> colors.error
                                            dateTransactions.any { it.type.equals("income", true) } -> if (isDarkMode) currentAccent else colors.incomeColor
                                            else -> Color.Transparent
                                        }

                                        val tileBg = when {
                                            isSelected -> currentAccent
                                            isCurrentMonth -> if (isDarkMode) Color(0xFF1C1C20) else colors.surfaceContainerHigh
                                            else -> Color.Transparent
                                        }

                                        val rowCount = androidx.compose.ui.res.pluralStringResource(
                                            VaultRes.plurals.ledger_rows, dateTransactions.size, dateTransactions.size)
                                        val billText = if (billDue) ", " + vaultText(VaultRes.string.calendar_due) else ""
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .padding(2.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(tileBg)
                                                .semantics {
                                                    selected = isSelected
                                                    contentDescription = dateForCell.format(calendarFormat) +
                                                        ", " + rowCount + billText
                                                }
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
                                            Text(
                                                text = dateForCell.dayOfMonth.toString(),
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = when {
                                                    isSelected -> colors.onPrimary
                                                    isCurrentMonth -> textColor
                                                    else -> textSecondary.copy(alpha = 0.65f)
                                                }
                                            )
                                            if (markerColor != Color.Transparent) {
                                                Box(
                                                    Modifier.align(Alignment.BottomCenter)
                                                        .padding(bottom = 5.dp).size(4.dp)
                                                        .background(if (isSelected) colors.onPrimary else markerColor, CircleShape)
                                                )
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
                    title = vaultText(VaultRes.string.ui_transactions),
                    actionText = vaultText(VaultRes.string.extra_see_all),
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
            }
            if (dayTransactions.isEmpty()) {
                item(key = "empty") {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = currentAccent, modifier = Modifier.size(48.dp))
                        Text(vaultText(VaultRes.string.ui_no_transactions_on_this_date), style = MaterialTheme.typography.titleSmall, color = textColor)
                        Text(vaultText(VaultRes.string.ui_choose_another_day_or_add_a_transaction), style = MaterialTheme.typography.bodySmall, color = textSecondary)
                    }
                }
            } else {
                items(dayTransactions, key = { "tx-" + it.id }) { transaction ->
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

            item(key = "wallets") {
                Spacer(modifier = Modifier.height(24.dp))

                SectionHeader(vaultText(VaultRes.string.ui_wallets), vaultText(VaultRes.string.extra_add_wallet), onNavigateToAddAccount)
                Row(
                    Modifier.fillMaxWidth().clickable { viewModel.toggleBalanceVisibility() }.heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(vaultText(VaultRes.string.ui_total), style = MaterialTheme.typography.bodyMedium, color = textSecondary)
                    Spacer(Modifier.width(8.dp))
                    FittedAmount(
                        formatCurrency(totalBalance, currencySymbol, isVisible = isBalanceVisible, decimalColor = textColor),
                        18.sp, textColor, Modifier.weight(1f)
                    )
                    Icon(
                        if (isBalanceVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        if (isBalanceVisible) vaultText(VaultRes.string.extra_hide_balances) else vaultText(VaultRes.string.extra_show_balances),
                        tint = textSecondary, modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))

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
                            Text(vaultText(VaultRes.string.ui_add_your_first_wallet_or_bank_account), color = textSecondary, fontSize = 14.sp)
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(accounts, key = { it.id }) { account ->
                            AccountCard(
                                account = account,
                                isBalanceVisible = isBalanceVisible,
                                currencySymbol = currencySymbol,
                                modifier = Modifier.width(200.dp),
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
                                contentDescription = vaultText(VaultRes.string.ui_archive),
                                tint = currentAccent, // LimeGreen accent instead of blue
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = vaultText(VaultRes.string.ui_view_transaction_archive),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                color = textColor
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = vaultText(VaultRes.string.ui_see_all_your_past_transactions_and_logs),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = textSecondary
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = vaultText(VaultRes.string.ui_navigate),
                            tint = textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(90.dp)) // padding for bottom bar
            }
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
                            contentDescription = vaultText(VaultRes.string.ui_close),
                            tint = textColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // TOTAL SPENT
                Text(
                    text = vaultText(VaultRes.string.ui_total_spent),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$currencySymbol${String.format(Locale.getDefault(), "%,.2f", dayTotalExpense)}",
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
                            vaultText(VaultRes.string.ui_no_transactions_on_this_date),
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
                        LazyColumn(modifier = Modifier.heightIn(max = 400.dp).padding(vertical = 4.dp)) {
                            itemsIndexed(dayTransactions, key = { _, tx -> tx.id }) { index, tx ->
                                val category = categories.find { it.name == tx.category }
                                val account = accounts.find { it.id == tx.accountId }

                                val (txColor, amountPrefix) = when (tx.type.lowercase()) {
                                    "income" -> Pair(if (isDarkMode) LimeGreen else LightIncome, "+")
                                    "transfer" -> Pair(if (isDarkMode) Color(0xFF18FFFF) else LightTransfer, "")
                                    else -> Pair(if (isDarkMode) RedBalance else LightExpense, "")
                                }
                                val amountDisplay = "$amountPrefix$currencySymbol${String.format(Locale.getDefault(), "%,.2f", tx.amount)}"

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
        val accounts by viewModel.accounts.collectAsStateWithLifecycle()
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = accounts,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LedgerMonthHeader(
    month: YearMonth,
    unpaidCount: Int,
    onMonthChange: (YearMonth) -> Unit,
    onToday: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    // Wrap the controls below the date on narrow screens or at large font sizes.
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        maxItemsInEachRow = 2
    ) {
        Column(Modifier.align(Alignment.CenterVertically).padding(end = 6.dp)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.primary)) {
                        append(month.format(DateTimeFormatter.ofPattern("MMMM", Locale.getDefault())))
                    }
                    append(" ${month.year}")
                },
                color = colors.onSurface, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (month == YearMonth.now()) {
                Text(
                    when (unpaidCount) {
                        0 -> vaultText(VaultRes.string.extra_no_upcoming_bills)
                        1 -> vaultText(VaultRes.string.extra_1_upcoming_bill)
                        else -> vaultText(VaultRes.string.extra_1_d_upcoming_bills, unpaidCount)
                    },
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant
                )
            }
        }
        Box(Modifier.align(Alignment.CenterVertically), contentAlignment = Alignment.Center) {
            Box(
                Modifier.matchParentSize().padding(vertical = 7.dp)
                    .background(colors.onSurface.copy(alpha = 0.06f), CircleShape)
                    .border(1.dp, colors.outlineVariant, CircleShape)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, vaultText(VaultRes.string.ui_previous_month), Modifier.size(19.dp))
                }
                TextButton(onClick = onToday, contentPadding = PaddingValues(0.dp)) {
                    Text(vaultText(VaultRes.string.ui_today), color = colors.onSurface, style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, vaultText(VaultRes.string.ui_next_month), Modifier.size(19.dp))
                }
            }
        }
    }
}
