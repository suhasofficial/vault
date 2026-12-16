package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.calculateBudgetSummary
import com.suhasofficially.vault.ui.getBudgetCycleInfo
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.*
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(viewModel: MainViewModel, onBack: () -> Unit = {}) {
    val budgets by viewModel.budgets.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyAsList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val monthlyBudget by viewModel.monthlyBudget.collectAsState()
    val rawMonthlyBudget by viewModel.rawMonthlyBudget.collectAsState()
    val budgetCycleStartDay by viewModel.budgetCycleStartDay.collectAsState()

    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()

    var showLimitsSheet by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var budgetToEdit by remember { mutableStateOf<Budget?>(null) }
    var budgetToDelete by remember { mutableStateOf<Budget?>(null) }

    val backgroundColor = if (isDarkMode) Black else LightBg
    val currentAccent = if (!isDarkMode && accentColor == LimeGreen) LightAccent else accentColor
    val textColor = if (isDarkMode) Color.White else LightTextPrimary

    val summary = calculateBudgetSummary(rawMonthlyBudget, budgets, transactions, budgetCycleStartDay)
    val totalBudget = summary.totalBudget
    val totalSpent = summary.totalSpent
    val totalPercent = summary.percentUsed
    val isTotalOver = summary.isOver
    val daysLeft = summary.daysRemaining

    val cycleInfo = getBudgetCycleInfo(budgetCycleStartDay)
    val currentMonthTransactions = transactions.filter {
        val txDate = it.date.toLongOrNull() ?: 0L
        it.type == "expense" && txDate in cycleInfo.startMillis..cycleInfo.endMillis
    }

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(R.string.budget_appbar_title),
                        style = ScreenTitle,
                        color = textColor
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = textColor
                        )
                    }
                },
                actions = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showLimitsSheet = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Adjust Limits", tint = currentAccent)
                        }
                        IconButton(
                            onClick = { budgetToEdit = null; showAddDialog = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.budget_add_cd), tint = currentAccent)
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = backgroundColor
                ),
                windowInsets = WindowInsets(top = 0.dp)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            PlanningPageHeader(
                label = stringResource(R.string.budget_header_label),
                title = stringResource(R.string.budget_header_title),
                isDarkMode = isDarkMode
            )
            Spacer(modifier = Modifier.height(24.dp))

            val animatedTotalPercent by animateFloatAsState(
                targetValue = totalPercent.coerceIn(0f, 1f),
                animationSpec = tween(durationMillis = 1000),
                label = "totalBudgetProgress"
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = PlanningCardStyle.cardElevation(isDarkMode),
                        shape = PlanningCardStyle.cardShape
                    ),
                colors = CardDefaults.cardColors(containerColor = PlanningCardStyle.cardBackground(isDarkMode)),
                shape = PlanningCardStyle.cardShape,
                border = BorderStroke(PlanningCardStyle.cardBorderWidth, PlanningCardStyle.cardBorderColor(isDarkMode))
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
                        Text(stringResource(R.string.budget_monthly_total), color = if (isDarkMode) TextSecondary else LightTextSecondary, fontSize = 14.sp)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = formatCurrency(totalSpent, currencySymbol),
                                color = if (isTotalOver) (if (isDarkMode) Color.Red else LightExpense) else textColor,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = stringResource(R.string.budget_of_total, formatCurrency(totalBudget, currencySymbol)),
                            color = if (isDarkMode) TextSecondary else LightTextSecondary,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.budget_days_left, daysLeft),
                            color = if (isTotalOver) (if (isDarkMode) Color.Red else LightExpense) else currentAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 120.dp)
            ) {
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
                            .shadow(
                                elevation = PlanningCardStyle.cardElevation(isDarkMode),
                                shape = PlanningCardStyle.cardShape
                            ),
                        colors = CardDefaults.cardColors(containerColor = PlanningCardStyle.cardBackground(isDarkMode)),
                        shape = PlanningCardStyle.cardShape,
                        border = BorderStroke(PlanningCardStyle.cardBorderWidth, PlanningCardStyle.cardBorderColor(isDarkMode))
                    ) {
                        Column(modifier = Modifier.padding(PlanningCardStyle.cardPadding)) {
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
                                        size = PlanningCardStyle.iconCircleSize,
                                    )
                                    Spacer(modifier = Modifier.width(PlanningCardStyle.cardInternalSpacing))
                                    Text(
                                        text = budget.category,
                                        color = PlanningCardStyle.cardTitleColor(isDarkMode),
                                        fontSize = PlanningCardStyle.cardTitleSize,
                                        fontWeight = PlanningCardStyle.cardTitleWeight
                                    )
                                }
                                
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = (if (isOver) (if (isDarkMode) Color.Red else LightExpense) else currentAccent).copy(alpha = 0.1f),
                                        shape = PlanningCardStyle.badgeShape
                                    ) {
                                        Text(
                                            text = if (isOver) stringResource(R.string.budget_over) else stringResource(R.string.budget_used_percent, (percent * 100).roundToInt()),
                                            color = if (isOver) (if (isDarkMode) Color.Red else LightExpense) else currentAccent,
                                            modifier = Modifier.padding(horizontal = PlanningCardStyle.badgePaddingH, vertical = PlanningCardStyle.badgePaddingV),
                                            fontSize = PlanningCardStyle.badgeTextSize,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(onClick = { 
                                        budgetToEdit = budget
                                        showAddDialog = true 
                                    }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.common_edit), modifier = Modifier.size(18.dp), tint = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                                    }
                                    IconButton(onClick = { budgetToDelete = budget }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.common_delete), modifier = Modifier.size(18.dp), tint = Color.Red.copy(alpha = 0.7f))
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            Text(
                                text = stringResource(
                                    R.string.budget_spent_limit_left,
                                    formatCurrency(categorySpent, currencySymbol),
                                    formatCurrency(budget.limit, currencySymbol),
                                    formatCurrency((budget.limit - categorySpent).coerceAtLeast(0.0), currencySymbol)
                                ),
                                color = PlanningCardStyle.cardSubtitleColor(isDarkMode),
                                fontSize = PlanningCardStyle.cardSubtitleSize,
                                modifier = Modifier.padding(start = 46.dp) // Indented: 36 (icon) + 10 (spacing)
                            )
                            
                            Spacer(modifier = Modifier.height(PlanningCardStyle.cardInternalSpacing))
                            
                            LinearProgressIndicator(
                                progress = { animatedPercent },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PlanningCardStyle.progressBarHeight)
                                    .clip(PlanningCardStyle.progressBarRadius),
                                color = if (isOver) (if (isDarkMode) Color.Red else LightExpense) else currentAccent,
                                trackColor = PlanningCardStyle.progressBarTrack(isDarkMode),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLimitsSheet) {
        SetBudgetLimitsBottomSheet(
            viewModel = viewModel,
            monthlyBudget = monthlyBudget,
            budgets = budgets,
            currencySymbol = currencySymbol,
            onDismiss = { showLimitsSheet = false },
            onOpenCategoryBudgets = { 
                showLimitsSheet = false
                budgetToEdit = null
                showAddDialog = true
            }
        )
    }

    if (showAddDialog) {
        val initialCat = budgetToEdit?.let { b -> categories.find { it.name == b.category } }
        CategoryBudgetsBottomSheet(
            viewModel = viewModel,
            categories = categories,
            budgets = budgets,
            currencySymbol = currencySymbol,
            onDismiss = {
                showAddDialog = false
                budgetToEdit = null
            },
            initialCategory = initialCat
        )
    }

    if (budgetToDelete != null) {
        AlertDialog(
            onDismissRequest = { budgetToDelete = null },
            title = { Text(stringResource(R.string.budget_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.budget_delete_msg, budgetToDelete?.category ?: "")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        budgetToDelete?.let { viewModel.deleteBudget(it) }
                        budgetToDelete = null
                    }
                ) {
                    Text(stringResource(R.string.common_delete), color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { budgetToDelete = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
            titleContentColor = if (isDarkMode) Color.White else Color.Black,
            textContentColor = if (isDarkMode) Color.LightGray else Color.DarkGray
        )
    }
}

private fun <T> emptyAsList(): List<T> = emptyList()
