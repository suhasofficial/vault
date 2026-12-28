package com.suhasofficially.vault.ui

import androidx.compose.ui.graphics.Color
import com.suhasofficially.vault.data.model.Bill
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.data.model.VaultTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class LedgerIndexTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 1, 3)
    private val date = LedgerDate(zone, today)

    private fun tx(id: String, amount: Double, day: LocalDate = today, type: String = "expense") =
        VaultTransaction(
            id, id, amount = amount, type = type, category = "Food", accountId = "sbi",
            date = day.atStartOfDay(zone).toInstant().toEpochMilli().toString()
        )

    @Test fun ledgerLookupAndCalendarAgreeAcrossLocalMidnight() {
        val midnight = tx("midnight", 5.0)
        val previous = midnight.copy(id = "previous", date = (midnight.date.toLong() - 1).toString())
        val ledger = LedgerIndex(listOf(midnight, previous), date)
        assertEquals(today, ledger.dateOf(midnight))
        assertEquals(today.minusDays(1), ledger.dateOf(previous))
        assertEquals(listOf(previous), ledger.byDay[requireNotNull(ledger.dateOf(previous))])
    }

    @Test fun overviewHasLocalWeekMonthAndYearBoundaries() {
        val ledger = LedgerIndex(listOf(
            tx("old", 30.0, today.minusDays(7)), tx("first", 5.0, today.minusDays(6)),
            tx("new", 10.0), tx("future", 9.0, today.plusDays(1)),
            tx("salary", 40.0, today.withDayOfMonth(31), "income"),
            tx("later", 2.0, today.plusMonths(11)), tx("transfer", 99.0, type = "transfer")
        ), date)
        assertEquals(listOf(5.0, 0.0, 0.0, 0.0, 0.0, 0.0, 10.0), ledger.overview("W").expense)
        assertEquals(19.0, ledger.overview("M").totalExpense, 0.0)
        assertEquals(listOf(0.0, 0.0, 0.0, 40.0), ledger.overview("M").income)
        assertEquals(21.0, ledger.overview("Y").totalExpense, 0.0)
        assertEquals(2.0, ledger.overview("Y").expense.last(), 0.0)
    }

    @Test fun legacyDatesAppearOnlyInTheCalendarAndBadDatesAreIgnored() {
        val legacy = tx("iso", 1.0).copy(date = today.toString())
        val invalid = tx("bad", 5.0).copy(date = "unknown")
        val ledger = LedgerIndex(listOf(legacy, invalid), date)
        assertEquals(listOf(legacy), ledger.byDay[today])
        assertNull(ledger.dateOf(legacy))
        assertEquals(emptySet<LocalDate>(), ledger.expenseDates)
        assertEquals(0.0, ledger.overview("Y").totalExpense, 0.0)
        assertEquals(0, ledger.currentStreak(emptySet()))
    }

    @Test fun streakBridgesNoSpendDaysAndCanEndYesterday() {
        val ledger = LedgerIndex(listOf(tx("income", 4.0, today.minusDays(1), "income"),
            tx("expense", 5.0, today.minusDays(3))), date)
        assertEquals(setOf(today.minusDays(3)), ledger.expenseDates)
        assertEquals(1, ledger.currentStreak(emptySet()))
        assertEquals(3, ledger.currentStreak(setOf(today.minusDays(2))))
        assertEquals(4, ledger.currentStreak(setOf(today.minusDays(2), today)))
    }

    @Test fun confirmationCountsSavedExpenseExactlyOnceAcrossRoomEmissions() {
        val saved = tx("save", 10.0)
        val other = listOf(tx("yesterday", 5.0, today.minusDays(1)),
            tx("previous", 90.0, today.minusMonths(1)), tx("future", 60.0, today.plusDays(1)))
        for (history in listOf(other, other + saved, other + saved.copy(amount = 80.0))) {
            assertEquals(Spending(10.0, 15.0), LedgerIndex(history, date).spendingWith(saved))
        }
        assertEquals(Spending(0.0, 5.0), LedgerIndex(other, date).spendingWith(saved.copy(type = "income")))
    }

    @Test fun archiveMatchesNotesAndFiltersByAccountMonthAndTypeInTimeOrder() {
        val note = tx("earlier", 10.0, today.minusDays(1)).copy(description = "coffee")
        val recent = tx("Coffee", 20.0)
        val index = ArchiveIndex(LedgerIndex(listOf(
            note, recent, tx("coffee2", 1.0, type = "income"),
            recent.copy(id = "other", accountId = "cash"), tx("coffee3", 1.0, today.minusMonths(1))
        ), date), Locale.ENGLISH)
        val result = index.search(ArchiveFilter("COFFEE", "Jan 2026", "Expense", "food", setOf("sbi")))
        assertEquals(listOf(recent, note), result.transactions)
        assertEquals(listOf("Today", "Yesterday"), result.groups.map { it.first })
        assertEquals(5, index.search(ArchiveFilter("", "All time", "All", "Show all", null)).transactions.size)
    }

    @Test fun dateRangeIncludesBothLocalDaysAndCombinesWithOtherFilters() {
        val start = LocalDate.of(2024,2,29)
        val end = start.plusDays(1)
        val first = tx("Tea",12.0,start)
        val after = tx("tea tomorrow",20.0,end.plusDays(1))
        val last = after.copy(id="tea latest", date=(after.date.toLong()-1).toString())
        val history = listOf(first, after, last, tx("tea before",12.0,start.minusDays(1)),
            first.copy(id="other",accountId="cash"), first.copy(id="refund",type="income"),
            first.copy(id="legacy",name="Legacy",date=start.toString()),first.copy(id="bad",date="unknown"))
        val index = ArchiveIndex(LedgerIndex(history,date),Locale.ENGLISH)
        val filter = ArchiveFilter("TEA","All time","Expense","food",setOf("sbi"),start,end)
        assertEquals(listOf(last,first),index.search(filter).transactions)
        assertEquals(listOf(first),index.search(filter.copy(to=start)).transactions)
        assertEquals(listOf(after,last),index.search(filter.copy(from=end,to=null)).transactions)
        assertEquals(listOf("Tea","tea before"),index.search(filter.copy(from=null,to=start)).transactions.map { it.id })
        assertEquals(listOf("Tea","legacy"),index.search(filter.copy(query="",to=start)).transactions.map { it.id })
        assertEquals(0,index.search(filter.copy(from=end,to=start)).transactions.size)
        assertEquals(history.size,index.search(ArchiveFilter("","All time","All","Show all",null)).transactions.size)
    }

    @Test fun endOfDayIsInclusiveWhenTheClockChanges() {
        val ny = ZoneId.of("America/New_York")
        val day = LocalDate.of(2026,11,1)
        val midnight = day.plusDays(1).atStartOfDay(ny).toInstant().toEpochMilli()
        val last = tx("last",1.0).copy(date=(midnight-1).toString())
        val next = tx("next",2.0).copy(date=midnight.toString())
        val index = ArchiveIndex(LedgerIndex(listOf(last,next),LedgerDate(ny,day)),Locale.ENGLISH)
        assertEquals(listOf(last),index.search(ArchiveFilter("","All time","All","Show all",null,day,day)).transactions)
    }

    @Test fun yearlyStatsKeepPreviousYearWalletRefundsAndPassThroughRules() {
        val ledger = LedgerIndex(listOf(
            tx("other", 400.0).copy(accountId = "cash"), tx("lunch", 10.0),
            tx("refund", 4.0, type = "income").copy(refundOfTransactionId = "lunch"),
            tx("pass", 20.0).copy(isPassThrough = true), tx("previous", 3.0, today.minusDays(3))
        ), date)
        val report = StatsRequest(ledger, StatsPeriod.YEAR, today.withDayOfYear(1),
            today.withMonth(12).withDayOfMonth(31), StatsKind.EXPENSE, "sbi",
            emptyList(), 100.0, emptyList(), Color.Gray).calculate()
        assertEquals(6.0, report.summary.outflow, 0.0)
        assertEquals(0.0, report.summary.inflow, 0.0)
        assertEquals(6.0, report.trend.first(), 0.0)
        assertEquals(3.0, report.prior.last(), 0.0)
        assertEquals(6.0, report.rows.single().amount, 0.0)
    }

    @Test fun pastWeekUsesIndexedDatesWithCurrentBudgetAndOriginalRefunds() {
        val start = today.minusWeeks(8)
        val old = List(10000) { tx(it.toString(), 1.0, today.minusYears(3)) }
        val refund = tx("refund", 20.0, start.plusDays(3), "income").copy(refundOfTransactionId = "dinner")
        val source = old + listOf(tx("dinner", 70.0, start), refund, tx("last", 12.0, start.minusWeeks(1)),
            tx("new", 15.0), tx("other", 9.0).copy(accountId = "other"), tx("iso", 40.0).copy(date = start.toString()))
        var reads = 0
        val counted = object : AbstractList<VaultTransaction>() {
            override val size get() = source.size
            override fun get(index: Int): VaultTransaction {
                reads++
                return source[index]
            }
        }
        val index = LedgerIndex(counted, date)
        assertEquals(source.size, reads)
        reads = 0
        val result = StatsRequest(index, StatsPeriod.WEEK, start, start.plusDays(6), StatsKind.EXPENSE,
            "sbi", emptyList(), 100.0, emptyList(), Color.Gray).calculate()
        assertEquals(0, reads)
        assertEquals(50.0, result.summary.outflow, 0.0)
        assertEquals(15.0, result.summary.monthSpend, 0.0)
        assertEquals(12.0, result.prior.first(), 0.0)
        assertEquals(refund, result.byCategory.getValue("Food").single { it.id == "refund" })
    }

    @Test fun changingBillsAndLimitsReusesThePeriodWithoutAnotherLedgerScan() {
        var reads = 0
        val old = tx("old", 50.0).copy(date = "1")
        val now = tx("new", 10.0).copy(date = System.currentTimeMillis().toString())
        val rows = object : AbstractList<VaultTransaction>() {
            override val size = 10_000
            override fun get(index: Int): VaultTransaction {
                reads++
                return if (index == size - 1) now else old
            }
        }
        val period = BudgetPeriod(rows, 1)
        assertEquals(10_000, reads)
        val bill = Bill("due", "Rent", "", 20.0, "Home", 20, "", true, true, "")
        reads = 0
        val initial = BudgetSnapshot(period, emptyList(), 100.0, emptyList())
        val updated = BudgetSnapshot(period, emptyList(), 150.0, listOf(bill))
        assertEquals(0, reads)
        assertEquals(90.0, initial.summary.remaining, .001)
        assertEquals(140.0, updated.summary.remaining, .001)
        assertEquals(listOf(bill), updated.unpaidBills)
    }

    @Test fun indexedBudgetKeepsTheOriginalOrderAndSkipsOldRowsAcrossCycleChanges() {
        var reads = 0
        val cycle = getBudgetCycleInfo(15)
        val current = LedgerDate()
        val rows = listOf(
            tx("last", 14.0).copy(date = cycle.endMillis.toString()),
            tx("first", 22.0).copy(date = cycle.startMillis.toString()),
            tx("refund", 3.0, type = "income").copy(date = cycle.startMillis.toString(), refundOfTransactionId = "first"),
            tx("outside", 10.0).copy(date = (cycle.startMillis - 1).toString()),
            tx("old", 80.0).copy(date = "1"),
            tx("oldest", 9.0).copy(date = "-1")
        )
        val counted = object : AbstractList<VaultTransaction>() {
            override val size = rows.size
            override fun get(index: Int): VaultTransaction { reads++; return rows[index] }
        }
        val history = LedgerIndex(counted, current)
        assertEquals(rows.size, reads)
        reads = 0
        for (start in 1..28) {
            val window = getBudgetCycleInfo(start)
            assertEquals(BudgetPeriod(rows, start, window).expenses, BudgetPeriod(history, start, window).expenses)
        }
        assertEquals(0, reads)
        assertEquals(listOf("last", "first", "refund"), BudgetPeriod(history, 15, cycle).expenses.map { it.id })
        assertEquals(33.0, BudgetPeriod(history, 15, cycle).expenses.sumOf { it.amount }, .001)
    }

    @Test fun widgetCountsAndCalendarDatesSurviveDstAndOutOfOrderRows() {
        val ny = ZoneId.of("America/New_York")
        val anchor = LocalDate.of(2026, 11, 1)
        val rows = listOf("2026-11-01T05:30:00Z", "2026-03-08T07:01:00Z", "2026-11-01T06:30:00Z",
            "2026-03-08T06:59:00Z", "1969-12-31T23:59:59.999Z").mapIndexed { i, stamp ->
            tx("t$i", 2.0).copy(date = java.time.Instant.parse(stamp).toEpochMilli().toString())
        }
        val legacy = tx("iso", 4.0).copy(date = anchor.toString())
        val history = LedgerIndex(rows + legacy, LedgerDate(ny, anchor))
        val expected = rows.groupingBy { java.time.Instant.ofEpochMilli(it.date.toLong()).atZone(ny).toLocalDate() }.eachCount()
        assertEquals(expected, history.activityCounts())
        assertEquals(3, history.byDay.getValue(anchor).size)
        assertEquals(2, history.activityCounts()[anchor])
        assertEquals(setOf(anchor, LocalDate.of(2026, 3, 8), LocalDate.of(1969, 12, 31)), history.expenseDates)
        val ids = mutableListOf<String>()
        history.forEachInRange(anchor, anchor) { _, tx -> ids.add(tx.id) }
        assertEquals(listOf("t0", "t2"), ids)
    }

    @Test fun changingTheDayOfAnExistingExpenseUsesItsOldDayForConfirmation() {
        val row = tx("same", 21.0)
        val older = row.copy(date = tx("past", 1.0, today.minusDays(1)).date)
        assertEquals(0.0, LedgerIndex(listOf(row), date).spendingWith(older).today, .001)
        assertEquals(21.0, LedgerIndex(listOf(older), date).spendingWith(row).today, .001)
    }

    @Test fun budgetAndUnpaidBillsRespectTheChosenCycle() {
        val cycle = getBudgetCycleInfo(15)
        val expenses = listOf(
            tx("Food", 11.0).copy(date = cycle.startMillis.toString()),
            tx("other", 5.0).copy(category = "Other", date = cycle.endMillis.toString()),
            tx("previous", 12.0).copy(date = (cycle.startMillis - 1).toString())
        )
        val limits = listOf(Budget("food", "Food", 80.0))
        val paid = Bill("paid", "Food", "", 11.0, "Food", 20, "", true, true, "")
        val pending = paid.copy(id = "due", name = "Rent", amount = 100.0, category = "Home")
        val snapshot = BudgetSnapshot(expenses, limits, 0.0, 15, listOf(paid, pending))
        assertEquals(11.0, snapshot.summary.totalSpent, 0.0)
        assertEquals(mapOf("Food" to 11.0, "Other" to 5.0), snapshot.spentByCategory)
        assertEquals(listOf(pending), snapshot.unpaidBills)
        assertEquals(16.0, BudgetSnapshot(expenses, limits, 100.0, 15, emptyList()).summary.totalSpent, 0.0)
    }
}
