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
import android.widget.RemoteViews
import com.suhasofficially.vault.MainActivity
import com.suhasofficially.vault.R
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.ui.NoSpendDayStore
import com.suhasofficially.vault.ui.StreakSummary
import com.suhasofficially.vault.ui.calculateStreakSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.NumberFormat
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
    val transactions = app.database.transactionDao().getAll().first()
    return calculateStreakSummary(transactions, noSpendDates = NoSpendDayStore.read(context))
}

class QuickTransactionWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val summary = loadStreak(context)
                val app = context.applicationContext as VaultApplication
                val balance = if (showNetWorth(context)) {
                    app.database.accountDao().getAll().first().sumOf { it.balance }
                } else null
                appWidgetIds.forEach { id ->
                    updateQuickWidget(context, manager, id, summary.currentStreak, balance)
                }
            } catch (error: Exception) {
                Log.e("VaultQuickWidget", "Unable to load widget data", error)
                appWidgetIds.forEach { id -> updateQuickWidget(context, manager, id, null, null) }
            } finally {
                result.finish()
            }
        }
    }

    private fun showNetWorth(context: Context): Boolean {
        val prefs = context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("widget_net_worth", false) &&
            prefs.getBoolean("is_balance_visible", true) && !prefs.getBoolean("is_biometric_enabled", false)
    }

    private fun updateQuickWidget(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        streak: Int?,
        balance: Double?
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_transaction)
        val label = if (balance != null && showNetWorth(context)) {
            val prefs = context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
            val symbol = prefs.getString("currency_symbol", "₹").orEmpty()
            val formatter = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }
            symbol + formatter.format(balance)
        } else "••••"
        views.setTextViewText(R.id.widget_net_worth, context.getString(R.string.widget_net_worth, label))
        views.setTextViewText(R.id.widget_quick_count, streak?.toString() ?: "–")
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
        manager.updateAppWidget(widgetId, views)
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
                ids.forEach { id -> manager.updateAppWidget(id, widgetViews(context, id, summary)) }
            } catch (error: Exception) {
                Log.e(TAG, "Unable to refresh streak widget", error)
                ids.forEach { id -> manager.updateAppWidget(id, widgetViews(context, id, null)) }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun widgetViews(context: Context, widgetId: Int, summary: StreakSummary?): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_streaks)
        if (summary != null) {
            val days = summary.currentStreak
            val active = summary.totalActiveDays
            views.setTextViewText(R.id.widget_streak_count,
                context.getString(R.string.widget_streak_title, days))
            views.setTextViewText(R.id.widget_streak_subtitle,
                context.resources.getQuantityString(R.plurals.widget_active_days, active, active))
            views.setTextViewText(R.id.widget_best, context.getString(R.string.widget_streak_best, summary.longestStreak))
            views.setImageViewBitmap(R.id.widget_streak_grid, createActivityGrid(context, summary))
        } else {
            views.setTextViewText(R.id.widget_streak_subtitle, "Tap to open Vault")
            views.setImageViewResource(R.id.widget_streak_grid, 0)
        }
        views.setOnClickPendingIntent(R.id.widget_streak_container, streakIntent(context, widgetId))
        return views
    }

    private fun createActivityGrid(context: Context, summary: StreakSummary): Bitmap {
        val density = context.resources.displayMetrics.density
        val cellSize = 8f * density
        val gap = 2f * density
        val width = (26 * cellSize + 25 * gap).roundToInt().coerceAtLeast(1)
        val height = (7 * cellSize + 6 * gap).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = intArrayOf(
            0xFF353940.toInt(),
            0xFF24623E.toInt(),
            0xFF369958.toInt(),
            0xFF59C979.toInt(),
            0xFF90ED97.toInt()
        )
        val today = LocalDate.now()
        repeat(26) { week ->
            repeat(7) { day ->
                val date: LocalDate = summary.gridStart.plusDays(week * 7L + day)
                paint.color = when {
                    summary.isNoSpendDay(date) -> 0xFFFFA451.toInt()
                    else -> colors[summary.levelFor(date)]
                }
                if (date > today) paint.alpha = 80
                val left = week * (cellSize + gap)
                val top = day * (cellSize + gap)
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
