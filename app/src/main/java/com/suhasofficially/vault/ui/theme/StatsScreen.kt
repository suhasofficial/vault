package com.suhasofficially.vault.ui.theme

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.GlassCard
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(viewModel: MainViewModel) {
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()

    var showReport by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf("expense") }

    val pagerState = rememberPagerState(pageCount = { accounts.size })
    val selectedAccount = if (accounts.isNotEmpty()) accounts[pagerState.currentPage] else null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "ACCOUNTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleBalanceVisibility() }) {
                        Icon(
                            imageVector = if (isBalanceVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Toggle Visibility",
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                windowInsets = WindowInsets(top = 0.dp)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (accounts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No accounts found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxWidth(),
                                pageSpacing = 16.dp
                            ) { page ->
                                val account = accounts[page]
                                val accountTransactions = transactions.filter { it.accountId == account.id }
                                val income = accountTransactions.filter { it.type == "income" }.sumOf { it.amount }
                                val expense = accountTransactions.filter { it.type == "expense" }.sumOf { it.amount }
                                
                                AccountSlidingCard(
                                    account = account,
                                    isDarkMode = isDarkMode,
                                    currencySymbol = currencySymbol,
                                    totalIncome = income,
                                    totalExpense = expense,
                                    isVisible = isBalanceVisible,
                                    onClick = { showReport = !showReport }
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Page Indicators
                            Row(
                                modifier = Modifier.padding(bottom = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                repeat(accounts.size) { iteration ->
                                    val color = if (pagerState.currentPage == iteration) accentColor else accentColor.copy(alpha = 0.3f)
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        AnimatedVisibility(visible = showReport) {
                            val accountTransactions = transactions.filter { it.accountId == selectedAccount?.id }
                            if (accountTransactions.isNotEmpty()) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    TransactionSummaryCard(
                                        transactions = accountTransactions,
                                        selectedType = selectedType,
                                        onTypeChange = { selectedType = it },
                                        accentColor = accentColor,
                                        currencySymbol = currencySymbol,
                                        isDarkMode = isDarkMode,
                                        isVisible = isBalanceVisible
                                    )
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            } else {
                                Text(
                                    "No data for this account",
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            "Recent transactions",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val filteredTransactions = transactions
                        .filter { it.accountId == selectedAccount?.id }
                        .sortedByDescending { it.date.toLongOrNull() ?: 0L }

                    if (filteredTransactions.isEmpty()) {
                        item {
                            Text(
                                "No transactions for this account",
                                modifier = Modifier.padding(16.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        // Date grouping logic added here
                        val groupedTransactions = groupTransactionsByDateStats(filteredTransactions)
                        
                        groupedTransactions.forEach { (dateHeader, transactionsInGroup) ->
                            item {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    DateHeader(dateHeader, Color(0xFFC6FF00))
                                }
                            }
                            items(transactionsInGroup) { transaction ->
                                val category = categories.find { it.name == transaction.category }
                                val account = accounts.find { it.id == transaction.accountId }
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    TransactionListItem(transaction, category, account, currencySymbol, isDarkMode, isVisible = isBalanceVisible)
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
fun AccountSlidingCard(
    account: Account,
    isDarkMode: Boolean,
    currencySymbol: String,
    totalIncome: Double,
    totalExpense: Double,
    isVisible: Boolean,
    onClick: () -> Unit
) {
    val accountColor = try {
        Color(account.color.toColorInt())
    } catch (e: Exception) {
        MaterialTheme.colorScheme.primary
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clickable { onClick() },
        isDarkMode = isDarkMode,
        tintColor = accountColor
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        account.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        account.type,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
                Text(account.icon, fontSize = 32.sp)
            }

            Column {
                Text(
                    "BALANCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.6f),
                    letterSpacing = 1.sp
                )
                Text(
                    formatCurrency(account.balance, currencySymbol, isVisible = isVisible),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).background(Color(0xFFC6FF00), CircleShape))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("INCOME", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f))
                    }
                    Text(
                        formatCurrency(totalIncome, currencySymbol, isVisible = isVisible),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("EXPENSE", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f))
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(modifier = Modifier.size(8.dp).background(Color(0xFFFF5252), CircleShape))
                    }
                    Text(
                        formatCurrency(totalExpense, currencySymbol, isVisible = isVisible),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

private fun groupTransactionsByDateStats(transactions: List<Transaction>): Map<String, List<Transaction>> {
    val grouped = mutableMapOf<String, MutableList<Transaction>>()
    val now = Calendar.getInstance()
    
    val dateFormat = SimpleDateFormat("MMMM dd", Locale.getDefault())
    val dayFormat = SimpleDateFormat("EEEE", Locale.getDefault())

    transactions.forEach { tx ->
        val txTime = tx.date.toLongOrNull() ?: 0L
        val txDate = Calendar.getInstance().apply { timeInMillis = txTime }
        
        val header = when {
            DateUtils.isToday(txTime) -> "TODAY"
            isYesterdayStats(txTime) -> "YESTERDAY"
            isSameWeekStats(txDate, now) -> dayFormat.format(txDate.time).uppercase()
            else -> dateFormat.format(txDate.time).uppercase()
        }
        
        if (!grouped.containsKey(header)) {
            grouped[header] = mutableListOf()
        }
        grouped[header]?.add(tx)
    }
    return grouped
}

private fun isYesterdayStats(time: Long): Boolean {
    return DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS)
}

private fun isSameWeekStats(cal1: Calendar, cal2: Calendar): Boolean {
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
           cal1.get(Calendar.WEEK_OF_YEAR) == cal2.get(Calendar.WEEK_OF_YEAR)
}

@Composable
fun TransactionSummaryCard(
    transactions: List<Transaction>,
    selectedType: String,
    onTypeChange: (String) -> Unit,
    accentColor: Color,
    currencySymbol: String,
    isDarkMode: Boolean,
    isVisible: Boolean = true
) {
    val totalIncome = transactions.filter { it.type == "income" }.sumOf { it.amount }
    val totalExpense = transactions.filter { it.type == "expense" }.sumOf { it.amount }
    val textColor = MaterialTheme.colorScheme.onSurface

    GlassCard(isDarkMode = isDarkMode) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TabButton(
                    label = "EXPENSES",
                    isSelected = selectedType == "expense",
                    activeColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                    onClick = { onTypeChange("expense") }
                )
                TabButton(
                    label = "INCOME",
                    isSelected = selectedType == "income",
                    activeColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                    onClick = { onTypeChange("income") }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Pie Chart Data Calculation
            val filteredTransactions = transactions.filter { it.type == selectedType }
            val categoryTotals = filteredTransactions.groupBy { it.category }
                .mapValues { entry -> entry.value.sumOf { it.amount } }
            
            val total = if (selectedType == "expense") totalExpense else totalIncome

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
                if (total > 0) {
                    DonutChart(categoryTotals, total)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(8.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), CircleShape)
                    )
                }
                
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (selectedType == "expense") "Spent" else "Earned",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.5f)
                    )
                    Text(
                        formatCurrency(total, currencySymbol, isVisible = isVisible),
                        style = MaterialTheme.typography.titleLarge,
                        color = textColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Legend
            categoryTotals.entries.sortedByDescending { it.value }.take(4).forEach { (category, amount) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(getCategoryColor(category), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(category, color = textColor.copy(alpha = 0.7f), fontSize = 14.sp)
                    }
                    Text(
                        formatCurrency(amount, currencySymbol, isVisible = isVisible),
                        color = textColor,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun DonutChart(categoryTotals: Map<String, Double>, total: Double) {
    var startAngle = 270f
    
    Canvas(modifier = Modifier.fillMaxSize()) {
        categoryTotals.forEach { (category, amount) ->
            val sweepAngle = (amount.toFloat() / total.toFloat()) * 360f
            drawArc(
                color = getCategoryColor(category),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                style = Stroke(width = 25.dp.toPx())
            )
            startAngle += sweepAngle
        }
    }
}

@Composable
fun TabButton(
    label: String,
    isSelected: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) activeColor.copy(alpha = 0.2f) else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isSelected) activeColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

fun getCategoryColor(category: String): Color {
    // Deterministic color based on name string
    val colors = listOf(
        Color(0xFF81C784), Color(0xFF64B5F6), Color(0xFFFFD54F),
        Color(0xFFBA68C8), Color(0xFFFF8A65), Color(0xFF4DB6AC),
        Color(0xFFAED581), Color(0xFF9575CD), Color(0xFF4DD0E1)
    )
    val index = Math.abs(category.hashCode()) % colors.size
    return colors[index]
}
