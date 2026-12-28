package com.suhasofficially.vault.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.data.ruleOffer
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.text.NumberFormat
import java.time.LocalDate

internal fun displayMoney(amount: Double, symbol: String) = symbol + NumberFormat.getNumberInstance().apply {
    maximumFractionDigits = 2
}.format(amount)

@Composable
internal fun RecoveryPreference(vm: MainViewModel) {
    var showBin by rememberSaveable { mutableStateOf(false) }
    val count by remember(vm, showBin) {
        vm.recentlyDeleted.map { visibleBinGroups(it, System.currentTimeMillis()).size }
            .catch { emit(-1) }
    }.collectAsState(initial = -1)
    val hint = if (count > 0) androidx.compose.ui.res.pluralStringResource(R.plurals.bin_available, count, count)
        else label(R.string.bin_hint)
    SettingsDetailItemInGroup(Icons.Default.Restore, label(R.string.bin_title), hint) { showBin = true }
    if (showBin) RecycleBin(vm) { showBin = false }
}

@Composable
internal fun RollControl(vm: MainViewModel, base: Budget, effective: Budget, symbol: String) {
    var edit by remember { mutableStateOf(false) }
    TextButton(onClick = { edit = true }) {
        Text(if (base.rollover == null) label(R.string.roll_title)
            else label(R.string.roll_applied, displayMoney(base.limit,symbol), displayMoney(money(effective.limit - base.limit),symbol)))
    }
    if (!edit) return
    var mode by remember { mutableStateOf(base.rollover) }
    var cap by remember { mutableStateOf(base.rolloverCap?.toString().orEmpty()) }
    val value = cap.toDoubleOrNull()
    AlertDialog(onDismissRequest = { edit = false }, title = { Text(base.category) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(label(R.string.roll_hint))
            listOf(null to R.string.roll_reset, "unused" to R.string.roll_unused, "both" to R.string.roll_both).forEach { (key, title) ->
                FilterChip(selected = mode == key, onClick = { mode = key }, label = { Text(label(title)) })
            }
            if (mode != null) OutlinedTextField(cap, { cap = it.replace(',', '.') }, singleLine = true,
                label = { Text(label(R.string.roll_cap)) })
        }
    }, confirmButton = { TextButton(enabled = mode == null || cap.isBlank() || (value != null && value.isFinite() && value >= 0),
        onClick = { vm.setRollover(base, mode, value.takeIf { mode != null }); edit = false }) { Text(label(android.R.string.ok)) } },
        dismissButton = { TextButton(onClick = { edit = false }) { Text(label(android.R.string.cancel)) } })
}

@Composable
internal fun MerchantChoices(vm: MainViewModel, query: String, type: String, accounts: List<Account>,
                             symbol: String, categories: List<Category>, allowRule: Boolean,
                             choose: (VaultTransaction) -> Unit) {
    val enabled by vm.suggest.collectAsState()
    if (!enabled || query.trim().length < 2) return
    val rules by vm.merchantRules.all.collectAsState()
    val active = rules.firstOrNull { it.matches(query, type) }
    val current = categories.firstOrNull { it.id == active?.categoryId }
    val recent by produceState(emptyList<VaultTransaction>(), query, type, accounts) {
        value = emptyList()
        delay(220)
        val valid = accounts.map { it.id }.toSet()
        value = vm.suggestions(query,type).filter { it.accountId in valid && !it.isOpening }
    }
    val matches = remember(recent) {
        recent.groupBy { Triple(it.name.lowercase(), it.category, it.accountId) }.values
            .sortedByDescending { it.size }.take(3).map { it.first() }
    }
    if (active != null && current != null && allowRule) {
        TextButton(onClick = { vm.merchantRules.forget(active) }) { Text(label(R.string.merchant_rule_active, current.name)) }
    } else if (allowRule) {
        ruleOffer(query, type, recent, categories)?.let { offer ->
            val category = categories.first { it.id == offer.categoryId }
            TextButton(onClick = { vm.merchantRules.remember(offer) }) {
                Text(label(R.string.merchant_rule_offer, category.name, offer.merchant))
            }
        }
    }
    if (matches.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        matches.forEach { item ->
            AssistChip(onClick = { choose(item) }, label = {
                Text(item.name + " · " + item.category + " · " + accounts.find { it.id == item.accountId }?.name.orEmpty() +
                    " · " + displayMoney(item.amount,symbol))
            })
        }
    }
}

@Composable
internal fun RuleList(vm: MainViewModel, close: () -> Unit) {
    val rules by vm.merchantRules.all.collectAsState()
    val enabled by vm.suggest.collectAsState()
    val categories by vm.categories.collectAsState()
    ProfilePage(label(R.string.merchant_rule_manage), close, secure = true) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text(label(R.string.merchant_rule_help)) }
            if (!enabled) item { Text(label(R.string.merchant_rule_paused)) }
            items(rules) { rule ->
                val category = categories.find { it.id == rule.categoryId }
                ListItem(headlineContent = { Text(rule.merchant) },
                    supportingContent = {
                        val type = label(if (rule.type == "income") R.string.screen_income else R.string.screen_expense)
                        Text(type + " · " + (category?.name ?: "—"))
                    },
                    trailingContent = {
                        IconButton(onClick = { vm.merchantRules.forget(rule) }) {
                            Icon(Icons.Default.Delete, label(R.string.merchant_rule_remove, rule.merchant))
                        }
                    })
            }
        }
    }
}
