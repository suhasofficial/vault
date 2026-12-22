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

    fun add(index: Int, tx: VaultTransaction) {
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
    // Confirmations only need to know whether the old expense was today.
    // Keeping a date hash entry for every transaction made launch scale with history.
    private val todayExpenseIds = HashSet<String>()
    private val calendarOnly = HashSet<String>()
    val expenseDates: Set<LocalDate>
    private val activeDates: Set<LocalDate>
    // Any cycle containing today starts this month or last and ends this
    // month or next. Keep references in DAO order to preserve sum order.
    private val windowStart = today.withDayOfMonth(1).minusMonths(1).atStartOfDay(date.zone).toInstant().toEpochMilli()
    private val windowEnd = today.withDayOfMonth(1).plusMonths(2).atStartOfDay(date.zone).toInstant().toEpochMilli()
    private val recentRows = ArrayList<VaultTransaction>()
    internal fun budgetRows(cycle: BudgetCycleInfo): List<VaultTransaction> =
        if (cycle.startMillis >= windowStart && cycle.endMillis < windowEnd) recentRows else transactions

    private val monthExpenses = HashMap<String, Double>()
    private val monthToDate: Spending
    private val week = OverviewSeries(7)
    private val month = OverviewSeries(4)
    private val year = OverviewSeries(12)

    init {
        val days = mutableMapOf<LocalDate, MutableList<VaultTransaction>>()
        val active = mutableSetOf<LocalDate>()
        val expenses = mutableSetOf<LocalDate>()
        val firstDay = today.minusDays(6)
        var dayTotal = 0.0
        var monthTotal = 0.0
        val rules = date.zone.rules
        val fixedOffset = if (rules.isFixedOffset) rules.getOffset(Instant.EPOCH).totalSeconds else null
        var lastEpochDay = Long.MIN_VALUE
        var lastDay = today
        var lastExpenseDay: LocalDate? = null
        var bucket = mutableListOf<VaultTransaction>()
        for (tx in transactions) {
            val millis = tx.date.toLongOrNull()
            // Legacy ISO dates have always appeared in the calendar only.
            if (millis == null) {
                val legacy = runCatching { LocalDate.parse(tx.date) }.getOrNull() ?: continue
                days.getOrPut(legacy) { mutableListOf() }.add(tx)
                calendarOnly.add(tx.id)
                continue
            }
            // Use the offset at each transaction, including DST and pre-epoch dates.
            val seconds = Math.floorDiv(millis, 1000L)
            val offset = fixedOffset ?: rules.getOffset(Instant.ofEpochMilli(millis)).totalSeconds
            val epochDay = Math.floorDiv(seconds + offset, 86400L)
            if (epochDay != lastEpochDay) {
                lastDay = LocalDate.ofEpochDay(epochDay)
                lastEpochDay = epochDay
                bucket = days.getOrPut(lastDay) { mutableListOf() }
                active += lastDay
            }
            val day = lastDay
            bucket.add(tx)
            if (millis >= windowStart && millis < windowEnd) recentRows.add(tx)
            // Outside both chart windows, only the first qualifying expense per day matters.
            val inWeek = day >= firstDay && day <= today
            if (!inWeek && day.year != today.year && (tx.type != "expense" || day == lastExpenseDay)) continue
            val report = tx.reportEntry() ?: continue
            if (tx.type == "expense" && report.type.equals("expense", true) && report.amount > 0 && day != lastExpenseDay) {
                expenses += day
                lastExpenseDay = day
            }
            if (inWeek) {
                week.add((day.toEpochDay() - firstDay.toEpochDay()).toInt(), report)
            }
            if (day.year == today.year) {
                year.add(day.monthValue - 1, report)
                if (day.month == today.month) {
                    month.add((day.dayOfMonth - 1) * 4 / today.lengthOfMonth(), report)
                    if (day <= today && report.type.equals("expense", true)) {
                        monthExpenses[tx.id] = report.amount
                        monthTotal += report.amount
                        if (day == today) {
                            todayExpenseIds.add(tx.id)
                            dayTotal += report.amount
                        }
                    }
                }
            }
        }
        monthToDate = Spending(dayTotal, monthTotal)
        byDay = days
        activeDates = active
        expenseDates = expenses
    }

    fun dateOf(tx: VaultTransaction): LocalDate? =
        tx.date.toLongOrNull()?.let { LocalDate.ofInstant(Instant.ofEpochMilli(it), date.zone) }

    // Reuse the calendar buckets instead of scanning years of unrelated history for every filter.
    internal inline fun forEachInRange(start: LocalDate, end: LocalDate, visit: (LocalDate, VaultTransaction) -> Unit) {
        var day = start
        while (day <= end) {
            for (row in byDay[day].orEmpty()) {
                if (row.id !in calendarOnly) visit(day, row)
            }
            day = day.plusDays(1)
        }
    }

    fun overview(timeFrame: String) = when (timeFrame) {
        "W" -> week
        "M" -> month
        else -> year
    }

    // Widget activity counts exclude ISO-only rows just like streakSummaryFromDates.
    internal fun activityCounts(): Map<LocalDate, Int> = activeDates.associateWith { day ->
        val rows = byDay.getValue(day)
        if (calendarOnly.isEmpty()) rows.size else rows.count { it.id !in calendarOnly }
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
        // Replace an older value for the same ID without walking a month of rows on the UI thread.
        val old = monthExpenses[saved.id] ?: 0.0
        val day = saved.date.toLongOrNull()?.let { Instant.ofEpochMilli(it).atZone(date.zone).toLocalDate() }
        val amount = if (day != null && day in today.withDayOfMonth(1)..today) saved.spending else 0.0
        return Spending(
            monthToDate.today - (if (saved.id in todayExpenseIds) old else 0.0) + (if (day == today) amount else 0.0),
            monthToDate.month - old + amount
        )
    }
}
