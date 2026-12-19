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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.ui.theme.incomeColor
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
internal fun OverviewTrendChart(
    series: OverviewSeries,
    today: LocalDate,
    isDarkMode: Boolean,
    timeFrame: String,
    accentColor: Color,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    visible: Boolean = true
) {
    val labels = remember(timeFrame, today) {
        when (timeFrame) {
            "W" -> (6 downTo 0).map { today.minusDays(it.toLong()).format(DateTimeFormatter.ofPattern("EE", Locale.getDefault())) }
            "M" -> listOf("W1", "W2", "W3", "W4")
            else -> (1..12).map { java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()) }
        }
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
        Spacer(Modifier.fillMaxWidth().height(164.dp).drawWithCache {
            val income = series.income
            val expense = series.expense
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
            val ticks = (0..3).map { line ->
                if (visible) compactMoney(maximum * (3 - line) / 3, currencySymbol) else "•••"
            }
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = muted.toArgb()
                textSize = 10.sp.toPx()
                typeface = android.graphics.Typeface.DEFAULT
            }
            fun smooth(points: List<Offset>) = Path().apply {
                if (points.isEmpty()) return@apply
                moveTo(points.first().x, points.first().y)
                points.zipWithNext().forEach { (a, b) ->
                    val midpoint = (a.x + b.x) / 2f
                    cubicTo(midpoint, a.y, midpoint, b.y, b.x, b.y)
                }
            }
            fun prepareSeries(values: List<Double>, color: Color, fillAlpha: Float): DrawScope.() -> Unit {
                val points = values.mapIndexed { i, value -> point(i, value) }
                val path = smooth(points)
                val fill = Path().apply {
                    addPath(path)
                    lineTo(right, bottom)
                    lineTo(left, bottom)
                    close()
                }
                val brush = Brush.verticalGradient(listOf(color.copy(alpha = fillAlpha), color.copy(alpha = 0f)), top, bottom)
                val glow = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
                val line = Stroke(2.8.dp.toPx(), cap = StrokeCap.Round)
                return {
                    drawPath(fill, brush)
                    drawPath(path, color.copy(alpha = .18f), style = glow)
                    drawPath(path, color, style = line)
                    points.forEach { drawCircle(color, 3.dp.toPx(), it) }
                }
            }
            val drawIncome = prepareSeries(income, incomeColor, if (isDarkMode) .2f else .13f)
            val drawExpense = prepareSeries(expense, expenseColor, if (isDarkMode) .12f else .08f)
            onDrawBehind {
                ticks.forEachIndexed { line, label ->
                    val y = top + (bottom - top) * line / 3f
                    drawLine(grid, Offset(left, y), Offset(right, y), 1.dp.toPx())
                    drawContext.canvas.nativeCanvas.drawText(label, 0f, y - 3.dp.toPx(), paint)
                }
                drawIncome()
                drawExpense()
            }
        })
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
