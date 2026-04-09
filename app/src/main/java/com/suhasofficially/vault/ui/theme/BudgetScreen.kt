package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.*
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(viewModel: MainViewModel, onBack: () -> Unit = {}) {
    val budgets by viewModel.budgets.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }

    val backgroundColor = if (isDarkMode) Black else LightBg
    val cardColor = if (isDarkMode) CardGrey else Color.White
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val currentAccent = if (!isDarkMode && accentColor == LimeGreen) LightAccent else accentColor

    val calendar = Calendar.getInstance()
    val currentYear = calendar.get(Calendar.YEAR)
    val currentMonth = calendar.get(Calendar.MONTH)
    
    val monthStart = Calendar.getInstance().apply {
        set(currentYear, currentMonth, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    
    val monthEnd = Calendar.getInstance().apply {
        set(currentYear, currentMonth, getActualMaximum(Calendar.DAY_OF_MONTH), 23, 59, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "BUDGET",
                        style = MaterialTheme.typography.labelSmall,
                        color = currentAccent,
                        letterSpacing = 2.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = textColor
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = backgroundColor
                ),
                windowInsets = WindowInsets(top = 0.dp)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = currentAccent,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.padding(bottom = 16.dp, end = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Budget")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "MONTHLY LIMITS",
                style = MaterialTheme.typography.labelSmall,
                color = currentAccent
            )
            Text(
                "Track your spending",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            )
            Spacer(modifier = Modifier.height(24.dp))

            val totalBudget = budgets.sumOf { it.limit }
            val currentMonthTransactions = transactions.filter {
                val txDate = it.date.toLongOrNull() ?: 0L
                it.type == "expense" && txDate in monthStart..monthEnd
            }
            val totalSpent = currentMonthTransactions.sumOf { it.amount }
            val totalPercent = if (totalBudget > 0) (totalSpent / totalBudget).toFloat() else 0f
            val isTotalOver = totalBudget > 0 && totalSpent >= totalBudget

            val today = calendar.get(Calendar.DAY_OF_MONTH)
            val maxDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
            val daysLeft = maxDays - today
            
            val animatedTotalPercent by animateFloatAsState(
                targetValue = totalPercent.coerceIn(0f, 1f),
                animationSpec = tween(durationMillis = 1000),
                label = "totalBudgetProgress"
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!isDarkMode) Modifier.shadow(2.dp, RoundedCornerShape(16.dp)) else Modifier),
                colors = CardDefaults.cardColors(containerColor = cardColor),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(90.dp)
                    ) {
                        Canvas(modifier = Modifier.size(90.dp)) {
                            drawArc(
                                color = if (isDarkMode) Color.DarkGray else Color.LightGray.copy(alpha = 0.3f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = if (isTotalOver) (if (isDarkMode) Color.Red else LightExpense) else currentAccent,
                                startAngle = -90f,
                                sweepAngle = (animatedTotalPercent * 360f),
                                useCenter = false,
                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${(totalPercent * 100).roundToInt()}%",
                            color = if (isTotalOver) (if (isDarkMode) Color.Red else LightExpense) else textColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(24.dp))

                    Column {
                        Text("Monthly total", color = if (isDarkMode) TextSecondary else LightTextSecondary, fontSize = 14.sp)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = formatCurrency(totalSpent, currencySymbol),
                                color = if (isTotalOver) (if (isDarkMode) Color.Red else LightExpense) else textColor,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "of ${formatCurrency(totalBudget, currencySymbol)}",
                            color = if (isDarkMode) TextSecondary else LightTextSecondary,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$daysLeft days left",
                            color = if (isTotalOver) (if (isDarkMode) Color.Red else LightExpense) else currentAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(budgets) { budget ->
                    val categorySpent = currentMonthTransactions
                        .filter { it.category == budget.category }
                        .sumOf { it.amount }
                    
                    val percent = if (budget.limit > 0) (categorySpent / budget.limit).toFloat() else 0f
                    val isOver = budget.limit > 0 && categorySpent >= budget.limit
                    
                    val animatedPercent by animateFloatAsState(
                        targetValue = percent.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 1000),
                        label = "categoryBudgetProgress"
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (!isDarkMode) Modifier.shadow(2.dp, RoundedCornerShape(16.dp)) else Modifier),
                        colors = CardDefaults.cardColors(containerColor = cardColor),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val cat = categories.find { it.name == budget.category }
                                    CategoryIcon(
                                        iconId = cat?.icon ?: "miscellaneous",
                                        categoryColor = cat?.color,
                                        size = 32.dp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(budget.category, color = textColor, fontWeight = FontWeight.Medium)
                                }
                                
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = (if (isOver) (if (isDarkMode) Color.Red else LightExpense) else currentAccent).copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            if (isOver) "OVER" else "${(percent * 100).roundToInt()}% used",
                                            color = if (isOver) (if (isDarkMode) Color.Red else LightExpense) else currentAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteBudget(budget) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = if (isDarkMode) TextSecondary else LightTextTertiary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { animatedPercent },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (isOver) (if (isDarkMode) Color.Red else LightExpense) else currentAccent,
                                trackColor = if (isDarkMode) Color.DarkGray else Color.LightGray.copy(alpha = 0.3f),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = buildAnnotatedString {
                                    append(formatCurrency(categorySpent, currencySymbol))
                                    append(" spent  •  ")
                                    append(formatCurrency(budget.limit, currencySymbol))
                                    append(" limit  •  ")
                                    append(formatCurrency((budget.limit - categorySpent).coerceAtLeast(0.0), currencySymbol))
                                    append(" left")
                                },
                                color = if (isDarkMode) TextSecondary else LightTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var selectedCategory by remember { mutableStateOf("") }
        var limit by remember { mutableStateOf("") }
        
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = cardColor,
            title = { Text("New Budget", color = textColor) },
            text = {
                Column {
                    Text("CATEGORY", color = if (isDarkMode) TextSecondary else LightTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    val expenseCategories = categories.filter { it.type == "expense" }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        expenseCategories.forEach { cat ->
                            val isSelected = selectedCategory == cat.name
                            Surface(
                                modifier = Modifier.clickable { selectedCategory = cat.name },
                                color = if (isSelected) currentAccent.copy(alpha = 0.15f) else if (isDarkMode) Color.Transparent else Color(0xFFF5F5F5),
                                shape = RoundedCornerShape(8.dp),
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, currentAccent) else null
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CategoryIcon(
                                        iconId = cat.icon,
                                        categoryColor = cat.color,
                                        size = 24.dp,
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(cat.name, color = if (isSelected) currentAccent else textColor, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("MONTHLY LIMIT ($currencySymbol)", color = if (isDarkMode) TextSecondary else LightTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = limit,
                        onValueChange = { limit = it },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = currentAccent,
                            unfocusedBorderColor = Color.Gray,
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedCategory.isNotEmpty() && limit.isNotEmpty()) {
                            viewModel.addBudget(selectedCategory, limit.toDoubleOrNull() ?: 0.0)
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = currentAccent, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Set Budget", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
