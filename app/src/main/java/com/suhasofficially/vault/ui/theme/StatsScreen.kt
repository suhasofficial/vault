package com.suhasofficially.vault.ui.theme

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category as ModelCategory
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.TransactionDetailBottomSheet
import com.suhasofficially.vault.ui.EditTransactionBottomSheet
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

val CategoryPalette = listOf(
    Color(0xFFC6FF00), Color(0xFFFF5252), Color(0xFF448AFF),
    Color(0xFFFFD740), Color(0xFFE040FB), Color(0xFF18FFFF),
    Color(0xFFFF9800), Color(0xFF4CAF50), Color(0xFF00BCD4),
    Color(0xFFE91E63), Color(0xFF9C27B0), Color(0xFF673AB7)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(viewModel: MainViewModel) {
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList<ModelCategory>())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())

    var showReport by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf("expense") }
    
    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showEditTxSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }

    val pagerState = rememberPagerState(pageCount = { accounts.size })
    val selectedAccount = if (accounts.isNotEmpty()) accounts[pagerState.currentPage] else null

    val textColor = if (isDarkMode) Color.White else Color.Black

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            "ACCOUNTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDarkMode) Color(0xFFC6FF00) else Color.Black,
                            letterSpacing = 2.sp
                        )
                    },
                    actions = {
                        IconButton(onClick = { viewModel.toggleBalanceVisibility() }) {
                            Icon(
                                imageVector = if (isBalanceVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle Visibility",
                                tint = textColor.copy(alpha = 0.6f)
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
                                    pageSpacing = 16.dp,
                                    contentPadding = PaddingValues(horizontal = 0.dp)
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
                                
                                Spacer(modifier = Modifier.height(16.dp))
                                
                                // Page Indicators
                                Row(
                                    modifier = Modifier.padding(bottom = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    repeat(accounts.size) { iteration ->
                                        val color = if (pagerState.currentPage == iteration) (if (isDarkMode) Color(0xFFC6FF00) else Color.Black) else (if (isDarkMode) Color(0xFF262626) else Color.LightGray)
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
                                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    TransactionSummaryCard(
                                        transactions = accountTransactions,
                                        categories = categories,
                                        selectedType = selectedType,
                                        onTypeChange = { selectedType = it },
                                        accentColor = accentColor,
                                        currencySymbol = currencySymbol,
                                        isDarkMode = isDarkMode,
                                        isVisible = isBalanceVisible
                                    )
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }
                        }

                        item {
                            Text(
                                "Recent transactions",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isDarkMode) Color(0xFFC6FF00) else Color.Black,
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
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            val groupedTransactions = groupTransactionsByDateStats(filteredTransactions)
                            
                            groupedTransactions.forEach { (dateHeader, transactionsInGroup) ->
                                item {
                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        DateHeader(label = dateHeader, color = if (isDarkMode) Color(0xFFC6FF00) else Color.Black)
                                    }
                                }
                                items(transactionsInGroup) { transaction ->
                                    val category = categories.find { it.name == transaction.category }
                                    val account = accounts.find { it.id == transaction.accountId }
                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        TransactionListItem(
                                            transaction = transaction, 
                                            category = category, 
                                            account = account, 
                                            currencySymbol = currencySymbol, 
                                            isDarkMode = isDarkMode, 
                                            isVisible = isBalanceVisible,
                                            onClick = { selectedTransaction = transaction }
                                        )
                                    }
                                }
                            }
                        }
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
                currencySymbol = currencySymbol,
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
                    showEditTxSheet = false
                    transactionToEdit = null
                }
            )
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
        Color(0xFF3F51B5)
    }
    
    val textColor = if (isDarkMode) Color.White else Color.Black

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clickable { onClick() },
        isDarkMode = isDarkMode,
        tintColor = accountColor,
        padding = 24.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = account.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f),
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Account Icon
                AccountIcon(
                    iconId = account.icon,
                    size = 40.dp,
                    backgroundColor = if (isDarkMode) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.05f),
                    tint = textColor
                )
            }

            Text(
                text = account.accountNumber?.chunked(4)?.joinToString(" ") ?: "•••• •••• •••• ••••",
                style = MaterialTheme.typography.headlineSmall,
                color = textColor,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Medium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "Total Balance",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f)
                    )
                    Text(
                        text = formatCurrency(account.balance, currencySymbol, isVisible = isVisible),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Income ${formatCurrency(totalIncome, currencySymbol, isVisible = isVisible)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor,
                        fontWeight = FontWeight.Light
                    )
                    Text(
                        text = "Expense ${formatCurrency(totalExpense, currencySymbol, isVisible = isVisible)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor,
                        fontWeight = FontWeight.Light
                    )
                }
            }
        }
    }
}

private fun groupTransactionsByDateStats(transactions: List<VaultTransaction>): Map<String, List<VaultTransaction>> {
    val grouped = mutableMapOf<String, MutableList<VaultTransaction>>()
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
    transactions: List<VaultTransaction>,
    categories: List<ModelCategory>,
    selectedType: String,
    onTypeChange: (String) -> Unit,
    accentColor: Color,
    currencySymbol: String,
    isDarkMode: Boolean,
    isVisible: Boolean = true
) {
    val filteredTransactions = transactions.filter { it.type == selectedType }
    val totalAmount = filteredTransactions.sumOf { it.amount }
    
    val categoryTotals = filteredTransactions
        .groupBy { it.category }
        .mapValues { it.value.sumOf { tx -> tx.amount } }
        .toList()
        .sortedByDescending { it.second }
        
    val textColor = if (isDarkMode) Color.White else Color.Black
    val barBgColor = if (isDarkMode) Color(0xFF262626) else Color.Black.copy(alpha = 0.05f)

    GlassCard(isDarkMode = isDarkMode, padding = 16.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barBgColor, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TabButton(
                    label = "EXPENSES",
                    isSelected = selectedType == "expense",
                    activeColor = Color(0xFFE57373),
                    isDarkMode = isDarkMode,
                    modifier = Modifier.weight(1f),
                    onClick = { onTypeChange("expense") }
                )
                TabButton(
                    label = "INCOME",
                    isSelected = selectedType == "income",
                    activeColor = Color(0xFF81C784),
                    isDarkMode = isDarkMode,
                    modifier = Modifier.weight(1f),
                    onClick = { onTypeChange("income") }
                )
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Donut Chart
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(240.dp)) {
                Canvas(modifier = Modifier.size(200.dp)) {
                    if (totalAmount > 0) {
                        var startAngle = -90f
                        categoryTotals.forEachIndexed { index, (catName, amount) ->
                            val cat = categories.find { it.name == catName }
                            val color = try { 
                                val catColor = cat?.color
                                if (catColor != null && catColor != "#757575") {
                                    Color(catColor.toColorInt())
                                } else {
                                    CategoryPalette[index % CategoryPalette.size]
                                }
                            } catch(e: Exception) { 
                                CategoryPalette[index % CategoryPalette.size] 
                            }
                            
                            val sweepAngle = (amount / totalAmount * 360f).toFloat()
                            drawArc(
                                color = color,
                                startAngle = startAngle,
                                sweepAngle = sweepAngle,
                                useCenter = false,
                                style = Stroke(width = 30.dp.toPx(), cap = StrokeCap.Round)
                            )
                            startAngle += sweepAngle
                        }
                    } else {
                        drawArc(
                            color = if (isDarkMode) Color.Gray.copy(alpha = 0.2f) else Color.Gray.copy(alpha = 0.5f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 30.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (selectedType == "expense") "Spent" else "Earned",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f)
                    )
                    Text(
                        text = formatCurrency(totalAmount, currencySymbol, isVisible = isVisible),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Legend
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                categoryTotals.forEachIndexed { index, (catName, amount) ->
                    val cat = categories.find { it.name == catName }
                    val color = try { 
                        val catColor = cat?.color
                        if (catColor != null && catColor != "#757575") {
                            Color(catColor.toColorInt())
                        } else {
                            CategoryPalette[index % CategoryPalette.size]
                        }
                    } catch(e: Exception) { 
                        CategoryPalette[index % CategoryPalette.size] 
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryIcon(
                                iconId = cat?.icon ?: "miscellaneous",
                                categoryColor = cat?.color,
                                size = 40.dp,
                                backgroundColors = if (isDarkMode) Color(0xFF262626) else Color.Black.copy(alpha = 0.05f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(catName, color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            text = formatCurrency(amount, currencySymbol, isVisible = isVisible),
                            color = textColor,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TabButton(
    label: String,
    isSelected: Boolean,
    activeColor: Color,
    isDarkMode: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) activeColor.copy(alpha = 0.2f) else Color.Transparent
    val contentColor = if (isSelected) activeColor else (if (isDarkMode) Color.White.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.4f))
    
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )
    }
}
