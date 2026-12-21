package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel

@Composable
fun AddMoneyBottomSheet(goal: SavingsGoal, viewModel: MainViewModel, onDismiss: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    val accounts by viewModel.activeAccounts.collectAsState()
    var value by rememberSaveable { mutableStateOf("") }
    var deduct by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(goal.linkedAccountId) }
    val account = accounts.find { it.id == selected }
    val amount = value.toDoubleOrNull() ?: 0.0
    val insufficient = deduct && account != null && account.balance < amount
    VaultEntryEditor(stringResource(R.string.goal_add_money_title, goal.name),
        stringResource(if (deduct) R.string.goal_action_add_with_tx else R.string.goal_action_add_no_tx),
        amount.isFinite() && amount > 0 && (!deduct || account != null && !insufficient),
        onDismiss, onSave = {
            viewModel.addMoneyToGoal(goal, amount, account?.id.takeIf { deduct }, deduct)
            onDismiss()
        }) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            EntryBlock(stringResource(R.string.goal_amount_remaining_to_goal,
                formatCurrency((goal.targetAmount - goal.currentAmount).coerceAtLeast(0.0), symbol).text)) {
                CategoryIcon(goal.emoji, tint = MaterialTheme.colorScheme.primary, size = 48.dp)
                PlanField(stringResource(R.string.goal_amount_to_add_label), value, true) { value = it }
                VaultSegments(listOf(stringResource(R.string.plan_goal_track), stringResource(R.string.plan_goal_deduct)),
                    if (deduct) 1 else 0) { deduct = it == 1 }
            }
            if (deduct) EntryBlock(stringResource(R.string.goal_account_to_deduct_label)) {
                PlanAccounts(accounts, selected) { selected = it }
                if (account == null || insufficient) Text(
                    stringResource(if (insufficient) R.string.plan_insufficient else R.string.no_source),
                    color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
