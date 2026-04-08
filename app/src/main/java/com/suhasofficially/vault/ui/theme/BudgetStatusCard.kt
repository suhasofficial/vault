package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import kotlin.math.roundToInt

@Composable
fun BudgetStatusCard(
    budgets: List<Budget>,
    transactions: List<VaultTransaction>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onSeeAllClick: () -> Unit
) {
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val cardColor = if (isDarkMode) CardGrey else Color.White
    val sectionHeaderColor = if (isDarkMode) LimeGreen else LightAccent
    
    val totalBudget = budgets.sumOf { it.limit }
    val totalSpent = transactions.filter { it.type == "expense" }.sumOf { it.amount }
    val totalPercent = if (totalBudget > 0) (totalSpent / totalBudget).toFloat() else 0f
    val isTotalOver = totalBudget > 0 && totalSpent > totalBudget

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "BUDGET STATUS",
                style = MaterialTheme.typography.labelSmall,
                color = sectionHeaderColor,
                letterSpacing = 1.sp
            )
            TextButton(onClick = onSeeAllClick) {
                Text("See all →", color = sectionHeaderColor, style = MaterialTheme.typography.labelMedium)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = cardColor),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (budgets.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSeeAllClick() }
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No budgets set", color = if (isDarkMode) TextSecondary else LightTextSecondary)
                    Text("Tap to add budget →", color = sectionHeaderColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatCurrency(totalSpent, currencySymbol)} / ${formatCurrency(totalBudget, currencySymbol)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${(totalPercent * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isTotalOver) (if (isDarkMode) Color.Red else LightExpense) else (if (accentColor.luminance() > 0.7f && !isDarkMode) LightAccent else accentColor),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    LinearProgressIndicator(
                        progress = { totalPercent.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (isTotalOver) (if (isDarkMode) Color.Red else LightExpense) else (if (accentColor.luminance() > 0.7f && !isDarkMode) LightAccent else accentColor),
                        trackColor = if (isDarkMode) Color.DarkGray else Color.LightGray.copy(alpha = 0.3f),
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    val budgetData = budgets.map { budget ->
                        val spent = transactions.filter { it.type == "expense" && it.category == budget.category }.sumOf { it.amount }
                        val percent = if (budget.limit > 0) (spent / budget.limit).toFloat() else 0f
                        Triple(budget.category, percent, spent)
                    }.sortedByDescending { it.second }.take(3)
                    
                    budgetData.forEach { (category, percent, spent) ->
                        val isOver = percent > 1f
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(category, fontSize = 12.sp, color = if (isDarkMode) TextSecondary else LightTextSecondary)
                                Text("${(percent * 100).roundToInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isOver) (if (isDarkMode) Color.Red else LightExpense) else textColor)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { percent.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = if (isOver) (if (isDarkMode) Color.Red else LightExpense) else (if (accentColor.luminance() > 0.7f && !isDarkMode) LightAccent else accentColor),
                                trackColor = if (isDarkMode) Color.DarkGray else Color.LightGray.copy(alpha = 0.3f),
                            )
                        }
                    }
                }
            }
        }
    }
}
