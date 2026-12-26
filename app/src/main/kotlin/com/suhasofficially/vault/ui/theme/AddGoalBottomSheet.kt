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
import java.time.LocalDate

@Composable
fun AddGoalBottomSheet(viewModel: MainViewModel, goal: SavingsGoal? = null, onDismiss: () -> Unit) {
    val accounts by viewModel.activeAccounts.collectAsState()
    val symbol by viewModel.currencySymbol.collectAsState()
    var name by rememberSaveable { mutableStateOf(goal?.name.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(goal?.emoji ?: "target") }
    var target by rememberSaveable { mutableStateOf(goal?.targetAmount?.toString().orEmpty()) }
    var saved by rememberSaveable { mutableStateOf(goal?.currentAmount?.toString() ?: "0") }
    var deadline by rememberSaveable { mutableStateOf(goal?.deadline.orEmpty()) }
    var account by rememberSaveable { mutableStateOf(goal?.linkedAccountId.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(goal?.note.orEmpty()) }
    var picker by rememberSaveable { mutableStateOf("") }
    val amount = target.toDoubleOrNull() ?: 0.0
    val initial = saved.ifBlank { "0" }.toDoubleOrNull() ?: -1.0
    val accent = MaterialTheme.colorScheme.primary
    VaultEntryEditor(
        stringResource(if (goal == null) R.string.goal_create_title else R.string.goal_edit_title),
        stringResource(if (goal == null) R.string.goal_action_start else R.string.goal_action_save),
        name.isNotBlank() && amount.isFinite() && amount > 0 && initial.isFinite() && initial >= 0,
        onDismiss, onSave = {
            if (goal == null) viewModel.addSavingsGoal(name.trim(), icon, amount, initial, deadline, account, note)
            else viewModel.updateSavingsGoal(goal.copy(name = name.trim(), emoji = icon, targetAmount = amount,
                currentAmount = initial, deadline = deadline, linkedAccountId = account, note = note,
                isCompleted = initial >= amount), goal)
            onDismiss()
        }, onDelete = if (goal == null) null else ({ picker = "delete" })
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            EntryBlock(stringResource(R.string.goal_name_label)) {
                Surface(onClick = { picker = "icon" }, shape = MaterialTheme.shapes.large,
                    color = accent.copy(alpha = .1f)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CategoryIcon(icon, tint = accent, size = 48.dp)
                        Text(stringResource(R.string.plan_choose_icon), Modifier.padding(start = 12.dp), color = accent)
                    }
                }
                PlanField(stringResource(R.string.goal_name_label), name) { name = it }
                PlanField(stringResource(R.string.goal_target_amount_label, symbol), target, true) { target = it }
                PlanField(stringResource(R.string.goal_saved_already_label, symbol), saved, true) { saved = it }
                Text(stringResource(R.string.plan_initial), style = MaterialTheme.typography.bodySmall)
            }
            EntryBlock(stringResource(R.string.goal_deadline_label)) {
                OutlinedButton({ picker = "date" }, Modifier.fillMaxWidth()) {
                    Text(storedDate(deadline)?.displayDate() ?: deadline.ifBlank { stringResource(R.string.plan_no_date) })
                }
                if (deadline.isNotBlank()) TextButton({ deadline = "" }) { Text(stringResource(R.string.ui_clear)) }
            }
            EntryBlock(stringResource(R.string.goal_linked_account_label)) {
                PlanAccounts(accounts, account) { account = if (account == it) "" else it }
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.goal_note_label)) })
            }
        }
    }
    when (picker) {
        "icon" -> IconPickerBottomSheet(icon, { icon = it; picker = "" }, { picker = "" }, accent)
        "date" -> DatePickerModal({ millis ->
            millis?.let { deadline = LocalDate.ofEpochDay(it / 86400000L).toString() }
        }, { picker = "" }, storedDate(deadline) ?: LocalDate.now())
        "delete" -> if (goal != null) AlertDialog(onDismissRequest = { picker = "" },
            title = { Text(stringResource(R.string.goal_delete_title)) },
            text = { Text(stringResource(R.string.goal_delete_msg, goal.name)) },
            confirmButton = {
                TextButton({ viewModel.deleteSavingsGoal(goal); onDismiss() }) {
                    Text(stringResource(R.string.ui_delete), color = MaterialTheme.colorScheme.error)
                }
            }, dismissButton = { TextButton({ picker = "" }) { Text(stringResource(R.string.ui_cancel)) } })
    }
}
