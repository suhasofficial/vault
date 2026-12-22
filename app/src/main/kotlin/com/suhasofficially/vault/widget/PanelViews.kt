package com.suhasofficially.vault.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.icu.text.RelativeDateTimeFormatter
import android.view.View
import android.widget.RemoteViews
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.TrackChanges
import com.suhasofficially.vault.MainActivity
import com.suhasofficially.vault.R
import android.icu.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

internal class PanelViews(private val context: Context) {
    private val locale = context.resources.configuration.locales[0]
    private val prefs = context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
    private val currency = prefs.getString("currency_symbol", "₹").orEmpty()
    private val amountFormat = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 0 }
    private val percent = NumberFormat.getPercentInstance(locale)
    private val palette = WidgetPalette(context)
    private val art = WidgetArt(context, palette)
    private val accent = palette.accent
    private val red = palette.expense

    private fun money(value: Double): String {
        // Display only. Use the original amounts for totals, progress and charts.
        val whole = value.toBigDecimal().setScale(0, java.math.RoundingMode.HALF_UP)
        val sign = if (whole.signum() < 0) "−" else ""
        return sign + currency + amountFormat.format(whole.abs())
    }

    private fun RemoteViews.show(id: Int) = setViewVisibility(id, View.VISIBLE)
    private fun RemoteViews.text(id: Int, text: String) = setTextViewText(id, text)

    private fun header(views: RemoteViews, page: WidgetPage, id: Int): PendingIntent {
        val (label, icon) = when (page) {
            WidgetPage.GOALS -> R.string.goals_appbar_title to Icons.Default.TrackChanges
            WidgetPage.BILLS -> R.string.bills_appbar_title to Icons.AutoMirrored.Filled.EventNote
            WidgetPage.BUDGET -> R.string.budget_appbar_title to Icons.Default.AccountBalanceWallet
            WidgetPage.OVERVIEW -> R.string.widget_overview_title to Icons.AutoMirrored.Filled.ShowChart
        }
        val launch = Intent(context, MainActivity::class.java).apply {
            action = page.action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val open = PendingIntent.getActivity(
            context, id, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        palette.surface(views)
        views.setOnClickPendingIntent(android.R.id.background, open)
        views.text(R.id.panel_title, context.getString(label))
        views.setTextColor(R.id.panel_title, accent)
        views.setImageViewBitmap(R.id.panel_icon, art.symbol(icon, accent))
        return open
    }

    // A locked card uses a separate layout without an attached adapter. This
    // discards the old list when the launcher switches to the private state.
    @Suppress("DEPRECATION")
    private fun collection(page: WidgetPage, panel: Panel, id: Int, size: WidgetSize): RemoteViews {
        require(page.isList)
        val views = RemoteViews(context.packageName, R.layout.widget_panel_list)
        val open = header(views, page, id)
        views.setOnClickPendingIntent(R.id.panel_header, open)
        views.setPendingIntentTemplate(R.id.panel_list, open)
        if (panel.usesService) {
            views.setRemoteAdapter(R.id.panel_list, listIntent(context, page, id, size))
        } else {
            val items = RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(false).setViewTypeCount(page.rowTypes)
            repeat(panel.itemCount) { items.addItem(it.toLong(), requireNotNull(listRow(panel, it, size))) }
            views.setRemoteAdapter(R.id.panel_list, items.build())
        }
        val empty = when (page) {
            WidgetPage.GOALS -> R.string.goals_action_create
            WidgetPage.BUDGET -> R.string.extra_set_budget
            else -> R.string.extra_no_upcoming_bills
        }
        views.text(R.id.panel_empty, context.getString(empty))
        views.setTextColor(R.id.panel_empty, palette.secondary)
        views.setEmptyView(R.id.panel_list, R.id.panel_empty)
        views.setOnClickPendingIntent(R.id.panel_empty, open)
        return views
    }

    private fun row(name: String, value: String, tint: Int, detail: String,
            fraction: Double? = null): RemoteViews {
        val line = RemoteViews(context.packageName, R.layout.widget_panel_row)
        line.text(R.id.panel_name, name)
        line.text(R.id.panel_value, value)
        line.setTextColor(R.id.panel_value, tint)
        line.setTextColor(R.id.panel_name, palette.primary)
        line.setTextColor(R.id.panel_detail, palette.secondary)
        line.show(R.id.panel_detail)
        line.text(R.id.panel_detail, detail)
        if (fraction != null) {
            line.show(R.id.panel_meter)
            line.setImageViewBitmap(R.id.panel_meter, art.bar(fraction, tint))
        }
        return line
    }

    private fun budgetSummary(panel: Panel.Budget): RemoteViews {
        val summary = panel.summary
        return RemoteViews(context.packageName, R.layout.widget_budget_summary).apply {
            text(R.id.panel_primary, context.getString(R.string.display_spent, money(summary.totalSpent)))
            text(R.id.panel_secondary, context.getString(R.string.budget_of_total, money(summary.totalBudget)))
            setTextColor(R.id.panel_primary, if (summary.isOver) red else palette.primary)
            setTextColor(R.id.panel_secondary, palette.secondary)
            setImageViewBitmap(R.id.panel_ring, art.ring(panel.left, if (summary.isOver) red else accent,
                context.getString(R.string.widget_left)))
            setContentDescription(R.id.panel_ring, context.getString(R.string.ui_budget_left) + " " + percent.format(panel.left))
        }
    }

    private fun category(item: CategorySpend): RemoteViews {
        val color = item.category?.color?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        val tint = color?.let(palette::readable) ?: accent
        val over = item.ratio > 1
        return RemoteViews(context.packageName, R.layout.widget_budget_item).apply {
            text(R.id.panel_name, item.name)
            text(R.id.panel_value, money(item.amount) + " / " + money(item.limit))
            setTextColor(R.id.panel_name, palette.primary)
            setTextColor(R.id.panel_value, if (over) red else palette.secondary)
            setImageViewBitmap(R.id.panel_badge, art.category(item.category?.icon ?: "miscellaneous", tint))
            setImageViewBitmap(R.id.panel_meter, art.bar(item.fraction, if (over) red else tint))
            setContentDescription(R.id.panel_row, item.name + ", " + context.getString(
                R.string.budget_spent_limit_left, money(item.amount), money(item.limit), money(item.limit - item.amount)))
        }
    }

    internal fun listRow(panel: Panel, position: Int, size: WidgetSize): RemoteViews? {
        if (position !in 0 until panel.itemCount) return null
        val line = when (panel) {
            is Panel.Budget -> if (position == 0) budgetSummary(panel).apply {
                visible(R.id.panel_ring, size.width >= 144)
            } else category(panel.rows[position - 1]).apply {
                visible(R.id.panel_badge, size.width >= 134)
            }
            is Panel.Goals -> {
                val goal = panel.rows.getOrNull(position) ?: return null
                row(goal.name, percent.format(goal.fraction), accent,
                    money(goal.saved) + " / " + money(goal.target), goal.fraction)
            }
            is Panel.Bills -> {
                val bill = panel.rows.getOrNull(position) ?: return null
                val days = ChronoUnit.DAYS.between(panel.today, bill.due)
                val date = when {
                    days == 0L -> context.getString(R.string.bill_today_label)
                    days in -6L..6L -> RelativeDateTimeFormatter.getInstance(locale).formatNumeric(
                        days.toDouble(), RelativeDateTimeFormatter.RelativeDateTimeUnit.DAY)
                    else -> bill.due.format(DateTimeFormatter.ofPattern(
                        if (bill.due.year == panel.today.year) "d MMM" else "d MMM yy", locale))
                }
                row(bill.name, money(bill.amount), if (days <= 3) red else palette.primary, date)
            }
            else -> return null
        }
        // Leave the 19dp header, 4dp gap and 8dp top/bottom insets fixed.
        // Fit whole rows when the host supplies a usable height. Keep single
        // items compact and top aligned even on unusually tall placements.
        val space = (size.height - 39).coerceAtLeast(1)
        val count = (space / 47f).roundToInt().coerceIn(1, maxOf(1, space / 43))
        val divider = (.5f * context.resources.displayMetrics.density).roundToInt()
        val row = ((context.dp(space) - (count - 1) * divider) / count)
            .coerceIn(context.dp(42), context.dp(64))
        val summary = panel is Panel.Budget && position == 0
        val content = when {
            summary -> context.dp(36)
            panel is Panel.Budget -> context.dp(15) + context.dp(14) + context.dp(2) + context.dp(4)
            panel is Panel.Goals -> context.dp(17) + context.dp(14) + context.dp(3) + context.dp(5)
            else -> context.dp(17) + context.dp(14)
        }
        val gap = (row - content).coerceAtLeast(0)
        val target = if (summary) R.id.panel_summary else R.id.panel_row
        line.setViewPadding(target, 0, gap / 2, 0, gap - gap / 2)
        line.setOnClickFillInIntent(target, Intent())
        return line
    }

    fun responsive(page: WidgetPage, panel: Panel, id: Int): RemoteViews {
        if (panel == Panel.Private || panel == Panel.Unavailable) return card(page, panel, id)
        if (panel is Panel.Overview) {
            return measuredViews(intArrayOf(110, 176, 304), intArrayOf(84, 100, 136, 174, 232)) {
                card(page, panel, id, it)
            }
        }
        return widgetViews(context, id, WidgetSize(158, 130)) { card(page, panel, id, it) }
    }

    internal fun card(page: WidgetPage, panel: Panel, id: Int, size: WidgetSize = WidgetSize(158, 158)): RemoteViews {
        if (page.isList && panel != Panel.Private && panel != Panel.Unavailable) return collection(page, panel, id, size)
        val views = RemoteViews(context.packageName, R.layout.widget_panel)
        header(views, page, id)
        val h = context.dp(if (size.narrow) 8 else 12)
        val v = context.dp(if (size.short) 5 else 10)
        views.setViewPadding(android.R.id.background, h, v, h, v)
        views.setTextColor(R.id.panel_message, palette.secondary)
        views.setTextColor(R.id.panel_subtitle, palette.secondary)
        views.setTextColor(R.id.panel_income_label, palette.secondary)
        views.setTextColor(R.id.panel_expense_label, palette.secondary)
        views.setTextColor(R.id.panel_income, palette.income)
        views.setTextColor(R.id.panel_expense, red)

        // A host may reapply to a populated view. Scrub the old chart and
        // amounts when locked, even if the corresponding views are gone.
        val overview = panel as? Panel.Overview
        val subtitle = overview != null && size.height >= 130
        val showChart = overview != null && size.height >= 100
        views.visible(R.id.panel_message, overview == null)
        views.visible(R.id.panel_subtitle, subtitle)
        views.visible(R.id.panel_chart, showChart)
        views.visible(R.id.panel_totals, overview != null)
        views.text(R.id.panel_message, when (panel) {
            Panel.Private -> context.getString(R.string.screen_amount_hidden)
            Panel.Unavailable -> context.getString(R.string.widget_open_vault)
            else -> ""
        })
        views.text(R.id.panel_subtitle, overview?.month?.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).orEmpty())
        if (overview != null && showChart) {
            val width = size.width - if (size.narrow) 16 else 24
            val height = size.height - 66 - (if (size.short) 10 else 20) - (if (subtitle) 18 else 0)
            views.setImageViewBitmap(R.id.panel_chart, art.trend(overview.trend, width, height))
        } else views.setImageViewResource(R.id.panel_chart, 0)
        views.text(R.id.panel_income, overview?.let { money(it.trend.income.sum()) }.orEmpty())
        views.text(R.id.panel_expense, overview?.let { money(it.trend.expenses.sum()) }.orEmpty())
        return views
    }
}
