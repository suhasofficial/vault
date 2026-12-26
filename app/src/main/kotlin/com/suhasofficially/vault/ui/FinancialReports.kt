package com.suhasofficially.vault.ui

import android.content.Context
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal enum class ReportKind(val title: Int) {
    MONTH(R.string.fr_month), CATEGORIES(R.string.fr_categories), BUDGET(R.string.fr_budget),
    CASH(R.string.fr_cash), GOALS(R.string.fr_goals), STATEMENT(R.string.fr_statement)
}

internal data class ReportLine(val label: String, val value: String, val detail: String = "", val progress: Float? = null)
internal class FinancialReport(
    val kind: ReportKind, val title: String, val period: String, val scope: String,
    val highlights: List<ReportLine>, val lines: List<ReportLine>, val note: String,
    val spreadsheet: Sequence<List<String>>? = null
)

internal data class Movement(val day: LocalDate, val row: VaultTransaction) {
    val change = row.amount.toBigDecimal().let { if (row.type.equals("income",true)) it else -it }
}
internal class Movements(val rows: List<Movement>, val undated: Int) {
    val incoming = rows.sumOf { it.change.max(BigDecimal.ZERO) }
    val outgoing = rows.sumOf { (-it.change).max(BigDecimal.ZERO) }
    val net = incoming - outgoing
}

// A statement reconciles movements, while Stats uses reportEntry for personal spending.
// Cash flow also cancels paired transfers only when both legs are inside the selected cash accounts.
internal fun LedgerIndex.movements(from: LocalDate, to: LocalDate, ids: Set<String>, cashFlow: Boolean): Movements {
    require(from <= to)
    var missing = 0
    val rows = transactions.mapNotNull { tx ->
        if (tx.deletedAt != null || tx.historyOnly == true || tx.accountId !in ids) return@mapNotNull null
        val day = storedDate(tx.date, date.zone)
        if (day == null) missing++
        if (day != null && day >= from && day <= to) Movement(day,tx) else null
    }
    if (cashFlow) {
        val internal = rows.filter { it.row.pairId != null }.groupBy { it.row.pairId }
            .filterValues { legs -> legs.size == 2 && legs.sumOf { it.change }.signum() == 0 }.keys
        return Movements(rows.filterNot { it.row.pairId in internal }, missing)
    }
    return Movements(rows.sortedWith(compareBy<Movement> { it.day }
        .thenBy { it.row.date.toLongOrNull() ?: Long.MIN_VALUE }.thenBy { it.row.id }), missing)
}

internal fun MonthReview.comparison(context: Context): String {
    val delta = change ?: return context.getString(R.string.v_no_comparison)
    if (delta.signum() == 0) return context.getString(R.string.v_flat)
    val format = NumberFormat.getPercentInstance(context.resources.configuration.locales[0]).apply { maximumFractionDigits = 1 }
    return context.getString(if (delta.signum() > 0) R.string.v_up else R.string.v_down, format.format(delta.abs()))
}

internal class ReportBuilder(private val context: Context, private val symbol: String) {
    private fun label(id: Int, vararg args: Any) = context.getString(id,*args)
    private val locale = context.resources.configuration.locales[0]
    private val number = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }
    private val percent = NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }
    @Synchronized private fun amount(n: Number) = symbol + number.format(n)
    private fun line(id: Int, n: Number) = ReportLine(label(id), amount(n))
    private fun span(a: LocalDate, b: LocalDate) = label(R.string.fr_range,a.displayDate(),b.displayDate())
    private fun ratio(value: Double, maximum: Double) =
        if (maximum <= 0.0) null else (value / maximum).toFloat().coerceIn(0f,1f)

    fun monthly(review: MonthReview, scope: String): FinancialReport {
        val month = review.month.format(DateTimeFormatter.ofPattern("MMMM yyyy",locale))
        val period = if (review.through < review.month.atEndOfMonth()) span(review.month.atDay(1),review.through) else month
        val metrics = listOf(line(R.string.v_net_income, review.income), line(R.string.v_personal, review.expense),
            line(R.string.v_surplus, review.surplus))
        val details = buildList {
            review.savingsRate?.let { add(ReportLine(label(R.string.v_rate), percent.format(it))) }
            val previous = if (review.through < review.month.atEndOfMonth()) R.string.v_comparison else R.string.v_comparison_full
            add(ReportLine(review.comparison(context), amount(review.comparable), label(previous) + " · " + amount(review.previous)))
            add(ReportLine(label(R.string.v_no_spend), review.confirmed.size.toString()))
            review.largest?.let { add(ReportLine(label(R.string.v_largest), amount(it.amount),it.name)) }
            review.topMerchant?.let { add(ReportLine(label(R.string.v_most), "× " + it.size,it.first().name)) }
        }
        return FinancialReport(ReportKind.MONTH,label(R.string.fr_month),period,scope,metrics,details,label(R.string.v_personal_hint))
    }

    fun categories(stats: StatsReport, kind: StatsKind, from: LocalDate, to: LocalDate, scope: String): FinancialReport {
        val title = if (kind == StatsKind.EXPENSE) R.string.fr_expenses else R.string.fr_income
        val rows = stats.rows.map {
            val count = context.resources.getQuantityString(R.plurals.ledger_rows,it.count,it.count)
            val fraction = it.amount.takeIf { n -> n >= 0 }?.let { n -> ratio(n, stats.summary.visibleTotal) }
            ReportLine(it.name, amount(it.amount), if (fraction == null) count else count + " · " +
                percent.format(it.amount / stats.summary.visibleTotal),fraction)
        }
        return FinancialReport(ReportKind.CATEGORIES,label(R.string.fr_categories),span(from,to),scope,
            listOf(line(title,stats.summary.visibleTotal)),rows,label(R.string.v_personal_hint))
    }

    fun budget(snapshot: BudgetSnapshot): FinancialReport {
        val summary = snapshot.summary
        val start = storedDate(snapshot.cycle.startMillis.toString())!!
        val end = storedDate(snapshot.cycle.endMillis.toString())!!
        val rows = snapshot.effective.sortedByDescending { it.limit }.map { budget ->
            val spent = snapshot.spentByCategory.filterKeys { it.equals(budget.category,true) }.values.sum()
            val diff = money(budget.limit - spent)
            val detail = label(if (diff < 0) R.string.fr_over else R.string.fr_left) + " · " + amount(kotlin.math.abs(diff))
            ReportLine(budget.category,label(R.string.fr_of, amount(spent),amount(budget.limit)),detail,ratio(spent,budget.limit))
        }
        val remaining = money(summary.totalBudget - summary.totalSpent)
        val metrics = listOf(line(R.string.fr_limit,summary.totalBudget),line(R.string.fr_spent,summary.totalSpent),
            line(if (remaining < 0) R.string.fr_over else R.string.fr_left,kotlin.math.abs(remaining)))
        return FinancialReport(ReportKind.BUDGET,label(R.string.fr_budget),span(start,end),label(R.string.extra_all_wallets),
            metrics,rows,label(R.string.fr_budget_note))
    }

    fun goals(goals: List<SavingsGoal>, today: LocalDate): FinancialReport {
        val saved = goals.sumOf { it.currentAmount.toBigDecimal() }
        val target = goals.sumOf { it.targetAmount.toBigDecimal() }
        val remaining = goals.sumOf { (it.targetAmount.toBigDecimal() - it.currentAmount.toBigDecimal()).max(BigDecimal.ZERO) }
        val rows = goals.map {
            val progress = ratio(it.currentAmount,it.targetAmount)
            val detail = listOfNotNull(progress?.let(percent::format),storedDate(it.deadline)?.displayDate()).joinToString(" · ")
            ReportLine(it.name,label(R.string.fr_of,amount(it.currentAmount),amount(it.targetAmount)),detail,progress)
        }
        return FinancialReport(ReportKind.GOALS,label(R.string.fr_goals),label(R.string.fr_today,today.displayDate()),
            label(R.string.fr_goals_hint), listOf(line(R.string.fr_saved,saved),line(R.string.fr_target,target),
                line(R.string.fr_left,remaining)), rows, "")
    }

    fun movementReport(kind: ReportKind, history: Movements, from: LocalDate, to: LocalDate,
                       accounts: List<Account>, notes: Boolean): FinancialReport {
        val names = accounts.associate { it.id to it.name }
        val cash = kind == ReportKind.CASH
        val metrics = listOf(line(R.string.fr_in,history.incoming),line(R.string.fr_out,history.outgoing),
            line(if (cash) R.string.fr_net else R.string.fr_net_change,history.net))
        val note = label(if (cash) R.string.fr_cash_note else R.string.fr_note) +
            if (history.undated > 0) " " + label(R.string.fr_omitted,history.undated) else ""
        val scope = names.values.joinToString(" · ")
        if (cash) {
            val rows = history.rows.groupBy { it.row.accountId }.map { (id, items) ->
                val movement = Movements(items,0)
                ReportLine(names.getValue(id), amount(movement.net),
                    label(R.string.fr_in) + " " + amount(movement.incoming) + "    " +
                        label(R.string.fr_out) + " " + amount(movement.outgoing))
            }
            return FinancialReport(kind,label(kind.title),span(from,to),scope,metrics,rows,note)
        }
        require(kind == ReportKind.STATEMENT)
        val records = history.rows
        val details = object : AbstractList<ReportLine>() {
            override val size = records.size
            override fun get(index: Int): ReportLine {
                val movement = records[index]
                val row = movement.row
                val info = listOf(movement.day.displayDate(), names.getValue(row.accountId), row.category,
                    if (notes) row.description else "").filter { it.isNotBlank() }.joinToString(" · ")
                return ReportLine(row.name,amount(movement.change),info)
            }
        }
        val headers = listOf(label(R.string.fr_date),label(R.string.ui_what_is_this_for),label(R.string.pdf_category),
            label(R.string.ui_type),label(R.string.v_account),label(R.string.fr_change,symbol)) +
            if (notes) listOf(label(R.string.ui_notes_optional)) else emptyList()
        val workbook = sequence {
            yield(headers)
            for ((day, row) in records) {
                val signed = row.amount.toBigDecimal().let { if (row.type.equals("income",true)) it else -it }
                yield(listOf(day.toString(),row.name,row.category,row.type,names.getValue(row.accountId),signed.toPlainString()) +
                    if (notes) listOf(row.description) else emptyList())
            }
        }
        return FinancialReport(kind,label(kind.title),span(from,to),scope,metrics,details,note,workbook)
    }
}
