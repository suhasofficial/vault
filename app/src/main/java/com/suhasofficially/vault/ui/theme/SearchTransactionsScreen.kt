package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.TransactionDetailsDialog
import com.suhasofficially.vault.ui.AddTransactionDialog
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchTransactionsScreen(viewModel: MainViewModel) {
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }
    var sortOrder by remember { mutableStateOf("new-old") }
    
    var showEditDialog by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<Transaction?>(null) }

    val filteredTransactions = remember(transactions, searchQuery, sortOrder) {
        val filtered = if (searchQuery.isEmpty()) {
            transactions
        } else {
            transactions.filter { 
                it.name.contains(searchQuery, ignoreCase = true) || 
                it.description.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
            }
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
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Summary Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SummaryItem("Income", "$currencySymbol${formatCurrency(totalIncome)}", LimeGreen)
                        VerticalDivider(modifier = Modifier.height(40.dp), color = if (isDarkMode) Color.DarkGray else Color.LightGray)
                        SummaryItem("Expense", "$currencySymbol${formatCurrency(totalExpense)}", RedBalance)
                        VerticalDivider(modifier = Modifier.height(40.dp), color = if (isDarkMode) Color.DarkGray else Color.LightGray)
                        SummaryItem("Net Balance", "${if (netBalance < 0) "-" else ""}$currencySymbol${formatCurrency(Math.abs(netBalance))}", if (netBalance >= 0) accentColor else Color(0xFF448AFF))
                    }
                }

                // Transaction Count and Sort
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${filteredTransactions.size} transaction${if (filteredTransactions.size != 1) "s" else ""}",
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                    
                    var showSortMenu by remember { mutableStateOf(false) }
                    Box {
                        Surface(
                            onClick = { showSortMenu = true },
                            shape = RoundedCornerShape(50),
                            color = Color.Transparent,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isDarkMode) Color.DarkGray else Color.LightGray)
                        ) {
                            Text(
                                text = when (sortOrder) {
                                    "new-old" -> "Date (new-old)"
                                    "old-new" -> "Date (old-new)"
                                    "high-low" -> "Amount (high-low)"
                                    "low-high" -> "Amount (low-high)"
                                    else -> "Sort"
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                fontSize = 12.sp,
                                color = textColor
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            containerColor = cardColor
                        ) {
                            DropdownMenuItem(text = { Text("Date (new-old)", color = textColor) }, onClick = { sortOrder = "new-old"; showSortMenu = false })
                            DropdownMenuItem(text = { Text("Date (old-new)", color = textColor) }, onClick = { sortOrder = "old-new"; showSortMenu = false })
                            DropdownMenuItem(text = { Text("Amount (high-low)", color = textColor) }, onClick = { sortOrder = "high-low"; showSortMenu = false })
                            DropdownMenuItem(text = { Text("Amount (low-high)", color = textColor) }, onClick = { sortOrder = "low-high"; showSortMenu = false })
                        }
                    }
                }

                // Transaction List
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredTransactions) { transaction ->
                        val category = categories.find { it.name == transaction.category }
                        val account = accounts.find { it.id == transaction.accountId }
                        Box(modifier = Modifier.clickable { selectedTransaction = transaction }) {
                            TransactionListItem(transaction, category, account, currencySymbol, isDarkMode)
                        }
                    }
                    item { Spacer(modifier = Modifier.height(100.dp)) }
                }
            }

            // Search Bar at the bottom
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                shape = RoundedCornerShape(50),
                color = cardColor,
                shadowElevation = 8.dp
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
                    IconButton(onClick = { /* Open detailed filters */ }) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = TextSecondary)
                    }
                }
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
private fun SummaryItem(label: String, amount: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextSecondary, fontSize = 12.sp)
        Text(amount, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
