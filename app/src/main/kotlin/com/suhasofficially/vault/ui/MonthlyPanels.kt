package com.suhasofficially.vault.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.displayDate
import com.suhasofficially.vault.ui.theme.VaultPanel
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

internal fun Modifier.swipePeriod(offset: Int, rtl: Boolean, change: (Int) -> Unit) =
    pointerInput(offset, rtl) {
        var dx = 0f
        val threshold = 54.dp.toPx()
        detectHorizontalDragGestures(
            onDragStart = { dx = 0f },
            onDragEnd = {
                val travel = if (rtl) -dx else dx
                if (travel > threshold) change(offset - 1)
                else if (travel < -threshold && offset < 0) change(offset + 1)
            }
        ) { _, delta -> dx += delta }
    }

@Composable
internal fun InlineMonth(review: MonthReview, symbol: String) {
    VaultPanel {
        Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heatmap(review, symbol)
            HorizontalDivider()
            Text(review.comparison(LocalContext.current), style = MaterialTheme.typography.titleMedium)
            val label = if (review.through < review.month.atEndOfMonth()) R.string.v_comparison else R.string.v_comparison_full
            Text(stringResource(label) + " · " + displayMoney(review.previous.toDouble(),symbol) + " → " +
                displayMoney(review.comparable.toDouble(),symbol),style = MaterialTheme.typography.bodySmall)
            SpendingChanges(review, symbol)
            review.largest?.let {
                ReviewRow(stringResource(R.string.v_largest), it.name + " · " + displayMoney(it.amount,symbol))
            }
            review.topMerchant?.let { ReviewRow(stringResource(R.string.v_most), it.first().name + " × " + it.size) }
            ReviewRow(stringResource(R.string.v_no_spend), review.confirmed.size.toString())
        }
    }
}

@Composable
internal fun ReviewRow(label: String, value: String,
                       valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, Modifier.weight(1f, fill = false), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Text(value, Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold, color = valueColor,
            textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
private fun Heatmap(review: MonthReview, symbol: String) {
    var chosen by remember(review) { mutableStateOf<LocalDate?>(null) }
    val locale = Locale.getDefault()
    val first = WeekFields.of(locale).firstDayOfWeek.value
    val pad = (review.month.atDay(1).dayOfWeek.value - first + 7) % 7
    val max = review.days.values.maxOrNull()?.toDouble()?.coerceAtLeast(.01) ?: 1.0
    val colors = MaterialTheme.colorScheme
    Text(stringResource(R.string.v_daily), style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth()) {
        repeat(7) {
            Text(DayOfWeek.of((first - 1 + it) % 7 + 1).getDisplayName(TextStyle.NARROW,locale),
                Modifier.weight(1f).padding(vertical = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
    repeat((pad + review.month.lengthOfMonth() + 6) / 7) { week ->
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { col ->
                val number = week * 7 + col - pad + 1
                if (number !in 1..review.month.lengthOfMonth()) Spacer(Modifier.weight(1f))
                else {
                    val day = review.month.atDay(number)
                    val amount = review.days[day]?.toDouble()
                    val marked = day in review.confirmed
                    val strength = ((amount ?: 0.0) / max).toFloat().coerceIn(0f,1f)
                    val detail = when {
                        marked -> stringResource(R.string.no_spend)
                        amount != null -> displayMoney(amount,symbol)
                        else -> stringResource(R.string.v_none)
                    }
                    val description = day.displayDate() + " · " + detail
                    val shape = RoundedCornerShape(10.dp)
                    val fill = when {
                        chosen == day -> colors.primary
                        marked -> colors.tertiaryContainer
                        amount != null -> colors.primary.copy(alpha = .1f + .32f * strength)
                        else -> colors.surfaceVariant.copy(alpha = .45f)
                    }
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).padding(2.dp)
                        .background(fill, shape).clickable(enabled = day <= review.through) { chosen = day }
                        .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
                        Text(when { marked -> "✓"; amount == null -> "–"; else -> number.toString() },
                            color = when { chosen == day -> colors.onPrimary; marked -> colors.onTertiaryContainer; else -> colors.onSurface })
                    }
                }
            }
        }
    }
    Text(stringResource(R.string.v_legend), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
    chosen?.let { date ->
        val entries = review.entries[date].orEmpty()
        AlertDialog(onDismissRequest = { chosen = null }, title = { Text(date.displayDate()) },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (date in review.confirmed) item { Text(stringResource(R.string.no_spend)) }
                    else if (entries.isEmpty()) item { Text(stringResource(R.string.v_none)) }
                    items(entries) { row ->
                        val flow = if (row.type.equals("expense",true)) -row.amount else row.amount
                        ReviewRow(row.name, displayMoney(flow,symbol))
                    }
                }
            }, confirmButton = { TextButton({ chosen = null }) { Text(stringResource(R.string.v_done)) } })
    }
}

@Composable
private fun SpendingChanges(review: MonthReview, symbol: String) {
    if (review.changes.isEmpty()) return
    var selected by remember(review) { mutableStateOf<SpendingChange?>(null) }
    Text(stringResource(R.string.monthly_changes), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.monthly_basis), style = MaterialTheme.typography.bodySmall)
    for (change in review.changes.take(3)) {
        Surface(onClick = { selected = change }, shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primary.copy(alpha = .08f)) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                val title = if (change.difference.signum() > 0) R.string.monthly_more else R.string.monthly_less
                Text(stringResource(title, displayMoney(change.difference.abs().toDouble(), symbol), change.category),
                    fontWeight = FontWeight.SemiBold)
                change.driver?.let { (name, prior, current) ->
                    Text(stringResource(R.string.monthly_driver, name,
                        displayMoney(prior.toDouble(), symbol), displayMoney(current.toDouble(), symbol)),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    selected?.let { change ->
        val now = review.month
        val prior = now.minusMonths(1)
        val partial = review.through < now.atEndOfMonth()
        val day = minOf(review.through.dayOfMonth, prior.lengthOfMonth())
        ProfilePage(change.category, { selected = null }, secure = true) {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((month, rows, total) in listOf(Triple(now, change.after, change.current),
                    Triple(prior, change.before, change.prior))) {
                    item {
                        val end = if (partial) month.atDay(day) else month.atEndOfMonth()
                        Text(stringResource(R.string.monthly_evidence, month.atDay(1).displayDate(),
                            end.displayDate(), displayMoney(total.toDouble(), symbol)),
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    if (rows.isEmpty()) item { Text(stringResource(R.string.monthly_empty)) }
                    items(rows, key = { it.id }) { row ->
                        ReviewRow(listOfNotNull(row.name, com.suhasofficially.vault.data.model.storedDate(row.date)?.displayDate())
                            .joinToString(" · "), displayMoney(row.amount, symbol))
                    }
                }
            }
        }
    }
}
