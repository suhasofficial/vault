package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import com.suhasofficially.vault.ui.theme.VaultPanel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.*
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
internal fun WalletCheck(vm: MainViewModel, id: String, close: () -> Unit) {
    val accounts by vm.activeAccounts.collectAsState()
    val transactions by vm.transactions.collectAsState()
    val symbol by vm.currencySymbol.collectAsState()
    val wallet = accounts.find { it.id == id }
    val writer = rememberFormWriter()
    val requestId = rememberSaveable(id) { UUID.randomUUID().toString() }
    var checked by remember(id) { mutableStateOf(HashSet(vm.clearedKeys(id))) }
    var raw by rememberSaveable(id) { mutableStateOf("") }
    val actual = raw.trim().replace(',', '.').toBigDecimalOrNull()?.takeIf {
        raw.trim().matches(Regex("[-+]?\\d{1,14}([.,]\\d{1,2})?"))
    }
    var confirmation by remember { mutableStateOf<Reconciliation?>(null) }
    val activity by produceState<List<Pair<VaultTransaction,String>>?>(null, transactions, id) {
        val ledger = transactions
        value = withContext(Dispatchers.Default) {
            ledger.filter { it.accountId == id && it.historyOnly != true && it.deletedAt == null }
                .sortedByDescending { it.date.toLongOrNull() }.map { it to it.clearingKey() }
        }
    }
    // Editing the bank balance only changes the comparison, never the set of cleared payments.
    val rows = activity
    val selected = checked
    val input = remember(wallet, rows, selected) { Any() }
    val snapshot by key(input) {
        produceState<Reconciliation?>(null) {
            if (wallet == null || rows == null) return@produceState
            value = withContext(Dispatchers.Default) { reconcileActivity(wallet, rows, selected, null) }
        }
    }
    val review = remember(snapshot, actual, wallet) {
        snapshot?.takeIf { it.wallet == wallet }?.copy(actual = actual)
    }
    val hasPayments = !rows.isNullOrEmpty()
    val focus = LocalFocusManager.current
    val title = label(R.string.reconcile_title)
    fun submit(current: Reconciliation, adjust: Boolean) {
        writer.submit({ vm.reconcileWallet(current, if (adjust) title else null, requestId) }) { close() }
    }
    val current = review
    ProfilePage(label(R.string.reconcile_wallet), { if (!writer.busy) close() },
        secure = true, fitActions = true) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("walletCheckList"),
            contentPadding = PaddingValues(start = 18.dp, top = 8.dp, end = 18.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (wallet == null) item { Text(label(R.string.reconcile_missing)) }
            else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ReviewRow(wallet.name, displayMoney(wallet.balance, symbol))
                        OutlinedTextField(raw, { raw = it }, label = { Text(label(R.string.reconcile_actual)) },
                            singleLine = true, enabled = !writer.busy, isError = raw.isNotBlank() && actual == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                            modifier = Modifier.fillMaxWidth().testTag("actualBalance"))
                        if (raw.isNotBlank() && actual == null) {
                            Text(label(R.string.reconcile_invalid), color = MaterialTheme.colorScheme.error)
                        }
                        if (rows != null) Text(label(if (hasPayments) R.string.reconcile_guide else R.string.reconcile_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (current != null && (hasPayments || actual != null)) VaultPanel {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (hasPayments) ReviewRow(label(R.string.reconcile_cleared),
                                    displayMoney(current.clearedBalance.toDouble(), symbol))
                                current.difference?.let { delta ->
                                    if (delta.signum() == 0) Text(label(R.string.reconcile_match),
                                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                    else {
                                        Text(label(if (delta.signum() > 0) R.string.reconcile_more else R.string.reconcile_less,
                                            displayMoney(delta.abs().toDouble(), symbol)), fontWeight = FontWeight.SemiBold)
                                        Text(label(R.string.reconcile_tip), style = MaterialTheme.typography.bodySmall)
                                        OutlinedButton(onClick = { focus.clearFocus(); confirmation = current },
                                            enabled = !writer.busy, modifier = Modifier.fillMaxWidth().testTag("adjustReview")) {
                                            Text(label(R.string.reconcile_adjust))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (hasPayments) item {
                    val all = current != null && current.cleared == current.keys
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label(R.string.reconcile_count, current?.cleared?.size ?: 0, rows.orEmpty().size),
                            Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        TextButton(enabled = current != null && !writer.busy, onClick = {
                            focus.clearFocus()
                            checked = if (all) hashSetOf() else HashSet(current?.keys.orEmpty())
                        }) { Text(label(if (all) R.string.reconcile_none else R.string.reconcile_all)) }
                    }
                }
                items(rows.orEmpty(), key = { it.first.id }) { (row, key) ->
                    val tick = key in checked
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .toggleable(tick, enabled = !writer.busy, role = Role.Checkbox) {
                            focus.clearFocus()
                            checked = HashSet(checked).apply { if (it) add(key) else remove(key) }
                        }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Checkbox(tick, onCheckedChange = null)
                        Column(Modifier.weight(1f)) {
                            val sign = if (row.cashDelta < 0) "−" else "+"
                            ReviewRow(row.name.ifBlank { row.category }, sign + displayMoney(kotlin.math.abs(row.cashDelta), symbol))
                            Text(storedDate(row.date)?.displayDate().orEmpty(), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (hasPayments) item {
                    Text(label(R.string.reconcile_local), Modifier.testTag("walletCheckEnd"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (wallet != null) Button(onClick = { if (hasPayments) current?.let { submit(it, false) } else close() },
            enabled = current != null && !writer.busy && (raw.isBlank() || actual != null),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 8.dp, bottom = 16.dp)
                .heightIn(min = 52.dp)) { Text(label(if (hasPayments) R.string.reconcile_save else R.string.ui_done)) }
    }
    confirmation?.let { reviewed ->
        AlertDialog(onDismissRequest = { confirmation = null }, title = { Text(title) },
            text = { Text(label(R.string.reconcile_confirm, reviewed.wallet.name,
                displayMoney(requireNotNull(reviewed.difference).toDouble(), symbol),
                displayMoney(requireNotNull(reviewed.adjusted).toDouble(), symbol))) },
            confirmButton = { Button(onClick = { confirmation = null; submit(reviewed, true) },
                enabled = !writer.busy && reviewed == review) { Text(label(R.string.ui_save)) } },
            dismissButton = { TextButton(onClick = { confirmation = null }) { Text(label(R.string.ui_cancel)) } })
    }
}
