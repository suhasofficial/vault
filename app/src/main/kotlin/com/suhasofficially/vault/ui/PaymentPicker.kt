package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.VaultSegments
import java.util.UUID

// A draft of an existing balance. No opening cash movement is implied. Save it
// together with the payment so Back, rotation and a rejected payment are harmless.
internal data class BalanceDraft(
    val id: String, val name: String, val balance: Double,
    val emi: Double? = null, val dueDay: Int? = null, val rate: Double? = null
) : java.io.Serializable {
    fun debt(type: String, account: String, date: Long) = Debt(
        id, name, balance, if (type == "income") "lent" else "borrowed", date.toString(),
        "", "", account, false, "", principalAmount = balance, remainingAmount = balance
    )

    fun loan(type: String, account: String, date: Long) = Loan(
        id, name, "", balance, balance, requireNotNull(emi), requireNotNull(rate),
        requireNotNull(storedDate(date.toString())).toString(), "", requireNotNull(dueDay),
        "Other", account, true, "", if (type == "income") "lent" else "borrowed", "MANUAL", false
    )
}

@Composable
internal fun PaymentPicker(
    loan: Boolean, type: String, repayCount: Int, receiveCount: Int,
    switch: (String) -> Unit, clear: () -> Unit, prepare: (BalanceDraft) -> Unit, choices: @Composable () -> Unit
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    val incoming = type == "income"
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        VaultSegments(
            listOf(stringResource(R.string.plan_repay_count, repayCount),
                stringResource(R.string.plan_receive_count, receiveCount)),
            if (incoming) 1 else 0
        ) { switch(if (it == 1) "income" else "expense") }
        Text(stringResource(if (incoming) R.string.plan_direction_in else R.string.plan_direction_out),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (adding) {
            key(incoming) {
                ExistingBalanceFields(loan, incoming, { adding = false }) {
                    adding = false
                    prepare(it)
                }
            }
        } else {
            choices()
            OutlinedButton(onClick = { clear(); adding = true }, modifier = Modifier.fillMaxWidth()
                .heightIn(min = 48.dp).testTag(if (loan) "newLoanBalance" else "newDebtBalance")) {
                Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(if (loan) R.string.plan_new_loan else R.string.plan_new_debt))
            }
        }
    }
}

@Composable
private fun ExistingBalanceFields(loan: Boolean, incoming: Boolean, close: () -> Unit, next: (BalanceDraft) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var balance by rememberSaveable { mutableStateOf("") }
    var emi by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf("") }
    var rate by rememberSaveable { mutableStateOf("") }
    fun cash(value: String) = value.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 && money(it) == it }
    val left = cash(balance)
    val installment = cash(emi)
    val due = day.toIntOrNull()?.takeIf { it in 1..31 }
    val percent = rate.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
    val ready = name.isNotBlank() && left != null && (!loan || (installment != null && due != null && percent != null))
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(if (incoming) R.string.plan_lent_balance else R.string.plan_borrowed_balance),
                style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.plan_balance_hint), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth().testTag("balanceName"),
                singleLine = true, label = { Text(stringResource(if (loan) R.string.loan_name_label else R.string.debt_person_name_label)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            PlanField(stringResource(R.string.plan_before), balance, true) { balance = it }
            if (loan) {
                PlanField(stringResource(R.string.loan_emi_label), emi, true) { emi = it }
                PlanField(stringResource(R.string.loan_due_day_label), day, true) { day = it }
                PlanField(stringResource(R.string.plan_rate), rate, true) { rate = it }
                Text(stringResource(R.string.plan_manual_hint), style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = close, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.ui_cancel)) }
                FilledTonalButton(enabled = ready, modifier = Modifier.weight(1.5f).testTag("useBalance"), onClick = {
                    next(BalanceDraft(UUID.randomUUID().toString(), name.trim(), requireNotNull(left), installment, due, percent))
                }) { Text(stringResource(R.string.plan_use_balance)) }
            }
        }
    }
}
