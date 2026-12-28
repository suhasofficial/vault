package com.suhasofficially.vault.ui

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.data.walletCode
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal enum class ReportKind(val title: Int) {
    MONTH(R.string.fr_month), CATEGORIES(R.string.fr_categories), BUDGET(R.string.fr_budget),
    CASH(R.string.fr_cash), GOALS(R.string.fr_goals), STATEMENT(R.string.fr_statement)
}

internal enum class ReportTone {
    DEFAULT, IN, OUT;

    companion object {
        fun signed(value: BigDecimal) = when (value.signum()) {
            1 -> IN
            -1 -> OUT
            else -> DEFAULT
        }
    }
}

internal data class StatementFields(
    val date: String, val category: String, val account: String, val type: String, val note: String
)
internal data class CashFields(val incoming: String, val outgoing: String)
internal data class ReportLine(
    val label: String, val value: String, val detail: String = "", val progress: Float? = null,
    val tone: ReportTone = ReportTone.DEFAULT, val statement: StatementFields? = null, val cash: CashFields? = null,
    val barColor: Int? = null
)

internal fun reportAccountNames(accounts: List<Account>): Map<String, String> {
    val counts = accounts.groupingBy { it.name.trim().lowercase() }.eachCount()
    return accounts.associate {
        val duplicate = counts.getValue(it.name.trim().lowercase()) > 1
        it.id to if (duplicate) "${it.name} · …${walletCode(it.id)}" else it.name
    }
}

internal class FinancialReport(
    val kind: ReportKind, val title: String, val period: String, val scope: String,
    val highlights: List<ReportLine>, val lines: List<ReportLine>, val note: String,
    val spreadsheet: List<List<String>>? = null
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
    private val statementNumber = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    @Synchronized private fun amount(n: Number): String {
        val value = n.toString().toBigDecimal()
        val format = if (value.stripTrailingZeros().scale() > 0) statementNumber else number
        return (if (value.signum() < 0) "−" else "") + symbol + format.format(value.abs())
    }
    @Synchronized private fun movementAmount(n: BigDecimal) =
        (if (n.signum() < 0) "−" else "") + symbol + statementNumber.format(n.abs())

    private fun line(id: Int, n: Number, tone: ReportTone = ReportTone.DEFAULT) = ReportLine(label(id), amount(n), tone = tone)
    private fun signed(n: BigDecimal) = (if (n.signum() > 0) "+" else "") + movementAmount(n)
    private fun span(a: LocalDate, b: LocalDate) = label(R.string.fr_range,a.displayDate(),b.displayDate())
    private fun ratio(value: Double, maximum: Double) =
        if (maximum <= 0.0) null else (value / maximum).toFloat().coerceIn(0f,1f)

    fun monthly(review: MonthReview, scope: String): FinancialReport {
        val month = review.month.format(DateTimeFormatter.ofPattern("MMMM yyyy",locale))
        val period = if (review.through < review.month.atEndOfMonth()) span(review.month.atDay(1),review.through) else month
        val metrics = listOf(line(R.string.v_net_income, review.income, ReportTone.IN),
            line(R.string.v_personal, review.expense, ReportTone.OUT),
            line(R.string.v_surplus, review.surplus, ReportTone.signed(review.surplus)))
        val details = buildList {
            review.savingsRate?.let {
                add(ReportLine(label(R.string.v_rate), percent.format(it),
                    progress = it.toFloat().takeIf { rate -> rate in 0f..1f }, tone = ReportTone.signed(it)))
            }
            val previous = if (review.through < review.month.atEndOfMonth()) R.string.v_comparison else R.string.v_comparison_full
            add(ReportLine(review.comparison(context), amount(review.comparable), label(previous) + " · " + amount(review.previous)))
            add(ReportLine(label(R.string.v_no_spend), review.confirmed.size.toString()))
            review.categories.firstOrNull { it.value.signum() > 0 }?.let {
                add(ReportLine(label(R.string.fr_top_category), amount(it.value), it.key, tone = ReportTone.OUT))
            }
            review.largest?.let {
                val detail = listOfNotNull(it.name, storedDate(it.date)?.displayDate()).joinToString(" · ")
                add(ReportLine(label(R.string.v_largest), amount(it.amount), detail, tone = ReportTone.OUT))
            }
            review.topMerchant?.let { add(ReportLine(label(R.string.v_most), "× " + it.size,it.first().name)) }
        }
        return FinancialReport(ReportKind.MONTH,label(R.string.fr_month),period,scope,metrics,details,label(R.string.v_personal_hint))
    }

    fun categories(stats: StatsReport, kind: StatsKind, from: LocalDate, to: LocalDate, scope: String): FinancialReport {
        val title = if (kind == StatsKind.EXPENSE) R.string.fr_expenses else R.string.fr_income
        val tone = if (kind == StatsKind.EXPENSE) ReportTone.OUT else ReportTone.IN
        val rows = stats.rows.map {
            val count = context.resources.getQuantityString(R.plurals.ledger_rows,it.count,it.count)
            val fraction = it.amount.takeIf { n -> n >= 0 }?.let { n -> ratio(n, stats.summary.visibleTotal) }
            ReportLine(it.name, amount(it.amount), if (fraction == null) count else count + " · " +
                percent.format(it.amount / stats.summary.visibleTotal),fraction, if (it.amount < 0) ReportTone.IN else tone,
                barColor = it.color.toArgb())
        }
        return FinancialReport(ReportKind.CATEGORIES,label(R.string.fr_categories),span(from,to),scope,
            listOf(line(title,stats.summary.visibleTotal,tone)),rows,label(R.string.v_personal_hint))
    }

    fun budget(snapshot: BudgetSnapshot): FinancialReport {
        val summary = snapshot.summary
        val start = storedDate(snapshot.cycle.startMillis.toString())!!
        val end = storedDate(snapshot.cycle.endMillis.toString())!!
        val rows = snapshot.effective.sortedByDescending { it.limit }.map { budget ->
            val spent = snapshot.spentByCategory.filterKeys { it.equals(budget.category,true) }.values.sum()
            val diff = money(budget.limit - spent)
            val detail = label(if (diff < 0) R.string.fr_over else R.string.fr_left) + " · " + amount(kotlin.math.abs(diff))
            ReportLine(budget.category,label(R.string.fr_of, amount(spent),amount(budget.limit)),detail,ratio(spent,budget.limit),
                if (diff < 0) ReportTone.OUT else ReportTone.DEFAULT)
        }
        val remaining = money(summary.totalBudget - summary.totalSpent)
        val metrics = listOf(line(R.string.fr_limit,summary.totalBudget),line(R.string.fr_spent,summary.totalSpent),
            line(if (remaining < 0) R.string.fr_over else R.string.fr_left,kotlin.math.abs(remaining),
                if (remaining < 0) ReportTone.OUT else ReportTone.IN))
        return FinancialReport(ReportKind.BUDGET,label(R.string.fr_budget),span(start,end),label(R.string.extra_all_wallets),
            metrics,rows,label(R.string.fr_budget_note))
    }

    fun goals(goals: List<SavingsGoal>, today: LocalDate): FinancialReport {
        val saved = goals.sumOf { it.currentAmount.toBigDecimal() }
        val target = goals.sumOf { it.targetAmount.toBigDecimal() }
        val remaining = goals.sumOf { (it.targetAmount.toBigDecimal() - it.currentAmount.toBigDecimal()).max(BigDecimal.ZERO) }
        val rows = goals.map {
            val progress = ratio(it.currentAmount,it.targetAmount)
            val remainingForGoal = (it.targetAmount.toBigDecimal() - it.currentAmount.toBigDecimal()).max(BigDecimal.ZERO)
            val detail = listOfNotNull(progress?.let(percent::format),
                label(R.string.fr_to_save, amount(remainingForGoal)), storedDate(it.deadline)?.displayDate()).joinToString(" · ")
            ReportLine(it.name,label(R.string.fr_of,amount(it.currentAmount),amount(it.targetAmount)),detail,progress,ReportTone.IN)
        }
        return FinancialReport(ReportKind.GOALS,label(R.string.fr_goals),label(R.string.fr_today,today.displayDate()),
            label(R.string.fr_goals_hint), listOf(line(R.string.fr_saved,saved,ReportTone.IN),line(R.string.fr_target,target),
                line(R.string.fr_left,remaining)), rows, "")
    }

    fun movementReport(kind: ReportKind, history: Movements, from: LocalDate, to: LocalDate,
                       accounts: List<Account>, notes: Boolean): FinancialReport {
        val names = reportAccountNames(accounts)
        val cash = kind == ReportKind.CASH
        val metrics = listOf(
            ReportLine(label(R.string.fr_in), movementAmount(history.incoming), tone = ReportTone.IN),
            ReportLine(label(R.string.fr_out), movementAmount(history.outgoing), tone = ReportTone.OUT),
            ReportLine(label(if (cash) R.string.fr_net else R.string.fr_net_change), movementAmount(history.net),
                tone = ReportTone.signed(history.net)))
        val note = label(if (cash) R.string.fr_cash_note else R.string.fr_note) +
            if (history.undated > 0) " " + label(R.string.fr_omitted,history.undated) else ""
        val scope = names.values.joinToString(" · ")
        if (cash) {
            val rows = history.rows.groupBy { it.row.accountId }.map { (id, items) ->
                val movement = Movements(items,0)
                ReportLine(names.getValue(id), signed(movement.net),
                    label(R.string.fr_in) + " " + movementAmount(movement.incoming) + "    " +
                        label(R.string.fr_out) + " " + movementAmount(movement.outgoing),
                    tone = ReportTone.signed(movement.net), cash = CashFields(movementAmount(movement.incoming),movementAmount(movement.outgoing)))
            }
            return FinancialReport(kind,label(kind.title),span(from,to),scope,metrics,rows,note)
        }
        require(kind == ReportKind.STATEMENT)
        // Both renderers start from the same signed movement. Never parse display strings or include
        // the notes field in a description when the user left private notes switched off.
        val records = history.rows
        val dates = DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale)
        fun Movement.typeLabel() = label(when {
            row.internalMove -> R.string.screen_transfer
            row.refundOfTransactionId != null -> R.string.ui_refund
            row.loanId != null -> R.string.ui_loan
            row.debtId != null -> R.string.ui_debt
            row.isPassThrough -> if (change.signum() > 0) R.string.fr_in else R.string.fr_out
            else -> if (change.signum() > 0) R.string.ui_income else R.string.ui_expense
        })
        fun Movement.description() = row.name.ifBlank { row.category.ifBlank { typeLabel() } }
        val details = object : AbstractList<ReportLine>() {
            override val size = records.size
            override fun get(index: Int): ReportLine {
                val movement = records[index]
                val row = movement.row
                val fields = StatementFields(movement.day.format(dates), row.category.ifBlank { "—" },
                    names.getValue(row.accountId), movement.typeLabel(), if (notes) row.description else "")
                val info = listOf(fields.date, fields.category, fields.account, fields.note)
                    .filter { it.isNotBlank() }.joinToString(" · ")
                return ReportLine(movement.description(), signed(movement.change), info,
                    tone = ReportTone.signed(movement.change), statement = fields)
            }
        }
        val headers = listOf(label(R.string.fr_date), label(R.string.pdf_description), label(R.string.pdf_category),
            label(R.string.ui_type), label(R.string.v_account), label(R.string.fr_change,symbol)) +
            if (notes) listOf(label(R.string.fr_notes_header)) else emptyList()
        val workbook = object : AbstractList<List<String>>() {
            override val size = records.size + 1
            override fun get(index: Int): List<String> {
                if (index == 0) return headers
                val movement = records[index-1]
                val row = movement.row
                return listOf(movement.day.toString(), movement.description(), row.category.ifBlank { "—" },
                    movement.typeLabel(), names.getValue(row.accountId), movement.change.toPlainString()) +
                    if (notes) listOf(row.description) else emptyList()
            }
        }
        return FinancialReport(kind,label(kind.title),span(from,to),scope,metrics,details,note,workbook)
    }
}
