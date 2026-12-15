package com.suhasofficially.vault.ui

import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.CategoryIcon
import com.suhasofficially.vault.ui.theme.BudgetOverviewBottomSheet
import com.suhasofficially.vault.ui.theme.CategoryBudgetsBottomSheet
import com.suhasofficially.vault.ui.theme.SetBudgetLimitsBottomSheet
import com.suhasofficially.vault.ui.theme.LimeGreen
import com.suhasofficially.vault.ui.theme.RedBalance
import com.suhasofficially.vault.ui.theme.MoneyText
import com.suhasofficially.vault.ui.theme.SectionHeader
import com.suhasofficially.vault.ui.theme.VaultBackground
import com.suhasofficially.vault.ui.theme.VaultBorder
import com.suhasofficially.vault.ui.theme.VaultExpense
import com.suhasofficially.vault.ui.theme.VaultIncome
import com.suhasofficially.vault.ui.theme.VaultSurface
import com.suhasofficially.vault.ui.theme.VaultSurfaceElevated
import com.suhasofficially.vault.ui.theme.VaultTransferCyan
import com.suhasofficially.vault.ui.theme.VaultWarningAmber
import com.suhasofficially.vault.ui.theme.Overline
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val StatsCard = VaultSurfaceElevated
private val StatsCardRaised = VaultSurface
private val StatsMuted = Color.White.copy(alpha = 0.60f)
private val StatsLine = VaultBorder
private val StatsIncome = VaultIncome
private val StatsAmber = VaultWarningAmber
private val StatsExpense = VaultExpense
private val StatsBlue = VaultTransferCyan

private enum class StatsPeriod { WEEK, MONTH, YEAR }
private enum class StatsKind { EXPENSE, INCOME }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle(initialValue = true)
    val transactions by viewModel.transactions.collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by viewModel.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val accounts by viewModel.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val budgets by viewModel.budgets.collectAsStateWithLifecycle(initialValue = emptyList())
    val currency by viewModel.currencySymbol.collectAsStateWithLifecycle(initialValue = "₹")
    val balanceVisible by viewModel.isBalanceVisible.collectAsStateWithLifecycle(initialValue = true)
    val monthlyBudget by viewModel.monthlyBudget.collectAsStateWithLifecycle(initialValue = 750.0)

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
    val previousTransactions = remember(walletTransactions, periodStart, periodEnd) {
        val duration = java.time.temporal.ChronoUnit.DAYS.between(periodStart, periodEnd) + 1
        val start = periodStart.minusDays(duration)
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
    val accent = if (kind == StatsKind.EXPENSE) StatsExpense else LimeGreen
    val previousLabel = when (period) {
        StatsPeriod.WEEK -> "Prior week"
        StatsPeriod.MONTH -> anchorDate.minusMonths(1).format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault()))
        StatsPeriod.YEAR -> (anchorDate.year - 1).toString()
    }
    val periodLabel = when (period) {
        StatsPeriod.WEEK -> "Week ${anchorDate.get(java.time.temporal.WeekFields.ISO.weekOfWeekBasedYear())}"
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
        val duration = java.time.temporal.ChronoUnit.DAYS.between(periodStart, when (period) {
            StatsPeriod.WEEK -> periodStart.plusDays(6)
            StatsPeriod.MONTH -> YearMonth.from(periodStart).atEndOfMonth()
            StatsPeriod.YEAR -> periodStart.withMonth(12).withDayOfMonth(31)
        }) + 1
        previousTransactions.forEach { tx ->
            val d = tx.epochDate() ?: return@forEach
            val shifted = d.plusDays(duration)
            val index = when (period) {
                StatsPeriod.WEEK -> java.time.temporal.ChronoUnit.DAYS.between(periodStart, shifted).toInt()
                StatsPeriod.MONTH -> ((shifted.dayOfMonth - 1) / max(1, (YearMonth.from(shifted).lengthOfMonth() + 3) / 4))
                StatsPeriod.YEAR -> shifted.monthValue - 1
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
    val categoryRows = remember(selectedTransactions, categories, budgets) {
        val total = selectedTransactions.sumOf { it.amount }
        val categoryPalette = listOf(VaultExpense, VaultIncome, VaultWarningAmber, VaultTransferCyan)
        selectedTransactions.groupBy { it.category }.entries.mapIndexed { index, (name, txs) ->
            val category = categories.firstOrNull { it.name == name }
            val amount = txs.sumOf { it.amount }
            StatsCategoryRow(name, category?.icon ?: "miscellaneous", categoryPalette[index % categoryPalette.size], amount,
                if (total > 0) amount / total else 0.0, txs.size, budgets.firstOrNull { it.category == name }?.limit)
        }.sortedByDescending { it.amount }
    }
    val chartSelectionLabel = chartIndex.takeIf { it in xLabels.indices }?.let { index ->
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Stats",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Box {
                    Surface(
                        modifier = Modifier.clip(CircleShape).clickable { showWalletPicker = true },
                        color = StatsCard, shape = CircleShape, border = androidx.compose.foundation.BorderStroke(1.dp, StatsLine)
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(StatsBlue))
                            Text(if (accountId == null) "All Wallets" else accounts.firstOrNull { it.id == accountId }?.name ?: "Wallet",
                                color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Default.ExpandMore, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        item(key = "period") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PeriodSelector(period = period, accent = LimeGreen, onSelect = { period = it; offset = 0; chartIndex = -1 }, modifier = Modifier.weight(1f))
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(StatsCard).border(1.dp, StatsLine, RoundedCornerShape(18.dp)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { offset--; chartIndex = -1 }) { Icon(Icons.Default.ChevronLeft, "Previous period", tint = Color.White) }
                        Text(periodLabel, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        IconButton(onClick = { if (!nextDisabled) { offset++; chartIndex = -1 } }, enabled = !nextDisabled) {
                            Icon(Icons.Default.ChevronRight, "Next period", tint = if (nextDisabled) StatsMuted.copy(.4f) else Color.White)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(StatsCard).padding(4.dp)) {
                    listOf(StatsKind.EXPENSE to "Expense", StatsKind.INCOME to "Income").forEach { (item, label) ->
                        val active = kind == item
                        val itemColor = if (item == StatsKind.EXPENSE) StatsExpense else LimeGreen
                        Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                            .background(if (active) itemColor else Color.Transparent)
                            .clickable { kind = item; chartIndex = -1 }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(label, color = if (active) Color.Black else StatsMuted, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (selectedTransactions.isEmpty()) {
            item(key = "empty") {
                if (initialLoading && transactions.isEmpty()) {
                    Surface(color = StatsCard, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(4) { index ->
                                Box(Modifier.fillMaxWidth(if (index == 0) .45f else if (index == 1) .8f else .62f)
                                    .height(if (index == 1) 34.dp else 18.dp).clip(CircleShape).background(StatsLine))
                            }
                        }
                    }
                } else {
                    Surface(color = StatsCard, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.EventBusy, null, tint = StatsMuted, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("No spending in this period", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("Try another date range or add a transaction.", color = StatsMuted, modifier = Modifier.padding(top = 5.dp))
                        }
                    }
                }
            }
        } else {
            item(key = "hero") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(StatsCard).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
                            MonoLabel(if (kind == StatsKind.EXPENSE) "TOTAL SPENT" else "TOTAL INCOME", color = accent)
                        }
                        Text(periodLabel, modifier = Modifier.clip(CircleShape).background(accent.copy(alpha = .14f)).padding(horizontal = 11.dp, vertical = 6.dp),
                            color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    StatsAmount(currency, summary.visibleTotal, Modifier.padding(top = 8.dp), 44.sp, balanceVisible)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Avg $currency${formatIndian(summary.dailyAverage)} / day", color = StatsMuted, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Legend(accent, "Actual")
                            Legend(StatsMuted, "Prior ($previousLabel)", dashed = true)
                        }
                    }
                    if (chartSelectionLabel != null) {
                        Text(chartSelectionLabel, modifier = Modifier.align(Alignment.End).padding(top = 10.dp).clip(CircleShape).background(StatsCardRaised).padding(horizontal = 12.dp, vertical = 7.dp),
                            color = accent, fontWeight = FontWeight.Bold)
                    }
                    TrendChart(trendValues, priorValues, accent, period, periodStart, chartIndex, onScrub = { chartIndex = it },
                        modifier = Modifier.fillMaxWidth().height(178.dp).padding(top = 12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        xLabels.forEachIndexed { i, label ->
                            val active = i == chartIndex || (chartIndex == -1 && period == StatsPeriod.MONTH && i == ((today.dayOfMonth - 1) / 8).coerceIn(0, 3))
                            Text(label, modifier = Modifier.clip(CircleShape).background(if (active) accent.copy(alpha = .18f) else Color.Transparent)
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                                color = if (active) accent else StatsMuted, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
            item(key = "totals") {
                TotalsRow(summary, currency, kind, onSelect = { kind = it })
            }
        }

        item(key = "summary-cards") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                val budgetStatus = when {
                    summary.monthSpend >= monthlyBudget -> "Over"
                    summary.monthSpend >= monthlyBudget * .8 -> "Watch"
                    else -> "On Track"
                }
                val remaining = (monthlyBudget - summary.monthSpend).coerceAtLeast(0.0)
                SummaryCard(
                    title = "BUDGET LEFT", status = budgetStatus, amount = remaining,
                    subtitle = "of $currency${formatIndian(monthlyBudget)} limit", footLabel = "Safe / day",
                    footAmount = currency + formatIndian(summary.safePerDay), progress = if (monthlyBudget > 0) (summary.monthSpend / monthlyBudget).toFloat().coerceIn(0f, 1f) else 0f,
                    color = when (budgetStatus) { "Over" -> StatsExpense; "Watch" -> StatsAmber; else -> StatsIncome },
                    currency = currency, visible = balanceVisible, modifier = Modifier.weight(1f).clickable { showBudgetSheet = true }
                )
                val savingsRate = if (summary.inflow > 0) ((summary.inflow - summary.outflow) / summary.inflow).coerceIn(-1.0, 1.0) else null
                SummaryCard(
                    title = "SAVINGS RATE", status = savingsRate?.let { "${(it * 100).roundToInt()}%" } ?: "--",
                    amount = summary.netSaved, subtitle = "of $currency${formatIndian(summary.inflow)} income",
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

        item(key = "category-heading") {
            SectionHeader(
                title = "Category Breakdown",
                actionText = "Budgets (${budgets.size} active)",
                onAction = { showCategoryBudgets = true }
            )
        }
        item(key = "categories") {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(StatsCard).padding(16.dp)) {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CategoryDonut(categoryRows, currency, balanceVisible, modifier = Modifier.size(200.dp), selected = expandedCategory,
                        onSelect = { expandedCategory = if (expandedCategory == it) null else it })
                    val selected = categoryRows.firstOrNull { it.name == expandedCategory }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 120.dp)) {
                        if (selected == null) {
                            StatsAmount(currency, selectedTransactions.sumOf { it.amount }, fontSize = 20.sp, visible = balanceVisible, centered = true)
                            Text(if (kind == StatsKind.EXPENSE) "spent" else "earned", color = StatsMuted, fontSize = 12.sp)
                        } else {
                            Text(selected.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            CategoryIcon(row.icon, categoryColor = row.color.toHex(), backgroundColors = row.color.copy(alpha = .17f), size = 44.dp)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(row.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${(row.share * 100).formatOne()}% · ${row.count} transactions", color = StatsMuted, fontSize = 12.sp)
                                if (row.limit != null && row.limit > 0) {
                                    Text("$currency${formatIndian(row.amount)} of $currency${formatIndian(row.limit)} budget",
                                        color = if (row.amount > row.limit) StatsExpense else StatsMuted, fontSize = 11.sp)
                                }
                            }
                            StatsAmount(currency, row.amount, fontSize = 16.sp, visible = balanceVisible)
                        }
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(StatsLine)) {
                            Box(Modifier.fillMaxWidth((row.limit?.takeIf { it > 0 }?.let { (row.amount / it).toFloat() } ?: row.share.toFloat()).coerceIn(0f, 1f))
                                .fillMaxHeight().clip(CircleShape).background(if (row.limit != null && row.amount > row.limit) StatsExpense else row.color))
                        }
                        if (expandedCategory == row.name) {
                            selectedTransactions.filter { it.category == row.name }.forEach { tx ->
                                Row(Modifier.fillMaxWidth().padding(start = 56.dp, top = 8.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(tx.name, color = StatsMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text("$currency${formatIndian(tx.amount)}", color = accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                if (categoryRows.isEmpty()) Text("No categories in this period", color = StatsMuted, modifier = Modifier.padding(12.dp))
            }
        }

        item(key = "habits") {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(StatsCard).padding(18.dp)) {
                Text("Spending Pace & Habits", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.height(16.dp))
                HabitGrid(summary, currency, balanceVisible)
            }
        }
        if (period == StatsPeriod.MONTH) {
            item(key = "month-phase") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(StatsCard).padding(18.dp)) {
                    MonoLabel("MONTH PHASE RHYTHM")
                    Spacer(Modifier.height(14.dp))
                    val phases = listOf("EARLY" to 0, "MIDDLE" to 1, "LATE" to 2)
                    phases.forEach { (label, index) ->
                        val amount = summary.phaseAmounts[index]
                        val share = if (summary.visibleTotal > 0) amount / summary.visibleTotal else 0.0
                        val active = summary.phaseAmounts.indices.maxByOrNull { summary.phaseAmounts[it] } == index && summary.visibleTotal > 0
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MonoLabel(label, if (active) LimeGreen else StatsMuted)
                            MonoLabel("${(share * 100).roundToInt()}%", if (active) LimeGreen else StatsMuted)
                        }
                        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(5.dp).clip(CircleShape).background(StatsLine)) {
                            Box(Modifier.fillMaxWidth(share.toFloat().coerceIn(0f, 1f)).fillMaxHeight().background(if (active) LimeGreen else StatsMuted))
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatsAmount(currency, amount, fontSize = 16.sp, visible = balanceVisible)
                            Text(listOf("Days 1–10", "Days 11–20", "Days 21–${YearMonth.from(anchorDate).lengthOfMonth()}")[index], color = StatsMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item(key = "insight") {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(VaultSurfaceElevated)
                    .border(1.dp, VaultBorder, RoundedCornerShape(20.dp))
            ) {
                Box(Modifier.width(3.dp).heightIn(min = 56.dp).background(LimeGreen))
                Icon(Icons.Default.Lightbulb, null, tint = LimeGreen, modifier = Modifier.padding(start = 14.dp, top = 16.dp, bottom = 16.dp).size(20.dp))
                Text(insight, color = Color.White.copy(alpha = .90f), modifier = Modifier.padding(14.dp), fontSize = 14.sp)
            }
        }

    }

    if (showWalletPicker) {
        ModalBottomSheet(onDismissRequest = { showWalletPicker = false }, containerColor = StatsCard, contentColor = Color.White) {
            Text("Choose wallet", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            WalletChoice("All Wallets", accountId == null) { accountId = null; showWalletPicker = false }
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
private fun PeriodSelector(period: StatsPeriod, accent: Color, onSelect: (StatsPeriod) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = StatsCard, shape = CircleShape, border = androidx.compose.foundation.BorderStroke(1.dp, StatsLine)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
            val segmentWidth = maxWidth / 3
            val target = segmentWidth * when (period) {
                StatsPeriod.WEEK -> 0
                StatsPeriod.MONTH -> 1
                StatsPeriod.YEAR -> 2
            }
            val animatedOffset by animateDpAsState(target, animationSpec = tween(220), label = "periodPill")
            Box(Modifier.offset(x = animatedOffset).width(segmentWidth).height(40.dp).clip(CircleShape).background(accent))
            Row(Modifier.fillMaxWidth()) {
                listOf(StatsPeriod.WEEK to "Week", StatsPeriod.MONTH to "Month", StatsPeriod.YEAR to "Year").forEach { (value, label) ->
                    val selected = period == value
                    Box(Modifier.weight(1f).height(40.dp).clip(CircleShape).clickable { onSelect(value) }, contentAlignment = Alignment.Center) {
                        Text(label, color = if (selected) Color.Black else StatsMuted, fontWeight = FontWeight.Bold, maxLines = 1, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonoLabel(text: String, color: Color = StatsMuted) {
    Text(text.uppercase(Locale.getDefault()), color = color, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
        letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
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
    values: List<Double>, prior: List<Double>, accent: Color, period: StatsPeriod, start: LocalDate,
    selected: Int, onScrub: (Int) -> Unit, modifier: Modifier = Modifier
) {
    val maxValue = max(1.0, max(values.maxOrNull() ?: 0.0, prior.maxOrNull() ?: 0.0))
    val gridColor = StatsLine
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
            drawLine(gridColor.copy(alpha = .65f), Offset(left, y), Offset(right, y), 1.dp.toPx())
            val valueLabel = formatIndian(maxValue * (2 - i) / 2)
            drawContext.canvas.nativeCanvas.drawText(valueLabel, left, y - 4.dp.toPx(), android.graphics.Paint().apply {
                color = android.graphics.Color.GRAY; textSize = 10.sp.toPx(); typeface = android.graphics.Typeface.DEFAULT
            })
        }
        val actualPath = smoothPath(values.mapIndexed { i, v -> point(i, v) })
        val fillPath = Path().apply { addPath(actualPath); lineTo(right, bottom); lineTo(left, bottom); close() }
        drawPath(fillPath, Brush.verticalGradient(listOf(accent.copy(alpha = .26f), accent.copy(alpha = .01f)), top, bottom))
        drawPath(actualPath, accent.copy(alpha = .22f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
        drawPath(actualPath, accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        val priorPath = smoothPath(prior.mapIndexed { i, v -> point(i, v) })
        drawPath(priorPath, StatsMuted.copy(alpha = .8f), style = Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()), 0f)))
        if (selected in values.indices) {
            val p = point(selected, values[selected])
            drawLine(StatsMuted.copy(alpha = .7f), Offset(p.x, top), Offset(p.x, bottom), 1.dp.toPx(),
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
private fun TotalsRow(summary: StatsDerivedData, currency: String, selected: StatsKind, onSelect: (StatsKind) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StatsCard).padding(vertical = 12.dp)) {
        val cells = listOf(
            Triple("OUTFLOW", summary.outflow, StatsKind.EXPENSE),
            Triple("INFLOW", summary.inflow, StatsKind.INCOME),
            Triple("NET SAVED", summary.netSaved, if (summary.netSaved >= 0) StatsKind.INCOME else StatsKind.EXPENSE)
        )
        cells.forEachIndexed { index, (label, amount, kind) ->
            Column(Modifier.weight(1f).heightIn(min = 48.dp).clickable { onSelect(kind) }.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if ((kind == selected) || (index == 2 && selected == if (amount >= 0) StatsKind.INCOME else StatsKind.EXPENSE)) {
                    Box(Modifier.fillMaxWidth(.7f).height(3.dp).clip(CircleShape).background(if (kind == StatsKind.EXPENSE) StatsExpense else LimeGreen))
                } else Spacer(Modifier.height(3.dp))
                Spacer(Modifier.height(6.dp))
                MonoLabel(label, if (kind == StatsKind.EXPENSE) StatsExpense else LimeGreen)
                StatsAmount(currency, amount, Modifier.padding(top = 4.dp), 16.sp, true, color = if (amount < 0) StatsExpense else if (kind == StatsKind.EXPENSE) StatsExpense else StatsIncome, prefix = if (amount < 0) "−" else "")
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
    Column(
        modifier.clip(RoundedCornerShape(24.dp))
            .background(VaultSurfaceElevated)
            .border(1.dp, color, RoundedCornerShape(24.dp))
            .padding(14.dp)
            .heightIn(min = 190.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                MonoLabel(title, color)
                Text(status, color = if (status == "Watch") StatsAmber else if (status == "Over") StatsExpense else StatsIncome,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp), maxLines = 1)
            }
            RingProgress(progress, color, Modifier.size(44.dp))
        }
        Spacer(Modifier.height(12.dp))
        StatsAmount(currency, amount, fontSize = 20.sp, visible = visible, prefix = if (amount < 0) "−" else "")
        Text(subtitle, color = StatsMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(1.dp).background(StatsLine))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(footLabel, color = StatsMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(footAmount, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun RingProgress(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), animationSpec = tween(600), label = "ring")
    Canvas(modifier) {
        drawArc(StatsLine, -90f, 360f, false, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
        drawArc(color, -90f, animated * 360f, false, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    }
}

private data class StatsCategoryRow(val name: String, val icon: String, val color: Color, val amount: Double, val share: Double, val count: Int, val limit: Double?)

@Composable
private fun CategoryDonut(rows: List<StatsCategoryRow>, currency: String, visible: Boolean, modifier: Modifier, selected: String?, onSelect: (String) -> Unit) {
    val kept = remember(rows) {
        val total = rows.sumOf { it.amount }
        val visibleRows = rows.filter { total == 0.0 || it.amount / total >= .03 }
        val tiny = rows.filter { total > 0 && it.amount / total < .03 }
        visibleRows + listOfNotNull(tiny.takeIf { it.isNotEmpty() }?.let { group ->
            StatsCategoryRow("Others", "more_horiz", StatsMuted, group.sumOf { it.amount }, group.sumOf { it.share }, group.sumOf { it.count }, null)
        })
    }
    var drawDonut by remember(rows) { mutableStateOf(false) }
    LaunchedEffect(rows) { drawDonut = true }
    val sweep by animateFloatAsState(if (drawDonut && rows.isNotEmpty()) 1f else 0f, animationSpec = tween(850), label = "donutSweep")
    val total = kept.sumOf { it.amount }
    Canvas(modifier.pointerInput(kept) {
        detectTapGestures { position ->
            val center = Offset(size.width.toFloat() / 2f, size.height.toFloat() / 2f)
            val dx = position.x - center.x
            val dy = position.y - center.y
            val radius = kotlin.math.sqrt(dx * dx + dy * dy)
            val diameter = minOf(size.width, size.height).toFloat()
            if (radius in (diameter * .29f)..(diameter * .49f)) {
                var angle = (Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()).toFloat() + 90f + 360f) % 360f
                var cursor = 0f
                kept.forEach { row ->
                    val arc = if (total > 0) (row.amount / total * 360f).toFloat() else 0f
                    if (angle in cursor..(cursor + arc)) onSelect(row.name)
                    cursor += arc
                }
            }
        }
    }) {
        var start = -90f
        val stroke = 22.dp.toPx()
        kept.forEach { row ->
            val valueSweep = if (total > 0) (row.amount / total * 360f).toFloat() * sweep else 0f
            val gap = if (valueSweep > 4f) 1.6f else 0f
            drawArc(row.color.copy(alpha = if (selected == null || selected == row.name) 1f else .35f), start + gap / 2, (valueSweep - gap).coerceAtLeast(0f), false,
                style = Stroke(stroke, cap = StrokeCap.Round))
            start += if (total > 0) (row.amount / total * 360f).toFloat() else 0f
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
            MonoLabel(label)
        }
        if (countMode) Text("${value.toInt()} days", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
        else StatsAmount(currency, value, Modifier.padding(top = 7.dp), 21.sp, visible)
        Text(subtitle, color = StatsMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun WalletChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (label == "All Wallets") Icons.Default.Wallet else Icons.Default.AccountBalanceWallet, null, tint = if (selected) LimeGreen else StatsMuted)
        Text(label, color = if (selected) LimeGreen else Color.White, modifier = Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        if (selected) Text("✓", color = LimeGreen, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatsAmount(
    currency: String, amount: Double, modifier: Modifier = Modifier, fontSize: androidx.compose.ui.unit.TextUnit = 24.sp,
    visible: Boolean = true, color: Color = Color.White, prefix: String = "", centered: Boolean = false
) {
    if (visible) {
        val signedAmount = if (prefix.isNotEmpty()) -abs(amount) else amount
        MoneyText(
            amount = signedAmount,
            fontSize = fontSize,
            modifier = modifier,
            color = color,
            showSign = prefix.isNotEmpty()
        )
    } else {
        Text(
            text = "$currency ••••",
            modifier = modifier,
            fontSize = fontSize,
            color = color,
            fontWeight = FontWeight.ExtraBold,
            textAlign = if (centered) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start,
            maxLines = 1
        )
    }
}

private fun formatIndian(value: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale("en", "IN"))
    formatter.minimumFractionDigits = 2
    formatter.maximumFractionDigits = 2
    return formatter.format(value)
}
private fun Double.formatOne() = String.format(Locale.getDefault(), "%.1f", this)
private fun String.asColor(): Color = try { Color(android.graphics.Color.parseColor(this)) } catch (_: Exception) { StatsBlue }
private fun Color.toHex(): String = String.format("#%06X", 0xFFFFFF and toArgb())
private fun VaultTransaction.epochDate(): LocalDate? = date.toLongOrNull()?.let {
    runCatching { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }.getOrNull()
}
