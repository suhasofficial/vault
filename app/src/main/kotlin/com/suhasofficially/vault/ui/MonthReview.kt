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
    val confirmed: Set<LocalDate>, val previous: BigDecimal, val comparable: BigDecimal,
    val changes: List<SpendingChange> = emptyList()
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
    val earlier = mutableListOf<VaultTransaction>()
    val later = mutableListOf<VaultTransaction>()
    var previous = BigDecimal.ZERO
    var comparable = BigDecimal.ZERO
    val rows = linkedMapOf<LocalDate, MutableList<VaultTransaction>>()
    forEachInRange(prior.atDay(1), end) { day, raw ->
        if (account != null && account != raw.accountId) return@forEachInRange
        val item = raw.reportEntry() ?: return@forEachInRange
        if (day < month.atDay(1)) {
            if (day.dayOfMonth <= through && item.type.equals("expense", true)) {
                earlier.add(item)
                previous += item.amount.toBigDecimal()
            }
        } else {
            rows.getOrPut(day) { mutableListOf() }.add(item)
            if ((!partial || day.dayOfMonth <= through) && item.type.equals("expense",true)) {
                later.add(item)
                comparable += item.amount.toBigDecimal()
            }
        }
    }
    val confirmed = marks.filterTo(mutableSetOf()) { it in month.atDay(1)..end && it !in expenseDates }
    val old = earlier.groupBy { it.category }
    val new = later.groupBy { it.category }
    // No prior sample is different from evidence of zero spending.
    val changes = if (earlier.isEmpty() || later.isEmpty()) emptyList() else
        (old.keys + new.keys).map { SpendingChange(it, old[it].orEmpty(), new[it].orEmpty()) }
            .filter { it.difference.signum() != 0 }.sortedByDescending { it.difference.abs() }
    return MonthReview(month, end, rows, confirmed, previous, comparable, changes)
}

internal data class SpendingChange(
    val category: String,
    val before: List<VaultTransaction>,
    val after: List<VaultTransaction>
) {
    val prior = before.sumOf { it.amount.toBigDecimal() }
    val current = after.sumOf { it.amount.toBigDecimal() }
    val difference = current - prior
    private fun List<VaultTransaction>.totals() = filter { it.name.isNotBlank() }
        .groupBy { it.name.trim().lowercase(Locale.ROOT) }
        .mapValues { (_, rows) -> rows.sumOf { it.amount.toBigDecimal() } }

    // Rank net merchant changes in the same direction, not the largest single payment.
    val driver = run {
        val old = before.totals()
        val new = after.totals()
        (new.keys + old.keys).map { merchant ->
            Triple(merchant, old[merchant] ?: BigDecimal.ZERO, new[merchant] ?: BigDecimal.ZERO)
        }.filter { (_, a, b) -> (b - a).signum() == difference.signum() }
            .maxByOrNull { (_, a, b) -> (b - a).abs() }?.let { (name, a, b) ->
                Triple((after + before).first { it.name.trim().lowercase(Locale.ROOT) == name }.name, a, b)
            }
    }
}
