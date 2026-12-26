package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.data.model.reportEntry
import com.suhasofficially.vault.data.model.spending
import com.suhasofficially.vault.data.model.Bill
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.data.model.VaultTransaction
import java.util.Calendar

data class BudgetCycleInfo(
    val startMillis: Long,
    val endMillis: Long,
    val daysInCycle: Int,
    val dayOfCycle: Int,
    val daysRemaining: Int
)

fun getBudgetCycleInfo(startDay: Int = 1): BudgetCycleInfo {
    val cal = Calendar.getInstance()
    val now = cal.timeInMillis
    val today = cal.get(Calendar.DAY_OF_MONTH)

    val targetStartDay = startDay.coerceIn(1, 28)
    val startCal = Calendar.getInstance()
    val endCal = Calendar.getInstance()

    if (today >= targetStartDay) {
        startCal.set(Calendar.DAY_OF_MONTH, targetStartDay)
        startCal.set(Calendar.HOUR_OF_DAY, 0)
        startCal.set(Calendar.MINUTE, 0)
        startCal.set(Calendar.SECOND, 0)
        startCal.set(Calendar.MILLISECOND, 0)

        endCal.time = startCal.time
        endCal.add(Calendar.MONTH, 1)
        endCal.add(Calendar.MILLISECOND, -1)
    } else {
        startCal.add(Calendar.MONTH, -1)
        val maxLastMonth = startCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        startCal.set(Calendar.DAY_OF_MONTH, targetStartDay.coerceAtMost(maxLastMonth))
        startCal.set(Calendar.HOUR_OF_DAY, 0)
        startCal.set(Calendar.MINUTE, 0)
        startCal.set(Calendar.SECOND, 0)
        startCal.set(Calendar.MILLISECOND, 0)

        endCal.set(Calendar.DAY_OF_MONTH, targetStartDay)
        endCal.set(Calendar.HOUR_OF_DAY, 0)
        endCal.set(Calendar.MINUTE, 0)
        endCal.set(Calendar.SECOND, 0)
        endCal.set(Calendar.MILLISECOND, 0)
        endCal.add(Calendar.MILLISECOND, -1)
    }

    val diffMillis = (endCal.timeInMillis - startCal.timeInMillis).coerceAtLeast(0L)
    val daysInCycle = (diffMillis / (1000L * 60 * 60 * 24)).toInt() + 1
    val elapsedMillis = (now - startCal.timeInMillis).coerceAtLeast(0L)
    val dayOfCycle = ((elapsedMillis / (1000L * 60 * 60 * 24)).toInt() + 1).coerceIn(1, daysInCycle)
    val daysRemaining = (daysInCycle - dayOfCycle + 1).coerceAtLeast(1)

    return BudgetCycleInfo(
        startMillis = startCal.timeInMillis,
        endMillis = endCal.timeInMillis,
        daysInCycle = daysInCycle,
        dayOfCycle = dayOfCycle,
        daysRemaining = daysRemaining
    )
}

data class BudgetSummary(
    val totalBudget: Double,
    val totalSpent: Double,
    val remaining: Double,
    val percentUsed: Float,
    val isOver: Boolean,
    val daysRemaining: Int,
    val isExplicitMonthly: Boolean
)

fun calculateBudgetSummary(
    rawMonthlyBudget: Double,
    budgets: List<Budget>,
    transactions: List<VaultTransaction>,
    cycleStartDay: Int = 1
): BudgetSummary {
    val cycleInfo = getBudgetCycleInfo(cycleStartDay)
    return summarizeBudget(rawMonthlyBudget, effectiveLimits(budgets, transactions, cycleInfo.startMillis), cycleInfo, transactions.cycleExpenses(cycleInfo))
}

private fun List<VaultTransaction>.cycleExpenses(cycleInfo: BudgetCycleInfo) =
    mapNotNull { raw ->
        val timestamp = raw.date.toLongOrNull() ?: 0L
        if (timestamp !in cycleInfo.startMillis..cycleInfo.endMillis) null
        else raw.reportEntry()?.takeIf { it.type.equals("expense", ignoreCase = true) }
    }

internal class BudgetPeriod private constructor(
    val startDay: Int,
    val cycle: BudgetCycleInfo,
    val history: List<VaultTransaction>,
    val expenses: List<VaultTransaction>
) {
    constructor(rows: List<VaultTransaction>, startDay: Int, cycle: BudgetCycleInfo = getBudgetCycleInfo(startDay)) :
        this(startDay, cycle, rows, rows.cycleExpenses(cycle))

    constructor(history: LedgerIndex, startDay: Int, cycle: BudgetCycleInfo = getBudgetCycleInfo(startDay)) :
        this(startDay, cycle, history.transactions, history.budgetRows(cycle).cycleExpenses(cycle))
}

internal class BudgetSnapshot(
    period: BudgetPeriod,
    budgets: List<Budget>,
    rawMonthlyBudget: Double,
    bills: List<Bill>
) {
    constructor(transactions: List<VaultTransaction>, budgets: List<Budget>, rawMonthlyBudget: Double,
                cycleStartDay: Int, bills: List<Bill>) :
        this(BudgetPeriod(transactions, cycleStartDay), budgets, rawMonthlyBudget, bills)

    val summary: BudgetSummary
    val spentByCategory: Map<String, Double>
    val cycle = period.cycle
    val effective = effectiveLimits(budgets, period.history, cycle.startMillis)
    val categoryLimitsSpent: Map<String, Double>
    val paidBillIds: Set<String>
    val unpaidBills: List<Bill>

    init {
        val expenses = period.expenses
        summary = summarizeBudget(rawMonthlyBudget, effective, cycle, expenses)
        spentByCategory = expenses.groupingBy { it.category }.fold(0.0) { total, tx -> total + tx.amount }
        // The limits editor historically counts only the exact "expense" type.
        categoryLimitsSpent = if (expenses.all { it.type == "expense" }) spentByCategory
        else expenses.filter { it.type == "expense" }
            .groupingBy { it.category }.fold(0.0) { total, tx -> total + tx.amount }
        paidBillIds = bills.filter { isBillPaidForCurrentMonth(it, expenses, cycle) }
            .mapTo(mutableSetOf()) { it.id }
        val today = java.time.LocalDate.now()
        unpaidBills = bills.mapNotNull { bill ->
            if (!bill.isActive || bill.id in paidBillIds) null
            else bill.nextDue(today)?.let { due -> bill to due }
        }.sortedBy { it.second }.map { it.first }
    }
}

private fun summarizeBudget(
    rawMonthlyBudget: Double,
    budgets: List<Budget>,
    cycleInfo: BudgetCycleInfo,
    currentCycleExpenses: List<VaultTransaction>
): BudgetSummary {
    val catSum = budgets.sumOf { it.limit }
    val isExplicitMonthly = rawMonthlyBudget > 0.0

    val totalBudget: Double
    val totalSpent: Double

    if (isExplicitMonthly) {
        totalBudget = maxOf(rawMonthlyBudget, catSum)
        totalSpent = currentCycleExpenses.sumOf { it.amount }
    } else if (budgets.isNotEmpty() && (catSum > 0.0 || budgets.any { it.rollover != null })) {
        totalBudget = catSum
        val budgetedCategories = budgets.map { it.category.lowercase() }.toSet()
        totalSpent = currentCycleExpenses.filter { budgetedCategories.contains(it.category.lowercase()) }.sumOf { it.amount }
    } else {
        totalBudget = 0.0
        totalSpent = 0.0
    }

    val remaining = (totalBudget - totalSpent).coerceAtLeast(0.0)
    val percentUsed = if (totalBudget > 0.0) (totalSpent / totalBudget).toFloat() else 0f
    val isOver = totalSpent > totalBudget && (totalBudget > 0.0 || budgets.any { it.rollover != null })

    return BudgetSummary(
        totalBudget = totalBudget,
        totalSpent = totalSpent,
        remaining = remaining,
        percentUsed = percentUsed,
        isOver = isOver,
        daysRemaining = cycleInfo.daysRemaining,
        isExplicitMonthly = isExplicitMonthly
    )
}

fun isBillPaidForCurrentMonth(
    bill: Bill,
    transactions: List<VaultTransaction>,
    cycleStartDay: Int = 1
): Boolean = isBillPaidForCurrentMonth(bill, transactions, getBudgetCycleInfo(cycleStartDay))

private fun isBillPaidForCurrentMonth(
    bill: Bill, transactions: List<VaultTransaction>, cycleInfo: BudgetCycleInfo
): Boolean {
    if (bill.firstDue != null || bill.isPaid) return bill.covered(java.time.LocalDate.now())
    if (!bill.isActive) return false

    val lastPaidMillis = bill.lastPaidDate.toLongOrNull() ?: 0L
    if (lastPaidMillis in cycleInfo.startMillis..cycleInfo.endMillis) {
        return true
    }

    val matchingTx = transactions.any { tx ->
        val txDate = tx.date.toLongOrNull() ?: 0L
        if (tx.type.equals("expense", ignoreCase = true) && txDate in cycleInfo.startMillis..cycleInfo.endMillis) {
            val nameEquals = tx.name.equals("Bill: ${bill.name}", ignoreCase = true) || tx.name.equals(bill.name, ignoreCase = true)
            val nameContains = tx.name.contains(bill.name, ignoreCase = true) || bill.name.contains(tx.name, ignoreCase = true)
            val categoryAndAmountMatch = tx.category.equals(bill.category, ignoreCase = true) && kotlin.math.abs(tx.amount - bill.amount) < 2.0
            nameEquals || nameContains || categoryAndAmountMatch
        } else {
            false
        }
    }

    return matchingTx
}
