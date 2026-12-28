package com.suhasofficially.vault.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.creditCard
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun FinancialReportLinks(period: String, kind: StatsKind, select: (ReportKind) -> Unit) {
    val direction = label(if (kind == StatsKind.INCOME) R.string.fr_income else R.string.fr_expenses)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label(R.string.fr_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        VaultPanel {
            ReportKind.entries.forEach { item ->
                val (icon,hint) = when (item) {
                    ReportKind.MONTH -> Icons.Default.CalendarMonth to label(R.string.fr_month_hint)
                    ReportKind.CATEGORIES -> Icons.Default.PieChart to label(R.string.fr_category_hint,direction,period)
                    ReportKind.BUDGET -> Icons.Default.TrackChanges to label(R.string.fr_budget_hint)
                    ReportKind.CASH -> Icons.Default.SwapVert to label(R.string.fr_cash_hint,period)
                    ReportKind.GOALS -> Icons.Default.Savings to label(R.string.fr_goals_hint)
                    ReportKind.STATEMENT -> Icons.Default.Receipt to label(R.string.fr_statement_hint)
                }
                if (item != ReportKind.MONTH) HorizontalDivider(Modifier.padding(start = 68.dp))
                Row(Modifier.fillMaxWidth().clickable { select(item) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val accent = MaterialTheme.colorScheme.primary
                    Surface(shape = CircleShape, color = accent.copy(alpha = .12f), contentColor = accent) {
                        Icon(icon,null,Modifier.padding(10.dp).size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(label(item.title),style = MaterialTheme.typography.titleSmall)
                        Text(hint,style = MaterialTheme.typography.bodySmall,color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null)
                }
            }
        }
    }
}

private enum class RangeChoice(val labelId: Int) {
    MONTH(R.string.v_this_month), LAST(R.string.fr_previous), DAYS(R.string.fr_30), CUSTOM(R.string.fr_custom)
}

@Composable
internal fun FinancialReportScreen(
    selected: ReportKind, vm: MainViewModel, ledger: LedgerIndex, accounts: List<Account>, accountId: String?,
    start: LocalDate, end: LocalDate, stats: StatsReport?, kind: StatsKind, budget: BudgetSnapshot,
    symbol: String, visible: Boolean, close: () -> Unit
) {
    val context = LocalContext.current
    val today = ledger.today
    val statement = selected == ReportKind.STATEMENT
    val goals = if (selected == ReportKind.GOALS) vm.savingsGoals.collectAsStateWithLifecycle().value else emptyList()
    var month by rememberSaveable { mutableStateOf(YearMonth.from(minOf(today,end))) }
    var range by rememberSaveable { mutableStateOf(if (start == today.withDayOfMonth(1) && end >= today)
        RangeChoice.MONTH else RangeChoice.CUSTOM) }
    var customFrom by rememberSaveable { mutableStateOf(start) }
    var customTo by rememberSaveable { mutableStateOf(minOf(today,end)) }
    val (from,to) = if (!statement) start to end else when (range) {
        RangeChoice.MONTH -> today.withDayOfMonth(1) to today
        RangeChoice.LAST -> today.withDayOfMonth(1).minusMonths(1) to today.withDayOfMonth(1).minusDays(1)
        RangeChoice.DAYS -> today.minusDays(29) to today
        RangeChoice.CUSTOM -> customFrom to customTo
    }
    var picked by rememberSaveable { mutableStateOf(ArrayList(listOfNotNull(accountId).ifEmpty { accounts.map { it.id } })) }
    var includeNotes by rememberSaveable { mutableStateOf(false) }
    val wallets = accounts.filter {
        if (statement) it.id in picked else (accountId == null || accountId == it.id) && !it.creditCard
    }
    val scope = accounts.firstOrNull { it.id == accountId }?.name ?: label(R.string.extra_all_wallets)
    val error = when {
        !visible -> R.string.v_hidden
        from > to -> R.string.fr_invalid
        statement && wallets.isEmpty() -> R.string.fr_select
        selected == ReportKind.CASH && wallets.isEmpty() -> R.string.fr_cash_wallet
        selected == ReportKind.GOALS && goals.isEmpty() -> R.string.fr_no_goals
        selected == ReportKind.BUDGET && budget.effective.isEmpty() && budget.summary.totalBudget <= 0 -> R.string.fr_no_budgets
        else -> null
    }
    var inspecting by remember(selected, visible) { mutableStateOf<FinancialReport?>(null) }
    val back = { if (inspecting != null) inspecting = null else close() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false, securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn)) {
        // Start and observe the calculation in the same window. A fast result must not
        // arrive between creating the dialog and its first composition.
        // Never keep the old preview or its download actions while a new filter is being calculated.
        val preview by key(selected, ledger, wallets, accountId, from, to, month, goals, kind,
            budget, stats, includeNotes, symbol, error, scope) {
            produceState<FinancialReport?>(null) {
                if (error != null || !vm.isLedgerLoaded(ledger)) return@produceState
                val ids = wallets.mapTo(hashSetOf()) { it.id }
                val showNotes = includeNotes
                val chosenMonth = month
                value = withContext(Dispatchers.Default) {
                    val builder = ReportBuilder(context,symbol)
                    when (selected) {
                        ReportKind.MONTH -> builder.monthly(ledger.review(chosenMonth,accountId,NoSpendDayStore.read(context)),scope)
                        ReportKind.CATEGORIES -> stats?.let { builder.categories(it,kind,from,to,scope) }
                        ReportKind.BUDGET -> builder.budget(budget)
                        ReportKind.GOALS -> builder.goals(goals,today)
                        ReportKind.CASH, ReportKind.STATEMENT -> builder.movementReport(selected,
                            ledger.movements(from,to,ids,!statement),from,to,wallets,showNotes)
                    }
                }
            }
        }

        val data = preview
        Surface(Modifier.fillMaxSize(),color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().formViewport()) {
                val snapshot = inspecting
                if (snapshot != null && visible) {
                    ReportPreview(snapshot, visible, back)
                    return@Column
                }
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,label(R.string.common_back)) }
                    Text(label(selected.title),Modifier.weight(1f),style = MaterialTheme.typography.titleLarge)
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(18.dp,8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (visible && selected == ReportKind.MONTH) item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton({ month = month.minusMonths(1) }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft,label(R.string.fr_prev))
                            }
                            Box(Modifier.weight(1f),contentAlignment = Alignment.Center) {
                                Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                                    style = MaterialTheme.typography.titleMedium)
                            }
                            IconButton({ month = month.plusMonths(1) },enabled = month < YearMonth.from(today)) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,label(R.string.fr_next))
                            }
                        }
                    }
                    if (visible && statement) item {
                        StatementFilters(range,{ range = it },customFrom,{ customFrom = it },customTo,{ customTo = it },
                            accounts,picked,{ picked = ArrayList(it) },includeNotes,{ includeNotes = it })
                    }
                    when {
                        error != null -> item { Text(label(error)) }
                        data == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                        else -> {
                            item {
                                VaultPanel {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(data.period,style = MaterialTheme.typography.titleMedium)
                                        Text(data.scope,style = MaterialTheme.typography.bodySmall)
                                        HorizontalDivider()
                                        data.highlights.forEach { ReportAmountRow(it) }
                                    }
                                }
                            }
                            if (data.note.isNotBlank()) item { Text(data.note,style = MaterialTheme.typography.bodySmall) }
                            if (data.lines.isEmpty() && selected != ReportKind.BUDGET) item { Text(label(R.string.v_none)) }
                            items(data.lines.size) { index ->
                                val row = data.lines[index]
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    ReportAmountRow(row)
                                    if (row.detail.isNotEmpty()) Text(row.detail, style = MaterialTheme.typography.bodySmall)
                                    row.progress?.let { LinearProgressIndicator(progress = { it },modifier = Modifier.fillMaxWidth()) }
                                }
                            }
                            item { Text(label(R.string.fr_sensitive),style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
                if (data != null && visible) {
                    Button({ inspecting = data }, Modifier.fillMaxWidth().padding(horizontal = 18.dp)
                        .padding(top = 8.dp, bottom = 16.dp).heightIn(min = 52.dp)) {
                        Icon(Icons.Default.Visibility, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(label(R.string.fr_preview))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementFilters(range: RangeChoice, choose: (RangeChoice) -> Unit,
    from: LocalDate, onFrom: (LocalDate) -> Unit, to: LocalDate, onTo: (LocalDate) -> Unit,
    accounts: List<Account>, picked: List<String>, select: (List<String>) -> Unit, notes: Boolean, update: (Boolean) -> Unit) {
    var dropdown by remember { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    VaultPanel {
        Column(Modifier.padding(14.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label(R.string.fr_period),style = MaterialTheme.typography.titleSmall)
            Box {
                OutlinedButton({ dropdown = true },Modifier.fillMaxWidth()) {
                    Text(label(range.labelId))
                    Icon(Icons.Default.ExpandMore,null)
                }
                DropdownMenu(dropdown, { dropdown = false }) {
                    RangeChoice.entries.forEach { option ->
                        DropdownMenuItem(text = { Text(label(option.labelId)) },
                            onClick = { choose(option); dropdown = false })
                    }
                }
            }
            if (range == RangeChoice.CUSTOM) {
                CalendarField(label(R.string.fr_from),from,onFrom)
                CalendarField(label(R.string.fr_to),to,onTo)
            }
            val all = accounts.isNotEmpty() && accounts.all { it.id in picked }
            TextButton({ expanded = !expanded }, Modifier.fillMaxWidth()) {
                Text(label(R.string.fr_accounts),Modifier.weight(1f))
                Text(if (all) label(R.string.extra_all_wallets) else label(R.string.safe_count, accounts.count { it.id in picked }))
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,null)
            }
            if (expanded) {
                ReportCheck(label(R.string.extra_all_wallets),all) { select(if (it) accounts.map { a -> a.id } else emptyList()) }
                val names = remember(accounts) { reportAccountNames(accounts) }
                accounts.forEach { wallet ->
                    val name = names.getValue(wallet.id)
                    ReportCheck(if (wallet.isArchived) label(R.string.fr_archived,name) else name,
                        wallet.id in picked) { select(if (it) picked + wallet.id else picked - wallet.id) }
                }
            }
            ReportCheck(label(R.string.fr_notes),notes,update)
        }
    }
}

@Composable
internal fun ReportCheck(text: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox, onValueChange = change).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Checkbox(checked, null)
        Text(text)
    }
}
