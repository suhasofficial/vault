package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.RecurringTransaction
import com.suhasofficially.vault.ui.formatCurrency

@Composable
fun UpcomingRecurringSection(
    recurring: List<RecurringTransaction>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onSeeAllClick: () -> Unit
) {
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val cardColor = if (isDarkMode) CardGrey else Color.White
    
    // Fix: Use accentColor in light mode too, with darkening only if it's the default lime
    val sectionHeaderColor = if (isDarkMode) accentColor else {
        if (accentColor == LimeGreen || accentColor == Color(0xFFC6FF00)) LightAccent else accentColor
    }
    
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.recurring_header_label).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = sectionHeaderColor,
                letterSpacing = 1.sp
            )
            TextButton(onClick = onSeeAllClick) {
                Text(stringResource(R.string.budget_see_all), color = sectionHeaderColor, style = MaterialTheme.typography.labelMedium)
            }
        }

        if (recurring.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = cardColor),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(modifier = Modifier.padding(24.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.upcoming_recurring_empty), color = if (isDarkMode) TextSecondary else LightTextSecondary)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                recurring.take(3).forEach { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = cardColor),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Autorenew, null, tint = accentColor, modifier = Modifier.size(20.dp))
                            }
                            
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, color = textColor, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.recurring_due_on, item.dayOfMonth, getDayOfMonthSuffix(item.dayOfMonth)), color = if (isDarkMode) TextSecondary else LightTextSecondary, fontSize = 12.sp)
                            }
                            
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatCurrency(item.amount, currencySymbol), color = textColor, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    color = (if (item.type == "income") (if (isDarkMode) accentColor else LightIncome) else LightExpense).copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    val typeText = if (item.type == "income") stringResource(R.string.home_action_income) else stringResource(R.string.home_action_expense)
                                    Text(
                                        typeText.uppercase(),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.type == "income") (if (isDarkMode) accentColor else LightIncome) else LightExpense,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getDayOfMonthSuffix(n: Int): String {
    if (n in 11..13) return "th"
    return when (n % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
}
