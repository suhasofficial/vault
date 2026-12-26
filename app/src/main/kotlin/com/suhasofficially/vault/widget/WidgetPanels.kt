package com.suhasofficially.vault.widget

import com.suhasofficially.vault.data.AppDatabase
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.BudgetPeriod
import com.suhasofficially.vault.ui.BudgetSnapshot
import com.suhasofficially.vault.ui.BudgetSummary
import com.suhasofficially.vault.ui.getBudgetCycleInfo
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

enum class WidgetPage {
    GOALS, BILLS, BUDGET, OVERVIEW;

    val action get() = "com.suhasofficially.vault.widget.OPEN_$name"
    companion object {
        fun fromAction(action: String?) = entries.firstOrNull { it.action == action }
    }
}

internal data class GoalProgress(val name: String, val saved: Double, val target: Double) {
    val fraction get() = if (target > 0) (saved / target).coerceIn(0.0, 1.0) else 0.0
}

internal data class DueBill(val name: String, val amount: Double, val due: LocalDate)
internal data class CategorySpend(val name: String, val amount: Double, val category: Category?, val limit: Double) {
    val ratio get() = if (limit > 0) amount / limit else 0.0
    val fraction get() = ratio.coerceIn(0.0, 1.0)
}
internal data class Trend(val income: List<Double>, val expenses: List<Double>)

internal sealed interface Panel {
    data class Goals(val rows: List<GoalProgress>) : Panel
    data class Bills(val rows: List<DueBill>, val today: LocalDate) : Panel
    data class Budget(val summary: BudgetSummary, val rows: List<CategorySpend>) : Panel {
        val left get() = if (summary.totalBudget > 0) (summary.remaining / summary.totalBudget).coerceIn(0.0, 1.0) else 0.0
    }
    data class Overview(val trend: Trend, val month: LocalDate) : Panel
    data object Private : Panel
    data object Unavailable : Panel
}

internal fun goalPanel(goals: List<SavingsGoal>): Panel.Goals = Panel.Goals(
    goals.asSequence().filterNot { it.isCompleted || it.targetAmount <= 0 }
        .sortedWith(compareBy<SavingsGoal> { storedDate(it.deadline) ?: LocalDate.MAX }.thenBy { it.name })
        .map { GoalProgress(it.name, it.currentAmount, it.targetAmount) }.toList()
)

internal fun billPanel(snapshot: BudgetSnapshot, today: LocalDate) = Panel.Bills(
    // BudgetSnapshot already orders unpaid occurrences by due date.
    snapshot.unpaidBills.mapNotNull { bill ->
        bill.nextDue(today)?.let { DueBill(bill.name, bill.amount, it) }
    }, today
)

internal fun budgetPanel(snapshot: BudgetSnapshot, limits: List<Budget>, categories: List<Category>): Panel.Budget {
    // Match the limits editor, including categories with no spending in this cycle.
    val icons = categories.filter { it.type.equals("expense", true) }.associateBy { it.name }
    val rows = limits.filter { it.limit > 0 || it.rollover != null }.map {
        CategorySpend(it.category, snapshot.categoryLimitsSpent[it.category] ?: 0.0, icons[it.category], it.limit)
    }.sortedWith(compareByDescending<CategorySpend> { it.ratio }.thenBy { it.name.lowercase() })
    return Panel.Budget(snapshot.summary, rows)
}

// The same calendar month and report projection as Stats. Four equal time
// bands make both lines readable on a two-cell launcher. Refunds stay signed.
internal fun overviewPanel(rows: List<VaultTransaction>, today: LocalDate,
                           zone: ZoneId = ZoneId.systemDefault()): Panel.Overview {
    val income = MutableList(4) { 0.0 }
    val expense = MutableList(4) { 0.0 }
    val slotDays = (today.lengthOfMonth() + 3) / 4
    val first = today.withDayOfMonth(1)
    val end = first.plusMonths(1)
    for (raw in rows) {
        val day = raw.date.toLongOrNull()?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: continue
        if (day < first || day >= end) continue
        val tx = raw.reportEntry() ?: continue
        val slot = (day.dayOfMonth - 1) / slotDays
        when {
            tx.type.equals("expense", true) -> expense[slot] += tx.amount
            tx.type.equals("income", true) -> income[slot] += tx.amount
        }
    }
    return Panel.Overview(Trend(income, expense), first)
}

internal suspend fun AppDatabase.loadPanels(
    requested: Set<WidgetPage>, startDay: Int, limit: Double
): Map<WidgetPage, Panel> = buildMap {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    if (WidgetPage.GOALS in requested) put(WidgetPage.GOALS, goalPanel(savingsGoalDao().getAll().first()))
    val budget = WidgetPage.BUDGET in requested
    val bills = WidgetPage.BILLS in requested
    val overview = WidgetPage.OVERVIEW in requested
    if (!bills && !budget && !overview) return@buildMap
    val cycle = getBudgetCycleInfo(startDay)
    val month = today.withDayOfMonth(1)
    val monthStart = month.atStartOfDay(zone).toInstant().toEpochMilli()
    val monthEnd = month.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val from = minOf(if (overview) monthStart else Long.MAX_VALUE, if (bills || budget) cycle.startMillis else Long.MAX_VALUE)
    val until = maxOf(if (overview) monthEnd else 0L, if (bills || budget) cycle.endMillis + 1 else 0L)
    val limits = if (budget) budgetDao().getAll().first() else emptyList()
    val since = limits.mapNotNull { it.rolloverSince }.minOrNull() ?: from
    val rows = transactionDao().between(minOf(from, since), until)
    if (overview) put(WidgetPage.OVERVIEW, overviewPanel(rows, today, zone))
    if (bills || budget) {
        val reminders = if (bills) billDao().getAllBills().first() else emptyList()
        val snapshot = BudgetSnapshot(BudgetPeriod(rows, startDay, cycle), limits, limit, reminders)
        if (bills) put(WidgetPage.BILLS, billPanel(snapshot, today))
        if (budget) put(WidgetPage.BUDGET, budgetPanel(snapshot, snapshot.effective, categoryDao().getAll().first()))
    }
}
