package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import com.suhasofficially.vault.ui.theme.ledgerIcon
import androidx.compose.ui.res.stringResource as vaultText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionArchiveScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit = {}
) {
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val savingsGoals by viewModel.savingsGoals.collectAsStateWithLifecycle()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()

    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("vault_prefs", 0)
    fun savedDate(key: String) = prefs.getString(key, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val locale = LocalConfiguration.current.locales[0]
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("MMM yyyy", locale) }
    var monthKey by rememberSaveable { mutableStateOf(prefs.getString("archive.month", null)) }
    val selectedMonthFilter = remember(monthKey, locale) {
        monthKey?.let { runCatching { java.time.YearMonth.parse(it).format(monthFormat) }.getOrNull() } ?: "All time"
    }
    var typeFilter by rememberSaveable { mutableStateOf(prefs.getString("archive.type","All") ?: "All") }
    var categoryFilter by rememberSaveable { mutableStateOf(prefs.getString("archive.category","Show all") ?: "Show all") }
    var accountFilter by rememberSaveable { mutableStateOf(prefs.getString("archive.account","All accounts") ?: "All accounts") }

    var showFilterSheet by remember { mutableStateOf(false) }
    var from by rememberSaveable { mutableStateOf(savedDate("archive.from")) }
    var to by rememberSaveable { mutableStateOf(savedDate("archive.to")) }
    LaunchedEffect(from, to, selectedMonthFilter, typeFilter, categoryFilter, accountFilter) {
        prefs.edit().putString("archive.from",from?.toString()).putString("archive.to",to?.toString())
            .putString("archive.month",monthKey).putString("archive.type",typeFilter)
            .putString("archive.category",categoryFilter).putString("archive.account",accountFilter).apply()
    }

    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }
    var transactionToDuplicate by remember { mutableStateOf<VaultTransaction?>(null) }

    val currentAccent = androidx.compose.material3.MaterialTheme.colorScheme.primary

    val index by key(ledger, locale) {
        produceState<ArchiveIndex?>(null) {
            value = withContext(Dispatchers.Default) { ArchiveIndex(ledger, locale) }
        }
    }
    val availableMonths = index?.months ?: listOf("All time")
    val matchingAccounts = remember(accounts, accountFilter) {
        if (accountFilter == "All accounts") null
        else setOf(accountFilter)
    }
    val filter = ArchiveFilter(searchQuery, selectedMonthFilter, typeFilter, categoryFilter, matchingAccounts, from, to)
    val results by key(index) {
        val source = index
        produceState<ArchiveResults?>(null, filter) {
            value = withContext(Dispatchers.Default) { source?.search(filter) }
        }
    }
    val ready = results?.filter == filter
    val filteredTransactions = results?.takeIf { ready }?.transactions.orEmpty()
    val groupedTransactions = results?.takeIf { ready }?.groups.orEmpty()
    val backgroundColor = if (isDarkMode) VaultBackground else LightBg
    val surfaceColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val textSecondary = if (isDarkMode) Color(0xFF8E8E93) else LightTextSecondary
    val borderColor = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFFE5E7EB)

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = vaultText(VaultRes.string.ui_back),
                        tint = textColor
                    )
                }

                Text(
                    text = vaultText(VaultRes.string.ui_transactions),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = textColor,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            // Search Bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(16.dp),
                color = surfaceColor,
                border = BorderStroke(1.dp, borderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                vaultText(VaultRes.string.ui_search_transactions),
                                color = textSecondary,
                                fontSize = 14.sp
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor,
                            cursorColor = currentAccent
                        ),
                        singleLine = true
                    )
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, contentDescription = vaultText(VaultRes.string.ui_clear), tint = textSecondary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            ArchiveDates(availableMonths,selectedMonthFilter,from,to,isDarkMode,
                filterActive = typeFilter != "All" || accountFilter != "All accounts" || categoryFilter != "Show all",
                openFilters = { showFilterSheet = true }) { month, start, end ->
                monthKey = runCatching { java.time.YearMonth.parse(month, monthFormat).toString() }.getOrNull()
                from = start
                to = end
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Transactions Grouped by Date List
            if (!ready) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (filteredTransactions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = textSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            vaultText(VaultRes.string.ui_no_transactions_found),
                            color = textSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().elasticScroll(),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(groupedTransactions, key = { it.first }) { (dateHeader, txList) ->
                        val dayNet = remember(txList) {
                            val income = txList.sumOf { if (it.type == "income") it.amount else 0.0 }
                            val expense = txList.sumOf { if (it.type == "expense") it.amount else 0.0 }
                            income - expense
                        }
                        val dayTotalDisplay = formatCurrency(
                            dayNet,
                            currencySymbol,
                            prefix = if (dayNet > 0) "+" else ""
                        )
                        Column {
                            // Date Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when (dateHeader) { "Today" -> vaultText(VaultRes.string.screen_today); "Yesterday" -> vaultText(VaultRes.string.screen_yesterday); else -> dateHeader },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    ),
                                    color = textColor
                                )
                                Text(
                                    text = dayTotalDisplay,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    ),
                                    color = if (dayNet >= 0) (if (isDarkMode) LimeGreen else LightIncome) else textSecondary
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Card Group
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = surfaceColor,
                                border = BorderStroke(1.dp, borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    txList.forEachIndexed { index, tx ->
                                        val category = categories.find { it.name == tx.category }
                                        val account = accounts.find { it.id == tx.accountId }

                                        val txColor = when (tx.type.lowercase()) {
                                            "income" -> if (isDarkMode) VaultIncome else LightIncome
                                            "transfer" -> if (isDarkMode) VaultTransferCyan else LightTransfer
                                            else -> if (isDarkMode) VaultExpense else LightExpense
                                        }
                                        val signedAmount = when (tx.type.lowercase()) {
                                            "expense" -> -tx.amount
                                            "income" -> tx.amount
                                            else -> tx.amount
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedTransaction = tx }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Icon with color matching transaction type
                                            CategoryIcon(
                                                iconId = tx.ledgerIcon(category?.icon),
                                                size = 38.dp,
                                                backgroundColors = txColor.copy(alpha = 0.15f),
                                                tint = txColor
                                            )

                                            Spacer(modifier = Modifier.width(14.dp))

                                            // Info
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
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontSize = 12.sp
                                                    ),
                                                    color = textSecondary
                                                )
                                            }

                                            // Amount colored based on transaction type (Green for income, Red for expense, Cyan for transfer)
                                            MoneyText(
                                                currencySymbol = currencySymbol,
                                                amount = signedAmount,
                                                fontSize = 15.sp,
                                                color = txColor,
                                                showSign = tx.type.equals("expense", true) || tx.type.equals("income", true),
                                                isVisible = isBalanceVisible
                                            )
                                        }

                                        if (index < txList.size - 1) {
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
                    item {
                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }
    }

    // Filter Sheet
    if (showFilterSheet) {
        var pendingType by rememberSaveable { mutableStateOf(typeFilter) }
        var pendingCategory by rememberSaveable { mutableStateOf(categoryFilter) }
        var pendingAccount by rememberSaveable { mutableStateOf(accountFilter) }
        ArchiveSheet(vaultText(VaultRes.string.ui_filter_transactions),
            cancel = { showFilterSheet = false },
            apply = {
                typeFilter = pendingType
                accountFilter = pendingAccount
                categoryFilter = pendingCategory
                showFilterSheet = false
            },tag = "archiveApplyFilters") {
            Text(vaultText(VaultRes.string.ui_type),color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All" to VaultRes.string.screen_all, "Expense" to VaultRes.string.screen_expense,
                    "Income" to VaultRes.string.screen_income).forEach { (type, label) ->
                    FilterChip(pendingType == type,{ pendingType = type },label = { Text(vaultText(label)) })
                }
            }
            Text(vaultText(VaultRes.string.ui_account_alt),color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(pendingAccount == "All accounts", { pendingAccount = "All accounts" },
                    label = { Text(vaultText(VaultRes.string.screen_all)) })
                accounts.forEach { account ->
                    FilterChip(pendingAccount == account.id,{ pendingAccount = account.id },
                        label = { Text(account.name) })
                }
            }
            Text(vaultText(VaultRes.string.ui_category_alt), color = MaterialTheme.colorScheme.onSurfaceVariant)
            val labels by produceState(emptyList<String>(), ledger, categories) {
                value = withContext(Dispatchers.Default) {
                    (categories.map { it.name } + ledger.transactions.map { it.category }).distinct().sorted()
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(pendingCategory == "Show all", { pendingCategory = "Show all" },
                    label = { Text(vaultText(VaultRes.string.v_all_categories)) })
                labels.forEach { name ->
                    FilterChip(pendingCategory == name, { pendingCategory = name }, label = { Text(name) })
                }
            }
            TextButton(onClick = {
                pendingType = "All"
                pendingAccount = "All accounts"
                pendingCategory = "Show all"
            }) { Text(vaultText(VaultRes.string.v_reset_filters)) }
        }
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
            onDelete = { tx, shares, finish ->
                viewModel.deleteTransaction(tx, shares) { success ->
                    finish(success)
                    if (success && selectedTransaction?.id == tx.id) selectedTransaction = null
                }
            },
            onEdit = {
                transactionToEdit = it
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
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = accounts,
            transaction = transactionToDuplicate,
            initialDateMillis = System.currentTimeMillis(),
            onDismiss = { transactionToDuplicate = null },
            onAdd = { id, name, description, amount, type, category, accId, date, linkedGoalId, loanId, debtId, receiptImagePath, principal, split ->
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
                    id = id, principal = principal, split = split
                )
                transactionToDuplicate = null
            }
        )
    }

    transactionToEdit?.let { original ->
        EditTransactionDialog(viewModel, original) { transactionToEdit = null }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveSheet(title: String, cancel: () -> Unit, apply: () -> Unit, tag: String,
                         enabled: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = cancel,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title,style = MaterialTheme.typography.titleLarge,fontWeight = FontWeight.Bold)
            content()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp),verticalAlignment = Alignment.CenterVertically) {
                val button = Modifier.weight(1f).heightIn(min = 48.dp)
                val inset = PaddingValues(horizontal = 10.dp,vertical = 10.dp)
                OutlinedButton(onClick = cancel,modifier = button,contentPadding = inset) {
                    Text(vaultText(VaultRes.string.ui_cancel))
                }
                Button(onClick = apply,enabled = enabled,modifier = button.testTag(tag),contentPadding = inset) {
                    Text(vaultText(VaultRes.string.ui_apply_filters))
                }
            }
        }
    }
}

@Composable
private fun ArchiveChip(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                        modifier: Modifier, selected: Boolean = false, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = click,modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp,if (selected) colors.primary else colors.outlineVariant),
        color = if (selected) colors.primaryContainer else colors.surface,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface) {
        Row(Modifier.padding(horizontal = 6.dp,vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.Center) {
            Icon(icon,null,Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(title,style = MaterialTheme.typography.labelLarge,maxLines = 2,overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveDates(
    months: List<String>, month: String, from: LocalDate?, to: LocalDate?, dark: Boolean,
    filterActive: Boolean, openFilters: () -> Unit, apply: (String, LocalDate?, LocalDate?) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val colors = MaterialTheme.colorScheme
    fun open() {
        focus.clearFocus()
        menu = false
        editing = true
    }
    val monthTitle = if (month == "All time") vaultText(VaultRes.string.extra_all_time) else month
    val dateTitle = vaultText(VaultRes.string.archive_range)
    val filterTitle = vaultText(VaultRes.string.ui_filter)
    val monthPicker: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            ArchiveChip(monthTitle,Icons.Default.KeyboardArrowDown,Modifier.fillMaxWidth().testTag("archiveMonth"),
                month != "All time") { focus.clearFocus(); menu = true }
            DropdownMenu(expanded = menu,onDismissRequest = { menu = false }) {
                months.forEach { option ->
                    DropdownMenuItem(text = {
                        Text(if (option == "All time") vaultText(VaultRes.string.extra_all_time) else option)
                    },onClick = { menu = false; apply(option,null,null) })
                }
            }
        }
    }
    val custom = from != null || to != null
    val measure = androidx.compose.ui.text.rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = androidx.compose.ui.platform.LocalDensity.current
    val needed = with(density) {
        listOf(monthTitle,dateTitle,filterTitle).maxOf { measure.measure(it,style).size.width }.toDp() + 34.dp
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = maxWidth < needed * 3 + 16.dp
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (custom) {
                val title = when {
                    from == null -> vaultText(VaultRes.string.archive_until,formatter.format(to))
                    to == null -> vaultText(VaultRes.string.archive_since,formatter.format(from))
                    from == to -> formatter.format(from)
                    else -> formatter.format(from) + " – " + formatter.format(to)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ArchiveChip(title,Icons.Default.DateRange,Modifier.weight(1f).testTag("archiveDates"),true,::open)
                    IconButton(onClick = { apply("All time",null,null) },modifier = Modifier.testTag("archiveClearDates")) {
                        Icon(Icons.Default.Close,vaultText(VaultRes.string.archive_clear),Modifier.size(18.dp))
                    }
                }
            } else if (stack) monthPicker(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!stack && !custom) monthPicker(Modifier.weight(1f))
                if (!custom) ArchiveChip(dateTitle,Icons.Default.DateRange,Modifier.weight(1f).testTag("archiveDates"),click = ::open)
                ArchiveChip(filterTitle,Icons.Default.Tune,Modifier.weight(1f).testTag("archiveFilters"),filterActive) {
                    focus.clearFocus()
                    openFilters()
                }
            }
        }
    }
    if (!editing) return
    var start by rememberSaveable { mutableStateOf(from) }
    var end by rememberSaveable { mutableStateOf(to) }
    var pickingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val valid = start == null || end == null || requireNotNull(start) <= requireNotNull(end)
    val picker = pickingStart
    if (picker != null) {
        val initial = (if (picker) start ?: end else end ?: start) ?: LocalDate.now()
        val zone = ZoneId.systemDefault()
        TransactionDatePickerBottomSheet(initial.atStartOfDay(zone).toInstant().toEpochMilli(),
            dark, colors.primary, { pickingStart = null }) { millis ->
            val date = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
            if (picker) start = date else end = date
        }
        return
    }
    ArchiveSheet(vaultText(VaultRes.string.archive_range),
        cancel = { editing = false },apply = { apply("All time",start,end); editing = false },
        tag = "archiveApply",enabled = valid && (start != null || end != null || from != null || to != null)) {
        Text(vaultText(VaultRes.string.archive_help), style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant)
        listOf(true, false).forEach { first ->
            val date = if (first) start else end
            val title = vaultText(if (first) VaultRes.string.archive_from else VaultRes.string.archive_to)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pickingStart = first }, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                        .testTag(if (first) "archiveFrom" else "archiveTo")) {
                    Icon(Icons.Default.CalendarToday, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(title, Modifier.weight(1f), color = colors.onSurface)
                    Text(date?.format(formatter) ?: vaultText(VaultRes.string.archive_any))
                }
                if (date != null) IconButton(onClick = { if (first) start = null else end = null }) {
                    Icon(Icons.Default.Close, vaultText(VaultRes.string.ui_clear) + " " + title)
                }
            }
        }
        if (!valid) Text(vaultText(VaultRes.string.archive_invalid), color = colors.error)
    }
}
