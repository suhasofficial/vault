package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.CalendarField
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

internal fun cardSign(category: String, value: Double) = if (category == "Credit Card") -value else value
private fun LocalDate.display() = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
private fun String.cash() = toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 && money(it) == it }

@Composable
private fun AmountInput(label: Int, text: String, change: (String) -> Unit) {
    OutlinedTextField(text, change, label = { Text(stringResource(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun PaymentDialog(accounts: List<Account>, loan: Loan?, dismiss: () -> Unit,
                          post: (String, Double, Double) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var interest by remember { mutableStateOf(if (loan?.interestRate == 0.0) "0" else "") }
    var source by remember { mutableStateOf(loan?.accountId.orEmpty()) }
    val value = amount.cash()
    val charge = if (loan == null) 0.0 else interest.cash()
    val valid = accounts.any { it.id == source } && value != null && value > 0 && charge != null &&
        charge <= value && (loan == null || money(value - charge) <= loan.remainingAmount)
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(R.string.post_payment)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AmountInput(R.string.payment_total, amount) { amount = it }
                if (loan != null) {
                    AmountInput(R.string.payment_interest, interest) { interest = it }
                    if (value != null && charge != null) Text(stringResource(R.string.principal_part, money(value - charge)))
                }
                Text(stringResource(if (accounts.isEmpty()) R.string.no_source else R.string.payment_account))
                accounts.forEach { FilterChip(source == it.id, { source = it.id }, { Text(it.name) }) }
            }
        }, confirmButton = {
            Button(enabled = valid, onClick = { post(source, value!!, charge!!); dismiss() }) {
                Text(stringResource(R.string.post_payment))
            }
        }, dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(android.R.string.cancel)) } })
}

@Composable
internal fun CardPanel(card: Account, vm: MainViewModel, accounts: List<Account>, symbol: String, saved: Boolean) {
    val rows by vm.transactions.collectAsState()
    val today = LocalDate.now()
    val bill = remember(card, rows, today) { card.statement(rows, today) }
    var pay by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf(false) }
    fun display(n: Double?) = n?.let { formatCurrency(it, symbol).text } ?: "—"
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.card_position, display(card.outstanding), display(card.availableCredit)),
                style = MaterialTheme.typography.titleMedium)
            card.utilization?.let { Text(stringResource(R.string.card_use, it)) }
            Text(stringResource(R.string.card_sign))
            if (bill != null) {
                Text(stringResource(if (bill.confirmed) R.string.entered_bill else R.string.projected_bill,
                    bill.start.display(), bill.close.display()))
                Text(stringResource(R.string.card_due, display(bill.total), display(bill.remaining),
                    display(bill.minimum), bill.due?.display() ?: "—"))
                if (bill.remaining > 0 && bill.due?.isBefore(today) == true) Text(stringResource(R.string.check_overdue))
                TextButton(enabled = saved, onClick = { edit = true }) { Text(stringResource(R.string.enter_bill)) }
            } else Text(stringResource(R.string.card_missing))
            Button(enabled = saved, onClick = { pay = true }) { Text(stringResource(R.string.pay_card)) }
        }
    }
    if (pay) {
        val name = stringResource(R.string.pay_card)
        PaymentDialog(accounts.filterNot { it.creditCard || it.isArchived }, null, { pay = false }) { id, amount, _ ->
            vm.addTransaction(name, card.name, amount, "transfer", "Transfer", id + "->" + card.id,
                System.currentTimeMillis().toString())
        }
    }
    if (edit && bill != null) {
        var total by remember { mutableStateOf(bill.total.toString()) }
        var minimum by remember { mutableStateOf(bill.minimum?.toString().orEmpty()) }
        var due by remember { mutableStateOf(bill.due ?: maxOf(today, bill.close.plusDays(1))) }
        AlertDialog(onDismissRequest = { edit = false }, title = { Text(stringResource(R.string.enter_bill)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(bill.close.display())
                    AmountInput(R.string.bill_total_input, total) { total = it }
                    AmountInput(R.string.bill_min_input, minimum) { minimum = it }
                    CalendarField(stringResource(R.string.bill_due_input), due) { due = it }
                }
            }, confirmButton = {
                Button(enabled = due > bill.close && total.cash()?.let { minimum.isBlank() ||
                    (minimum.cash() ?: Double.MAX_VALUE) <= it } == true, onClick = {
                    vm.updateAccount(card.copy(statementDate = bill.close.toString(), statementDue = due.toString(),
                        statementTotal = total.cash(), minimumDue = minimum.cash()))
                    edit = false
                }) { Text(stringResource(android.R.string.ok)) }
            })
    }
}

internal data class Terms(val amount: Double, val rate: Double, val periods: Int)
internal fun loanTerms(total: String, remaining: String, rate: String, start: String, end: String, day: String): Terms? {
    val amount = total.cash()?.takeIf { it > 0 } ?: return null
    if (remaining.isNotBlank() && (remaining.cash() ?: Double.MAX_VALUE) > amount) return null
    val percent = rate.ifBlank { "0" }.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: return null
    val d = day.toIntOrNull()?.takeIf { it in 1..31 } ?: return null
    if (start.isBlank() || end.isBlank()) return Terms(amount, percent, 0)
    val first = storedDate(start) ?: return null
    val last = storedDate(end) ?: return null
    val a = YearMonth.from(first)
    val b = YearMonth.from(last)
    val count = ChronoUnit.MONTHS.between(a, b) + (if (a.day(d) > first) 1 else 0) - (if (b.day(d) > last) 1 else 0)
    return if (count in 1..1200) Terms(amount, percent, count.toInt()) else null
}

@Composable
internal fun LoanChoices(method: String, terms: Terms?, choose: (String) -> Unit, use: (String) -> Unit) {
    listOf("REDUCING" to R.string.loan_reducing, "FLAT" to R.string.loan_flat, "MANUAL" to R.string.loan_manual).forEach { (id, label) ->
        FilterChip(method == id, { choose(id) }, { Text(stringResource(label)) })
    }
    if (terms == null) Text(stringResource(R.string.invalid_terms))
    else if (method != "MANUAL" && terms.periods > 0) {
        val emi = monthlyEmi(terms.amount, terms.rate, terms.periods, method == "FLAT")
        TextButton(onClick = { use(emi.toString()) }) { Text(stringResource(R.string.use_emi, emi, terms.periods)) }
    }
    Text(stringResource(R.string.estimate_note), style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun PaymentSplit(tx: VaultTransaction, symbol: String) {
    Text(tx.principalPaid?.let { stringResource(R.string.split_amounts, formatCurrency(it, symbol).text,
        formatCurrency(money(tx.amount - it), symbol).text) } ?: stringResource(R.string.no_split),
        style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun LoanPanel(loan: Loan, vm: MainViewModel, accounts: List<Account>, symbol: String) {
    val plan = remember(loan) { loan.schedule() }
    var pay by remember { mutableStateOf(false) }
    var visible by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(if (loan.receiving) R.string.loan_lent else R.string.loan_borrowed))
        if (loan.isActive) Button(onClick = { pay = true }) { Text(stringResource(R.string.post_payment)) }
        if (plan.isNotEmpty()) {
            Text(stringResource(R.string.estimate_note))
            plan.firstOrNull { it.remaining < loan.remainingAmount }?.let {
                Text(stringResource(R.string.next_instalment, it.due.display()))
                if (it.due < LocalDate.now()) Text(stringResource(R.string.check_overdue))
            }
            plan.take(visible).forEach {
                Text(it.due.display() + " · " + stringResource(R.string.split_amounts,
                    formatCurrency(it.principal, symbol).text, formatCurrency(it.interest, symbol).text))
            }
            TextButton(onClick = { visible = if (visible >= plan.size) 0 else visible + 12 }) {
                Text(stringResource(if (visible >= plan.size) R.string.hide_plan else R.string.show_plan))
            }
        }
    }
    if (pay) PaymentDialog(accounts.filterNot { it.isArchived }, loan, { pay = false }) { id, amount, charge ->
        vm.recordLoanPayment(loan, amount, id, charge)
    }
}

// Historical rows explain the deltas that were actually posted. Never present today's
// wallet balance as the balance at the time of an older payment.
internal fun repaymentEffect(
    context: android.content.Context, tx: VaultTransaction, symbol: String, wallet: String
): String? {
    if (tx.historyOnly == true || tx.isOpening || (tx.loanId == null && tx.debtId == null)) return null
    val cash = displayMoney(tx.cashDelta, symbol)
    val split = when {
        tx.loanId == null -> context.getString(R.string.payment_principal, displayMoney(tx.amount, symbol))
        tx.principalPaid == null -> context.getString(R.string.no_split)
        else -> context.getString(R.string.split_amounts, displayMoney(tx.principalPaid, symbol),
            displayMoney(money(tx.amount - tx.principalPaid), symbol))
    }
    return context.getString(R.string.payment_effect, wallet, cash) + "\n" + split
}
