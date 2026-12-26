package com.suhasofficially.vault.ui

import androidx.room.withTransaction
import com.suhasofficially.vault.data.AppDatabase
import com.suhasofficially.vault.data.model.*
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

internal data class Reserve(val id: String, val date: LocalDate, val name: String, val amount: BigDecimal)

internal data class CashPlan(val cash: BigDecimal, val until: LocalDate, val days: Long,
                             val items: List<Reserve>, val incomplete: Boolean) {
    private val duplicates = items.groupBy { Triple(it.date, it.name.trim().lowercase(), it.amount.stripTrailingZeros()) }
        .values.filter { group -> group.map { it.id.substringBefore(':') }.distinct().size > 1 }
    val overlaps = duplicates.flatten().mapTo(hashSetOf()) { it.id }
    fun hasOverlap(skipped: Set<String>) = duplicates.any { group -> group.count { it.id !in skipped } > 1 }

    fun left(buffer: BigDecimal, savings: BigDecimal, skipped: Set<String>) =
        cash - buffer - savings - items.filterNot { it.id in skipped }.sumOf { it.amount }
    fun daily(left: BigDecimal) = left.divide(days.toBigDecimal(), 2, RoundingMode.FLOOR)
}

internal class CashBook(
    val accounts: List<Account>, val bills: List<Bill>, val rules: List<RecurringTransaction>,
    val debts: List<Debt>, val loans: List<Loan>, val history: List<VaultTransaction>
) {
    val wallets = accounts.filterNot { it.creditCard || it.isArchived }

    // All values in a plan come from one Room read transaction. Payday itself belongs to the next cycle.
    fun plan(today: LocalDate, payday: Int, selected: Set<String>): CashPlan? {
        if (payday !in 1..31 || wallets.none { it.id in selected }) return null
        val month = YearMonth.from(today)
        val end = month.day(payday).takeIf { it > today } ?: month.plusMonths(1).day(payday)
        val chosen = wallets.filter { it.id in selected }
        val ids = chosen.mapTo(hashSetOf()) { it.id }
        val items = mutableListOf<Reserve>()
        var incomplete = false
        fun reserve(key: String, date: LocalDate, name: String, value: Double) {
            if (date < end && value > 0) items.add(Reserve("$key@$date",date,name,value.toBigDecimal()))
        }
        for (bill in bills) {
            if (!bill.isActive) continue
            val due = bill.nextDue(today) ?: continue
            if (due >= end) continue
            var period = YearMonth.from(due)
            // Respect every missed instalment, including multiple weekly bills in the prior month.
            if (ChronoUnit.MONTHS.between(period, YearMonth.from(end)) > 120) return null
            while (period.atDay(1) < end) {
                for (day in bill.calendarDates(period,today)) {
                    reserve("bill:" + bill.id, day, bill.name, bill.amount)
                }
                period = period.plusMonths(1)
            }
        }
        for (rule in rules) {
            // A bank transfer leaving this set is a cash outflow. Card purchases are covered by statements.
            if (rule.accountId !in ids || rule.type == "income" ||
                (rule.type == "transfer" && rule.destinationId in ids)) continue
            var date = rule.nextDate(today) ?: continue
            var count = 0
            while (date < end) {
                if (++count > 400) return null
                reserve("recurring:" + rule.id, date, rule.name, rule.amount)
                val next = rule.copy(lastOccurrence = date.toString()).nextDate(today) ?: break
                if (next <= date) return null
                date = next
            }
        }
        for (loan in loans) {
            if (!loan.isActive || loan.receiving || loan.remainingAmount <= 0) continue
            val schedule = loan.schedule()
            if (schedule.isEmpty()) incomplete = true
            for (instalment in schedule) {
                if (instalment.remaining >= loan.remainingAmount) continue
                val remainingPrincipal = minOf(instalment.principal,loan.remainingAmount - instalment.remaining)
                reserve("loan:" + loan.id, instalment.due, loan.name, money(remainingPrincipal + instalment.interest))
            }
        }
        for (debt in debts) {
            if (debt.isSettled || debt.type == "lent") continue
            val due = storedDate(debt.dueDate) ?: continue
            reserve("debt:" + debt.id, due, debt.personName, debt.remainingAmount)
        }
        for (card in accounts.filter { it.creditCard && !it.isArchived }) {
            val statement = card.statement(history,today)
            if (statement?.due != null) {
                reserve("card:" + card.id, statement.due, card.name, statement.remaining)
            } else if (card.outstanding > 0) incomplete = true
        }
        return CashPlan(chosen.sumOf { it.balance.toBigDecimal() },end,ChronoUnit.DAYS.between(today,end),
            items.distinctBy { it.id }.sortedBy { it.date },incomplete)
    }
}

internal suspend fun AppDatabase.cashBook() = withTransaction {
    val accounts = accountDao().getAll().first()
    // Use the indexed wallet IDs. Opening Home should never load a second copy of the entire ledger.
    val cards = accounts.filter { it.creditCard && !it.isArchived }.map { it.id }
    CashBook(accounts, billDao().getAllBills().first(), recurringTransactionDao().getAllActive().first(),
        debtDao().getAllDebts().first(),loanDao().getAllActive().first(),
        cards.chunked(900).flatMap { transactionDao().statementRows(it) })
}
