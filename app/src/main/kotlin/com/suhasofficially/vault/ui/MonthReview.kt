package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.data.model.reportEntry
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

internal class MonthReview(
    val month: YearMonth, val through: LocalDate, val entries: Map<LocalDate, List<VaultTransaction>>,
    val confirmed: Set<LocalDate>, val previous: BigDecimal, val comparable: BigDecimal
) {
    private val all = entries.values.flatten()
    private val spending = all.filter { it.type.equals("expense", true) }
    private val purchases = spending.filter { it.amount > 0 }
    val income = all.filter { it.type.equals("income", true) }.sumOf { it.amount.toBigDecimal() }
    val expense = spending.sumOf { it.amount.toBigDecimal() }
    val surplus = income - expense
    val savingsRate = if (income.signum() > 0) surplus.divide(income, 6, RoundingMode.HALF_UP) else null
    val change = if (previous.signum() > 0 && comparable.signum() >= 0)
        (comparable - previous).divide(previous, 6, RoundingMode.HALF_UP) else null
    val categories = spending.groupBy { it.category }.mapValues { (_, items) ->
        items.sumOf { it.amount.toBigDecimal() }
    }.entries.sortedByDescending { it.value }
    val topMerchant = purchases.filter { it.name.isNotBlank() }
        .groupBy { it.name.trim().lowercase(Locale.ROOT) }.values.maxByOrNull { it.size }?.takeIf { it.size > 1 }
    val largest = purchases.maxByOrNull { it.amount }
    val days = entries.mapValues { (_, list) ->
        list.filter { it.type.equals("expense",true) }.sumOf { it.amount.toBigDecimal() }
    }
}

internal fun LedgerIndex.review(month: YearMonth, account: String?, marks: Set<LocalDate>): MonthReview {
    val prior = month.minusMonths(1)
    val end = minOf(today, month.atEndOfMonth())
    val partial = end < month.atEndOfMonth()
    val through = if (partial) minOf(end.dayOfMonth, prior.lengthOfMonth()) else prior.lengthOfMonth()
    var previous = BigDecimal.ZERO
    var comparable = BigDecimal.ZERO
    val rows = linkedMapOf<LocalDate, MutableList<VaultTransaction>>()
    forEachInRange(prior.atDay(1), end) { day, raw ->
        if (account != null && account != raw.accountId) return@forEachInRange
        val item = raw.reportEntry() ?: return@forEachInRange
        if (day < month.atDay(1)) {
            if (day.dayOfMonth <= through && item.type.equals("expense", true)) previous += item.amount.toBigDecimal()
        } else {
            rows.getOrPut(day) { mutableListOf() }.add(item)
            if ((!partial || day.dayOfMonth <= through) && item.type.equals("expense",true))
                comparable += item.amount.toBigDecimal()
        }
    }
    val confirmed = marks.filterTo(mutableSetOf()) { it in month.atDay(1)..end && it !in expenseDates }
    return MonthReview(month, end, rows, confirmed, previous, comparable)
}
