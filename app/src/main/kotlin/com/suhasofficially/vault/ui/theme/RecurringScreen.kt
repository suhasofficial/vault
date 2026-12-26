package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.RecurringTransaction
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val recurringTransactions by viewModel.recurringTransactions.collectAsState(initial = emptyList())
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currentAccent = MaterialTheme.colorScheme.primary
    val currency by viewModel.currencySymbol.collectAsState()

    var showAddBottomSheet by remember { mutableStateOf(false) }
    var selectedRt by remember { mutableStateOf<RecurringTransaction?>(null) }

    var filter by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val wallets by viewModel.accounts.collectAsState()
    val archived = remember(wallets) { wallets.filter { it.isArchived }.mapTo(mutableSetOf()) { it.id } }
    var subscriptions by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val visible = remember(recurringTransactions, filter, subscriptions) {
        recurringTransactions.filter { (!subscriptions || it.subscriptionKind != null && it.type == "expense") &&
            (filter == 0 || it.isActive == (filter == 1)) }
    }
    SchedulePage(
        title = R.string.recurring_appbar_title, label = R.string.recurring_header_label,
        subtitle = R.string.recurring_header_title,
        addLabel = R.string.ui_add_recurring_transaction, dark = isDarkMode,
        tabs = listOf(R.string.ui_all, R.string.rule_active, R.string.rule_paused),
        filter = filter, select = { filter = it },
        extra = {
            SubscriptionSummary(viewModel, recurringTransactions, subscriptions, currency) {
                subscriptions = !subscriptions
                filter = 0
            }
        }, emptyIcon = Icons.Default.Autorenew,
        emptyMessage = when {
            recurringTransactions.isEmpty() -> R.string.recurring_empty
            visible.isEmpty() -> R.string.filter_none
            else -> null
        },
        back = onBack, add = { filter = 0; selectedRt = null; showAddBottomSheet = true }
    ) {
        items(visible, key = { it.id }) { rt ->
            RecurringItem(
                rt = rt, currency = currency,
                blocked = rt.accountId in archived || rt.destinationId in archived,
                isDarkMode = isDarkMode,
                accentColor = currentAccent,
                onEdit = {
                    selectedRt = rt
                    showAddBottomSheet = true
                },
                onToggle = { viewModel.toggleRecurringTransaction(rt) },
                onExecute = { viewModel.executeRecurringTransaction(rt) }
            )
        }
    }

    if (showAddBottomSheet) {
        RecurringEditor(
            viewModel = viewModel,
            rt = selectedRt,
            newSubscription = selectedRt == null && subscriptions,
            onDismiss = { showAddBottomSheet = false }
        )
    }

}

@Composable
fun RecurringItem(
    rt: RecurringTransaction,
    currency: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onExecute: () -> Unit,
    blocked: Boolean = false
) {
    var showExecuteConfirm by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = PlanningCardStyle.cardElevation(isDarkMode),
                shape = PlanningCardStyle.cardShape
            )
            .clickable { onEdit() },
        shape = PlanningCardStyle.cardShape,
        colors = CardDefaults.cardColors(containerColor = PlanningCardStyle.cardBackground(isDarkMode)),
        border = BorderStroke(PlanningCardStyle.cardBorderWidth, PlanningCardStyle.cardBorderColor(isDarkMode))
    ) {
        Column(modifier = Modifier.padding(PlanningCardStyle.cardPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(PlanningCardStyle.iconCircleSize)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = IconMapper.getIconById(rt.displayIcon()),
                            contentDescription = null,
                            tint = Services.tint(rt.displayIcon(), MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(PlanningCardStyle.cardInternalSpacing))
                    Column {
                        Text(
                            text = rt.name,
                            fontSize = PlanningCardStyle.cardTitleSize,
                            fontWeight = PlanningCardStyle.cardTitleWeight,
                            color = PlanningCardStyle.cardTitleColor(isDarkMode)
                        )
                        Text(
                            text = rt.category,
                            fontSize = PlanningCardStyle.cardSubtitleSize,
                            color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(0.85f)) {
                    Text(
                        text = formatCurrency(rt.amount, currency, when (rt.type) { "expense" -> "−"; "income" -> "+"; else -> "" }),
                        fontSize = PlanningCardStyle.amountSize,
                        fontWeight = PlanningCardStyle.amountWeight,
                        color = when (rt.type) { "expense" -> MaterialTheme.colorScheme.error; "income" -> MaterialTheme.colorScheme.incomeColor; else -> accentColor }
                    )
                    Switch(
                        enabled = !blocked,
                        checked = rt.isActive,
                        onCheckedChange = { onToggle() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accentColor,
                            uncheckedThumbColor = if (isDarkMode) Color.Gray else Color.LightGray,
                            uncheckedTrackColor = if (isDarkMode) Color.DarkGray else Color(0xFFEEEEEE)
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            if (blocked) Text(stringResource(R.string.wallet_restore_first),
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 12.dp))
            HorizontalDivider(color = PlanningCardStyle.cardBorderColor(isDarkMode))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(14.dp), tint = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = cycleName(rt),
                            fontSize = PlanningCardStyle.cardSubtitleSize,
                            color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(14.dp), tint = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = nextLabel(rt),
                            fontSize = PlanningCardStyle.cardSubtitleSize,
                            color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                        )
                    }
                }

                Row {
                    IconButton(enabled = rt.isActive && !blocked, onClick = { showExecuteConfirm = true }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.rule_run), tint = accentColor, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    if (showExecuteConfirm) {
        AlertDialog(
            onDismissRequest = { showExecuteConfirm = false },
            title = { Text(stringResource(R.string.recurring_run_now_title), color = PlanningCardStyle.cardTitleColor(isDarkMode)) },
            text = { Text(stringResource(R.string.rule_run_info)) },
            confirmButton = {
                TextButton(onClick = {
                    onExecute()
                    showExecuteConfirm = false

                }) { Text(stringResource(R.string.rule_run), color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showExecuteConfirm = false }) { Text(vaultText(VaultRes.string.ui_cancel), color = PlanningCardStyle.cardTitleColor(isDarkMode)) }
            },
            containerColor = PlanningCardStyle.cardBackground(isDarkMode)
        )
    }
}

@Composable
private fun SubscriptionSummary(vm: MainViewModel, rules: List<RecurringTransaction>, selected: Boolean,
                                symbol: String, toggle: () -> Unit) {
    val visible by vm.isBalanceVisible.collectAsState()
    val ledger by vm.ledger.collectAsState()
    TextButton(onClick = toggle) {
        Icon(Icons.Default.Subscriptions, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(if (selected) R.string.v_sub_all else R.string.v_subscriptions))
    }
    if (selected) {
        if (rules.none { it.subscriptionKind != null }) Text(stringResource(R.string.v_sub_empty))
        else if (visible) {
            val total by produceState<java.math.BigDecimal?>(null, rules, ledger.today) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    com.suhasofficially.vault.data.model.subscriptionCost(rules,ledger.today)
                }
            }
            total?.let {
                Text(stringResource(R.string.v_sub_total, displayMoney(it.toDouble() / 12, symbol),
                    displayMoney(it.toDouble(), symbol)), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
