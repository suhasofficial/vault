package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.receipt.ReceiptInbox
import com.suhasofficially.vault.viewmodel.MainViewModel

@Composable
internal fun ReceiptReview(inbox: ReceiptInbox, viewModel: MainViewModel) {
    DisposableEffect(inbox) {
        inbox.setUnlocked(true)
        onDispose { inbox.setUnlocked(false) }
    }
    if (inbox.current == null) return
    val draft = inbox.draft
    if (draft == null) {
        AlertDialog(
            onDismissRequest = inbox::dismiss,
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Text(vaultText(VaultRes.string.ui_reading_your_receipt))
                }
            },
            confirmButton = { TextButton(onClick = inbox::dismiss) { Text(vaultText(VaultRes.string.ui_cancel)) } }
        )
        return
    }
    key(draft.id) {
        val accounts by viewModel.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = accounts,
            receiptDraft = draft,
            receiptInbox = inbox,
            initialType = draft.fields.type,
            initialDateMillis = draft.fields.dateMillis,
            saving = inbox.saving,
            onDismiss = inbox::dismiss,
            onAdd = { id, name, note, amount, type, category, account, date, goal, loan, debt, path, principal, split ->
                inbox.confirm(draft, path) { attachment ->
                    viewModel.addTransaction(name, note, amount, type, category, account, date,
                        linkedGoalId = goal, loanId = loan, debtId = debt, receiptImagePath = attachment, id = id, principal = principal, split = split)
                }
            }
        )
    }
}
