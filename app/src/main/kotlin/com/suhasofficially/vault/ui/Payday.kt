package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.displayDate
import com.suhasofficially.vault.ui.theme.VaultEntryEditor
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate

private fun reserveInput(text: String) = text.ifBlank { "0" }.replace(',', '.').toBigDecimalOrNull()
    ?.takeIf { it.signum() >= 0 && it.scale() in 0..2 }

@Composable
internal fun PaydayCard(vm: MainViewModel, today: LocalDate, symbol: String, visible: Boolean) {
    // Dispose the entire plan, including drafts and asynchronous work, when balances are hidden.
    if (!visible) {
        Surface(Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(label(R.string.v_safe),style = MaterialTheme.typography.titleSmall)
                Text(label(R.string.v_hidden),style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }
    VisiblePaydayCard(vm,today,symbol)
}

@Composable
private fun VisiblePaydayCard(vm: MainViewModel, today: LocalDate, symbol: String) {
    val prefs = LocalContext.current.getSharedPreferences("vault_prefs",0)
    var enabled by remember { mutableStateOf(prefs.contains("payday.day")) }
    var open by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    fun amount(n: BigDecimal) = displayMoney(n.toDouble(),symbol)
    val book = if (enabled || open) vm.cashBook.collectAsStateWithLifecycle(initialValue = null).value else null
    key(open,revision) {
        var day by remember { mutableStateOf(prefs.getString("payday.day","1").orEmpty()) }
        var buffer by remember { mutableStateOf(prefs.getString("payday.buffer","").orEmpty()) }
        var savings by remember { mutableStateOf(prefs.getString("payday.savings","").orEmpty()) }
        var selection by remember { mutableStateOf(prefs.getStringSet("payday.accounts",null)?.toSet()) }
        var skipped by remember { mutableStateOf(prefs.getStringSet("payday.skipped",null).orEmpty().toSet()) }
        val ids = selection ?: book?.wallets.orEmpty().mapTo(mutableSetOf()) { it.id }
        val payday = day.toIntOrNull() ?: 0
        val plan by key(book, today, payday, ids) {
            produceState<Pair<Boolean,CashPlan?>>(false to null) {
                if (book != null) value = true to withContext(Dispatchers.Default) { book.plan(today,payday,ids) }
            }
        }
        val cash = plan.second
        val cushion = reserveInput(buffer)
        val setAside = reserveInput(savings)
        val left = if (cash != null && cushion != null && setAside != null)
            cash.left(cushion,setAside,skipped) else null
        val overlap = cash?.hasOverlap(skipped) == true
        val invalid = payday !in 1..31 || ids.none { id -> book?.wallets?.any { it.id == id } == true }
        val short = left != null && left.signum() < 0
        val caption = when {
            !enabled && !open -> label(R.string.safe_help)
            !plan.first -> null
            invalid || cushion == null || setAside == null -> label(R.string.v_plan_pick)
            cash == null || left == null -> label(R.string.v_plan_overflow)
            overlap -> label(R.string.v_overlap)
            short -> label(R.string.v_shortfall,amount(-left))
            else -> label(R.string.safe_today,amount(cash.daily(left)))
        }
        val detail = if (cash != null && left != null && !overlap) {
            if (short) label(R.string.safe_date,cash.until.displayDate())
            else label(R.string.safe_until,amount(left),cash.until.displayDate())
        } else null
        val accent = MaterialTheme.colorScheme.primary
        val large = enabled && cash != null && left != null && !overlap
        val warning = if (short) MaterialTheme.colorScheme.error else accent
        Surface(onClick = { open = true }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Savings,null,tint = accent,modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(9.dp))
                    Text(label(R.string.v_safe),Modifier.weight(1f),style = MaterialTheme.typography.titleSmall)
                    Icon(if (enabled) Icons.Default.Tune else Icons.Default.Add,null,tint = accent)
                }
                if (caption != null) Text(caption, color = if (large) warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyMedium,
                    fontWeight = if (large) FontWeight.Bold else FontWeight.Normal)
                if (detail != null) Text(detail,style = MaterialTheme.typography.bodySmall)
                if (cash?.incomplete == true) Text(label(R.string.safe_caution),style = MaterialTheme.typography.bodySmall)
            }
        }
        if (open) {
            var reset by remember { mutableStateOf(false) }
            VaultEntryEditor(label(R.string.v_safe),label(R.string.v_save),left != null,
                onDismiss = { open = false },
                onSave = {
                    val relevant = cash?.items?.mapTo(hashSetOf()) { it.id }.orEmpty()
                    prefs.edit().putString("payday.day",day).putString("payday.savings",savings)
                        .putString("payday.buffer",buffer).putStringSet("payday.accounts",ids.toSet())
                        .putStringSet("payday.skipped",skipped.intersect(relevant)).apply()
                    enabled = true
                    open = false
                    revision++
                },
                headerAction = { if (enabled) TextButton({ reset = true }) { Text(label(R.string.v_clear)) } }
            ) {
                Column(Modifier.fillMaxWidth(),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (caption != null) Text(caption,style = if (left != null && !overlap) MaterialTheme.typography.headlineMedium
                        else MaterialTheme.typography.bodyLarge,color = warning,fontWeight = FontWeight.Bold)
                    if (detail != null) Text(detail)
                    OutlinedTextField(day,{ if (it.length <= 2 && it.all(Char::isDigit)) day = it },
                        Modifier.fillMaxWidth(),label = { Text(label(R.string.v_payday)) },singleLine = true,
                        isError = payday !in 1..31, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    val wallets = book?.wallets.orEmpty()
                    val count = wallets.count { it.id in ids }
                    PlanGroup(label(R.string.v_spendable),label(R.string.safe_count,count),expand = count == 0 && book != null) {
                        wallets.forEach { wallet ->
                            ReportCheck(wallet.name + " · " + displayMoney(wallet.balance,symbol),wallet.id in ids) {
                                selection = if (it) ids + wallet.id else ids - wallet.id
                            }
                        }
                    }
                    PlanGroup(label(R.string.safe_extra), if (cushion == null || setAside == null) "—" else amount(cushion + setAside)) {
                        ReserveField(buffer,R.string.v_buffer) { buffer = it }
                        ReserveField(savings,R.string.v_save_reserve) { savings = it }
                    }
                    if (cash != null && left != null) {
                        val reserved = cash.items.filterNot { it.id in skipped }.sumOf { it.amount }
                        if (cash.incomplete) Text(label(R.string.v_plan_unknown),style = MaterialTheme.typography.bodySmall)
                        if (cash.items.isNotEmpty()) PlanGroup(label(R.string.safe_payments),amount(reserved),expand = overlap) {
                            Text(label(R.string.v_plan_dues),style = MaterialTheme.typography.bodySmall)
                            cash.items.forEach { payment ->
                                val source = when (payment.id.substringBefore(':')) {
                                    "bill" -> R.string.v_from_bill
                                    "recurring" -> R.string.v_from_rule
                                    else -> R.string.v_from_plan
                                }
                                val name = if (payment.id in cash.overlaps) label(source,payment.name) else payment.name
                                ReportCheck(name + " · " + payment.date.displayDate() + " · " + amount(payment.amount),
                                    payment.id !in skipped) { skipped = if (it) skipped - payment.id else skipped + payment.id }
                            }
                        }
                        PlanGroup(label(R.string.safe_explain), "") {
                            Text(label(R.string.safe_short))
                            ReviewRow(label(R.string.v_plan_cash),amount(cash.cash))
                            ReviewRow(label(R.string.v_plan_reserved),amount(cash.cash - left))
                            ReviewRow(label(R.string.v_plan_left),amount(left))
                            ReviewRow(label(R.string.safe_days),cash.days.toString())
                            Text(label(R.string.v_plan_note),style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (reset) AlertDialog(onDismissRequest = { reset = false }, text = { Text(label(R.string.safe_reset)) },
                dismissButton = { TextButton({ reset = false }) { Text(label(R.string.common_cancel)) } },
                confirmButton = {
                    TextButton({
                        val editor = prefs.edit()
                        listOf("day","accounts","buffer","savings","skipped").forEach { editor.remove("payday." + it) }
                        editor.apply()
                        enabled = false
                        open = false
                        revision++
                    }) { Text(label(R.string.v_clear)) }
                })
        }
    }
}

@Composable
private fun PlanGroup(title: String, detail: String, expand: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(expand) }
    Surface(Modifier.fillMaxWidth(),shape = MaterialTheme.shapes.large,color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.heightIn(min = 58.dp).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, Modifier.weight(1f),style = MaterialTheme.typography.titleSmall)
                if (detail.isNotEmpty()) Text(detail,style = MaterialTheme.typography.bodySmall)
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,null)
            }
            if (expanded) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),content = content)
        }
    }
}

@Composable
private fun ReserveField(input: String, title: Int, change: (String) -> Unit) {
    OutlinedTextField(input, { if (it.length <= 14 && it.all { c -> c in "0123456789.," }) change(it) },
        Modifier.fillMaxWidth(), label = { Text(label(title)) }, singleLine = true,
        isError = reserveInput(input) == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}
