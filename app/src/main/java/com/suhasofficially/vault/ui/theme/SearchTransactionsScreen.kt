package com.suhasofficially.vault.ui.theme

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.TransactionDetailsDialog
import com.suhasofficially.vault.ui.AddTransactionDialog
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchTransactionsScreen(viewModel: MainViewModel) {
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var selectedTabFilter by remember { mutableStateOf("All") } // For the chips below search bar
    
    // Detailed Filters
    var typeFilter by remember { mutableStateOf("All") }
    var dateRangeFilter by remember { mutableStateOf("All time") }
    var amountRangeFilter by remember { mutableStateOf("Any amount") }
    var categoryFilter by remember { mutableStateOf("Show all") }
    
    var showFilterSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }
    var sortOrder by remember { mutableStateOf("new-old") }
    
    var showEditDialog by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<Transaction?>(null) }

    val isFilterActive = typeFilter != "All" || dateRangeFilter != "All time" || amountRangeFilter != "Any amount" || categoryFilter != "Show all"

    val filteredTransactions = remember(transactions, searchQuery, selectedTabFilter, typeFilter, dateRangeFilter, amountRangeFilter, categoryFilter, sortOrder) {
        var filtered = if (searchQuery.isEmpty()) {
            transactions
        } else {
            transactions.filter { 
                it.name.contains(searchQuery, ignoreCase = true) || 
                it.description.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
            }
        }

        // Apply selected filter chips (Top Bar Chips)
        filtered = when (selectedTabFilter) {
            "Income" -> filtered.filter { it.type == "income" }
            "Expense" -> filtered.filter { it.type == "expense" }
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

        // Apply Detailed Filters (Bottom Sheet)
        if (typeFilter != "All") {
            filtered = filtered.filter { it.type.lowercase() == typeFilter.lowercase() }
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

    val backgroundColor = if (isDarkMode) Black else Color(0xFFF5F5F5)
    val cardColor = if (isDarkMode) CardGrey else Color.White
    val textColor = if (isDarkMode) Color.White else Color.Black

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            Column(modifier = Modifier.background(backgroundColor)) {
                TopAppBar(
                    title = { Text("Search", color = textColor, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { /* Handle back if needed */ }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                        }
                    },
                    actions = {
                        IconButton(onClick = { /* Export to CSV */ }) {
                            Icon(Icons.Default.TableChart, contentDescription = "Export CSV", tint = textColor)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = backgroundColor)
                )

                // Search Bar at the top
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(50),
                    color = cardColor,
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary)
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Search", color = TextSecondary) },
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
                                Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = if (isFilterActive) Color(0xFFC6FF00) else TextSecondary)
                            }
                            if (isFilterActive) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFC6FF00))
                                )
                            }
                        }
                    }
                }

                // Filter Chips (Tab style)
                val filterChips = listOf("All", "Income", "Expense", "This Week", "This Month")
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filterChips) { filter ->
                        FilterChip(
                            selected = selectedTabFilter == filter,
                            onClick = { selectedTabFilter = filter },
                            label = { Text(filter) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFC6FF00),
                                selectedLabelColor = Color.Black,
                                labelColor = textColor.copy(alpha = 0.6f),
                                containerColor = cardColor
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedTabFilter == filter,
                                borderColor = if (isDarkMode) Color.DarkGray else Color.LightGray,
                                selectedBorderColor = Color(0xFFC6FF00),
                                borderWidth = 1.dp
                            ),
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (filteredTransactions.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(64.dp), tint = TextSecondary.copy(alpha = 0.2f))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("No transactions found", color = TextSecondary)
                }
            } else {
                val groupedTransactions = groupTransactionsForSearch(filteredTransactions)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    // Summary Card
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 24.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = cardColor)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text("Filtered Summary", color = TextSecondary, fontSize = 14.sp)
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SummaryItem("Income", formatCurrency(totalIncome, currencySymbol), LimeGreen)
                                    SummaryItem("Expense", formatCurrency(totalExpense, currencySymbol), RedBalance)
                                    SummaryItem("Net", formatCurrency(netBalance, currencySymbol), if (netBalance >= 0) LimeGreen else RedBalance)
                                }
                            }
                        }
                    }

                    groupedTransactions.forEach { (dateHeader, txList) ->
                        item {
                            Text(
                                text = dateHeader,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        items(txList) { transaction ->
                            val category = categories.find { it.name == transaction.category }
                            val account = accounts.find { it.id == transaction.accountId }
                            TransactionListItem(
                                transaction = transaction,
                                category = category,
                                account = account,
                                currencySymbol = currencySymbol,
                                isDarkMode = isDarkMode,
                                onClick = { selectedTransaction = transaction }
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(100.dp)) }
                }
            }
        }
    }

    // Filter Bottom Sheet
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF1A1A1A),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color.DarkGray) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filters", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        typeFilter = "All"
                        dateRangeFilter = "All time"
                        amountRangeFilter = "Any amount"
                        categoryFilter = "Show all"
                    }) {
                        Text("Clear all", color = Color(0xFFC6FF00))
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                FilterSection("Type") {
                    val types = listOf("All", "Income", "Expense")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        types.forEach { type ->
                            FilterOptionChip(type, typeFilter == type) { typeFilter = type }
                        }
                    }
                }
                
                FilterSection("Date Range") {
                    val ranges = listOf("All time", "Today", "This Week", "This Month", "This Year")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ranges.forEach { range ->
                            FilterOptionChip(range, dateRangeFilter == range) { dateRangeFilter = range }
                        }
                    }
                }
                
                FilterSection("Amount Range") {
                    val ranges = listOf("Any amount", "Below ₹500", "₹500 - ₹2000", "₹2000 - ₹5000", "Above ₹5000")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ranges.forEach { range ->
                            FilterOptionChip(range, amountRangeFilter == range) { amountRangeFilter = range }
                        }
                    }
                }
                
                FilterSection("Category") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterOptionChip("Show all", categoryFilter == "Show all") { categoryFilter = "Show all" }
                        categories.forEach { cat ->
                            FilterOptionChip("${cat.icon} ${cat.name}", categoryFilter == cat.name) { categoryFilter = cat.name }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC6FF00), contentColor = Color.Black),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Apply Filters", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (selectedTransaction != null) {
        TransactionDetailsDialog(
            transaction = selectedTransaction!!,
            category = categories.find { it.name == selectedTransaction?.category },
            account = accounts.find { it.id == selectedTransaction?.accountId },
            currencySymbol = currencySymbol,
            onDismiss = { selectedTransaction = null },
            onDelete = {
                viewModel.deleteTransaction(it)
                selectedTransaction = null
            },
            onEdit = {
                transactionToEdit = it
                showEditDialog = true
                selectedTransaction = null
            },
            onCopy = {
                viewModel.addTransaction(it.name, it.description, it.amount, it.type, it.category, it.accountId, System.currentTimeMillis().toString())
                selectedTransaction = null
            }
        )
    }

    if (showEditDialog && transactionToEdit != null) {
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = accounts,
            initialType = transactionToEdit!!.type,
            transaction = transactionToEdit,
            onDismiss = { 
                showEditDialog = false
                transactionToEdit = null
            },
            onAdd = { name, description, amount, type, category, accId, date ->
                viewModel.updateTransaction(transactionToEdit!!.copy(
                    name = name, description = description, amount = amount, type = type, category = category, accountId = accId, date = date
                ))
                showEditDialog = false
                transactionToEdit = null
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
fun FilterOptionChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick() },
        color = if (isSelected) Color(0xFFC6FF00).copy(alpha = 0.1f) else Color.Transparent,
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) Color(0xFFC6FF00) else Color.DarkGray)
    ) {
        Text(
            label,
            color = if (isSelected) Color(0xFFC6FF00) else Color.White,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            fontSize = 14.sp
        )
    }
}

@Composable
private fun SummaryItem(label: String, amount: AnnotatedString, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextSecondary, fontSize = 12.sp)
        Text(amount, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

private fun groupTransactionsForSearch(transactions: List<Transaction>): Map<String, List<Transaction>> {
    val grouped = mutableMapOf<String, MutableList<Transaction>>()
    val now = Calendar.getInstance()
    
    val dateFormat = SimpleDateFormat("MMMM dd", Locale.getDefault())
    val dayFormat = SimpleDateFormat("EEEE", Locale.getDefault())

    transactions.forEach { tx ->
        val txTime = tx.date.toLongOrNull() ?: 0L
        val txDate = Calendar.getInstance().apply { timeInMillis = txTime }
        
        val header = when {
            DateUtils.isToday(txTime) -> "TODAY"
            SearchUtils.isYesterday(txTime) -> "YESTERDAY"
            SearchUtils.isSameWeek(txDate, now) -> dayFormat.format(txDate.time).uppercase()
            else -> dateFormat.format(txDate.time).uppercase()
        }
        
        if (!grouped.containsKey(header)) {
            grouped[header] = mutableListOf()
        }
        grouped[header]?.add(tx)
    }
    return grouped
}

@Composable
fun TransactionListItem(
    transaction: Transaction,
    category: com.suhasofficially.vault.data.model.Category?,
    account: com.suhasofficially.vault.data.model.Account?,
    currencySymbol: String,
    isDarkMode: Boolean,
    isVisible: Boolean = true,
    onClick: () -> Unit = {}
) {
    val textColor = if (isDarkMode) Color.White else Color.Black
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (isDarkMode) Color(0xFF252525) else Color(0xFFE0E0E0)),
            contentAlignment = Alignment.Center
        ) {
            Text(category?.icon ?: "❓", fontSize = 20.sp)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                transaction.name,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                "${category?.name ?: "Unknown"} • ${account?.name ?: "Unknown"}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Text(
            text = formatCurrency(transaction.amount, currencySymbol, if (transaction.type == "expense") "-" else "+"),
            style = MaterialTheme.typography.bodyLarge,
            color = if (transaction.type == "expense") RedBalance else LimeGreen,
            fontWeight = FontWeight.Bold
        )
    }
}

object SearchUtils {
    fun isYesterday(time: Long): Boolean {
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val txDate = Calendar.getInstance().apply { timeInMillis = time }
        return yesterday.get(Calendar.YEAR) == txDate.get(Calendar.YEAR) && 
               yesterday.get(Calendar.DAY_OF_YEAR) == txDate.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameWeek(cal1: Calendar, cal2: Calendar): Boolean {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) && 
               cal1.get(Calendar.WEEK_OF_YEAR) == cal2.get(Calendar.WEEK_OF_YEAR)
    }
}
