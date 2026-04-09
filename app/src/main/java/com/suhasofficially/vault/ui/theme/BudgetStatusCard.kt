package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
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
    onSeeAllClick: () -> Unit
) {
    val limeGreen = Color(0xFFC6FF00)
    val cardBackground = Color(0xFF1A1A1A)
    val borderColor = Color.White.copy(alpha = 0.08f)
    val dividerColor = Color.White.copy(alpha = 0.06f)
    val textSecondary = Color(0xFF9E9E9E)

    val totalBudget = budgets.sumOf { it.limit }
    val totalSpent = transactions.filter { it.type == "expense" }.sumOf { it.amount }
    val totalPercent = if (totalBudget > 0) (totalSpent / totalBudget).toFloat() else 0f
    val isTotalOver = totalBudget > 0 && totalSpent > totalBudget

    val calendar = Calendar.getInstance()
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val currentDay = calendar.get(Calendar.DAY_OF_MONTH)
    val daysLeft = daysInMonth - currentDay

    var animationPlayed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        animationPlayed = true
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "BUDGET STATUS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = limeGreen
            )
            TextButton(
                onClick = onSeeAllClick,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text(
                    "See all →",
                    style = MaterialTheme.typography.labelMedium,
                    color = textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Card container
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardBackground),
            border = BorderStroke(0.5.dp, borderColor)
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
                        tint = limeGreen,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "No budgets set",
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Tap See all to create one →",
                        color = textSecondary,
                        fontSize = 12.sp
                    )
                }
            } else {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Monthly Overview Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val animatedMonthlyPercent by animateFloatAsState(
                            targetValue = if (animationPlayed) totalPercent else 0f,
                            animationSpec = tween(800),
                            label = "monthlyPercent"
                        )

                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { animatedMonthlyPercent.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxSize(),
                                color = if (isTotalOver) Color(0xFFFF3B3B) else limeGreen,
                                strokeWidth = 5.dp,
                                trackColor = Color.White.copy(alpha = 0.08f),
                                strokeCap = StrokeCap.Round
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column {
                            Text(
                                text = "${formatCurrency(totalSpent, currencySymbol)} / ${formatCurrency(totalBudget, currencySymbol)}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "${(totalPercent * 100).roundToInt()}% • $daysLeft days left",
                                color = if (isTotalOver) Color(0xFFFF3B3B) else textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = dividerColor, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(16.dp))

                    // Category Budget Rows
                    val budgetData = budgets.map { budget ->
                        val spent = transactions.filter { it.type == "expense" && it.category == budget.category }.sumOf { it.amount }
                        val percent = if (budget.limit > 0) (spent / budget.limit).toFloat() else 0f
                        BudgetInfo(budget, spent, percent)
                    }.sortedByDescending { it.percent }

                    budgetData.take(3).forEachIndexed { index, info ->
                        CategoryBudgetRow(
                            info = info,
                            categories = categories,
                            currencySymbol = currencySymbol,
                            animationPlayed = animationPlayed
                        )
                        if (index < 2 && index < budgetData.size - 1) {
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    }

                    if (budgetData.size > 3) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            "+ ${budgetData.size - 3} more categories",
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
    animationPlayed: Boolean
) {
    val category = categories.find { it.name == info.budget.category }
    val iconId = category?.icon ?: "miscellaneous"
    val colorHex = category?.color ?: "#C6FF00"
    val categoryColor = try { Color(colorHex.toColorInt()) } catch (e: Exception) { Color(0xFFC6FF00) }
    
    val textSecondary = Color(0xFF9E9E9E)
    val limeGreen = Color(0xFFC6FF00)

    Row(modifier = Modifier.fillMaxWidth()) {
        // Icon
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
            // Row 1: Name and Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = info.budget.category,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                
                val percentInt = (info.percent * 100).roundToInt()
                if (info.percent >= 1f) {
                    Surface(
                        color = Color(0xFFFF3B3B),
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
                        color = Color(0xFFFFA500),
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

            // Row 2: Spent/Limit Text
            val remaining = info.budget.limit - info.spent
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${formatCurrency(info.spent, currencySymbol)} / ${formatCurrency(info.budget.limit, currencySymbol)}",
                    color = textSecondary,
                    fontSize = 12.sp
                )
                if (info.spent <= info.budget.limit) {
                    Text(
                        text = " • ${formatCurrency(remaining, currencySymbol)} left",
                        color = Color(0xFF4CAF50),
                        fontSize = 12.sp
                    )
                } else {
                    Text(
                        text = " • ${formatCurrency(info.spent - info.budget.limit, currencySymbol)} over!",
                        color = Color(0xFFFF3B3B),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 3: Progress Bar
            val animatedPercent by animateFloatAsState(
                targetValue = if (animationPlayed) info.percent else 0f,
                animationSpec = tween(800),
                label = "categoryPercent"
            )

            val barColor = when {
                info.percent > 1f -> Color(0xFFFF3B3B)
                info.percent > 0.8f -> Color(0xFFFF6B35)
                info.percent > 0.5f -> Color(0xFFFFA500)
                else -> limeGreen
            }

            LinearProgressIndicator(
                progress = { animatedPercent.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = barColor,
                trackColor = Color.White.copy(alpha = 0.08f),
                strokeCap = StrokeCap.Round
            )
        }
    }
}
