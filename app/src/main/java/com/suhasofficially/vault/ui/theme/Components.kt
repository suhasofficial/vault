package com.suhasofficially.vault.ui.theme

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.GlassCard
import java.text.SimpleDateFormat
import java.util.*

enum class TimeFrame { WEEK, MONTH, YEAR }

@Composable
fun AccountSlidingCard(
    account: Account,
    isDarkMode: Boolean,
    currencySymbol: String,
    totalIncome: Double,
    totalExpense: Double,
    isVisible: Boolean = true,
    onClick: () -> Unit
) {
    val textColor = Color.White
    val accountColor = try {
        Color(android.graphics.Color.parseColor(account.color))
    } catch (e: Exception) {
        Color(0xFF6B7335)
    }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(accountColor, accountColor.copy(alpha = 0.7f))
                    )
                )
                .padding(24.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            account.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            account.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor.copy(alpha = 0.9f)
                        )
                    }
                    
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(account.icon, fontSize = 24.sp)
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                val displayNum = if (isVisible) {
                    account.accountNumber?.let { 
                        if (it.length >= 4) {
                            it.chunked(4).joinToString(" ")
                        } else it 
                    } ?: ""
                } else "•••• •••• •••• ••••"
                
                Text(
                    displayNum,
                    style = MaterialTheme.typography.headlineSmall,
                    color = textColor,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Medium
                )
                
                Spacer(modifier = Modifier.weight(1f))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            "Total Balance",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.6f)
                        )
                        Text(
                            text = formatCurrency(account.balance, currencySymbol, isVisible = isVisible),
                            style = MaterialTheme.typography.titleLarge,
                            color = textColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "Income ${formatCurrency(totalIncome, currencySymbol, isVisible = isVisible)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.8f)
                        )
                        Text(
                            "Expense ${formatCurrency(totalExpense, currencySymbol, isVisible = isVisible)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AccountCard(
    account: Account,
    isDarkMode: Boolean,
    currencySymbol: String,
    isBalanceVisible: Boolean = true,
    onClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val accountColor = try {
        Color(android.graphics.Color.parseColor(account.color))
    } catch (e: Exception) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    }
    
    GlassCard(
        modifier = Modifier
            .width(160.dp)
            .height(160.dp)
            .clickable { onClick() },
        isDarkMode = isDarkMode,
        tintColor = accountColor
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accountColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(account.icon, fontSize = 18.sp)
                }
                
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (account.category == "Credit Card") {
                            if (account.balance == 0.0) LimeGreen else Color(0xFFFF9800)
                        } else {
                            if (account.balance >= 0) LimeGreen else Color(0xFFFF5252)
                        })
                )
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            Text(
                account.name,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatCurrency(account.balance, currencySymbol, isVisible = isBalanceVisible),
                    style = MaterialTheme.typography.headlineSmall,
                    color = textColor,
                    fontWeight = FontWeight.Bold
                )
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    account.type,
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.4f)
                )

                if (account.category == "Credit Card" && account.creditLimit != null && account.creditLimit > 0) {
                    val utilization = (account.balance / account.creditLimit) * 100
                    val utilizationColor = when {
                        utilization >= 70 -> Color(0xFFFF5252)
                        utilization >= 30 -> Color(0xFFFF9800)
                        else -> LimeGreen
                    }
                    Text(
                        "${utilization.toInt()}%",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = utilizationColor
                    )
                }
            }
            
            if (account.category == "Credit Card" && account.creditLimit != null && account.creditLimit > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                val utilization = (account.balance / account.creditLimit) * 100
                val utilizationColor = when {
                    utilization >= 70 -> Color(0xFFFF5252)
                    utilization >= 30 -> Color(0xFFFF9800)
                    else -> LimeGreen
                }
                LinearProgressIndicator(
                    progress = { (utilization / 100).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
                    color = utilizationColor,
                    trackColor = textColor.copy(alpha = 0.1f)
                )
                
                val calendar = Calendar.getInstance()
                val currentDay = calendar.get(Calendar.DAY_OF_MONTH)
                account.dueDate?.let { dueDay ->
                    if (account.balance > 0 && (dueDay - currentDay in 0..3 || currentDay > dueDay)) {
                        Text(
                            if (currentDay > dueDay) "OVERDUE" else "Due: $dueDay",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                            color = Color(0xFFFF5252),
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddAccountCard(isDarkMode: Boolean, onClick: () -> Unit) {
    val iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    val borderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
    
    Box(
        modifier = Modifier
            .width(80.dp)
            .height(160.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() }
            .drawBehind {
                val stroke = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                )
                drawRoundRect(
                    color = borderColor,
                    style = stroke,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx())
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Add",
                style = MaterialTheme.typography.labelSmall,
                color = iconColor,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun QuickActionItem(
    icon: ImageVector,
    label: String,
    iconColor: Color,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
    val bgColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor
        )
    }
}

@Composable
fun SpendingOverviewCard(
    transactions: List<Transaction>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    isVisible: Boolean = true
) {
    var selectedTimeFrame by remember { mutableStateOf(TimeFrame.WEEK) }

    val totalExpense = transactions.filter { it.type == "expense" }.sumOf { it.amount }
    val totalIncome = transactions.filter { it.type == "income" }.sumOf { it.amount }
    val textColor = MaterialTheme.colorScheme.onSurface

    GlassCard(isDarkMode = isDarkMode) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "OVERVIEW",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor
                )

                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TimeFrameButton("W", selectedTimeFrame == TimeFrame.WEEK, accentColor) { selectedTimeFrame = TimeFrame.WEEK }
                    TimeFrameButton("M", selectedTimeFrame == TimeFrame.MONTH, accentColor) { selectedTimeFrame = TimeFrame.MONTH }
                    TimeFrameButton("Y", selectedTimeFrame == TimeFrame.YEAR, accentColor) { selectedTimeFrame = TimeFrame.YEAR }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LineChart(
                transactions = transactions,
                timeFrame = selectedTimeFrame,
                currencySymbol = currencySymbol,
                isDarkMode = isDarkMode,
                accentColor = accentColor
            )

            Spacer(modifier = Modifier.height(24.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total Spent", style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.5f))
                    Text(
                        text = formatCurrency(totalExpense, currencySymbol, isVisible = isVisible),
                        style = MaterialTheme.typography.titleLarge,
                        color = RedBalance,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Total Income", style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.5f))
                    Text(
                        text = formatCurrency(totalIncome, currencySymbol, isVisible = isVisible),
                        style = MaterialTheme.typography.titleLarge,
                        color = LimeGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun TimeFrameButton(label: String, isSelected: Boolean, accentColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (isSelected) accentColor else Color.Transparent)
            .clickable { onClick() }
            .border(1.dp, if (isSelected) accentColor else Color.Gray.copy(alpha = 0.2f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val textColor = if (isSelected) {
            if (accentColor.luminance() > 0.5f) Color.Black else Color.White
        } else {
            Color.Gray
        }
        Text(
            label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun LineChart(
    transactions: List<Transaction>,
    timeFrame: TimeFrame,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color
) {
    val dataPoints = remember(transactions, timeFrame) {
        processTransactionData(transactions, timeFrame)
    }

    val textColor = MaterialTheme.colorScheme.onSurface

    if (dataPoints.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
            Text("No data available", color = textColor.copy(alpha = 0.3f))
        }
        return
    }

    val maxAmount = dataPoints.maxOf { maxOf(it.expense, it.income) }.coerceAtLeast(100.0)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .padding(top = 10.dp, bottom = 20.dp, start = 45.dp, end = 10.dp)
    ) {
        val width = size.width
        val height = size.height
        val spacing = width / (dataPoints.size - 1).coerceAtLeast(1)

        val gridLines = 4
        for (i in 0..gridLines) {
            val y = height - (i * height / gridLines)
            drawLine(
                color = textColor.copy(alpha = 0.05f),
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx()
            )

            drawIntoCanvas { canvas ->
                val paint = Paint().apply {
                    color = if (isDarkMode) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                    alpha = 60
                    textSize = 9.sp.toPx()
                    textAlign = Paint.Align.RIGHT
                }
                val label = "${currencySymbol}${String.format(Locale.getDefault(), "%,.0f", i * maxAmount / gridLines)}"
                canvas.nativeCanvas.drawText(label, -8.dp.toPx(), y + 3.dp.toPx(), paint)
            }
        }

        val expensePath = Path()
        val incomePath = Path()

        dataPoints.forEachIndexed { index, point ->
            val x = index * spacing
            val yExp = height - (point.expense.toFloat() / maxAmount.toFloat() * height)
            val yInc = height - (point.income.toFloat() / maxAmount.toFloat() * height)

            if (index == 0) {
                expensePath.moveTo(x, yExp)
                incomePath.moveTo(x, yInc)
            } else {
                expensePath.lineTo(x, yExp)
                incomePath.lineTo(x, yInc)
            }
        }

        drawPath(
            path = incomePath,
            color = LimeGreen,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        drawPath(
            path = expensePath,
            color = RedBalance,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val incomeFill = Path().apply {
            addPath(incomePath)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(
            path = incomeFill,
            brush = Brush.verticalGradient(
                colors = listOf(LimeGreen.copy(alpha = 0.15f), Color.Transparent)
            )
        )

        val expenseFill = Path().apply {
            addPath(expensePath)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(
            path = expenseFill,
            brush = Brush.verticalGradient(
                colors = listOf(RedBalance.copy(alpha = 0.15f), Color.Transparent)
            )
        )

        dataPoints.forEachIndexed { index, point ->
            val x = index * spacing
            val yExp = height - (point.expense.toFloat() / maxAmount.toFloat() * height)
            val yInc = height - (point.income.toFloat() / maxAmount.toFloat() * height)

            drawCircle(color = LimeGreen, radius = 2.5.dp.toPx(), center = Offset(x, yInc))
            drawCircle(color = RedBalance, radius = 2.5.dp.toPx(), center = Offset(x, yExp))
        }

        dataPoints.forEachIndexed { index, point ->
            val shouldShow = when (timeFrame) {
                TimeFrame.WEEK -> true
                TimeFrame.MONTH -> index % 6 == 0 || index == dataPoints.size - 1
                TimeFrame.YEAR -> true
            }

            if (shouldShow) {
                val x = index * spacing
                drawIntoCanvas { canvas ->
                    val paint = Paint().apply {
                        color = if (isDarkMode) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                        alpha = 80
                        textSize = 9.sp.toPx()
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.nativeCanvas.drawText(point.label, x, height + 18.dp.toPx(), paint)
                }
            }
        }
    }
}

data class GraphDataPoint(val label: String, val expense: Double, val income: Double)

fun processTransactionData(transactions: List<Transaction>, timeFrame: TimeFrame): List<GraphDataPoint> {
    val calendar = Calendar.getInstance()
    val now = calendar.timeInMillis

    return when (timeFrame) {
        TimeFrame.WEEK -> {
            (0..6).reversed().map { daysAgo ->
                calendar.timeInMillis = now
                calendar.add(Calendar.DAY_OF_YEAR, -daysAgo)
                val dateStr = SimpleDateFormat("EEE", Locale.getDefault()).format(calendar.time)

                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                val dayStart = calendar.timeInMillis

                calendar.set(Calendar.HOUR_OF_DAY, 23)
                calendar.set(Calendar.MINUTE, 59)
                calendar.set(Calendar.SECOND, 59)
                val dayEnd = calendar.timeInMillis

                val expense = transactions.filter {
                    val tDate = it.date.toLongOrNull() ?: 0L
                    tDate in dayStart..dayEnd && it.type == "expense"
                }.sumOf { it.amount }

                val income = transactions.filter {
                    val tDate = it.date.toLongOrNull() ?: 0L
                    tDate in dayStart..dayEnd && it.type == "income"
                }.sumOf { it.amount }

                GraphDataPoint(dateStr, expense, income)
            }
        }
        TimeFrame.MONTH -> {
            (0..29).reversed().map { daysAgo ->
                calendar.timeInMillis = now
                calendar.add(Calendar.DAY_OF_YEAR, -daysAgo)
                val dateStr = SimpleDateFormat("d", Locale.getDefault()).format(calendar.time)

                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                val dayStart = calendar.timeInMillis

                calendar.set(Calendar.HOUR_OF_DAY, 23)
                calendar.set(Calendar.MINUTE, 59)
                calendar.set(Calendar.SECOND, 59)
                val dayEnd = calendar.timeInMillis

                val expense = transactions.filter {
                    val tDate = it.date.toLongOrNull() ?: 0L
                    tDate in dayStart..dayEnd && it.type == "expense"
                }.sumOf { it.amount }

                val income = transactions.filter {
                    val tDate = it.date.toLongOrNull() ?: 0L
                    tDate in dayStart..dayEnd && it.type == "income"
                }.sumOf { it.amount }

                GraphDataPoint(dateStr, expense, income)
            }
        }
        TimeFrame.YEAR -> {
            (0..11).reversed().map { monthsAgo ->
                calendar.timeInMillis = now
                calendar.add(Calendar.MONTH, -monthsAgo)
                val dateStr = SimpleDateFormat("MMM", Locale.getDefault()).format(calendar.time)

                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                val monthStart = calendar.timeInMillis

                calendar.set(Calendar.DAY_OF_MONTH, calendar.getActualMaximum(Calendar.DAY_OF_MONTH))
                calendar.set(Calendar.HOUR_OF_DAY, 23)
                calendar.set(Calendar.MINUTE, 59)
                calendar.set(Calendar.SECOND, 59)
                val monthEnd = calendar.timeInMillis

                val expense = transactions.filter {
                    val tDate = it.date.toLongOrNull() ?: 0L
                    tDate in monthStart..monthEnd && it.type == "expense"
                }.sumOf { it.amount }

                val income = transactions.filter {
                    val tDate = it.date.toLongOrNull() ?: 0L
                    tDate in monthStart..monthEnd && it.type == "income"
                }.sumOf { it.amount }

                GraphDataPoint(dateStr, expense, income)
            }
        }
    }
}

@Composable
fun TransactionListItem(
    transaction: Transaction,
    category: Category?,
    account: Account?,
    currencySymbol: String,
    isDarkMode: Boolean,
    isVisible: Boolean = true
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center
        ) {
            Text(category?.icon ?: "❓", fontSize = 20.sp)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                transaction.name,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                fontWeight = FontWeight.Medium
            )
            Text(
                "${category?.name ?: "Unknown"} • ${account?.name ?: "Unknown"}",
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.4f)
            )
        }
        Text(
            text = buildAnnotatedString {
                val prefix = if (transaction.type == "expense") "-" else "+"
                append(formatCurrency(transaction.amount, currencySymbol, prefix, isVisible = isVisible))
            },
            style = MaterialTheme.typography.bodyLarge,
            color = if (transaction.type == "expense") RedBalance else LimeGreen,
            fontWeight = FontWeight.Bold
        )
    }
}
