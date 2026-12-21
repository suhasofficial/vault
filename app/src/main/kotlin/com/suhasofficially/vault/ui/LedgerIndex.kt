package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.reportEntry
import com.suhasofficially.vault.data.model.spending
import com.suhasofficially.vault.data.model.VaultTransaction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal data class LedgerDate(
    val zone: ZoneId = ZoneId.systemDefault(),
    val today: LocalDate = LocalDate.now(zone)
)

internal class OverviewSeries(size: Int) {
    private val incomes = MutableList(size) { 0.0 }
    private val expenses = MutableList(size) { 0.0 }
    val income: List<Double> get() = incomes
    val expense: List<Double> get() = expenses
    var totalIncome = 0.0
        private set
    var totalExpense = 0.0
        private set

    fun add(index: Int, raw: VaultTransaction) {
        val tx = raw.reportEntry() ?: return
        when {
            tx.type.equals("income", true) -> incomes[index] += tx.amount
            tx.type.equals("expense", true) -> expenses[index] += tx.amount
        }
        // Preserve the original overview totals for imported, mixed-case types.
        when (tx.type) {
            "income" -> totalIncome += tx.amount
            "expense" -> totalExpense += tx.amount
        }
    }
}

internal data class Spending(val today: Double, val month: Double)

/** Built on a worker thread once per history or local date change. */
internal class LedgerIndex(
    val transactions: List<VaultTransaction>,
    val date: LedgerDate
) {
    val today = date.today
    val byDay: Map<LocalDate, List<VaultTransaction>>
    private val datesById: Map<String, LocalDate>
    val expenseDates: Set<LocalDate>
    private val activeDates: Set<LocalDate>
    private val week = OverviewSeries(7)
    private val month = OverviewSeries(4)
    private val year = OverviewSeries(12)

    init {
        val days = mutableMapOf<LocalDate, MutableList<VaultTransaction>>()
        val dates = HashMap<String, LocalDate>(transactions.size)
        val active = mutableSetOf<LocalDate>()
        val expenses = mutableSetOf<LocalDate>()
        val firstDay = today.minusDays(6)
        for (tx in transactions) {
            val millis = tx.date.toLongOrNull()
            // Legacy ISO dates have always appeared in the calendar only.
            val day = if (millis == null) {
                runCatching { LocalDate.parse(tx.date) }.getOrNull() ?: continue
            } else {
                Instant.ofEpochMilli(millis).atZone(date.zone).toLocalDate()
            }
            days.getOrPut(day) { mutableListOf() }.add(tx)
            if (millis == null) continue
            dates[tx.id] = day
            active += day
            if (tx.type == "expense" && tx.spending > 0) expenses += day
            if (day >= firstDay && day <= today) {
                week.add((day.toEpochDay() - firstDay.toEpochDay()).toInt(), tx)
            }
            if (day.year == today.year) {
                year.add(day.monthValue - 1, tx)
                if (day.month == today.month) {
                    month.add((day.dayOfMonth - 1) * 4 / today.lengthOfMonth(), tx)
                }
            }
        }
        datesById = dates
        byDay = days
        activeDates = active
        expenseDates = expenses
    }

    fun dateOf(tx: VaultTransaction): LocalDate? = datesById[tx.id]

    fun overview(timeFrame: String) = when (timeFrame) {
        "W" -> week
        "M" -> month
        else -> year
    }

    fun currentStreak(noSpendDates: Set<LocalDate>): Int {
        fun active(day: LocalDate) = day in activeDates || day in noSpendDates
        var day = if (active(today)) today else today.minusDays(1)
        var count = 0
        while (active(day)) {
            count++
            day = day.minusDays(1)
        }
        return count
    }

    // Room may publish the saved row before or after the confirmation event.
    fun spendingWith(saved: VaultTransaction): Spending {
        var dayTotal = 0.0
        var monthTotal = 0.0
        for (day in 1..today.dayOfMonth) {
            val total = byDay[today.withDayOfMonth(day)].orEmpty().sumOf { tx ->
                if (tx.id != saved.id && dateOf(tx) != null) tx.spending else 0.0
            }
            monthTotal += total
            if (day == today.dayOfMonth) dayTotal = total
        }
        if (saved.spending != 0.0) {
            saved.date.toLongOrNull()?.let {
                val savedDay = Instant.ofEpochMilli(it).atZone(date.zone).toLocalDate()
                if (savedDay == today) dayTotal += saved.spending
                if (savedDay >= today.withDayOfMonth(1) && savedDay <= today) monthTotal += saved.spending
            }
        }
        return Spending(dayTotal, monthTotal)
    }
}
