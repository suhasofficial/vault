package com.suhasofficially.vault.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.StatsDerivedData
import com.suhasofficially.vault.viewmodel.deriveStats
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val StatsCard: Color @Composable get() = MaterialTheme.colorScheme.surface
private val StatsCardRaised: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
private val StatsText: Color @Composable get() = MaterialTheme.colorScheme.onSurface
private val StatsMuted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val StatsLine: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
private val StatsIncome: Color @Composable get() = MaterialTheme.colorScheme.incomeColor
private val StatsAmber: Color @Composable get() =
    if (StatsCard.luminance() < 0.5f) VaultWarningAmber else Color(0xFF905000)
private val StatsExpense: Color @Composable get() = MaterialTheme.colorScheme.error
private val StatsBlue: Color @Composable get() = MaterialTheme.colorScheme.transferColor
private val StatsAccent: Color @Composable get() = MaterialTheme.colorScheme.primary

private enum class StatsPeriod { WEEK, MONTH, YEAR }
private enum class StatsKind { EXPENSE, INCOME }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val transactions by viewModel.transactions.collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by viewModel.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val accounts by viewModel.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val budgets by viewModel.budgets.collectAsStateWithLifecycle(initialValue = emptyList())
    val currency by viewModel.currencySymbol.collectAsStateWithLifecycle(initialValue = "₹")
    val balanceVisible by viewModel.isBalanceVisible.collectAsStateWithLifecycle(initialValue = true)
    val monthlyBudget by viewModel.monthlyBudget.collectAsStateWithLifecycle(initialValue = 0.0)

    val today = remember { LocalDate.now() }
    var initialLoading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(350)
        initialLoading = false
    }
    var period by remember { mutableStateOf(StatsPeriod.MONTH) }
    var kind by remember { mutableStateOf(StatsKind.EXPENSE) }
    var offset by remember { mutableIntStateOf(0) }
    var accountId by remember { mutableStateOf<String?>(null) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var showBudgetSheet by remember { mutableStateOf(false) }
    var showSetBudgetLimitsSheet by remember { mutableStateOf(false) }
    var showCategoryBudgets by remember { mutableStateOf(false) }
    var expandedCategory by remember { mutableStateOf<String?>(null) }
    var chartIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(accountId, kind, period, offset) {
        expandedCategory = null
        chartIndex = -1
    }

    val anchorDate = remember(period, offset) {
        when (period) {
            StatsPeriod.WEEK -> today.plusWeeks(offset.toLong())
            StatsPeriod.MONTH -> today.plusMonths(offset.toLong())
            StatsPeriod.YEAR -> today.plusYears(offset.toLong())
        }
    }
    val periodStart = remember(anchorDate, period) {
        when (period) {
            StatsPeriod.WEEK -> anchorDate.with(DayOfWeek.MONDAY)
            StatsPeriod.MONTH -> anchorDate.withDayOfMonth(1)
            StatsPeriod.YEAR -> anchorDate.withDayOfYear(1)
        }
    }
    val periodEnd = remember(anchorDate, period, periodStart) {
        when (period) {
            StatsPeriod.WEEK -> periodStart.plusDays(6)
            StatsPeriod.MONTH -> YearMonth.from(anchorDate).atEndOfMonth()
            StatsPeriod.YEAR -> anchorDate.withMonth(12).withDayOfMonth(31)
        }
    }
    val walletTransactions = remember(transactions, accountId) {
        if (accountId == null) transactions else transactions.filter { it.accountId == accountId }
    }
    val periodTransactions = remember(walletTransactions, periodStart, periodEnd) {
        walletTransactions.filter { it.epochDate()?.let { date -> date >= periodStart && date <= periodEnd } == true }
    }
    val currentMonthTransactions = remember(walletTransactions, today) {
        val month = YearMonth.from(today)
        walletTransactions.filter { tx -> tx.epochDate()?.let { it.year == month.year && it.month == month.month } == true }
    }
    val allPeriod = periodTransactions
    val selectedTransactions = remember(allPeriod, kind) {
        allPeriod.filter { it.type.equals(kind.name.lowercase(), true) }
    }
    val previousStart = when (period) {
        StatsPeriod.WEEK -> periodStart.minusWeeks(1)
        StatsPeriod.MONTH -> periodStart.minusMonths(1)
        StatsPeriod.YEAR -> periodStart.minusYears(1)
    }
    val previousTransactions = remember(walletTransactions, previousStart, periodStart, kind) {
        val start = previousStart
        val end = periodStart.minusDays(1)
        walletTransactions.filter { tx -> tx.epochDate()?.let { it >= start && it <= end } == true && tx.type.equals(kind.name.lowercase(), true) }
    }
    val summary: StatsDerivedData = remember(allPeriod, selectedTransactions, budgets, monthlyBudget, currentMonthTransactions, today) {
        deriveStats(
            periodTransactions = allPeriod,
            visibleTransactions = selectedTransactions,
            budgets = budgets,
            monthlyBudget = monthlyBudget,
            elapsedDays = (java.time.temporal.ChronoUnit.DAYS.between(periodStart, minOf(today, periodEnd)).toInt() + 1)
                .coerceIn(1, max(1, java.time.temporal.ChronoUnit.DAYS.between(periodStart, periodEnd).toInt() + 1)),
            monthTransactions = currentMonthTransactions,
            periodStart = periodStart,
            periodEnd = periodEnd,
            remainingDays = (YearMonth.from(today).lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
        )
    }
    val accent = if (kind == StatsKind.EXPENSE) StatsExpense else StatsIncome
    val previousLabel = when (period) {
        StatsPeriod.WEEK -> "last week"
        StatsPeriod.MONTH -> anchorDate.minusMonths(1).format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault()))
        StatsPeriod.YEAR -> (anchorDate.year - 1).toString()
    }
    val periodLabel = when (period) {
        StatsPeriod.WEEK -> {
            val day = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
            "${periodStart.format(day)} – ${periodEnd.format(day)}"
        }
        StatsPeriod.MONTH -> anchorDate.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()))
        StatsPeriod.YEAR -> anchorDate.year.toString()
    }
    val nextDisabled = when (period) {
        StatsPeriod.WEEK -> !anchorDate.with(DayOfWeek.MONDAY).isBefore(today.with(DayOfWeek.MONDAY))
        StatsPeriod.MONTH -> YearMonth.from(anchorDate) >= YearMonth.from(today)
        StatsPeriod.YEAR -> anchorDate.year >= today.year
    }
    val trendValues = remember(selectedTransactions, periodStart, period) {
        val slots = when (period) { StatsPeriod.WEEK -> 7; StatsPeriod.MONTH -> 4; StatsPeriod.YEAR -> 12 }
        val values = MutableList(slots) { 0.0 }
        selectedTransactions.forEach { tx ->
            val d = tx.epochDate() ?: return@forEach
            val index = when (period) {
                StatsPeriod.WEEK -> (java.time.temporal.ChronoUnit.DAYS.between(periodStart, d)).toInt()
                StatsPeriod.MONTH -> ((d.dayOfMonth - 1) / max(1, (YearMonth.from(d).lengthOfMonth() + 3) / 4))
                StatsPeriod.YEAR -> d.monthValue - 1
            }.coerceIn(0, slots - 1)
            values[index] += tx.amount
        }
        values
    }
    val priorValues = remember(previousTransactions, period, periodStart) {
        val slots = when (period) { StatsPeriod.WEEK -> 7; StatsPeriod.MONTH -> 4; StatsPeriod.YEAR -> 12 }
        val values = MutableList(slots) { 0.0 }
        previousTransactions.forEach { tx ->
            val d = tx.epochDate() ?: return@forEach
            val index = when (period) {
                StatsPeriod.WEEK -> java.time.temporal.ChronoUnit.DAYS.between(previousStart, d).toInt()
                StatsPeriod.MONTH -> ((d.dayOfMonth - 1) / max(1, (YearMonth.from(d).lengthOfMonth() + 3) / 4))
                StatsPeriod.YEAR -> d.monthValue - 1
            }.coerceIn(0, slots - 1)
            values[index] += tx.amount
        }
        values
    }
    val xLabels = when (period) {
        StatsPeriod.WEEK -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        StatsPeriod.MONTH -> listOf("W1", "W2", "W3", "W4")
        StatsPeriod.YEAR -> listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    }
    val missingCategoryColor = StatsMuted
    val categoryRows = remember(selectedTransactions, categories, budgets, kind, missingCategoryColor) {
        val total = selectedTransactions.sumOf { it.amount }
        selectedTransactions.groupBy { it.category }.map { (name, txs) ->
            val category = categories.categoryForStats(name, txs.first().type)
            val amount = txs.sumOf { it.amount }
            StatsCategoryRow(
                name = name,
                icon = category?.icon ?: "miscellaneous",
                color = category?.color.savedColorOr(missingCategoryColor),
                amount = amount,
                share = if (total > 0) amount / total else 0.0,
                count = txs.size,
                limit = if (kind == StatsKind.EXPENSE) budgets.firstOrNull { it.category == name }?.limit else null
            )
        }.sortedByDescending { it.amount }
    }
    val chartSelectionLabel = chartIndex.takeIf { balanceVisible && it in xLabels.indices }?.let { index ->
        val day = when (period) {
            StatsPeriod.WEEK -> periodStart.plusDays(index.toLong()).format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
            StatsPeriod.MONTH -> "W${index + 1}"
            StatsPeriod.YEAR -> xLabels[index]
        }
        "$day: ${currency}${formatIndian(trendValues[index])}"
    }
    val insight = when {
        selectedTransactions.isEmpty() -> "Your spending picture will appear here as you add transactions."
        summary.topCategoryAmount > 0 && summary.visibleTotal > 0 ->
            "${summary.topCategory} is ${(summary.topCategoryAmount / summary.visibleTotal * 100).roundToInt()}% of your ${periodLabel.lowercase()} ${kind.name.lowercase()}."
        summary.netSaved >= 0 -> "You are keeping more of your income this period."
        else -> "Your outflow is higher than your inflow this period."
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "header") {
            VaultPageHeader("Stats") {
                Surface(
                    onClick = { showWalletPicker = true },
                    shape = CircleShape, color = StatsCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, StatsLine)
                ) {
                    Row(
                        Modifier.widthIn(max = 174.dp).heightIn(min = 48.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Wallet, null, Modifier.size(18.dp), tint = StatsAccent)
                        Text(
                            accounts.firstOrNull { it.id == accountId }?.name ?: "All wallets",
                            Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Default.ExpandMore, null, Modifier.size(18.dp), tint = StatsMuted)
                    }
                }
            }
            VaultSegments(listOf("Week", "Month", "Year"), period.ordinal) {
                period = StatsPeriod.entries[it]
                offset = 0
                chartIndex = -1
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset--; chartIndex = -1 }) {
                    Icon(Icons.Default.ChevronLeft, "Previous period", tint = StatsText)
                }
                Text(
                    periodLabel, Modifier.weight(1f), color = StatsText,
                    style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center
                )
                IconButton(onClick = { offset++; chartIndex = -1 }, enabled = !nextDisabled) {
                    Icon(Icons.Default.ChevronRight, "Next period", tint = if (nextDisabled) StatsMuted.copy(.4f) else StatsText)
                }
            }
            VaultSegments(listOf("Expense", "Income"), kind.ordinal, accent) {
                kind = StatsKind.entries[it]
                chartIndex = -1
            }
        }

        if (selectedTransactions.isEmpty()) {
            item(key = "empty") {
                if (initialLoading && transactions.isEmpty()) {
                    Surface(color = StatsCard, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(4) { index ->
                                Box(Modifier.fillMaxWidth(if (index == 0) .45f else if (index == 1) .8f else .62f)
                                    .height(if (index == 1) 34.dp else 18.dp).clip(CircleShape).background(StatsLine))
                            }
                        }
                    }
                } else {
                    Surface(color = StatsCard, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.EventBusy, null, tint = StatsMuted, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(if (kind == StatsKind.EXPENSE) "No expenses in this period" else "No income in this period", color = StatsText, fontWeight = FontWeight.SemiBold)
                            Text("Try another date range or add a transaction.", color = StatsMuted, modifier = Modifier.padding(top = 5.dp))
                        }
                    }
                }
            }
        } else {
            item(key = "hero") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StatsCard).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
                            StatsLabel(if (kind == StatsKind.EXPENSE) "TOTAL SPENT" else "TOTAL INCOME", color = accent)
                        }
                    }
                    StatsAmount(currency, summary.visibleTotal, Modifier.padding(top = 8.dp), 38.sp, balanceVisible)
                    if (balanceVisible) {
                        Text("Daily average  $currency${formatIndian(summary.dailyAverage)}", color = StatsMuted)
                    }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Legend(accent, "Actual")
                        Legend(StatsMuted, "Prior ($previousLabel)", dashed = true)
                    }
                    if (chartSelectionLabel != null) {
                        Text(chartSelectionLabel, modifier = Modifier.align(Alignment.End).padding(top = 10.dp).clip(CircleShape).background(StatsCardRaised).padding(horizontal = 12.dp, vertical = 7.dp),
                            color = accent, fontWeight = FontWeight.Bold)
                    }
                    TrendChart(trendValues, priorValues, accent, period, balanceVisible, chartIndex, onScrub = { chartIndex = it },
                        modifier = Modifier.fillMaxWidth().height(178.dp).padding(top = 12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        xLabels.forEachIndexed { i, label ->
                            val active = i == chartIndex
                            Text(
                                if (period == StatsPeriod.YEAR) label.take(1) else label,
                                modifier = Modifier.weight(1f).padding(vertical = 5.dp), textAlign = TextAlign.Center,
                                color = if (active) accent else StatsMuted, style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
            item(key = "totals") {
                TotalsRow(summary, currency, kind, balanceVisible, onSelect = { kind = it })
            }
        }

        item(key = "summary-cards") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                val budgetStatus = when {
                    monthlyBudget <= 0 -> "Set budget"
                    summary.monthSpend > monthlyBudget -> "Over"
                    summary.monthSpend >= monthlyBudget * .8 -> "Watch"
                    else -> "On Track"
                }
                val remaining = (monthlyBudget - summary.monthSpend).coerceAtLeast(0.0)
                SummaryCard(
                    title = "Budget left", status = budgetStatus, amount = remaining,
                    subtitle = if (!balanceVisible) "Amount hidden" else "of $currency${formatIndian(monthlyBudget)} limit", footLabel = "Safe / day",
                    footAmount = if (balanceVisible) currency + formatIndian(summary.safePerDay) else "••••", progress = if (monthlyBudget > 0) (summary.monthSpend / monthlyBudget).toFloat().coerceIn(0f, 1f) else 0f,
                    color = when (budgetStatus) { "Over" -> StatsExpense; "Watch" -> StatsAmber; else -> StatsIncome },
                    currency = currency, visible = balanceVisible, modifier = Modifier.weight(1f).clickable { if (monthlyBudget > 0) showBudgetSheet = true else showSetBudgetLimitsSheet = true }
                )
                val savingsRate = if (summary.inflow > 0) ((summary.inflow - summary.outflow) / summary.inflow).coerceIn(-1.0, 1.0) else null
                SummaryCard(
                    title = "Savings rate", status = savingsRate?.let { "${(it * 100).roundToInt()}%" } ?: "--",
                    amount = summary.netSaved, subtitle = if (!balanceVisible) "Amount hidden" else "of $currency${formatIndian(summary.inflow)} income",
                    footLabel = "Top category", footAmount = summary.topCategory.ifBlank { "—" },
                    progress = (savingsRate ?: 0.0).toFloat().coerceIn(0f, 1f),
                    color = when {
                        savingsRate == null -> StatsAmber
                        savingsRate >= 0.2 -> StatsIncome
                        savingsRate >= 0.0 -> StatsAmber
                        else -> StatsExpense
                    },
                    currency = currency, visible = balanceVisible, modifier = Modifier.weight(1f)
                )
            }
        }

        if (categoryRows.isNotEmpty()) item(key = "category-heading") {
            SectionHeader(
                title = "Categories",
                actionText = "Budgets (${budgets.size})",
                onAction = { showCategoryBudgets = true }
            )
        }
        if (categoryRows.isNotEmpty()) item(key = "categories") {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StatsCard).padding(16.dp)) {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CategoryDonut(categoryRows, modifier = Modifier.size(200.dp), selected = expandedCategory,
                        onSelect = { expandedCategory = if (expandedCategory == it) null else it })
                    val selected = categoryRows.firstOrNull { it.name == expandedCategory }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 120.dp)) {
                        if (selected == null) {
                            StatsAmount(currency, selectedTransactions.sumOf { it.amount }, fontSize = 20.sp, visible = balanceVisible, centered = true)
                            Text(if (kind == StatsKind.EXPENSE) "spent" else "earned", color = StatsMuted, fontSize = 12.sp)
                        } else {
                            Text(selected.name, color = StatsText, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            StatsAmount(currency, selected.amount, fontSize = 18.sp, visible = balanceVisible, centered = true)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                categoryRows.forEach { row ->
                    Column {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { expandedCategory = if (expandedCategory == row.name) null else row.name }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryIcon(row.icon, categoryColor = row.color.toHex(), size = 44.dp)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(row.name, color = StatsText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val count = if (row.count == 1) "1 transaction" else "${row.count} transactions"
                                Text("${(row.share * 100).formatOne()}% · $count", color = StatsMuted, fontSize = 12.sp)
                                if (balanceVisible && row.limit != null && row.limit > 0) {
                                    Text("$currency${formatIndian(row.amount)} of $currency${formatIndian(row.limit)} budget",
                                        color = if (row.amount > row.limit) StatsExpense else StatsMuted, fontSize = 11.sp)
                                }
                            }
                            StatsAmount(currency, row.amount, fontSize = 16.sp, visible = balanceVisible)
                        }
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(StatsLine)) {
                            Box(Modifier.fillMaxWidth((row.limit?.takeIf { it > 0 }?.let { (row.amount / it).toFloat() } ?: row.share.toFloat()).coerceIn(0f, 1f))
                                .fillMaxHeight().clip(CircleShape).background(row.color))
                        }
                        if (expandedCategory == row.name) {
                            selectedTransactions.filter { it.category == row.name }.forEach { tx ->
                                Row(Modifier.fillMaxWidth().padding(start = 56.dp, top = 8.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(tx.name, color = StatsMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(if (balanceVisible) "$currency${formatIndian(tx.amount)}" else "••••", color = accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                if (categoryRows.isEmpty()) Text("No categories in this period", color = StatsMuted, modifier = Modifier.padding(12.dp))
            }
        }

        if (kind == StatsKind.EXPENSE && selectedTransactions.isNotEmpty()) item(key = "habits") {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StatsCard).padding(18.dp)) {
                Text("Spending habits", color = StatsText, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(16.dp))
                HabitGrid(summary, currency, balanceVisible)
            }
        }
        if (period == StatsPeriod.MONTH && selectedTransactions.isNotEmpty()) {
            item(key = "month-phase") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StatsCard).padding(18.dp)) {
                    StatsLabel("Monthly breakdown")
                    Spacer(Modifier.height(14.dp))
                    val phases = listOf("EARLY" to 0, "MIDDLE" to 1, "LATE" to 2)
                    phases.forEach { (label, index) ->
                        val amount = summary.phaseAmounts[index]
                        val share = if (summary.visibleTotal > 0) amount / summary.visibleTotal else 0.0
                        val active = summary.phaseAmounts.indices.maxByOrNull { summary.phaseAmounts[it] } == index && summary.visibleTotal > 0
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatsLabel(label, if (active) StatsAccent else StatsMuted)
                            StatsLabel("${(share * 100).roundToInt()}%", if (active) StatsAccent else StatsMuted)
                        }
                        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(5.dp).clip(CircleShape).background(StatsLine)) {
                            Box(Modifier.fillMaxWidth(share.toFloat().coerceIn(0f, 1f)).fillMaxHeight().background(if (active) StatsAccent else StatsMuted))
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatsAmount(currency, amount, fontSize = 16.sp, visible = balanceVisible)
                            Text(listOf("Days 1–10", "Days 11–20", "Days 21–${YearMonth.from(anchorDate).lengthOfMonth()}")[index], color = StatsMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (selectedTransactions.isNotEmpty()) item(key = "insight") {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(StatsCard)
                    .border(1.dp, StatsLine, RoundedCornerShape(20.dp))
            ) {
                Box(Modifier.width(3.dp).heightIn(min = 56.dp).background(StatsAccent))
                Icon(Icons.Default.Lightbulb, null, tint = StatsAccent, modifier = Modifier.padding(start = 14.dp, top = 16.dp, bottom = 16.dp).size(20.dp))
                Text(insight, color = StatsText.copy(alpha = .90f), modifier = Modifier.padding(14.dp), fontSize = 14.sp)
            }
        }

    }

    if (showWalletPicker) {
        ModalBottomSheet(onDismissRequest = { showWalletPicker = false }, containerColor = StatsCard, contentColor = StatsText) {
            Text("Choose wallet", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            WalletChoice("All wallets", accountId == null) { accountId = null; showWalletPicker = false }
            accounts.forEach { account -> WalletChoice(account.name, accountId == account.id) { accountId = account.id; showWalletPicker = false } }
            Spacer(Modifier.height(20.dp))
        }
    }
    if (showBudgetSheet) {
        BudgetOverviewBottomSheet(viewModel, monthlyBudget, walletTransactions, currency,
            onDismiss = { showBudgetSheet = false },
            onAdjustLimits = { showBudgetSheet = false; showSetBudgetLimitsSheet = true },
            onCategoryBudgetsClick = { showBudgetSheet = false; showCategoryBudgets = true })
    }
    if (showSetBudgetLimitsSheet) {
        SetBudgetLimitsBottomSheet(viewModel, monthlyBudget, budgets, currency,
            onDismiss = { showSetBudgetLimitsSheet = false },
            onOpenCategoryBudgets = { showSetBudgetLimitsSheet = false; showCategoryBudgets = true })
    }
    if (showCategoryBudgets) {
        CategoryBudgetsBottomSheet(viewModel, categories, budgets, currency, onDismiss = { showCategoryBudgets = false })
    }
}

@Composable
private fun StatsLabel(text: String, color: Color = StatsMuted) {
    Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Legend(color: Color, label: String, dashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(Modifier.width(18.dp).height(8.dp)) {
            if (dashed) {
                var x = 0f
                while (x < size.width) {
                    drawLine(color, Offset(x, size.height / 2), Offset((x + 5.dp.toPx()).coerceAtMost(size.width), size.height / 2), 2.dp.toPx())
                    x += 8.dp.toPx()
                }
            } else drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3.dp.toPx(), StrokeCap.Round)
        }
        Text(label, color = StatsMuted, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun TrendChart(
    values: List<Double>, prior: List<Double>, accent: Color, period: StatsPeriod, visible: Boolean,
    selected: Int, onScrub: (Int) -> Unit, modifier: Modifier = Modifier
) {
    val maxValue = max(1.0, max(values.maxOrNull() ?: 0.0, prior.maxOrNull() ?: 0.0))
    val gridColor = StatsLine
    val muted = StatsMuted
    Canvas(modifier.pointerInput(values, period) {
        detectTapGestures { pos -> onScrub(((pos.x / size.width) * values.size).toInt().coerceIn(values.indices)) }
    }.pointerInput(values, period) {
        detectDragGestures(onDragStart = { pos -> onScrub(((pos.x / size.width) * values.size).toInt().coerceIn(values.indices)) },
            onDrag = { change, _ -> onScrub(((change.position.x / size.width) * values.size).toInt().coerceIn(values.indices)) })
    }) {
        val left = 34.dp.toPx()
        val right = size.width - 4.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = size.height - 8.dp.toPx()
        val count = values.size.coerceAtLeast(1)
        fun point(index: Int, value: Double): Offset {
            val x = if (count == 1) left else left + (right - left) * index / (count - 1)
            val y = bottom - (bottom - top) * (value / maxValue).toFloat().coerceIn(0f, 1f)
            return Offset(x, y)
        }
        for (i in 0..2) {
            val y = top + (bottom - top) * i / 2f
            drawLine(gridColor, Offset(left, y), Offset(right, y), 1.dp.toPx())
            val valueLabel = if (visible) formatIndian(maxValue * (2 - i) / 2) else "•••"
            drawContext.canvas.nativeCanvas.drawText(valueLabel, 0f, y - 4.dp.toPx(), android.graphics.Paint().apply {
                color = muted.toArgb(); textSize = 10.sp.toPx(); typeface = android.graphics.Typeface.DEFAULT
            })
        }
        val actualPath = smoothPath(values.mapIndexed { i, v -> point(i, v) })
        val fillPath = Path().apply { addPath(actualPath); lineTo(right, bottom); lineTo(left, bottom); close() }
        drawPath(fillPath, Brush.verticalGradient(listOf(accent.copy(alpha = .26f), accent.copy(alpha = .01f)), top, bottom))
        drawPath(actualPath, accent.copy(alpha = .22f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
        drawPath(actualPath, accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        val priorPath = smoothPath(prior.mapIndexed { i, v -> point(i, v) })
        drawPath(priorPath, muted.copy(alpha = .8f), style = Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()), 0f)))
        if (selected in values.indices) {
            val p = point(selected, values[selected])
            drawLine(muted.copy(alpha = .7f), Offset(p.x, top), Offset(p.x, bottom), 1.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()), 0f))
            drawCircle(accent.copy(alpha = .24f), 12.dp.toPx(), p)
            drawCircle(accent, 6.dp.toPx(), p)
        }
    }
}

private fun smoothPath(points: List<Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, points.first().y)
    points.zipWithNext().forEach { (a, b) ->
        val mid = (a.x + b.x) / 2f
        cubicTo(mid, a.y, mid, b.y, b.x, b.y)
    }
}

@Composable
private fun TotalsRow(summary: StatsDerivedData, currency: String, selected: StatsKind, visible: Boolean, onSelect: (StatsKind) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StatsCard).padding(vertical = 12.dp)) {
        val cells = listOf(
            Triple("OUTFLOW", summary.outflow, StatsKind.EXPENSE),
            Triple("INFLOW", summary.inflow, StatsKind.INCOME),
            Triple("NET SAVED", summary.netSaved, if (summary.netSaved >= 0) StatsKind.INCOME else StatsKind.EXPENSE)
        )
        cells.forEachIndexed { index, (label, amount, kind) ->
            Column(Modifier.weight(1f).heightIn(min = 48.dp).clickable { onSelect(kind) }.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (index < 2 && kind == selected) {
                    Box(Modifier.fillMaxWidth(.7f).height(3.dp).clip(CircleShape).background(if (kind == StatsKind.EXPENSE) StatsExpense else StatsIncome))
                } else Spacer(Modifier.height(3.dp))
                Spacer(Modifier.height(6.dp))
                StatsLabel(label, if (kind == StatsKind.EXPENSE) StatsExpense else StatsIncome)
                StatsAmount(currency, amount, Modifier.padding(top = 4.dp), 16.sp, visible, color = if (amount < 0) StatsExpense else if (kind == StatsKind.EXPENSE) StatsExpense else StatsIncome)
            }
            if (index < 2) Spacer(Modifier.width(1.dp).height(44.dp).background(StatsLine))
        }
    }
}

@Composable
private fun SummaryCard(
    title: String, status: String, amount: Double, subtitle: String, footLabel: String, footAmount: String,
    progress: Float, color: Color, currency: String, visible: Boolean, modifier: Modifier = Modifier
) {
    VaultPanel(modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            StatsLabel(title)
            Text(status, color = color, style = MaterialTheme.typography.titleSmall)
            LinearProgressIndicator(
                progress = { progress },
                color = color, trackColor = StatsLine,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
            )
            if (status == "Set budget") {
                Text("Choose a monthly limit", color = StatsMuted, style = MaterialTheme.typography.bodyMedium)
            } else {
                StatsAmount(currency, amount, fontSize = 20.sp, visible = visible)
                Text(subtitle, color = StatsMuted, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(color = StatsLine)
                StatsLabel(footLabel)
                Text(footAmount, color = StatsText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// Transactions store the category name. The same name can exist in income and expenses.
internal fun List<Category>.categoryForStats(name: String, type: String): Category? {
    return firstOrNull { it.type.equals(type, ignoreCase = true) && it.name == name }
        ?: singleOrNull { it.type.equals(type, ignoreCase = true) && it.name.trim().equals(name.trim(), ignoreCase = true) }
}

private data class StatsCategoryRow(val name: String, val icon: String, val color: Color, val amount: Double, val share: Double, val count: Int, val limit: Double?)

@Composable
private fun CategoryDonut(
    rows: List<StatsCategoryRow>,
    modifier: Modifier,
    selected: String?,
    onSelect: (String) -> Unit
) {
    var drawDonut by remember(rows) { mutableStateOf(false) }
    LaunchedEffect(rows) { drawDonut = true }
    val sweep by animateFloatAsState(if (drawDonut && rows.isNotEmpty()) 1f else 0f, animationSpec = tween(850), label = "donutSweep")
    Canvas(modifier.pointerInput(rows) {
        detectTapGestures { position ->
            val dx = position.x - size.width / 2f
            val dy = position.y - size.height / 2f
            val radius = kotlin.math.sqrt(dx * dx + dy * dy)
            val outer = minOf(size.width, size.height) / 2f
            if (radius in (outer - 30.dp.toPx())..outer) {
                val angle = (Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()) + 450.0) % 360.0
                var end = 0.0
                for (row in rows) {
                    end += row.share * 360.0
                    if (angle < end) {
                        onSelect(row.name)
                        break
                    }
                }
            }
        }
    }) {
        var start = -90f
        val inset = 14.dp.toPx()
        val bounds = Size(size.width - inset * 2, size.height - inset * 2)
        // Retain even small slices in their own color. A wider stroke marks selection.
        rows.forEach { row ->
            val arc = (row.share * 360).toFloat()
            val gap = if (rows.size == 1) 0f else minOf(1.6f, arc * 0.1f)
            drawArc(
                color = row.color,
                startAngle = start + gap / 2,
                sweepAngle = (arc - gap) * sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = bounds,
                style = Stroke(if (selected == row.name) 28.dp.toPx() else 22.dp.toPx())
            )
            start += arc
        }
    }
}

@Composable
private fun HabitGrid(summary: StatsDerivedData, currency: String, visible: Boolean) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            HabitCell("WEEKDAY AVERAGE", summary.weekdayAverage, "per day (Mon–Fri)", StatsBlue, currency, visible, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(74.dp).background(StatsLine))
            HabitCell("WEEKEND AVERAGE", summary.weekendAverage, "per day (Sat–Sun)", StatsIncome, currency, visible, Modifier.weight(1f))
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(1.dp).background(StatsLine))
        Row(Modifier.fillMaxWidth()) {
            HabitCell("BIGGEST DAY", summary.biggestDayAmount, summary.biggestDayLabel, StatsAmber, currency, visible, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(74.dp).background(StatsLine))
            HabitCell("NO-SPEND DAYS", summary.noSpendDays.toDouble(), "${summary.noSpendPercent.roundToInt()}% of elapsed days", StatsBlue, currency, visible, Modifier.weight(1f), countMode = true)
        }
    }
}

@Composable
private fun HabitCell(label: String, value: Double, subtitle: String, color: Color, currency: String, visible: Boolean, modifier: Modifier, countMode: Boolean = false) {
    Column(modifier.padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            StatsLabel(label)
        }
        if (countMode) Text("${value.toInt()} days", color = StatsText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
        else StatsAmount(currency, value, Modifier.padding(top = 7.dp), 21.sp, visible)
        Text(subtitle, color = StatsMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun WalletChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (label == "All wallets") Icons.Default.Wallet else Icons.Default.AccountBalanceWallet, null, tint = if (selected) StatsAccent else StatsMuted)
        Text(label, color = if (selected) StatsAccent else StatsText, modifier = Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        if (selected) Text("✓", color = StatsAccent, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatsAmount(
    currency: String, amount: Double, modifier: Modifier = Modifier, fontSize: androidx.compose.ui.unit.TextUnit = 24.sp,
    visible: Boolean = true, color: Color = StatsText, centered: Boolean = false
) {
    Box(modifier, contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart) {
        FittedAmount(formatCurrency(amount, currency, isVisible = visible, decimalColor = color), fontSize, color)
    }
}

private fun formatIndian(value: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale("en", "IN"))
    formatter.minimumFractionDigits = 2
    formatter.maximumFractionDigits = 2
    return formatter.format(value)
}
private fun Double.formatOne() = String.format(Locale.getDefault(), "%.1f", this)
private fun Color.toHex(): String = String.format("#%06X", 0xFFFFFF and toArgb())
private fun VaultTransaction.epochDate(): LocalDate? = date.toLongOrNull()?.let {
    runCatching { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }.getOrNull()
}
