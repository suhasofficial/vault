package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.PdfExporter
import com.suhasofficially.vault.ui.PdfPreviewDialog
import com.suhasofficially.vault.ui.TransactionDetailBottomSheet
import com.suhasofficially.vault.ui.EditTransactionBottomSheet
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchTransactionsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val savingsGoals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val accentColor by viewModel.accentColor.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedTabFilter by remember { mutableStateOf("All") }
    
    var typeFilter by remember { mutableStateOf("All") }
    var dateRangeFilter by remember { mutableStateOf("All time") }
    var amountRangeFilter by remember { mutableStateOf("Any amount") }
    var categoryFilter by remember { mutableStateOf("Show all") }
    var accountFilter by remember { mutableStateOf("All accounts") }
    var hasReceiptFilter by remember { mutableStateOf(false) }
    
    var showFilterSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    
    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var sortOrder by remember { mutableStateOf("new-old") }
    
    var showEditSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }

    var pdfPreviewFile by remember { mutableStateOf<File?>(null) }

    // Toggle View State
    val viewMode by viewModel.searchViewMode.collectAsState()
    var selectedDateForBottomSheet by remember { mutableStateOf<LocalDate?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var preselectedDateForAdd by remember { mutableStateOf<Long?>(null) }

    val currentAccent = if (isDarkMode) accentColor else {
        if (accentColor == LimeGreen) Color(0xFF7AB800) else accentColor
    }
    val isFilterActive = typeFilter != "All" || dateRangeFilter != "All time" || amountRangeFilter != "Any amount" || categoryFilter != "Show all" || accountFilter != "All accounts" || hasReceiptFilter

    val filteredTransactions = remember(transactions, searchQuery, selectedTabFilter, typeFilter, dateRangeFilter, amountRangeFilter, categoryFilter, accountFilter, hasReceiptFilter, sortOrder) {
        var filtered = if (searchQuery.isEmpty()) {
            transactions
        } else {
            transactions.filter { 
                it.name.contains(searchQuery, ignoreCase = true) || 
                it.description.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
            }
        }

        filtered = when (selectedTabFilter) {
            "Income" -> filtered.filter { it.type == "income" }
            "Expense" -> filtered.filter { it.type == "expense" }
            "Transfer" -> filtered.filter { it.category == "Transfer" }
            "This Week" -> {
                val now = Calendar.getInstance()
                filtered.filter { 
                    val txDate = Calendar.getInstance().apply { timeInMillis = it.date.toLongOrNull() ?: 0L }
                    txDate.get(Calendar.YEAR) == now.get(Calendar.YEAR) && 
                    txDate.get(Calendar.WEEK_OF_YEAR) == now.get(Calendar.WEEK_OF_YEAR)
                }
            }
            "This Month" -> {
                val now = Calendar.getInstance()
                filtered.filter { 
                    val txDate = Calendar.getInstance().apply { timeInMillis = it.date.toLongOrNull() ?: 0L }
                    txDate.get(Calendar.YEAR) == now.get(Calendar.YEAR) && 
                    txDate.get(Calendar.MONTH) == now.get(Calendar.MONTH)
                }
            }
            else -> filtered
        }

        if (typeFilter != "All") {
            filtered = filtered.filter { it.type.equals(typeFilter, ignoreCase = true) }
        }
        
        if (dateRangeFilter != "All time") {
            val now = Calendar.getInstance()
            filtered = filtered.filter {
                val txDate = Calendar.getInstance().apply { timeInMillis = it.date.toLongOrNull() ?: 0L }
                when (dateRangeFilter) {
                    "Today" -> DateUtils.isToday(it.date.toLongOrNull() ?: 0L)
                    "This Week" -> txDate.get(Calendar.YEAR) == now.get(Calendar.YEAR) && txDate.get(Calendar.WEEK_OF_YEAR) == now.get(Calendar.WEEK_OF_YEAR)
                    "This Month" -> txDate.get(Calendar.YEAR) == now.get(Calendar.YEAR) && txDate.get(Calendar.MONTH) == now.get(Calendar.MONTH)
                    "This Year" -> txDate.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                    else -> true
                }
            }
        }
        
        if (amountRangeFilter != "Any amount") {
            filtered = filtered.filter {
                when (amountRangeFilter) {
                    "Below ₹500" -> it.amount < 500
                    "₹500 - ₹2000" -> it.amount in 500.0..2000.0
                    "₹2000 - ₹5000" -> it.amount in 2000.0..5000.0
                    "Above ₹5000" -> it.amount > 5000
                    else -> true
                }
            }
        }
        
        if (categoryFilter != "Show all") {
            filtered = filtered.filter { it.category == categoryFilter }
        }

        if (accountFilter != "All accounts") {
            val selectedAccountId = accounts.find { it.name == accountFilter }?.id
            filtered = filtered.filter { it.accountId == selectedAccountId }
        }

        if (hasReceiptFilter) {
            filtered = filtered.filter { it.receiptImagePath != null }
        }
        
        when (sortOrder) {
            "new-old" -> filtered.sortedByDescending { it.date.toLongOrNull() ?: 0L }
            "old-new" -> filtered.sortedBy { it.date.toLongOrNull() ?: 0L }
            "high-low" -> filtered.sortedByDescending { it.amount }
            "low-high" -> filtered.sortedBy { it.amount }
            else -> filtered
        }
    }

    val totalIncome = filteredTransactions.filter { it.type == "income" }.sumOf { it.amount }
    val totalExpense = filteredTransactions.filter { it.type == "expense" }.sumOf { it.amount }
    val netBalance = totalIncome - totalExpense

    val backgroundColor = if (isDarkMode) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkMode) Color(0xFF161616) else Color.White
    val textColor = if (isDarkMode) Color.White else Color(0xFF1F2937)

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            Column(modifier = Modifier.background(backgroundColor)) {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            "SEARCH TRANSACTIONS",
                            style = MaterialTheme.typography.labelSmall,
                            color = currentAccent,
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(onClick = {
                            pdfPreviewFile = PdfExporter.exportTransactions(
                                context = context,
                                transactions = filteredTransactions,
                                currencySymbol = currencySymbol
                            )
                        }) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "Export PDF",
                                tint = currentAccent
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = backgroundColor
                    ),
                    windowInsets = WindowInsets(top = 0.dp)
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .then(if (!isDarkMode) Modifier.shadow(2.dp, RoundedCornerShape(50.dp)) else Modifier),
                    shape = RoundedCornerShape(50),
                    color = cardColor,
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = if (isDarkMode) Color.Gray else Color(0xFF9CA3AF))
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Search", color = if (isDarkMode) Color.Gray else Color(0xFF9CA3AF)) },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor
                            ),
                            singleLine = true
                        )
                        Box {
                            IconButton(onClick = { showFilterSheet = true }) {
                                Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = if (isFilterActive) currentAccent else (if (isDarkMode) Color.Gray else Color(0xFF9CA3AF)))
                            }
                            if (isFilterActive) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 8.dp)
                                        .clip(CircleShape)
                                        .background(currentAccent)
                                )
                            }
                        }
                    }
                }

                val filterChips = listOf("All", "Income", "Expense", "Transfer", "This Week", "This Month")
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filterChips) { filter ->
                        FilterChip(
                            selected = selectedTabFilter == filter,
                            onClick = { selectedTabFilter = filter },
                            label = { Text(filter) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = currentAccent,
                                selectedLabelColor = if (isDarkMode) Color.Black else Color.White,
                                labelColor = if (isDarkMode) textColor.copy(alpha = 0.6f) else Color(0xFF6B7280),
                                containerColor = cardColor
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedTabFilter == filter,
                                borderColor = if (isDarkMode) Color.DarkGray else Color(0xFFE5E7EB),
                                selectedBorderColor = Color.Transparent
                            ),
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                // List / Calendar Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(cardColor, RoundedCornerShape(50))
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("List", "Calendar").forEach { mode ->
                        val isSelected = viewMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (isSelected) currentAccent else Color.Transparent)
                                .clickable { viewModel.setSearchViewMode(mode) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode,
                                color = if (isSelected) (if (isDarkMode) Color.Black else Color.White) else (if (isDarkMode) Color.Gray else Color(0xFF6B7280)),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Crossfade(
            targetState = viewMode,
            modifier = Modifier.padding(paddingValues),
            label = "ViewModeCrossfade"
        ) { mode ->
            if (mode == "List") {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filteredTransactions.isNotEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                colors = CardDefaults.cardColors(containerColor = cardColor),
                                shape = RoundedCornerShape(24.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = if (isDarkMode) 0.dp else 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SummaryItemSearch(
                                        label = "Income",
                                        value = formatCurrency(totalIncome, currencySymbol, isVisible = isBalanceVisible),
                                        isDarkMode = isDarkMode,
                                        valueColor = if (isDarkMode) Color(0xFF81C784) else Color(0xFF2E7D32)
                                    )
                                    
                                    Box(modifier = Modifier.size(1.dp, 30.dp).background(if (isDarkMode) Color.DarkGray else Color(0xFFE5E7EB)))
                                    
                                    SummaryItemSearch(
                                        label = "Expense",
                                        value = formatCurrency(totalExpense, currencySymbol, isVisible = isBalanceVisible),
                                        isDarkMode = isDarkMode,
                                        valueColor = if (isDarkMode) Color(0xFFE57373) else Color(0xFFC62828)
                                    )
                                    
                                    Box(modifier = Modifier.size(1.dp, 30.dp).background(if (isDarkMode) Color.DarkGray else Color(0xFFE5E7EB)))
                                    
                                    SummaryItemSearch(
                                        label = "Net",
                                        value = formatCurrency(netBalance, currencySymbol, isVisible = isBalanceVisible),
                                        isDarkMode = isDarkMode,
                                        valueColor = if (netBalance >= 0) (if (isDarkMode) Color(0xFF81C784) else Color(0xFF2E7D32)) else (if (isDarkMode) Color(0xFFE57373) else Color(0xFFC62828))
                                    )
                                }
                            }
                        }

                        val groupedTransactions = groupTransactionsForSearch(filteredTransactions)
                        groupedTransactions.forEach { (date, txList) ->
                            val dailyIncome = txList.filter { it.type == "income" }.sumOf { it.amount }
                            val dailyExpense = txList.filter { it.type == "expense" }.sumOf { it.amount }
                            
                            item {
                                DateGroupHeader(
                                    dateLabel = date,
                                    dailyIncome = dailyIncome,
                                    dailyExpense = dailyExpense,
                                    currencySymbol = currencySymbol,
                                    isDarkMode = isDarkMode,
                                    isVisible = isBalanceVisible
                                )
                            }
                            items(txList) { transaction ->
                                val category = categories.find { it.name == transaction.category }
                                val account = accounts.find { it.id == transaction.accountId }
                                val debt = debts.find { it.id == transaction.debtId }
                                val loan = loans.find { it.id == transaction.loanId }
                                val goal = savingsGoals.find { it.id == transaction.linkedGoalId }
                                
                                TransactionListItem(
                                    transaction = transaction,
                                    category = category,
                                    accountName = account?.name ?: "Unknown",
                                    currencySymbol = currencySymbol,
                                    isDarkMode = isDarkMode,
                                    isBalanceVisible = isBalanceVisible,
                                    debt = debt,
                                    loan = loan,
                                    goal = goal,
                                    accentColor = currentAccent,
                                    onClick = { selectedTransaction = transaction }
                                )
                            }
                        }
                    } else {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 100.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = if (isDarkMode) Color.DarkGray else Color.LightGray
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    "No transactions found",
                                    color = if (isDarkMode) Color.Gray else Color(0xFF6B7280),
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }
            } else {
                CalendarView(
                    transactions = filteredTransactions,
                    onDateClick = { date ->
                        selectedDateForBottomSheet = date
                    },
                    accentColor = currentAccent,
                    isDarkMode = isDarkMode
                )
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = cardColor,
            scrimColor = Color.Black.copy(alpha = 0.32f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 40.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filters", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
                    TextButton(onClick = {
                        typeFilter = "All"
                        dateRangeFilter = "All time"
                        amountRangeFilter = "Any amount"
                        categoryFilter = "Show all"
                        accountFilter = "All accounts"
                        hasReceiptFilter = false
                    }) {
                        Text("Reset All", color = currentAccent)
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                FilterSection(title = "TRANSACTION TYPE") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Income", "Expense").forEach { type ->
                            FilterOptionChip(
                                label = type,
                                isSelected = typeFilter == type,
                                isDarkMode = isDarkMode,
                                accentColor = currentAccent,
                                onClick = { typeFilter = type }
                            )
                        }
                    }
                }

                FilterSection(title = "ACCOUNTS") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterOptionChip(
                            label = "All accounts",
                            isSelected = accountFilter == "All accounts",
                            isDarkMode = isDarkMode,
                            accentColor = currentAccent,
                            onClick = { accountFilter = "All accounts" }
                        )
                        accounts.forEach { account ->
                            val accountColor = try { Color(android.graphics.Color.parseColor(account.color)) } catch (e: Exception) { currentAccent }
                            FilterOptionChip(
                                label = account.name,
                                isSelected = accountFilter == account.name,
                                isDarkMode = isDarkMode,
                                accentColor = if (isDarkMode) accountColor else Color(0xFF7AB800),
                                onClick = { accountFilter = account.name }
                            )
                        }
                    }
                }
                
                FilterSection(title = "TIME PERIOD") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All time", "Today", "This Week", "This Month", "This Year").forEach { range ->
                            FilterOptionChip(
                                label = range,
                                isSelected = dateRangeFilter == range,
                                isDarkMode = isDarkMode,
                                accentColor = currentAccent,
                                onClick = { dateRangeFilter = range }
                            )
                        }
                    }
                }
                
                FilterSection(title = "AMOUNT") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Any amount", "Below ₹500", "₹500 - ₹2000", "₹2000 - ₹5000", "Above ₹5000").forEach { amount ->
                            FilterOptionChip(
                                label = amount,
                                isSelected = amountRangeFilter == amount,
                                isDarkMode = isDarkMode,
                                accentColor = currentAccent,
                                onClick = { amountRangeFilter = amount }
                            )
                        }
                    }
                }

                FilterSection(title = "OTHER") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { hasReceiptFilter = !hasReceiptFilter }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Has Receipt", color = textColor, style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = hasReceiptFilter,
                            onCheckedChange = { hasReceiptFilter = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }
                }
                
                FilterSection(title = "SORT BY") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        mapOf(
                            "new-old" to "Newest first",
                            "old-new" to "Oldest first",
                            "high-low" to "Highest amount",
                            "low-high" to "Lowest amount"
                        ).forEach { (value, label) ->
                            FilterOptionChip(
                                label = label,
                                isSelected = sortOrder == value,
                                isDarkMode = isDarkMode,
                                accentColor = currentAccent,
                                onClick = { sortOrder = value }
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = currentAccent),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    Text("Apply Filters", color = if (isDarkMode) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    selectedTransaction?.let { transaction ->
        TransactionDetailBottomSheet(
            transaction = transaction,
            category = categories.find { it.name == transaction.category },
            account = accounts.find { it.id == transaction.accountId },
            debt = debts.find { it.id == transaction.debtId },
            loan = loans.find { it.id == transaction.loanId },
            goal = savingsGoals.find { it.id == transaction.linkedGoalId },
            currencySymbol = currencySymbol,
            accentColor = currentAccent,
            onDismiss = { selectedTransaction = null },
            onEdit = { 
                transactionToEdit = it
                showEditSheet = true
                selectedTransaction = null
            },
            onDelete = { 
                viewModel.deleteTransaction(it)
                Toast.makeText(context, "Transaction deleted", Toast.LENGTH_SHORT).show()
                selectedTransaction = null
            }
        )
    }
    
    if (showEditSheet && transactionToEdit != null) {
        EditTransactionBottomSheet(
            viewModel = viewModel,
            transaction = transactionToEdit!!,
            onDismiss = { 
                showEditSheet = false
                transactionToEdit = null
            },
            onSave = { updatedTx ->
                viewModel.updateTransaction(updatedTx)
                Toast.makeText(context, "Transaction updated ✓", Toast.LENGTH_SHORT).show()
                showEditSheet = false
                transactionToEdit = null
            }
        )
    }

    // Date Bottom Sheet for Calendar
    selectedDateForBottomSheet?.let { date ->
        val transactionsForDay = remember(filteredTransactions, date) {
            filteredTransactions.filter {
                try {
                    val millis = it.date.toLongOrNull()
                    if (millis != null) {
                        java.time.Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate() == date
                    } else {
                        LocalDate.parse(it.date) == date
                    }
                } catch (e: Exception) {
                    false
                }
            }
        }
        
        TransactionBottomSheet(
            selectedDate = date,
            transactions = transactionsForDay,
            categories = categories,
            accounts = accounts,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            isBalanceVisible = isBalanceVisible,
            onDismiss = { selectedDateForBottomSheet = null },
            onTransactionClick = { tx ->
                selectedTransaction = tx
                selectedDateForBottomSheet = null
            },
            onAddClick = { clickedDate ->
                preselectedDateForAdd = clickedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                showAddDialog = true
                selectedDateForBottomSheet = null
            }
        )
    }

    if (showAddDialog) {
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = accounts,
            onDismiss = { 
                showAddDialog = false
                preselectedDateForAdd = null
            },
            initialDateMillis = preselectedDateForAdd,
            onAdd = { id, name, desc, amount, type, cat, accId, date, goalId, loanId, debtId, receiptImagePath ->
                viewModel.addTransaction(name, desc, amount, type, cat, accId, date, goalId, loanId, debtId, receiptImagePath, id)
                Toast.makeText(context, "Transaction added ✓", Toast.LENGTH_SHORT).show()
                showAddDialog = false
                preselectedDateForAdd = null
            }
        )
    }

    pdfPreviewFile?.let { file ->
        PdfPreviewDialog(
            pdfFile = file,
            onDismiss = { pdfPreviewFile = null },
            onConfirm = {
                PdfExporter.saveToDownloads(context, file)
                pdfPreviewFile = null
            }
        )
    }
}

@Composable
fun FilterSection(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Text(title, color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
        content()
    }
}

@Composable
fun FilterOptionChip(label: String, isSelected: Boolean, isDarkMode: Boolean, accentColor: Color, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick() },
        color = if (isSelected) accentColor.copy(alpha = 0.15f) else Color.Transparent,
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) accentColor else (if (isDarkMode) Color.DarkGray else Color(0xFFE5E7EB)))
    ) {
        Text(
            label,
            color = if (isSelected) accentColor else (if (isDarkMode) Color.White else Color(0xFF6B7280)),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            fontSize = 14.sp
        )
    }
}

@Composable
private fun SummaryItemSearch(label: String, value: androidx.compose.ui.text.AnnotatedString, isDarkMode: Boolean, valueColor: Color? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = if (isDarkMode) Color.Gray else Color(0xFF6B7280), fontSize = 12.sp)
        Text(value, color = valueColor ?: (if (isDarkMode) Color.White else Color(0xFF1F2937)), fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

private fun groupTransactionsForSearch(transactions: List<VaultTransaction>): Map<String, List<VaultTransaction>> {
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
