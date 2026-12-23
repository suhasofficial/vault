package com.suhasofficially.vault.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import android.util.TypedValue
import android.widget.RemoteViews
import java.text.NumberFormat
import com.suhasofficially.vault.MainActivity
import com.suhasofficially.vault.R
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.ui.NoSpendDayStore
import com.suhasofficially.vault.ui.StreakSummary
import com.suhasofficially.vault.ui.streakSummaryFromDates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

private fun streakIntent(context: Context, widgetId: Int): PendingIntent {
    val openIntent = Intent(context, MainActivity::class.java).apply {
        action = "com.suhasofficially.vault.WIDGET_OPEN_STREAKS"
        putExtra(MainActivity.EXTRA_WIDGET_SHOW_STREAKS, true)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    return PendingIntent.getActivity(
        context,
        widgetId + 20000,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

private suspend fun loadStreak(context: Context): StreakSummary {
    val app = context.applicationContext as VaultApplication
    val dates = app.database.transactionDao().getTransactionDates()
    return streakSummaryFromDates(dates.asSequence(), dates.size, LocalDate.now(), NoSpendDayStore.read(context))
}

class QuickTransactionWidgetProvider : AppWidgetProvider() {
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager,
        appWidgetId: Int, newOptions: android.os.Bundle) {
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val summary = loadStreak(context)
                appWidgetIds.forEach { id ->
                    updateQuickWidget(context, manager, id, summary.currentStreak)
                }
            } catch (error: Exception) {
                Log.e("VaultQuickWidget", "Unable to load widget data", error)
                appWidgetIds.forEach { id -> updateQuickWidget(context, manager, id, null) }
            } finally {
                result?.finish()
            }
        }
    }

    internal fun updateQuickWidget(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        streak: Int?
    ) {
        manager.updateAppWidget(widgetId, adaptiveQuick(context, widgetId, streak))
    }

    internal fun adaptiveQuick(context: Context, widgetId: Int, streak: Int?): RemoteViews =
        measuredViews(intArrayOf(160, 198, 278, 380), intArrayOf(60, 94, 130, 218)) {
            quickViews(context, widgetId, streak, it)
        }

    internal fun quickViews(context: Context, widgetId: Int, streak: Int?,
                            size: WidgetSize = WidgetSize(280, 110)): RemoteViews {
        val palette = WidgetPalette(context)
        val layout = if (size.stacked) R.layout.widget_quick_stacked else R.layout.widget_quick_transaction
        val views = RemoteViews(context.packageName, layout)
        palette.surface(views)
        val x = context.dp(when {
            size.width < 185 -> 3
            size.width < 285 -> 8
            else -> 13
        })
        val y = context.dp(if (size.strip) 5 else if (size.short || size.stacked) 6 else 11)
        views.setViewPadding(android.R.id.background, x, y, x, y)
        views.visible(R.id.quick_header, !size.strip)
        views.setViewLayoutMargin(R.id.quick_actions, RemoteViews.MARGIN_TOP,
            if (size.strip) 0f else 6f, TypedValue.COMPLEX_UNIT_DIP)
        views.setTextViewText(R.id.quick_title, context.getString(if (size.width < 198)
            R.string.widget_quick_short else R.string.widget_default_0))
        views.setTextColor(R.id.quick_title, palette.accent)
        views.setTextColor(R.id.widget_quick_count, palette.primary)
        views.setInt(R.id.widget_quick_streak, "setBackgroundResource", palette.chip)
        fun style(button: Int, icon: Int, label: Int, caption: Int, darkBg: Int, lightBg: Int, color: Int) {
            views.setInt(button, "setBackgroundResource", if (palette.dark) darkBg else lightBg)
            views.setInt(icon, "setColorFilter", color)
            views.setTextColor(label, color)
            // A wrap-content auto-sized label can settle at its minimum on
            // some hosts. Use a stable size for the roomy inline layout.
            views.setTextViewTextSize(label, TypedValue.COMPLEX_UNIT_SP, if (size.width >= 380) 15f else 13f)
            views.setTextColor(caption, color)
            val inline = size.stacked || size.width >= 278
            views.visible(label, inline)
            views.visible(caption, !inline && (size.width >= 188 || !size.strip))
        }
        style(R.id.widget_expense, R.id.quick_expense_icon, R.id.quick_expense_label, R.id.quick_expense_caption,
            R.drawable.widget_action_expense, R.drawable.widget_action_expense_light,
            if (palette.dark) 0xffff929a.toInt() else 0xffa22331.toInt())
        style(R.id.widget_income, R.id.quick_income_icon, R.id.quick_income_label, R.id.quick_income_caption,
            R.drawable.widget_action_income, R.drawable.widget_action_income_light,
            if (palette.dark) 0xffc6ff00.toInt() else 0xff405d00.toInt())
        style(R.id.widget_transfer, R.id.quick_transfer_icon, R.id.quick_transfer_label, R.id.quick_transfer_caption,
            R.drawable.widget_action_transfer, R.drawable.widget_action_transfer_light, palette.transfer)
        views.setTextViewText(R.id.widget_quick_count, streak?.let { NumberFormat.getIntegerInstance().format(it) } ?: "–")
        views.setContentDescription(R.id.widget_quick_streak, context.getString(R.string.widget_streak_open, streak ?: 0))
        views.setOnClickPendingIntent(R.id.widget_quick_streak, streakIntent(context, widgetId))
        listOf(
            "expense" to R.id.widget_expense,
            "income" to R.id.widget_income,
            "transfer" to R.id.widget_transfer
        ).forEachIndexed { index, (type, viewId) ->
            val intent = Intent(context, MainActivity::class.java).apply {
                action = "com.suhasofficially.vault.WIDGET_ADD_$type"
                putExtra(MainActivity.EXTRA_WIDGET_TRANSACTION_TYPE, type)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                widgetId * 10 + index,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(viewId, pending)
        }
        return views
    }
}

class StreakWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        refresh(context, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        refresh(context, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            refresh(context, manager.getAppWidgetIds(ComponentName(context, StreakWidgetProvider::class.java)))
        }
    }

    private fun refresh(context: Context, ids: IntArray) {
        if (ids.isEmpty()) return
        val manager = AppWidgetManager.getInstance(context)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val summary = loadStreak(context)
                ids.forEach { id -> manager.updateAppWidget(id, adaptiveStreak(context, id, summary)) }
            } catch (error: Exception) {
                Log.e(TAG, "Unable to refresh streak widget", error)
                ids.forEach { id -> manager.updateAppWidget(id, adaptiveStreak(context, id, null)) }
            } finally {
                pendingResult?.finish()
            }
        }
    }

    internal fun adaptiveStreak(context: Context, id: Int, summary: StreakSummary?): RemoteViews {
        val bitmaps = mutableMapOf<GridLayout, Bitmap>()
        return measuredViews(intArrayOf(122, 208, 302, 390), intArrayOf(92, 134, 180, 286)) { size ->
            streakViews(context, id, summary, size, bitmaps)
        }
    }

    // All forms represent the same 182 dates. In a portrait column weeks
    // run down the card. A square card has two rows of thirteen weeks.
    internal enum class GridLayout(val columns: Int, val rows: Int) {
        WIDE(26, 7), SQUARE(13, 14), TALL(7, 26);

        fun cell(week: Int, day: Int) = when (this) {
            WIDE -> week to day
            SQUARE -> (week % 13) to (day + 7 * (week / 13))
            TALL -> day to week
        }
    }

    internal fun streakViews(context: Context, widgetId: Int, summary: StreakSummary?,
                             size: WidgetSize = WidgetSize(280, 158),
                             grids: MutableMap<GridLayout, Bitmap> = mutableMapOf()): RemoteViews {
        val strip = size.width >= 302 && size.height <= 128
        val views = RemoteViews(context.packageName, if (strip) R.layout.widget_streak_strip else R.layout.widget_streaks)
        val palette = WidgetPalette(context)
        palette.surface(views)
        val inset = context.dp(if (size.narrow || size.short) 7 else 12)
        val pad = context.dp(if (size.short) 4 else 9)
        views.setViewPadding(android.R.id.background, inset, pad, inset, pad)
        views.setTextColor(R.id.widget_streak_count, palette.primary)
        views.setTextColor(R.id.widget_streak_subtitle, palette.secondary)
        views.setTextColor(R.id.widget_best, palette.primary)
        views.setInt(R.id.streak_trophy, "setColorFilter", palette.accent)
        views.setInt(R.id.streak_best_badge, "setBackgroundResource", palette.chip)
        views.setTextColor(R.id.streak_period, palette.secondary)
        views.setTextColor(R.id.streak_legend, palette.secondary)
        views.setInt(R.id.streak_dot, "setColorFilter", palette.noSpend)
        views.visible(R.id.streak_best_badge, !strip && size.width >= 208)
        views.visible(R.id.widget_streak_subtitle, strip || !size.short || summary == null)
        views.visible(R.id.streak_period, !strip && size.width >= 196)
        val ratio = (size.width - 20).toFloat() / (size.height - (if (size.short) 55 else 77)).coerceAtLeast(1)
        val layout = when {
            strip || ratio >= 1.85f -> GridLayout.WIDE
            ratio >= .5f -> GridLayout.SQUARE
            else -> GridLayout.TALL
        }
        if (summary != null) {
            val days = summary.currentStreak
            val active = summary.totalActiveDays
            views.setTextViewText(R.id.widget_streak_count,
                context.getString(R.string.widget_streak_title, days))
            views.setTextViewText(R.id.widget_streak_subtitle,
                context.resources.getQuantityString(R.plurals.widget_active_days, active, active))
            views.setTextViewText(R.id.widget_best, context.getString(R.string.widget_streak_best, summary.longestStreak))
            views.setImageViewBitmap(R.id.widget_streak_grid, grids.getOrPut(layout) {
                createActivityGrid(context, summary, layout, palette)
            })
        } else {
            views.setTextViewText(R.id.widget_streak_count, context.getString(R.string.widget_default_1))
            views.setTextViewText(R.id.widget_best, context.getString(R.string.widget_default_3))
            views.setTextViewText(R.id.widget_streak_subtitle, context.getString(R.string.widget_open_vault))
            views.setImageViewResource(R.id.widget_streak_grid, 0)
        }
        views.setOnClickPendingIntent(android.R.id.background, streakIntent(context, widgetId))
        return views
    }

    private fun createActivityGrid(context: Context, summary: StreakSummary,
                                   layout: GridLayout, palette: WidgetPalette): Bitmap {
        val density = context.resources.displayMetrics.density
        val cellSize = 8f * density
        val gap = 2f * density
        val width = (layout.columns * (cellSize + gap) - gap).roundToInt().coerceAtLeast(1)
        val separator = if (layout == GridLayout.SQUARE) gap * 1.5f else 0f
        val height = (layout.rows * (cellSize + gap) - gap + separator).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = if (palette.dark) intArrayOf(
            0xFF353940.toInt(),
            0xFF24623E.toInt(),
            0xFF369958.toInt(),
            0xFF59C979.toInt(),
            0xFF90ED97.toInt()
        ) else intArrayOf(0xffe5eaed.toInt(), 0xffa2e7b3.toInt(), 0xff58bf80.toInt(),
            0xff229e61.toInt(), 0xff06653e.toInt())
        val today = LocalDate.now()
        repeat(26) { week ->
            repeat(7) { day ->
                val date: LocalDate = summary.gridStart.plusDays(week * 7L + day)
                paint.color = when {
                    summary.isNoSpendDay(date) -> palette.noSpend
                    else -> colors[summary.levelFor(date)]
                }
                if (date > today) paint.alpha = 80
                val (column, row) = layout.cell(week, day)
                val left = column * (cellSize + gap)
                val top = row * (cellSize + gap) + if (row >= 7) separator else 0f
                canvas.drawRoundRect(
                    RectF(left, top, left + cellSize, top + cellSize),
                    2f * density,
                    2f * density,
                    paint
                )
            }
        }
        return bitmap
    }

    companion object {
        const val ACTION_REFRESH = "com.suhasofficially.vault.widget.REFRESH_STREAKS"
        private const val TAG = "VaultStreakWidget"

        // Home already owns the complete index. Publishing that snapshot avoids
        // a broadcast and another full transaction-date query from each widget.
        internal fun publishHome(context: Context, history: com.suhasofficially.vault.ui.LedgerIndex,
                                 noSpend: Set<LocalDate>) {
            val manager = AppWidgetManager.getInstance(context)
            val quick = manager.getAppWidgetIds(ComponentName(context, QuickTransactionWidgetProvider::class.java))
            val streaks = manager.getAppWidgetIds(ComponentName(context, StreakWidgetProvider::class.java))
            if (quick.isEmpty() && streaks.isEmpty()) return
            // Quick Log only needs the current run, already indexed by Home.
            if (quick.isNotEmpty()) {
                val current = history.currentStreak(noSpend)
                val provider = QuickTransactionWidgetProvider()
                quick.forEach { provider.updateQuickWidget(context, manager, it, current) }
            }
            if (streaks.isNotEmpty()) {
                val summary = com.suhasofficially.vault.ui.streakSummaryFromActivity(
                    history.activityCounts(), history.transactions.size, history.today, noSpend
                )
                val provider = StreakWidgetProvider()
                streaks.forEach { manager.updateAppWidget(it, provider.adaptiveStreak(context, it, summary)) }
            }
        }

        fun requestQuickRefresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val quick = ComponentName(context, QuickTransactionWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(quick)
            if (ids.isNotEmpty()) {
                context.sendBroadcast(Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                    component = quick
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                })
            }
        }

        fun requestRefresh(context: Context) {
            requestQuickRefresh(context)
            context.sendBroadcast(Intent(context, StreakWidgetProvider::class.java).setAction(ACTION_REFRESH))
        }
    }
}
