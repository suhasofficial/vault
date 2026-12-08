package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import java.util.*
import kotlin.math.roundToInt

@Composable
fun BudgetStatusCard(
    budgets: List<Budget>,
    transactions: List<VaultTransaction>,
    categories: List<Category>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onSeeAllClick: () -> Unit,
    hasPlayedAnimation: Boolean = false,
    onAnimationPlayed: () -> Unit = {}
) {
    val cardBackground = if (isDarkMode) VaultSurfaceElevated else Color.White
    val borderColor = if (isDarkMode) VaultBorder else Color.Black.copy(alpha = 0.05f)
    val dividerColor = if (isDarkMode) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f)
    val textPrimary = if (isDarkMode) Color.White else LightTextPrimary
    val textSecondary = if (isDarkMode) Color(0xFF9E9E9E) else LightTextSecondary
    val labelAccent = if (isDarkMode) accentColor else (if (accentColor == LimeGreen) LightAccent else accentColor)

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

    val currentMonthExpenses = transactions.filter {
        val txDate = it.date.toLongOrNull() ?: 0L
        it.type == "expense" && txDate in monthStart..monthEnd
    }

    val totalBudget = budgets.sumOf { it.limit }
    val totalSpent = currentMonthExpenses.sumOf { it.amount }
    val totalPercent = if (totalBudget > 0) (totalSpent / totalBudget).toFloat() else 0f
    val isTotalOver = totalBudget > 0 && totalSpent > totalBudget

    val today = calendar.get(Calendar.DAY_OF_MONTH)
    val maxDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val daysLeft = maxDays - today

    val animateOnThisVisit = remember { !hasPlayedAnimation }
    var animationPlayed by remember { mutableStateOf(hasPlayedAnimation) }
    LaunchedEffect(Unit) {
        animationPlayed = true
        if (animateOnThisVisit) onAnimationPlayed()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.budget_status_label),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = labelAccent
            )
            TextButton(
                onClick = onSeeAllClick,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text(
                    stringResource(R.string.budget_see_all),
                    style = MaterialTheme.typography.labelMedium,
                    color = labelAccent
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = cardBackground),
            border = BorderStroke(1.dp, borderColor)
        ) {
            if (budgets.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                        .clickable { onSeeAllClick() },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.PieChart,
                        contentDescription = null,
                        tint = labelAccent,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.planning_card_budget_no_budgets),
                        color = textPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(R.string.budget_empty_state_subtitle),
                        color = textSecondary,
                        fontSize = 12.sp
                    )
                }
            } else {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val animatedMonthlyPercent by animateFloatAsState(
                            targetValue = if (animationPlayed) totalPercent else 0f,
                            animationSpec = if (animateOnThisVisit) tween(800) else snap(),
                            label = "monthlyPercent"
                        )

                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { animatedMonthlyPercent.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxSize(),
                                color = if (isTotalOver) VaultExpense else labelAccent,
                                strokeWidth = 5.dp,
                                trackColor = borderColor,
                                strokeCap = StrokeCap.Round
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column {
                            Text(
                                text = "${formatCurrency(totalSpent, currencySymbol)} / ${formatCurrency(totalBudget, currencySymbol)}",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "${(totalPercent * 100).roundToInt()}% • ${stringResource(R.string.budget_days_left, daysLeft)}",
                                color = if (isTotalOver) VaultExpense else textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = dividerColor, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(16.dp))

                    val budgetData = budgets.map { budget ->
                        val spent = currentMonthExpenses.filter { it.category == budget.category }.sumOf { it.amount }
                        val percent = if (budget.limit > 0) (spent / budget.limit).toFloat() else 0f
                        BudgetInfo(budget, spent, percent)
                    }.sortedByDescending { it.percent }

                    budgetData.take(3).forEachIndexed { index, info ->
                        CategoryBudgetRow(
                            info = info,
                            categories = categories,
                            currencySymbol = currencySymbol,
                            animationPlayed = animationPlayed,
                            animateOnThisVisit = animateOnThisVisit,
                            accentColor = labelAccent,
                            isDarkMode = isDarkMode
                        )
                        if (index < 2 && index < budgetData.size - 1) {
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    }

                    if (budgetData.size > 3) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            stringResource(R.string.budget_more_categories, budgetData.size - 3),
                            color = textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

private data class BudgetInfo(
    val budget: Budget,
    val spent: Double,
    val percent: Float
)

@Composable
private fun CategoryBudgetRow(
    info: BudgetInfo,
    categories: List<Category>,
    currencySymbol: String,
    animationPlayed: Boolean,
    animateOnThisVisit: Boolean,
    accentColor: Color,
    isDarkMode: Boolean
) {
    val category = categories.find { it.name == info.budget.category }
    val iconId = category?.icon ?: "miscellaneous"
    val colorHex = category?.color ?: "#C6FF00"
    val categoryColor = try { Color(colorHex.toColorInt()) } catch (e: Exception) { accentColor }
    
    val textPrimary = if (isDarkMode) Color.White else LightTextPrimary
    val textSecondary = if (isDarkMode) Color(0xFF9E9E9E) else LightTextSecondary
    val trackColor = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)

    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(categoryColor.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = IconMapper.getIconById(iconId),
                contentDescription = null,
                tint = categoryColor,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = info.budget.category,
                    color = textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                
                val percentInt = (info.percent * 100).roundToInt()
                if (info.percent >= 1f) {
                    Surface(
                        color = VaultExpense,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            text = "$percentInt%",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else if (info.percent >= 0.8f) {
                    Surface(
                        color = VaultWarningAmber,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            text = "$percentInt%",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Text(
                        text = "$percentInt%",
                        color = textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            val remaining = info.budget.limit - info.spent
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${formatCurrency(info.spent, currencySymbol)} / ${formatCurrency(info.budget.limit, currencySymbol)}",
                    color = textSecondary,
                    fontSize = 12.sp
                )
                if (info.spent <= info.budget.limit) {
                    Text(
                        text = stringResource(R.string.budget_left_prefix, formatCurrency(remaining, currencySymbol)),
                        color = accentColor,
                        fontSize = 12.sp
                    )
                } else {
                    Text(
                        text = stringResource(R.string.budget_over_prefix, formatCurrency(info.spent - info.budget.limit, currencySymbol)),
                        color = VaultExpense,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val animatedPercent by animateFloatAsState(
                targetValue = if (animationPlayed) info.percent else 0f,
                animationSpec = if (animateOnThisVisit) tween(800) else snap(),
                label = "categoryPercent"
            )

            val barColor = when {
                info.percent > 1f -> VaultExpense
                info.percent > 0.8f -> VaultWarningAmber
                info.percent > 0.5f -> VaultWarningAmber
                else -> accentColor
            }

            LinearProgressIndicator(
                progress = { animatedPercent.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = barColor,
                trackColor = trackColor,
                strokeCap = StrokeCap.Round
            )
        }
    }
}
