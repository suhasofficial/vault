package com.suhasofficially.vault.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.data.model.displayDate
import com.suhasofficially.vault.ui.theme.ClearDialogNavigation
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.*

internal suspend fun matchingEntries(history: List<VaultTransaction>, input: String): List<VaultTransaction> {
    val query = input.trim()
    if (query.isEmpty()) return emptyList()
    val latest = java.util.PriorityQueue<VaultTransaction>(compareBy { it.date.toLongOrNull() ?: 0L })
    history.forEachIndexed { index, row ->
        if (index % 128 == 0) currentCoroutineContext().ensureActive()
        if (row.deletedAt == null && (row.name.contains(query,true) || row.category.contains(query,true) ||
                row.description.contains(query,true))) {
            latest.add(row)
            if (latest.size > 30) latest.remove()
        }
    }
    return latest.sortedByDescending { it.date.toLongOrNull() ?: 0L }
}

private class Hit(val title: String, val info: String, val open: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultSearch(vm: MainViewModel, close: () -> Unit, plan: (PlanningFeature) -> Unit,
                         settings: (SettingsScreenType) -> Unit, editAccount: (String) -> Unit,
                         budget: () -> Unit, stats: () -> Unit, transaction: (VaultTransaction) -> Unit) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    val text = input.trim()
    val ledger by vm.ledger.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val debts by vm.debts.collectAsStateWithLifecycle()
    val loans by vm.loans.collectAsStateWithLifecycle()
    val goals by vm.savingsGoals.collectAsStateWithLifecycle()
    val bills by vm.bills.collectAsStateWithLifecycle()
    val rules by vm.recurringTransactions.collectAsStateWithLifecycle()
    val visible by vm.isBalanceVisible.collectAsStateWithLifecycle()
    val currency by vm.currencySymbol.collectAsStateWithLifecycle()
    val rows by key(text,ledger,visible) {
        produceState<List<VaultTransaction>?>(null) {
            if (visible && text.isNotEmpty()) {
                delay(160)
                val history = ledger.transactions
                value = withContext(Dispatchers.Default) { matchingEntries(history,text) }
            } else value = emptyList()
        }
    }
    val matches = buildList<Hit> {
        fun page(id: Int, open: () -> Unit) {
            val name = context.getString(id)
            if (text.isNotBlank() && name.contains(text,true)) add(Hit(name,"",open))
        }
        page(R.string.wallet_manage) { settings(SettingsScreenType.MANAGE_ACCOUNTS) }
        page(R.string.display_categories) { settings(SettingsScreenType.CATEGORIES) }
        page(R.string.display_backup_restore) { settings(SettingsScreenType.BACKUP) }
        page(R.string.display_personalisation) { settings(SettingsScreenType.PERSONALISATION) }
        page(R.string.app_language) { settings(SettingsScreenType.LANGUAGE) }
        page(R.string.display_currency) { settings(SettingsScreenType.CURRENCY) }
        page(R.string.display_notifications_reminders) { settings(SettingsScreenType.NOTIFICATIONS) }
        page(R.string.ui_app_lock) { settings(SettingsScreenType.MANAGE_ACCOUNTS) }
        page(R.string.desktop_title) { vm.showDesktop.value = true }
        page(R.string.planning_card_budget_title, budget)
        page(R.string.ui_stats, stats)
        page(R.string.planning_card_bills_title) { plan(PlanningFeature.BILLS) }
        page(R.string.planning_card_recurring_title) { plan(PlanningFeature.RECURRING) }
        page(R.string.v_subscriptions) { plan(PlanningFeature.RECURRING) }
        page(R.string.planning_card_debt_title) { plan(PlanningFeature.DEBT) }
        page(R.string.planning_card_goals_title) { plan(PlanningFeature.GOALS) }
        page(R.string.planning_card_loans_title) { plan(PlanningFeature.LOANS) }
        if (text.isNotEmpty() && visible) {
            fun result(name: String, kind: Int, action: () -> Unit) {
                if (name.contains(text,true)) add(Hit(name,context.getString(kind),action))
            }
            accounts.filterNot { it.isArchived }.forEach { result(it.name,R.string.v_account) { editAccount(it.id) } }
            categories.forEach { result(it.name,R.string.ui_category_alt) { settings(SettingsScreenType.CATEGORIES) } }
            bills.forEach { result(it.name,R.string.planning_card_bills_title) { plan(PlanningFeature.BILLS) } }
            debts.forEach { result(it.personName,R.string.planning_card_debt_title) { plan(PlanningFeature.DEBT) } }
            loans.forEach { result(it.name,R.string.planning_card_loans_title) { plan(PlanningFeature.LOANS) } }
            goals.forEach { result(it.name,R.string.planning_card_goals_title) { plan(PlanningFeature.GOALS) } }
            rules.forEach { result(it.name,R.string.planning_card_recurring_title) { plan(PlanningFeature.RECURRING) } }
            rows.orEmpty().forEach { row ->
                add(Hit(row.name, listOfNotNull(ledger.dateOf(row)?.displayDate(), row.category,
                    displayMoney(row.amount,currency)).joinToString(" · ")) { transaction(row) })
            }
        }
    }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        ClearDialogNavigation()
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).imePadding()) {
            OutlinedTextField(input, { input = it.take(120) }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(label(R.string.v_find)) }, leadingIcon = { Icon(Icons.Default.Search,null) })
            if (!visible) Text(label(R.string.v_hidden),Modifier.padding(vertical = 12.dp))
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false),contentPadding = PaddingValues(vertical = 14.dp)) {
                if (text.isBlank()) item { Text(label(R.string.v_find_hint)) }
                else if (matches.isEmpty() && rows != null) item { Text(label(R.string.v_no_match)) }
                items(matches) { hit ->
                    ListItem(headlineContent = { Text(hit.title) },
                        supportingContent = if (hit.info.isBlank()) null else ({ Text(hit.info) }),
                        modifier = Modifier.clickable { close(); hit.open() })
                }
            }
        }
    }
}
