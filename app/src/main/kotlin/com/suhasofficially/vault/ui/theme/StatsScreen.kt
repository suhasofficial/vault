package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.ui.theme.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.StatsDerivedData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.YearMonth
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val scroll = androidx.compose.foundation.lazy.rememberLazyListState()
    val activeReport = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<ReportKind?>(null) }
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val currency by viewModel.currencySymbol.collectAsStateWithLifecycle()
    val balanceVisible by viewModel.isBalanceVisible.collectAsStateWithLifecycle()
    val monthlyBudget by viewModel.monthlyBudget.collectAsStateWithLifecycle()

    val today = ledger.today
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("vault_prefs",0)
    var selectedPeriod by remember { mutableStateOf(
        StatsPeriod.entries.find { it.name == prefs.getString("stats.period", null) } ?: StatsPeriod.MONTH) }
    val period = selectedPeriod
    var kind by remember { mutableStateOf(
        StatsKind.entries.find { it.name == prefs.getString("stats.kind", null) } ?: StatsKind.EXPENSE) }
    var offset by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    var accountId by remember { mutableStateOf(prefs.getString("stats.account", null)) }
    LaunchedEffect(accounts, accountId) {
        if (accounts.isNotEmpty() && accounts.none { it.id == accountId }) accountId = null
    }
    LaunchedEffect(selectedPeriod, kind, accountId) {
        prefs.edit().putString("stats.period", selectedPeriod.name).putString("stats.kind", kind.name)
            .putString("stats.account", accountId).apply()
    }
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

    val anchorDate = remember(today, period, offset) {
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
    val missingCategoryColor = StatsMuted
    val snapshot by viewModel.budgetSnapshot.collectAsStateWithLifecycle()
    val reportLimits = if (period == StatsPeriod.MONTH && offset == 0) snapshot.effective else budgets
    val request = remember(ledger, period, periodStart, periodEnd, kind, accountId, reportLimits, monthlyBudget, categories, missingCategoryColor) {
        StatsRequest(ledger, period, periodStart, periodEnd, kind, accountId, reportLimits, monthlyBudget, categories, missingCategoryColor)
    }
    val report by key(request) {
        produceState<StatsReport?>(null) {
            value = withContext(Dispatchers.Default) { request.calculate() }
        }
    }
    val accent = if (kind == StatsKind.EXPENSE) StatsExpense else StatsIncome
    val previousLabel = when (period) {
        StatsPeriod.WEEK -> vaultText(VaultRes.string.extra_last_week)
        StatsPeriod.MONTH -> anchorDate.minusMonths(1).format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault()))
        StatsPeriod.YEAR -> (anchorDate.year - 1).toString()
    }
    val local = androidx.compose.ui.platform.LocalContext.current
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
    val xLabels = when (period) {
        StatsPeriod.WEEK -> DayOfWeek.entries.map { it.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()) }
        StatsPeriod.MONTH -> listOf("W1", "W2", "W3", "W4")
        StatsPeriod.YEAR -> java.time.Month.entries.map { it.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()) }
    }
    val review by key(ledger, periodStart, accountId, period, balanceVisible) {
        produceState<MonthReview?>(null) {
            if (period == StatsPeriod.MONTH && balanceVisible && viewModel.isLedgerLoaded(ledger)) {
                val wallet = accountId
                value = withContext(Dispatchers.Default) {
                    ledger.review(YearMonth.from(periodStart), wallet, NoSpendDayStore.read(local))
                }
            }
        }
    }
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    LazyColumn(
        state = scroll,
        modifier = Modifier.fillMaxSize().testTag("statsList").elasticScroll().swipePeriod(offset, rtl) { offset = it },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = com.suhasofficially.vault.ui.LocalListBottomPadding.current),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "header") {
            VaultPageHeader(vaultText(VaultRes.string.ui_stats)) {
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
                            accounts.firstOrNull { it.id == accountId }?.name ?: vaultText(VaultRes.string.extra_all_wallets),
                            Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Default.ExpandMore, null, Modifier.size(18.dp), tint = StatsMuted)
                    }
                }
            }
            VaultSegments(listOf(vaultText(VaultRes.string.screen_week),vaultText(VaultRes.string.screen_month),vaultText(VaultRes.string.screen_year)), period.ordinal) {
                selectedPeriod = StatsPeriod.entries[it]
                offset = 0
                chartIndex = -1
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset--; chartIndex = -1 }) {
                    Icon(Icons.Default.ChevronLeft, vaultText(VaultRes.string.ui_previous_period), tint = StatsText)
                }
                Text(
                    periodLabel, Modifier.weight(1f), color = StatsText,
                    style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center
                )
                IconButton(onClick = { offset++; chartIndex = -1 }, enabled = !nextDisabled) {
                    Icon(Icons.Default.ChevronRight, vaultText(VaultRes.string.ui_next_period), tint = if (nextDisabled) StatsMuted.copy(.4f) else StatsText)
                }
            }
            VaultSegments(androidx.compose.ui.res.stringArrayResource(VaultRes.array.rule_types).take(2), kind.ordinal, accent) {
                kind = StatsKind.entries[it]
                chartIndex = -1
            }
        }

        val result = report
        if (result == null) {
            item(key = "loading") {
                Surface(color = StatsCard, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(4) { index ->
                            Box(Modifier.fillMaxWidth(if (index == 0) .45f else if (index == 1) .8f else .62f)
                                .height(if (index == 1) 34.dp else 18.dp).clip(CircleShape).background(StatsLine))
                        }
                    }
                }
            }
            return@LazyColumn
        }
        val summary = result.summary
        val trendValues = result.trend
        val priorValues = result.prior
        val categoryRows = result.rows
        val insight = when {
            categoryRows.isEmpty() -> local.getString(VaultRes.string.extra_your_spending_picture_will_appear_here_as)
            summary.topCategoryAmount > 0 && summary.visibleTotal > 0 ->
                local.getString(VaultRes.string.extra_1_s_2_d_of_the_selected, summary.topCategory, (summary.topCategoryAmount / summary.visibleTotal * 100).roundToInt())
            summary.netSaved >= 0 -> local.getString(VaultRes.string.extra_you_are_keeping_more_of_your_income)
            else -> local.getString(VaultRes.string.extra_your_outflow_is_higher_than_your_inflow)
        }

        if (categoryRows.isEmpty()) {
            item(key = "empty") {
                Surface(color = StatsCard, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.EventBusy, null, tint = StatsMuted, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(if (kind == StatsKind.EXPENSE) vaultText(VaultRes.string.choice_no_expenses_in_this_period) else vaultText(VaultRes.string.choice_no_income_in_this_period), color = StatsText, fontWeight = FontWeight.SemiBold)
                        Text(vaultText(VaultRes.string.ui_try_another_date_range_or_add_a), color = StatsMuted, modifier = Modifier.padding(top = 5.dp))
                    }
                }
            }
        } else {
            item(key = "hero") {
                val chartSelectionLabel = chartIndex.takeIf { balanceVisible && it in xLabels.indices }?.let { index ->
                    val day = when (period) {
                        StatsPeriod.WEEK -> periodStart.plusDays(index.toLong()).format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
                        StatsPeriod.MONTH -> "W${index + 1}"
                        StatsPeriod.YEAR -> xLabels[index]
                    }
                    "$day: ${currency}${formatAmount(trendValues[index])}"
                }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StatsCard).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
                            StatsLabel(if (kind == StatsKind.EXPENSE) vaultText(VaultRes.string.screen_total_spent) else vaultText(VaultRes.string.screen_total_income), color = accent)
                        }
                    }
                    StatsAmount(currency, summary.visibleTotal, Modifier.padding(top = 8.dp), 38.sp, balanceVisible)
                    if (balanceVisible) {
                        Text(vaultText(VaultRes.string.display_daily_average, currency, formatAmount(summary.dailyAverage)), color = StatsMuted)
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
                    monthlyBudget <= 0 -> vaultText(VaultRes.string.extra_set_budget)
                    summary.monthSpend > monthlyBudget -> vaultText(VaultRes.string.extra_over)
                    summary.monthSpend >= monthlyBudget * .8 -> vaultText(VaultRes.string.extra_watch)
                    else -> vaultText(VaultRes.string.extra_on_track)
                }
                val remaining = (monthlyBudget - summary.monthSpend).coerceAtLeast(0.0)
                SummaryCard(
                    title = vaultText(VaultRes.string.ui_budget_left), status = budgetStatus, amount = remaining,
                    subtitle = if (!balanceVisible) vaultText(VaultRes.string.screen_amount_hidden) else vaultText(VaultRes.string.screen_of_limit, currency + formatAmount(monthlyBudget)), footLabel = vaultText(VaultRes.string.v_daily_budget),
                    footAmount = if (balanceVisible) currency + formatAmount(summary.safePerDay) else "••••", progress = if (monthlyBudget > 0) (summary.monthSpend / monthlyBudget).toFloat().coerceIn(0f, 1f) else 0f,
                    color = when (budgetStatus) { vaultText(VaultRes.string.extra_over) -> StatsExpense; vaultText(VaultRes.string.extra_watch) -> StatsAmber; else -> StatsIncome },
                    currency = currency, visible = balanceVisible, modifier = Modifier.weight(1f).clickable { if (monthlyBudget > 0) showBudgetSheet = true else showSetBudgetLimitsSheet = true }
                )
                val savingsRate = if (summary.inflow > 0) ((summary.inflow - summary.outflow) / summary.inflow).coerceIn(-1.0, 1.0) else null
                SummaryCard(
                    title = vaultText(VaultRes.string.ui_savings_rate), status = savingsRate?.let { "${(it * 100).roundToInt()}%" } ?: "--",
                    amount = summary.netSaved, subtitle = if (!balanceVisible) vaultText(VaultRes.string.screen_amount_hidden) else vaultText(VaultRes.string.screen_of_income, currency + formatAmount(summary.inflow)),
                    footLabel = vaultText(VaultRes.string.screen_top_category), footAmount = summary.topCategory.ifBlank { "—" },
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
                title = vaultText(VaultRes.string.ui_categories),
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
                            StatsAmount(currency, summary.visibleTotal, fontSize = 20.sp, visible = balanceVisible, centered = true)
                            Text(if (kind == StatsKind.EXPENSE) vaultText(VaultRes.string.choice_spent) else vaultText(VaultRes.string.choice_earned), color = StatsMuted, fontSize = 12.sp)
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
                                val count = androidx.compose.ui.res.pluralStringResource(VaultRes.plurals.ledger_rows, row.count, row.count)
                                Text("${(row.share * 100).formatOne()}% · $count", color = StatsMuted, fontSize = 12.sp)
                                if (balanceVisible && row.limit != null && row.limit > 0) {
                                    Text(vaultText(VaultRes.string.display_of_budget, currency, formatAmount(row.amount), currency, formatAmount(row.limit)),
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
                            val entries = result.byCategory[row.name].orEmpty()
                            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                                items(entries, key = { it.id }) { tx ->
                                    Row(Modifier.fillMaxWidth().padding(start = 56.dp, top = 8.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(tx.name, color = StatsMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        Text(if (balanceVisible) "$currency${formatAmount(tx.amount)}" else "••••", color = accent, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (kind == StatsKind.EXPENSE && categoryRows.isNotEmpty()) item(key = "habits") {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StatsCard).padding(18.dp)) {
                Text(vaultText(VaultRes.string.ui_spending_habits), color = StatsText, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(16.dp))
                HabitGrid(summary, currency, balanceVisible)
            }
        }
        if (period == StatsPeriod.MONTH && categoryRows.isNotEmpty()) {
            item(key = "month-phase") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StatsCard).padding(18.dp)) {
                    StatsLabel(vaultText(VaultRes.string.screen_monthly_breakdown))
                    Spacer(Modifier.height(14.dp))
                    val phases = listOf(vaultText(VaultRes.string.extra_early) to 0, vaultText(VaultRes.string.extra_middle) to 1, vaultText(VaultRes.string.extra_late) to 2)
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
                            Text(vaultText(VaultRes.string.extra_days_1_d_2_d, index * 10 + 1, if (index < 2) (index + 1) * 10 else YearMonth.from(anchorDate).lengthOfMonth()), color = StatsMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (categoryRows.isNotEmpty()) item(key = "insight") {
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

        if (balanceVisible && period == StatsPeriod.MONTH && kind == StatsKind.EXPENSE) {
            val month = review
            if (month != null && (month.entries.isNotEmpty() || month.confirmed.isNotEmpty())) {
                item(key = "spending-calendar") { InlineMonth(month, currency) }
            }
        }
        item(key = "financial-reports") {
            FinancialReportLinks(periodLabel, kind) { activeReport.value = it }
        }
    }

    // Keep the selection outside the changing chart and review calculations.
    ReportOverlay(activeReport) { selected ->
        FinancialReportScreen(selected, viewModel, ledger, accounts, accountId, periodStart, periodEnd,
            report, kind, snapshot, currency, balanceVisible) { activeReport.value = null }
    }

    if (showWalletPicker) {
        ModalBottomSheet(onDismissRequest = { showWalletPicker = false }, containerColor = StatsCard, contentColor = StatsText) {
            Text(vaultText(VaultRes.string.ui_choose_wallet), fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            WalletChoice(vaultText(VaultRes.string.extra_all_wallets), accountId == null) { accountId = null; showWalletPicker = false }
            accounts.forEach { account -> WalletChoice(account.name, accountId == account.id) { accountId = account.id; showWalletPicker = false } }
            Spacer(Modifier.height(20.dp))
        }
    }
    if (showBudgetSheet) {
        val walletTransactions = remember(ledger, accountId) {
            if (accountId == null) ledger.transactions else ledger.transactions.filter { it.accountId == accountId }
        }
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
    val selection = rememberUpdatedState(selected)
    Spacer(modifier.pointerInput(values, period) {
        detectTapGestures { pos -> onScrub(((pos.x / size.width) * values.size).toInt().coerceIn(values.indices)) }
    }.pointerInput(values, period) {
        detectDragGestures(onDragStart = { pos -> onScrub(((pos.x / size.width) * values.size).toInt().coerceIn(values.indices)) },
            onDrag = { change, _ -> onScrub(((change.position.x / size.width) * values.size).toInt().coerceIn(values.indices)) })
    }.drawWithCache {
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
        val ticks = (0..2).map { i -> if (visible) formatAmount(maxValue * (2 - i) / 2) else "•••" }
        val paint = android.graphics.Paint().apply {
            color = muted.toArgb()
            textSize = 10.sp.toPx()
            typeface = android.graphics.Typeface.DEFAULT
        }
        val points = values.mapIndexed { i, v -> point(i, v) }
        val actualPath = smoothPath(points)
        val priorPath = smoothPath(prior.mapIndexed { i, v -> point(i, v) })
        val fillPath = Path().apply { addPath(actualPath); lineTo(right, bottom); lineTo(left, bottom); close() }
        val fill = Brush.verticalGradient(listOf(accent.copy(alpha = .26f), accent.copy(alpha = .01f)), top, bottom)
        val glow = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
        val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        val priorStroke = Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())))
        val cursorDash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
        onDrawBehind {
            ticks.forEachIndexed { i, label ->
                val y = top + (bottom - top) * i / 2f
                drawLine(gridColor, Offset(left, y), Offset(right, y), 1.dp.toPx())
                drawContext.canvas.nativeCanvas.drawText(label, 0f, y - 4.dp.toPx(), paint)
            }
            drawPath(fillPath, fill)
            drawPath(actualPath, accent.copy(alpha = .22f), style = glow)
            drawPath(actualPath, accent, style = line)
            drawPath(priorPath, muted.copy(alpha = .8f), style = priorStroke)
            points.getOrNull(selection.value)?.let { p ->
                drawLine(muted.copy(alpha = .7f), Offset(p.x, top), Offset(p.x, bottom), 1.dp.toPx(), pathEffect = cursorDash)
                drawCircle(accent.copy(alpha = .24f), 12.dp.toPx(), p)
                drawCircle(accent, 6.dp.toPx(), p)
            }
        }
    })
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
            Triple(vaultText(VaultRes.string.extra_outflow), summary.outflow, StatsKind.EXPENSE),
            Triple(vaultText(VaultRes.string.extra_inflow), summary.inflow, StatsKind.INCOME),
            Triple(vaultText(VaultRes.string.extra_net_saved), summary.netSaved, if (summary.netSaved >= 0) StatsKind.INCOME else StatsKind.EXPENSE)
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
            if (status == vaultText(VaultRes.string.extra_set_budget)) {
                Text(vaultText(VaultRes.string.ui_choose_a_monthly_limit), color = StatsMuted, style = MaterialTheme.typography.bodyMedium)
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

@Composable
private fun CategoryDonut(
    rows: List<StatsCategoryRow>,
    modifier: Modifier,
    selected: String?,
    onSelect: (String) -> Unit
) {
    var drawDonut by remember(rows) { mutableStateOf(false) }
    LaunchedEffect(rows) { drawDonut = true }
    val sweep by animateFloatAsState(if (drawDonut && rows.isNotEmpty()) 1f else 0f, animationSpec = tween(300), label = vaultText(VaultRes.string.ui_donutsweep))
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
            HabitCell(vaultText(VaultRes.string.extra_weekday_average), summary.weekdayAverage, vaultText(VaultRes.string.extra_per_day_mon_fri), StatsBlue, currency, visible, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(74.dp).background(StatsLine))
            HabitCell(vaultText(VaultRes.string.extra_weekend_average), summary.weekendAverage, vaultText(VaultRes.string.extra_per_day_sat_sun), StatsIncome, currency, visible, Modifier.weight(1f))
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(1.dp).background(StatsLine))
        Row(Modifier.fillMaxWidth()) {
            HabitCell(vaultText(VaultRes.string.extra_biggest_day), summary.biggestDayAmount, summary.biggestDayLabel, StatsAmber, currency, visible, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(74.dp).background(StatsLine))
            HabitCell(vaultText(VaultRes.string.extra_no_spend_days), summary.noSpendDays.toDouble(), vaultText(VaultRes.string.extra_1_d_of_elapsed_days, summary.noSpendPercent.roundToInt()), StatsBlue, currency, visible, Modifier.weight(1f), countMode = true)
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
        if (countMode) Text(androidx.compose.ui.res.pluralStringResource(VaultRes.plurals.calendar_days, value.toInt(), value.toInt()), color = StatsText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
        else StatsAmount(currency, value, Modifier.padding(top = 7.dp), 21.sp, visible)
        Text(subtitle, color = StatsMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun WalletChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (label == vaultText(VaultRes.string.extra_all_wallets)) Icons.Default.Wallet else Icons.Default.AccountBalanceWallet, null, tint = if (selected) StatsAccent else StatsMuted)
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

private val numberFormats = ThreadLocal<Pair<Locale, NumberFormat>>()

private fun formatAmount(value: Double): String {
    val locale = Locale.getDefault()
    val formatter = numberFormats.get()?.takeIf { it.first == locale }?.second
        ?: NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
            numberFormats.set(locale to this)
        }
    return formatter.format(value)
}
private fun Double.formatOne() = String.format(Locale.getDefault(), "%.1f", this)
private fun Color.toHex(): String = String.format("#%06X", 0xFFFFFF and toArgb())

@Composable
private fun ReportOverlay(
    choice: androidx.compose.runtime.State<ReportKind?>,
    content: @Composable (ReportKind) -> Unit
) {
    val selected = choice.value
    if (selected != null) content(selected)
}
