package com.suhasofficially.vault.data.model

import java.math.RoundingMode
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.pow

internal fun money(amount: Double): Double =
    amount.toBigDecimal().setScale(2, RoundingMode.HALF_UP).toDouble()

internal fun storedDate(value: String?, zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
    if (value.isNullOrBlank()) return null
    value.toLongOrNull()?.let { return Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    return runCatching { LocalDate.parse(value) }.getOrNull()
        ?: listOf(Locale.ENGLISH, Locale.getDefault()).firstNotNullOfOrNull {
            runCatching { LocalDate.parse(value, DateTimeFormatter.ofPattern("dd MMM yyyy", it)) }.getOrNull()
        }
}

internal fun YearMonth.day(day: Int) = atDay(day.coerceIn(1, lengthOfMonth()))
internal val Account.creditCard get() = category.equals("Credit Card", true)
internal val Account.outstanding get() = (-balance).coerceAtLeast(0.0)
internal val Account.availableCredit get() = creditLimit?.takeIf { it > 0 }?.let { money(it - outstanding).coerceAtLeast(0.0) }
internal val Account.utilization get() = creditLimit?.takeIf { it > 0 }?.let { outstanding / it * 100 }

internal data class Statement(val start: LocalDate, val close: LocalDate, val due: LocalDate?,
    val total: Double, val remaining: Double, val minimum: Double?, val confirmed: Boolean)

internal fun Account.statement(history: List<VaultTransaction>, today: LocalDate): Statement? {
    val day = billingDate?.takeIf { it in 1..31 } ?: return null
    val month = YearMonth.from(today)
    val close = month.day(day).takeUnless { it > today } ?: month.minusMonths(1).day(day)
    val cycle = YearMonth.from(close)
    val due = dueDate?.takeIf { it in 1..31 }?.let {
        cycle.day(it).takeIf { d -> d > close } ?: cycle.plusMonths(1).day(it)
    }
    val afterClose = history.filter { it.accountId == id && it.historyOnly != true &&
        (storedDate(it.date) ?: LocalDate.MIN) > close }
    val confirmed = storedDate(statementDate) == close && statementTotal != null
    val billed = if (confirmed) statementTotal!! else money(afterClose.sumOf { it.cashDelta } - balance).coerceAtLeast(0.0)
    val credits = afterClose.filter { it.type == "income" && storedDate(it.date)!! <= today }.sumOf { it.amount }
    return Statement(cycle.minusMonths(1).day(day).plusDays(1), close,
        if (confirmed) storedDate(statementDue) ?: due else due, billed,
        money(billed - credits).coerceAtLeast(0.0), minimumDue.takeIf { confirmed }, confirmed)
}

// Opening cash movements have stable IDs, separate from repayment rows.
internal val VaultTransaction.isOpening: Boolean
    get() = isPassThrough && ((debtId != null && id == "opening:debt:$debtId") ||
        (loanId != null && id == "opening:loan:$loanId"))

internal val VaultTransaction.cashDelta get() = if (type == "income") amount else -amount
internal val VaultTransaction.internalMove get() = pairId != null || type == "transfer" ||
    (category == "Transfer" && (name.startsWith("Transfer to ") || name.startsWith("Transfer from ")))
// Legacy history rows can contain principal metadata unrelated to spending. Only loan
// payments and the explicitly identified CSV format carry a reporting deduction here.
internal val VaultTransaction.reportDeduction: Double?
    get() = principalPaid.takeIf { loanId != null || (historyOnly == true && id.startsWith("csv:")) }

// Use projections only for aggregation. Raw history remains editable at its original cash amount.
internal fun VaultTransaction.reportEntry(): VaultTransaction? = when {
    deletedAt != null || internalMove || isPassThrough || debtId != null -> null
    refundOfTransactionId != null -> copy(type = "expense", amount = -amount, refundOfTransactionId = null)
    reportDeduction != null -> (amount - requireNotNull(reportDeduction)).takeIf { it > 0.000001 }
        ?.let { copy(amount = money(it), principalPaid = null) }
    sharedAmount != null -> copy(amount = money(amount - sharedAmount), sharedAmount = null)
    else -> this
}
internal val VaultTransaction.spending get() = reportEntry()?.takeIf { it.type.equals("expense",true) }?.amount ?: 0.0

internal enum class InterestMethod { REDUCING, FLAT, MANUAL }
internal fun monthlyEmi(principal: Double, annualPercent: Double, months: Int, flat: Boolean): Double {
    require(principal.isFinite() && principal > 0 && annualPercent.isFinite() && annualPercent >= 0 && months > 0)
    val rate = annualPercent / 1200
    return money(when {
        flat || rate == 0.0 -> principal / months + principal * rate
        else -> principal * rate / (1 - (1 + rate).pow(-months))
    })
}
internal data class Instalment(val due: LocalDate, val principal: Double, val interest: Double, val remaining: Double)
internal val Loan.receiving get() = direction == "lent"
internal val Loan.repaymentType get() = if (receiving) "income" else "expense"
internal val Debt.repaymentType get() = if (type == "lent") "income" else "expense"

// Monthly illustration only. Actual postings always use the entered principal/interest split.
internal fun Loan.schedule(): List<Instalment> {
    val start = storedDate(startDate) ?: return emptyList()
    val end = storedDate(endDate) ?: return emptyList()
    if (dayOfMonth !in 1..31 || interestMethod !in listOf("REDUCING", "FLAT") ||
        interestRate < 0 || !interestRate.isFinite() || emiAmount <= 0 || totalAmount <= 0) return emptyList()
    var month = YearMonth.from(start)
    if (month.day(dayOfMonth) <= start) month = month.plusMonths(1)
    var balance = totalAmount
    return buildList {
        while (month.day(dayOfMonth) <= end && balance > 0 && size < 1200) {
            val interest = money((if (interestMethod == "FLAT") totalAmount else balance) * interestRate / 1200)
            val principal = minOf(balance, money(emiAmount - interest))
            if (principal <= 0) break
            balance = money(balance - principal)
            add(Instalment(month.day(dayOfMonth), principal, interest, balance))
            month = month.plusMonths(1)
        }
    }
}
