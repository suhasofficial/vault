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
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.*
import java.text.NumberFormat
import java.time.LocalDate

internal fun displayMoney(amount: Double, symbol: String) = symbol + NumberFormat.getNumberInstance().apply {
    maximumFractionDigits = 2
}.format(amount)

@Composable
internal fun EverydayPreferences(vm: MainViewModel) {
    var page by rememberSaveable { mutableStateOf("") }
    val suggest by vm.suggest.collectAsState()
    SettingsDivider()
    SettingsDetailItemInGroup(Icons.Default.Devices, label(R.string.desktop_title), label(R.string.desktop_sub)) { vm.showDesktop.value = true }
    SettingsDivider()
    SettingsDetailItemInGroup(Icons.Default.Restore, label(R.string.bin_title), label(R.string.bin_hint)) { page = "bin" }
    SettingsDivider()
    ListItem(headlineContent = { Text(label(R.string.smart_suggest)) },
        supportingContent = { Text(label(R.string.smart_hint)) },
        trailingContent = { Switch(suggest, vm::suggestionsEnabled) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
    when (page) {
        "bin" -> RecycleBin(vm) { page = "" }
    }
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
                             symbol: String, choose: (VaultTransaction) -> Unit) {
    val enabled by vm.suggest.collectAsState()
    if (!enabled || query.trim().length < 2) return
    val matches by produceState(emptyList<VaultTransaction>(), query, type, accounts) {
        value = emptyList()
        delay(220)
        val valid = accounts.map { it.id }.toSet()
        value = vm.suggestions(query,type).filter { it.accountId in valid && !it.isOpening }
            .groupBy { Triple(it.name.lowercase(), it.category, it.accountId) }.values
            .sortedByDescending { it.size }.take(3).map { it.first() }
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
