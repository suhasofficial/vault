package com.suhasofficially.vault.ui

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.*
import java.time.*

internal data class Expected(val source: String, val day: LocalDate, val title: String, val amount: Double?, val kind: Int)

internal fun upcoming(month: YearMonth, today: LocalDate, bills: List<Bill>, rules: List<RecurringTransaction>,
                      loans: List<Loan>, debts: List<Debt>, goals: List<SavingsGoal>): List<Expected> = buildList {
    bills.forEach { bill ->
        bill.calendarDates(month,today).forEach {
            add(Expected("bill:"+bill.id,it,bill.name,-bill.amount,R.string.plan_bill_due))
        }
    }
    for (rule in rules) {
        var cursor = maxOf(month.atDay(1), storedDate(rule.resumeFrom) ?: month.atDay(1))
        while (cursor <= month.atEndOfMonth()) {
            val date = rule.copy(resumeFrom = cursor.toString()).nextDate(today) ?: break
            if (date > month.atEndOfMonth() || date < cursor) break
            val amount = when(rule.type) { "transfer" -> 0.0; "income" -> rule.amount; else -> -rule.amount }
            add(Expected("rule:"+rule.id,date,rule.name,amount,if (rule.type=="transfer") R.string.plan_transfer_due else R.string.plan_repeat_due))
            cursor = date.plusDays(1)
        }
    }
    loans.filter { it.isActive && it.remainingAmount > 0 }.forEach { loan ->
        loan.schedule().filter { YearMonth.from(it.due) == month && it.remaining < loan.remainingAmount }.forEach {
            val payment = money(minOf(it.principal, loan.remainingAmount - it.remaining) + it.interest)
            add(Expected("loan:"+loan.id,it.due,loan.name,if (loan.receiving) payment else -payment,R.string.plan_emi_due))
        }
    }
    debts.filterNot { it.isSettled }.forEach {
        val day = storedDate(it.dueDate) ?: return@forEach
        if (YearMonth.from(day) == month) add(Expected("debt:"+it.id,day,it.personName,
            if (it.type == "lent") it.remainingAmount else -it.remainingAmount,R.string.plan_debt_due))
    }
    goals.filterNot { it.isCompleted }.forEach {
        val day = storedDate(it.deadline) ?: return@forEach
        if (YearMonth.from(day) == month) add(Expected("goal:"+it.id,day,it.name,null,R.string.plan_goal_due))
    }
}.sortedBy { it.day }

@Composable
internal fun rememberUpcoming(vm: MainViewModel, month: YearMonth, today: LocalDate, bills: List<Bill>): List<Expected> {
    val rules by vm.recurringTransactions.collectAsStateWithLifecycle()
    val loans by vm.loans.collectAsStateWithLifecycle()
    val debts by vm.debts.collectAsStateWithLifecycle()
    val goals by vm.savingsGoals.collectAsStateWithLifecycle()
    return produceState(emptyList<Expected>(), month,today,bills,rules,loans,debts,goals) {
        value = emptyList()
        value = withContext(Dispatchers.Default) { upcoming(month,today,bills,rules,loans,debts,goals) }
    }.value
}

@Composable
internal fun Outlook(rows: List<Expected>, date: LocalDate, visible: Boolean, symbol: String) {
    val due = rows.filter { it.day == date }
    Text(date.displayDate(), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(if (due.isEmpty()) R.string.plan_empty_day else R.string.plan_estimates))
    due.forEach { item ->
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(item.title)
                Text(stringResource(item.kind), style = MaterialTheme.typography.bodySmall)
            }
            if (item.amount != null && item.amount != 0.0)
                Text(if (visible) displayMoney(item.amount,symbol) else "••••")
        }
    }
    if (visible && due.any { it.amount != null })
        Text(stringResource(R.string.plan_net, displayMoney(money(due.sumOf { it.amount ?: 0.0 }),symbol)))
}
