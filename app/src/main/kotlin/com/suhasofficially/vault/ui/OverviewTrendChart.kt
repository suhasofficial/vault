package com.suhasofficially.vault.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.incomeColor
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
fun OverviewTrendChart(
    transactions: List<VaultTransaction>,
    isDarkMode: Boolean,
    timeFrame: String,
    accentColor: Color,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    visible: Boolean = true
) {
    val today = remember { LocalDate.now() }
    val labels = remember(timeFrame, today) {
        when (timeFrame) {
            "W" -> (6 downTo 0).map { today.minusDays(it.toLong()).format(DateTimeFormatter.ofPattern("EE", Locale.getDefault())) }
            "M" -> listOf("W1", "W2", "W3", "W4")
            else -> (1..12).map { java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()) }
        }
    }
    val totals = remember(transactions, timeFrame, today) {
        val count = when (timeFrame) { "W" -> 7; "M" -> 4; else -> 12 }
        val income = MutableList(count) { 0.0 }
        val expense = MutableList(count) { 0.0 }
        val monthLength = YearMonth.from(today).lengthOfMonth()
        transactions.forEach { tx ->
            val date = tx.date.toLongOrNull()?.let {
                runCatching { java.time.Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }.getOrNull()
            } ?: return@forEach
            val index = when (timeFrame) {
                "W" -> {
                    if (date < today.minusDays(6) || date > today) return@forEach
                    java.time.temporal.ChronoUnit.DAYS.between(today.minusDays(6), date).toInt()
                }
                "M" -> {
                    if (YearMonth.from(date) != YearMonth.from(today)) return@forEach
                    (date.dayOfMonth - 1) * 4 / monthLength
                }
                else -> {
                    if (date.year != today.year) return@forEach
                    date.monthValue - 1
                }
            }
            if (index !in 0 until count) return@forEach
            when (tx.type.lowercase()) {
                "income" -> income[index] += tx.amount
                "expense" -> expense[index] += tx.amount
            }
        }
        income to expense
    }
    val incomeColor = MaterialTheme.colorScheme.incomeColor
    val expenseColor = MaterialTheme.colorScheme.error
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant

    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegend(incomeColor, "Income")
            Spacer(Modifier.width(14.dp))
            ChartLegend(expenseColor, "Expense")
        }
        Canvas(Modifier.fillMaxWidth().height(164.dp)) {
            val income = totals.first
            val expense = totals.second
            val observedMaximum = max(income.maxOrNull() ?: 0.0, expense.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
            val tickSize = kotlin.math.ceil(observedMaximum / 3.0 / 50.0) * 50.0
            val maximum = tickSize * 3.0
            val left = 40.dp.toPx()
            val right = size.width - 4.dp.toPx()
            val top = 12.dp.toPx()
            val bottom = size.height - 8.dp.toPx()
            val count = income.size.coerceAtLeast(1)
            fun point(index: Int, value: Double): Offset {
                val x = if (count == 1) left else left + (right - left) * index / (count - 1)
                val y = bottom - (bottom - top) * (value / maximum).toFloat().coerceIn(0f, 1f)
                return Offset(x, y)
            }
            for (line in 0..3) {
                val y = top + (bottom - top) * line / 3f
                drawLine(grid, Offset(left, y), Offset(right, y), 1.dp.toPx())
                val value = maximum * (3 - line) / 3
                val label = if (visible) compactMoney(value, currencySymbol) else "•••"
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    0f,
                    y - 3.dp.toPx(),
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = muted.toArgb()
                        textSize = 10.sp.toPx()
                        typeface = android.graphics.Typeface.DEFAULT
                    }
                )
            }
            fun smooth(points: List<Offset>) = Path().apply {
                if (points.isEmpty()) return@apply
                moveTo(points.first().x, points.first().y)
                points.zipWithNext().forEach { (a, b) ->
                    val midpoint = (a.x + b.x) / 2f
                    cubicTo(midpoint, a.y, midpoint, b.y, b.x, b.y)
                }
            }
            fun drawSeries(values: List<Double>, color: Color, fillAlpha: Float) {
                val points = values.mapIndexed { i, value -> point(i, value) }
                val path = smooth(points)
                val fill = Path().apply {
                    addPath(path)
                    lineTo(right, bottom)
                    lineTo(left, bottom)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = fillAlpha), color.copy(alpha = 0f)), top, bottom))
                drawPath(path, color.copy(alpha = .18f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                drawPath(path, color, style = Stroke(2.8.dp.toPx(), cap = StrokeCap.Round))
                points.forEach { drawCircle(color, 3.dp.toPx(), it) }
            }
            drawSeries(income, incomeColor, if (isDarkMode) .2f else .13f)
            drawSeries(expense, expenseColor, if (isDarkMode) .12f else .08f)
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1,
                    color = muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ChartLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(16.dp).height(8.dp)) {
            drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.5.dp.toPx(), StrokeCap.Round)
        }
        Spacer(Modifier.width(5.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

private fun compactMoney(value: Double, currencySymbol: String): String {
    val absolute = max(0.0, value)
    val formatted = when {
        absolute >= 1_000_000 -> String.format(Locale.getDefault(), "%.1fM", absolute / 1_000_000)
        absolute >= 10_000 -> String.format(Locale.getDefault(), "%.0fk", absolute / 1_000)
        absolute >= 1_000 -> String.format(Locale.getDefault(), "%.1fk", absolute / 1_000)
        else -> NumberFormat.getNumberInstance(Locale("en", "IN")).format(absolute)
    }
    return currencySymbol + formatted
}
