package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Receipt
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
import com.suhasofficially.vault.data.model.Bill
import com.suhasofficially.vault.ui.formatCurrency
import java.util.*

@Composable
fun UpcomingBillsSection(
    bills: List<Bill>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onSeeAllClick: () -> Unit,
    onBillClick: (Bill) -> Unit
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
                stringResource(R.string.bills_header_label).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = sectionHeaderColor,
                letterSpacing = 1.sp
            )
            TextButton(onClick = onSeeAllClick) {
                Text(stringResource(R.string.budget_see_all), color = sectionHeaderColor, style = MaterialTheme.typography.labelMedium)
            }
        }

        if (bills.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = cardColor),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(modifier = Modifier.padding(24.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.upcoming_bills_empty), color = if (isDarkMode) TextSecondary else LightTextSecondary)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                bills.take(3).forEach { bill ->
                    val (badgeText, badgeColor) = getBillBadgeInfo(bill.dayOfMonth)
                    
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onBillClick(bill) },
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
                                Icon(Icons.Default.Receipt, null, tint = accentColor, modifier = Modifier.size(20.dp))
                            }
                            
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bill.name, color = textColor, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.bills_due_date_this_month, bill.dayOfMonth, getDayOfMonthSuffix(bill.dayOfMonth)), color = if (isDarkMode) TextSecondary else LightTextSecondary, fontSize = 12.sp)
                            }
                            
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatCurrency(bill.amount, currencySymbol), color = textColor, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    color = badgeColor.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        badgeText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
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

private fun getBillBadgeInfo(dueDay: Int): Pair<String, Color> {
    val calendar = Calendar.getInstance()
    val today = calendar.get(Calendar.DAY_OF_MONTH)
    
    return when {
        dueDay < today -> "Overdue" to Color.Red
        dueDay == today -> "Due Today" to Color.Red
        dueDay - today <= 3 -> "${dueDay - today} days left" to Color.Red
        dueDay - today <= 7 -> "${dueDay - today} days left" to Color.Yellow
        else -> "${dueDay - today} days left" to Color.Gray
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
