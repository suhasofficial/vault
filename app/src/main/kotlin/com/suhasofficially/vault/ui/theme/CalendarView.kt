package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.VaultTransaction
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.*

@Composable
fun CalendarView(
    transactions: List<VaultTransaction>,
    onDateClick: (LocalDate) -> Unit,
    accentColor: Color,
    isDarkMode: Boolean
) {
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    val daysInMonth = currentMonth.lengthOfMonth()
    val firstDayOffset = (currentMonth.atDay(1).dayOfWeek.value - 1) % 7 // Monday as first column

    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val secondaryTextColor = if (isDarkMode) TextSecondary else LightTextSecondary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Month Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = vaultText(VaultRes.string.ui_previous_month_alt), tint = textColor)
            }
            Text(
                text = vaultText(VaultRes.string.screen__alt_alt_alt_alt_alt, currentMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()), currentMonth.year),
                style = MaterialTheme.typography.titleMedium,
                color = textColor,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = vaultText(VaultRes.string.ui_next_month_alt), tint = textColor)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Weekday Headers
        Row(modifier = Modifier.fillMaxWidth()) {
            val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            weekdays.forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor.copy(alpha = 0.7f),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Calendar Grid
        val totalCells = daysInMonth + firstDayOffset
        val rows = (totalCells + 6) / 7

        Column(modifier = Modifier.fillMaxWidth()) {
            for (row in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val day = cellIndex - firstDayOffset + 1
                        
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(0.7f) // Adjusted for more space for labels
                                .padding(1.5.dp)
                        ) {
                            if (day in 1..daysInMonth) {
                                val date = currentMonth.atDay(day)
                                val isToday = date == LocalDate.now()
                                
                                val transactionsForDay = remember(transactions, date) {
                                    transactions.filter {
                                        try {
                                            val millis = it.date.toLongOrNull()
                                            if (millis != null) {
                                                java.time.Instant.ofEpochMilli(millis)
                                                    .atZone(ZoneId.systemDefault())
                                                    .toLocalDate() == date
                                            } else {
                                                LocalDate.parse(it.date) == date
                                            }
                                        } catch (e: Exception) {
                                            false
                                        }
                                    }
                                }

                                CalendarDayCell(
                                    day = day,
                                    isToday = isToday,
                                    hasIncome = transactionsForDay.any { it.type == "income" },
                                    hasExpense = transactionsForDay.any { it.type == "expense" },
                                    accentColor = accentColor,
                                    textColor = textColor,
                                    isDarkMode = isDarkMode,
                                    onClick = { onDateClick(date) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarDayCell(
    day: Int,
    isToday: Boolean,
    hasIncome: Boolean,
    hasExpense: Boolean,
    accentColor: Color,
    textColor: Color,
    isDarkMode: Boolean,
    onClick: () -> Unit
) {
    val expenseColor = if (isDarkMode) Color(0xFFE57373) else Color(0xFFC62828)
    val incomeColor = if (isDarkMode) Color(0xFF81C784) else Color(0xFF2E7D32)
    
    // Themed tile styling with visible box background and subtle border
    val baseTileColor = if (isDarkMode) Color.White.copy(alpha = 0.08f) else accentColor.copy(alpha = 0.04f)
    val tileBorderColor = if (isDarkMode) Color.White.copy(alpha = 0.10f) else accentColor.copy(alpha = 0.12f)
    
    val cellBg = if (isToday) accentColor.copy(alpha = 0.15f) else baseTileColor
    val borderColor = if (isToday) accentColor.copy(alpha = 0.5f) else tileBorderColor

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(cellBg)
            .border(0.5.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Date Number
        Box(
            modifier = Modifier
                .size(24.dp)
                .then(if (isToday) Modifier.background(accentColor, CircleShape) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = day.toString(),
                fontSize = 12.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                color = if (isToday) (if (isDarkMode) Color.Black else Color.White) else textColor
            )
        }
        
        Spacer(modifier = Modifier.height(4.dp))
        
        // Indicator Labels (matching reference design style)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (hasExpense) {
                IndicatorLabel(text = vaultText(VaultRes.string.ui_expens), color = expenseColor, isDarkMode = isDarkMode)
            }
            if (hasIncome) {
                IndicatorLabel(text = vaultText(VaultRes.string.ui_income_alt), color = incomeColor, isDarkMode = isDarkMode)
            }
        }
    }
}

@Composable
fun IndicatorLabel(text: String, color: Color, isDarkMode: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            fontSize = 8.sp,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Bold
        )
    }
}
