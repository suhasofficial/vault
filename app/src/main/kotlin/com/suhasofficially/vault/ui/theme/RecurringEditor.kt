package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.*
import java.time.format.*
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID

private val cycles = listOf("weekly","biweekly","monthly","quarterly","yearly","custom","daily")
private val units = listOf("days","weeks","months")

@Composable
internal fun billDateLabel(bill: Bill): String {
    val today = LocalDate.now()
    val due = bill.nextDue(today) ?: return stringResource(R.string.rule_ended)
    val cycle = if (bill.isRecurring) cycleName(bill.asRule(today)) else stringResource(R.string.bill_once)
    return stringResource(R.string.bill_date_cycle, cycle, due.displayDate())
}

@Composable
internal fun cycleName(rule: RecurringTransaction): String {
    if (rule.frequency == "custom") {
        val count = rule.intervalCount ?: 1
        val label = when (rule.intervalUnit) {
            "months" -> R.plurals.interval_month
            "weeks" -> R.plurals.interval_week
            else -> R.plurals.interval_day
        }
        return androidx.compose.ui.res.pluralStringResource(label, count, count)
    }
    return stringArrayResource(R.array.rule_cycles).getOrNull(cycles.indexOf(rule.frequency)) ?: rule.frequency
}

@Composable
internal fun nextLabel(rule: RecurringTransaction): String {
    if (!rule.isActive && rule.copy(isActive = true).nextDate(LocalDate.now()) != null) return stringResource(R.string.rule_paused)
    val date = rule.nextDate(LocalDate.now()) ?: return stringResource(R.string.rule_ended)
    return stringResource(R.string.rule_next, date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
}

@Composable
internal fun EntryBlock(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalendarField(label: String, date: LocalDate, change: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.CalendarMonth, null)
        Spacer(Modifier.width(8.dp))
        Text(label + " · " + date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
    }
    if (picking) {
        DatePickerModal({ selected ->
            selected?.let { change(LocalDate.ofEpochDay(Math.floorDiv(it, 86400000L))) }
        }, { picking = false }, date)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RecurringEditor(viewModel: MainViewModel, rt: RecurringTransaction?, newSubscription: Boolean = false, onDismiss: () -> Unit) {
    val accounts by viewModel.activeAccounts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val symbol by viewModel.currencySymbol.collectAsState()
    val today = LocalDate.now()
    val id = rememberSaveable { rt?.id ?: UUID.randomUUID().toString() }
    var name by rememberSaveable { mutableStateOf(rt?.name.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(rt?.amount?.toString().orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(rt?.type ?: "expense") }
    var category by rememberSaveable { mutableStateOf(rt?.category.orEmpty()) }
    var account by rememberSaveable { mutableStateOf(rt?.accountId.orEmpty()) }
    var destination by rememberSaveable { mutableStateOf(rt?.destinationId.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(rt?.note.orEmpty()) }
    var cycle by rememberSaveable { mutableStateOf(rt?.frequency ?: "monthly") }
    var unit by rememberSaveable { mutableStateOf(rt?.intervalUnit ?: "months") }
    var interval by rememberSaveable { mutableStateOf((rt?.intervalCount ?: 1).toString()) }
    var subscription by rememberSaveable { mutableStateOf(newSubscription || rt?.subscriptionKind != null) }
    var trial by rememberSaveable { mutableStateOf(rt?.subscriptionKind == "trial") }
    var active by rememberSaveable { mutableStateOf(rt?.isActive ?: true) }
    var start by rememberSaveable { mutableStateOf(
        if (rt?.startDate?.toLongOrNull() != null) rt.copy(isActive = true).nextDate(today) ?: today
        else storedDate(rt?.startDate) ?: today) }
    var end by rememberSaveable { mutableStateOf(storedDate(rt?.endDate)) }
    var selectedIcon by rememberSaveable { mutableStateOf(rt?.iconId?.takeUnless { it == "wallet" }) }
    val icon = selectedIcon ?: Services.match(name) ?: "recurring_plan"
    var picking by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val transfer = kind == "transfer"
    val custom = cycle == "custom"
    val value = amount.replace(',', '.').toDoubleOrNull() ?: 0.0
    val rule = RecurringTransaction(id, name.trim(), value, kind, if (transfer) "Transfer" else category, account,
        cycle, start.dayOfMonth, start.dayOfWeek.value % 7 + 1, start.toString(), rt?.lastExecuted.orEmpty(),
        active, note.trim(), destination.takeIf { transfer }, end?.toString(),
        if (custom) interval.toIntOrNull() else 1, if (custom) unit else null, icon, rt?.lastOccurrence,
        if (rt != null && (!rt.isActive || rt.startDate != start.toString() || rt.frequency != cycle ||
            rt.intervalCount != (if (custom) interval.toIntOrNull() else 1) || rt.intervalUnit != unit.takeIf { custom }))
            today.toString() else rt?.resumeFrom,
        subscriptionKind = if (!subscription || kind != "expense") null
            else if (trial && rt?.lastOccurrence == null) "trial" else "paid")
    val validDates = (start >= today || rt?.startDate == start.toString()) && (end == null || end!! >= start) &&
        (!custom || (interval.toIntOrNull() ?: 0) in 1..10000) && (!active || rule.nextDate(today) != null)
    val valid = validDates && name.isNotBlank() && value.isFinite() && value > 0 &&
        accounts.any { it.id == account } && if (transfer) destination != account && accounts.any { it.id == destination }
        else categories.any { it.type == kind && it.name == category } || (rt != null && category == rt.category && kind == rt.type)
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    VaultEntryEditor(
        title = stringResource(if (rt == null) R.string.recurring_add_title else R.string.recurring_edit_title),
        action = stringResource(R.string.recurring_action_save),
        enabled = valid, onDismiss = onDismiss,
        onSave = { viewModel.saveRule(rule, rt == null); onDismiss() },
        onDelete = if (rt == null) null else ({ deleting = true })
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TransactionTabs(kind) { kind = it; category = "" }
            if (kind == "expense") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.v_subscription), Modifier.weight(1f))
                    Switch(subscription, { subscription = it })
                }
                if (subscription) {
                    if (rt?.lastOccurrence == null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(trial, { trial = it })
                            Text(stringResource(R.string.v_trial))
                        }
                    }
                    Text(stringResource(R.string.v_subscription_tip), style = MaterialTheme.typography.bodySmall)
                }
            }
            EntryBlock(stringResource(R.string.recurring_name_label)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = { picking = true }) {
                        Icon(IconMapper.getIconById(icon), stringResource(R.string.rule_icon), tint = Services.tint(icon, MaterialTheme.colorScheme.onSurface))
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(name, { name = it }, Modifier.weight(1f), singleLine = true,
                        label = { Text(stringResource(R.string.recurring_name_placeholder)) }, keyboardOptions = words)
                }
                OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.recurring_amount_label, symbol)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), keyboardOptions = words,
                    label = { Text(stringResource(R.string.recurring_note_label)) })
            }
            EntryBlock(stringResource(if (transfer) R.string.rule_from else R.string.recurring_account_label)) {
                if (accounts.isEmpty()) Text(stringResource(R.string.rule_need_wallet))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accounts.forEach { a -> AccountChip(a, account == a.id) {
                        account = a.id
                        if (destination == account) destination = ""
                    } }
                }
                if (transfer) {
                    Text(stringResource(R.string.rule_to))
                    if (accounts.size < 2) Text(stringResource(R.string.rule_need_two))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        accounts.filter { it.id != account }.forEach { a ->
                            AccountChip(a, destination == a.id) { destination = a.id }
                        }
                    }
                } else {
                    Text(stringResource(R.string.recurring_category_label))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.filter { it.type == kind }.forEach { c ->
                            CategoryChip(c, category == c.name) { category = c.name }
                        }
                    }
                }
            }
            EntryBlock(stringResource(R.string.rule_cycle)) {
                CycleFields(cycle, interval, unit, start, end, { cycle = it }, { interval = it },
                    { unit = it }, { start = it }, { end = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.rule_active), Modifier.weight(1f))
                    Switch(active, { active = it })
                }
                Text(if (validDates) nextLabel(rule) else stringResource(R.string.rule_dates_error),
                    color = if (validDates) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                Text(stringResource(R.string.rule_dates_hint), style = MaterialTheme.typography.bodySmall)
            }
            if (rt != null) EntryBlock(stringResource(R.string.rule_history)) {
                val history = remember(transactions, id) { transactions.filter { it.recurringId == id &&
                    (it.pairId == null || it.type == "expense") }.sortedByDescending { it.date.toLongOrNull() } }
                if (history.isEmpty()) Text(stringResource(R.string.rule_history_empty))
                history.take(30).forEach {
                    Text("${storedDate(it.date)?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))}  ·  ${formatCurrency(it.amount, symbol).text}")
                }
            }
        }
        if (picking) IconPickerBottomSheet(currentIconId = icon, onIconSelected = { selectedIcon = it; picking = false },
            onDismiss = { picking = false }, accentColor = MaterialTheme.colorScheme.primary)
        if (deleting && rt != null) AlertDialog(onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.recurring_delete_title)) },
            text = { Text(stringResource(R.string.recurring_delete_msg)) },
            confirmButton = { TextButton(onClick = { viewModel.deleteRecurringTransaction(rt); onDismiss() }) {
                Text(stringResource(R.string.common_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.common_cancel)) } })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CycleFields(
    cycle: String, interval: String, unit: String, start: LocalDate, end: LocalDate?,
    changeCycle: (String) -> Unit, changeInterval: (String) -> Unit, changeUnit: (String) -> Unit,
    changeStart: (LocalDate) -> Unit, changeEnd: (LocalDate?) -> Unit
) {
    val today = LocalDate.now()
    val custom = cycle == "custom"
    val labels = stringArrayResource(R.array.rule_cycles)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cycles.forEachIndexed { i, key ->
            FilterChip(colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                selectedLabelColor = MaterialTheme.colorScheme.primary), selected = cycle == key, onClick = { changeCycle(key) }, label = { Text(labels[i]) })
        }
    }
    if (custom) {
        OutlinedTextField(interval, { changeInterval(it.filter(Char::isDigit).take(5)) }, singleLine = true,
            label = { Text(stringResource(R.string.rule_custom)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        VaultSegments(stringArrayResource(R.array.rule_units).toList(), units.indexOf(unit)) { changeUnit(units[it]) }
    }
    if (cycle == "weekly") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DayOfWeek.values().forEach { day ->
                FilterChip(start.dayOfWeek == day, { changeStart(maxOf(today, start).with(TemporalAdjusters.nextOrSame(day))) },
                    label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) })
            }
        }
    }
    when (cycle) {
        "monthly" -> Text(stringResource(R.string.rule_monthly))
        "biweekly" -> Text(stringResource(R.string.rule_biweekly))
        "quarterly" -> Text(stringResource(R.string.rule_quarterly))
        "yearly" -> Text(stringResource(R.string.rule_yearly))
    }
    CalendarField(stringResource(R.string.rule_start), start) { changeStart(it) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.rule_forever), Modifier.weight(1f))
        Switch(end == null, { changeEnd(if (it) null else maxOf(start,today).plusYears(1)) })
    }
    end?.let { CalendarField(stringResource(R.string.rule_end), it) { date -> changeEnd(date) } }
}
