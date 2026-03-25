package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.GlassCard
import com.suhasofficially.vault.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(viewModel: MainViewModel) {
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())

    var selectedType by remember { mutableStateOf("expense") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "TRANSACTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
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
                .padding(horizontal = 16.dp)
        ) {
            if (transactions.isEmpty()) {
                Text(
                    "No transactions yet", 
                    color = MaterialTheme.colorScheme.onSurfaceVariant, 
                    modifier = Modifier.padding(top = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        TransactionSummaryCard(
                            transactions = transactions,
                            selectedType = selectedType,
                            onTypeChange = { selectedType = it },
                            accentColor = accentColor,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode
                        )
                    }

                    item {
                        Text(
                            "HISTORY",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    items(transactions.sortedByDescending { it.date.toLongOrNull() ?: 0L }) { transaction ->
                        val category = categories.find { it.name == transaction.category }
                        val account = accounts.find { it.id == transaction.accountId }
                        TransactionListItem(transaction, category, account, currencySymbol, isDarkMode)
                    }
                    
                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
fun TransactionSummaryCard(
    transactions: List<Transaction>,
    selectedType: String,
    onTypeChange: (String) -> Unit,
    accentColor: Color,
    currencySymbol: String,
    isDarkMode: Boolean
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
                        "$currencySymbol${formatCurrency(total)}",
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
                        "$currencySymbol${formatCurrency(amount)}",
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
