package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.ledgerIcon

import com.suhasofficially.vault.data.model.reportEntry
import com.suhasofficially.vault.data.model.spending
import androidx.compose.ui.graphics.Color
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.savedColorOr
import com.suhasofficially.vault.viewmodel.StatsDerivedData
import com.suhasofficially.vault.viewmodel.deriveStats
import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS

internal enum class StatsPeriod(val slots: Int) { WEEK(7), MONTH(4), YEAR(12) }
internal enum class StatsKind { EXPENSE, INCOME }

internal data class StatsCategoryRow(
    val name: String,
    val icon: String,
    val color: Color,
    val amount: Double,
    val share: Double,
    val count: Int,
    val limit: Double?
)

/** Capture all filter values together before dispatching work to the worker thread. */
internal class StatsRequest(
    private val ledger: LedgerIndex,
    private val period: StatsPeriod,
    private val periodStart: LocalDate,
    private val periodEnd: LocalDate,
    private val kind: StatsKind,
    private val accountId: String?,
    private val budgets: List<Budget>,
    private val monthlyBudget: Double,
    private val categories: List<Category>,
    private val missingCategoryColor: Color
) {
    private fun slot(day: LocalDate, start: LocalDate) = when (period) {
        StatsPeriod.WEEK -> DAYS.between(start, day).toInt()
        StatsPeriod.MONTH -> (day.dayOfMonth - 1) / ((day.lengthOfMonth() + 3) / 4)
        StatsPeriod.YEAR -> day.monthValue - 1
    }

    fun calculate(): StatsReport {
        val today = ledger.today
        val previousStart = when (period) {
            StatsPeriod.WEEK -> periodStart.minusWeeks(1)
            StatsPeriod.MONTH -> periodStart.minusMonths(1)
            StatsPeriod.YEAR -> periodStart.minusYears(1)
        }
        val current = mutableListOf<VaultTransaction>()
        val month = mutableListOf<VaultTransaction>()
        val selected = mutableListOf<VaultTransaction>()
        val trend = MutableList(period.slots) { 0.0 }
        val prior = MutableList(period.slots) { 0.0 }
        val originals = mutableMapOf<String, MutableList<VaultTransaction>>()
        val monthStart = today.withDayOfMonth(1)
        val monthEnd = today.withDayOfMonth(today.lengthOfMonth())
        ledger.forEachInRange(previousStart, periodEnd) { day, raw ->
            if (accountId != null && raw.accountId != accountId) return@forEachInRange
            val tx = raw.reportEntry() ?: return@forEachInRange
            if (day in monthStart..monthEnd) month += tx
            if (day >= periodStart) current += tx
            if (!tx.type.equals(kind.name, true)) return@forEachInRange
            if (day < periodStart) {
                prior[slot(day, previousStart)] += tx.amount
            } else {
                selected += tx
                originals.getOrPut(tx.category) { mutableListOf() }.add(raw)
                trend[slot(day, periodStart)] += tx.amount
            }
        }
        // The budget always covers this month, even when looking at an older week or year.
        if (monthStart < previousStart || monthEnd > periodEnd) {
            ledger.forEachInRange(monthStart, monthEnd) { day, raw ->
                if (day !in previousStart..periodEnd && (accountId == null || raw.accountId == accountId)) {
                    raw.reportEntry()?.let { month += it }
                }
            }
        }
        val summary = deriveStats(
            periodTransactions = current,
            visibleTransactions = selected,
            budgets = budgets,
            monthlyBudget = monthlyBudget,
            elapsedDays = (DAYS.between(periodStart, minOf(today, periodEnd)).toInt() + 1).coerceAtLeast(1),
            monthTransactions = month,
            periodStart = periodStart,
            periodEnd = periodEnd,
            remainingDays = today.lengthOfMonth() - today.dayOfMonth + 1,
            dateOf = ledger::dateOf
        )
        val byCategory = selected.groupBy { it.category }
        val positiveTotal = byCategory.values.sumOf { group -> group.sumOf { it.amount }.coerceAtLeast(0.0) }
        val rows = byCategory.map { (name, txs) ->
            val category = categories.categoryForStats(name, txs.first().type)
            val amount = txs.sumOf { it.amount }
            StatsCategoryRow(
                name = name,
                icon = if (txs.size == 1 || txs.all { it.category == "Loan" }) txs.first().ledgerIcon(category?.icon) else category?.icon ?: "receipt",
                color = category?.color.savedColorOr(missingCategoryColor),
                amount = amount,
                share = if (positiveTotal > 0) amount.coerceAtLeast(0.0) / positiveTotal else 0.0,
                count = txs.size,
                limit = if (kind == StatsKind.EXPENSE) budgets.firstOrNull { it.category == name }?.limit else null
            )
        }.sortedByDescending { it.amount }
        return StatsReport(summary, trend, prior, rows, originals)
    }
}

internal class StatsReport(
    val summary: StatsDerivedData,
    val trend: List<Double>,
    val prior: List<Double>,
    val rows: List<StatsCategoryRow>,
    val byCategory: Map<String, List<VaultTransaction>>
)
