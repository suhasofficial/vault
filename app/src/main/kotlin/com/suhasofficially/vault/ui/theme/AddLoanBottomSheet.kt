@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.LocalDate

@Composable
internal fun OpeningChoice(
    accounts: List<Account>, accountId: String, lent: Boolean, value: Double, symbol: String,
    record: Boolean, change: (Boolean) -> Unit
) {
    val account = accounts.find { it.id == accountId }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.plan_record), Modifier.weight(1f))
        Switch(record, change)
    }
    Text(when {
        !record -> stringResource(R.string.plan_existing)
        account == null -> stringResource(R.string.no_source)
        else -> stringResource(if (lent) R.string.plan_debit else R.string.plan_credit,
            formatCurrency(value.takeIf { it.isFinite() } ?: 0.0, symbol).text, account.name)
    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun PlanAccounts(accounts: List<Account>, selected: String, change: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        accounts.forEach { account -> AccountChip(account, account.id == selected) { change(account.id) } }
    }
}

@Composable
internal fun PlanField(label: String, value: String, number: Boolean = false, readOnly: Boolean = false,
                       change: (String) -> Unit) {
    OutlinedTextField(value, { change(if (number) it.replace(',', '.') else it) },
        Modifier.fillMaxWidth(), singleLine = true, readOnly = readOnly, label = { Text(label) },
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal)
            else KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences))
}

@Composable
internal fun AddLoanBottomSheet(viewModel: MainViewModel, loanToEdit: Loan? = null, onDismiss: () -> Unit) {
    val accounts by viewModel.activeAccounts.collectAsState()
    val symbol by viewModel.currencySymbol.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val posted = loanToEdit != null && transactions.any { it.loanId == loanToEdit.id && it.isOpening }
    var type by rememberSaveable { mutableStateOf(loanToEdit?.type ?: "Home") }
    var name by rememberSaveable { mutableStateOf(loanToEdit?.name.orEmpty()) }
    var bank by rememberSaveable { mutableStateOf(loanToEdit?.bankName.orEmpty()) }
    var total by rememberSaveable { mutableStateOf(loanToEdit?.totalAmount?.toString().orEmpty()) }
    var remaining by rememberSaveable { mutableStateOf(loanToEdit?.remainingAmount?.toString().orEmpty()) }
    var emi by rememberSaveable { mutableStateOf(loanToEdit?.emiAmount?.toString().orEmpty()) }
    var rate by rememberSaveable { mutableStateOf(loanToEdit?.interestRate?.toString().orEmpty()) }
    var start by rememberSaveable { mutableStateOf(loanToEdit?.startDate ?: LocalDate.now().toString()) }
    var end by rememberSaveable { mutableStateOf(loanToEdit?.endDate.orEmpty()) }
    var chooseEnd by rememberSaveable { mutableStateOf(false) }
    if (chooseEnd) DatePickerModal({ millis ->
        millis?.let { end = LocalDate.ofEpochDay(it / 86400000L).toString() }
    }, { chooseEnd = false }, com.suhasofficially.vault.data.model.storedDate(end) ?: LocalDate.now())
    var day by rememberSaveable { mutableStateOf(loanToEdit?.dayOfMonth?.toString() ?: "5") }
    var account by rememberSaveable { mutableStateOf(loanToEdit?.accountId.orEmpty()) }
    LaunchedEffect(accounts) { if (account.isBlank() && loanToEdit == null) account = accounts.firstOrNull()?.id.orEmpty() }
    var record by rememberSaveable { mutableStateOf(true) }
    var note by rememberSaveable { mutableStateOf(loanToEdit?.note.orEmpty()) }
    var reminder by rememberSaveable { mutableStateOf(loanToEdit?.reminder ?: true) }
    var direction by rememberSaveable { mutableStateOf(loanToEdit?.direction ?: "borrowed") }
    var method by rememberSaveable { mutableStateOf(loanToEdit?.interestMethod ?: if (loanToEdit == null) "REDUCING" else "MANUAL") }
    val principal = total.toDoubleOrNull() ?: 0.0
    val left = remaining.toDoubleOrNull() ?: principal
    val historical = loanToEdit == null && principal > 0 && left < principal
    val terms = loanTerms(total, remaining, rate, start, end, day)
    val instalment = emi.toDoubleOrNull() ?: 0.0
    val post = loanToEdit == null && !historical && record
    val valid = name.isNotBlank() && terms != null && instalment.isFinite() && instalment > 0 &&
        (!(post || posted) || accounts.any { it.id == account }) && (!(post || posted) || storedDate(start)?.isAfter(LocalDate.now()) != true)
    VaultEntryEditor(stringResource(if (loanToEdit == null) R.string.loan_add_title else R.string.loan_edit_title),
        stringResource(if (loanToEdit == null) R.string.loan_action_save else R.string.loan_action_update),
        valid, onDismiss, onSave = {
            if (loanToEdit == null) {
                viewModel.addLoan(name.trim(), bank, principal, left, instalment, rate.toDoubleOrNull() ?: 0.0,
                    start, end, day.toInt(), type, account, note, reminder, direction, method, post)
            } else {
                viewModel.updateLoan(loanToEdit.copy(name = name.trim(), bankName = bank, totalAmount = principal,
                    remainingAmount = left, emiAmount = instalment, interestRate = rate.toDoubleOrNull() ?: 0.0,
                    startDate = start, endDate = end, dayOfMonth = day.toInt(), type = type, accountId = account,
                    note = note, interestMethod = method, reminder = reminder), loanToEdit)
            }
            onDismiss()
        }) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (loanToEdit == null) VaultSegments(listOf(stringResource(R.string.loan_borrowed), stringResource(R.string.loan_lent)),
                if (direction == "lent") 1 else 0) { direction = if (it == 1) "lent" else "borrowed" }
            else Text(stringResource(if (direction == "lent") R.string.loan_lent else R.string.loan_borrowed))
            EntryBlock(stringResource(R.string.loan_type_label)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Home" to R.string.loan_type_home, "Car" to R.string.loan_type_car,
                        "Personal" to R.string.loan_type_personal, "Education" to R.string.loan_type_education,
                        "Other" to R.string.loan_type_other).forEach { (id, label) ->
                        FilterChip(type.equals(id,true), { type = id }, { Text(stringResource(label)) })
                    }
                }
                PlanField(stringResource(R.string.loan_name_label), name) { name = it }
                PlanField(stringResource(if (direction == "lent") R.string.plan_person else R.string.loan_bank_label), bank) { bank = it }
                PlanField(stringResource(R.string.loan_total_amount_label) + " ($symbol)", total, true) {
                    total = it
                    if (posted && loanToEdit != null) remaining = money((it.toDoubleOrNull()?.takeIf { n -> n.isFinite() }
                        ?: 0.0) - (loanToEdit.totalAmount - loanToEdit.remainingAmount)).toString()
                }
                PlanField(stringResource(R.string.loan_remaining_label), remaining, true, posted) { remaining = it }
                if (posted) Text(stringResource(R.string.plan_principal), style = MaterialTheme.typography.bodySmall)
            }
            EntryBlock(stringResource(R.string.loan_linked_account_label)) {
                PlanAccounts(accounts, account) { account = it }
                when {
                    historical -> Text(stringResource(R.string.plan_history))
                    loanToEdit == null -> OpeningChoice(accounts, account, direction == "lent", principal, symbol, record) { record = it }
                    posted -> Text(stringResource(R.string.plan_opening_edit))
                    else -> Text(stringResource(R.string.plan_existing))
                }
            }
            EntryBlock(stringResource(R.string.loan_emi_label)) {
                PlanField(stringResource(R.string.loan_emi_label), emi, true) { emi = it }
                PlanField(stringResource(R.string.loan_rate_label), rate, true) { rate = it }
                PlanField(stringResource(R.string.loan_due_day_label), day, true) { day = it }
                CalendarField(stringResource(R.string.loan_start_date_label), storedDate(start) ?: LocalDate.now()) { start = it.toString() }
                if ((post || posted) && storedDate(start)?.isAfter(LocalDate.now()) == true) Text(stringResource(R.string.invalid_terms), color = MaterialTheme.colorScheme.error)
                if (end.isBlank()) {
                    OutlinedButton({ chooseEnd = true }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.loan_end_date_label))
                    }
                    Text(stringResource(R.string.plan_loan_dates), style = MaterialTheme.typography.bodySmall)
                } else {
                    CalendarField(stringResource(R.string.loan_end_date_label), storedDate(end) ?: LocalDate.now()) { end = it.toString() }
                    TextButton({ end = "" }) { Text(stringResource(R.string.ui_clear)) }
                }
                LoanChoices(method, terms, { method = it }, { emi = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.loan_reminder_label), Modifier.weight(1f))
                    Switch(reminder, { reminder = it })
                }
                PlanField(stringResource(R.string.loan_note_label), note) { note = it }
            }
        }
    }
}
