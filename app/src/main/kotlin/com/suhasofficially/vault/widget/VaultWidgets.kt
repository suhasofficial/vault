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
import java.time.LocalDate
import kotlin.math.roundToInt

class QuickTransactionWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateQuickWidget(context, manager, id) }
    }

    private fun updateQuickWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_transaction)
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
        ids.forEach { id -> manager.updateAppWidget(id, widgetViews(context, id, null)) }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? VaultApplication
                    ?: error("VaultApplication unavailable to streak widget")
                val transactions = app.database.transactionDao().getAll().first()
                val summary = calculateStreakSummary(transactions, noSpendDates = NoSpendDayStore.read(context))
                ids.forEach { id -> manager.updateAppWidget(id, widgetViews(context, id, summary)) }
            } catch (error: Exception) {
                Log.e(TAG, "Unable to refresh streak widget", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun widgetViews(context: Context, widgetId: Int, summary: StreakSummary?): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_streaks)
        views.setTextViewText(R.id.widget_streak_count, summary?.currentStreak?.toString() ?: "…")
        views.setTextViewText(
            R.id.widget_streak_subtitle,
            summary?.let { "${it.totalActiveDays} active days  •  best ${it.longestStreak}" } ?: "Loading activity"
        )
        summary?.let { views.setImageViewBitmap(R.id.widget_streak_grid, createActivityGrid(context, it)) }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.suhasofficially.vault.WIDGET_OPEN_STREAKS"
            putExtra(MainActivity.EXTRA_WIDGET_SHOW_STREAKS, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            widgetId + 20000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_streak_container, pending)
        return views
    }

    private fun createActivityGrid(context: Context, summary: StreakSummary): Bitmap {
        val density = context.resources.displayMetrics.density
        val cellSize = 6f * density
        val gap = 2f * density
        val width = (26 * cellSize + 25 * gap).roundToInt().coerceAtLeast(1)
        val height = (7 * cellSize + 6 * gap).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = intArrayOf(
            0xFF3E3E46.toInt(),
            0xFF315D3C.toInt(),
            0xFF3F8D4F.toInt(),
            0xFF62B86B.toInt(),
            0xFF8CE99A.toInt()
        )
        repeat(26) { week ->
            repeat(7) { day ->
                val date: LocalDate = summary.gridStart.plusDays(week * 7L + day)
                paint.color = when {
                    summary.isNoSpendDay(date) -> 0xFFFF9D32.toInt()
                    else -> colors[summary.levelFor(date)]
                }
                val left = week * (cellSize + gap)
                val top = day * (cellSize + gap)
                canvas.drawRoundRect(
                    RectF(left, top, left + cellSize, top + cellSize),
                    1.5f * density,
                    1.5f * density,
                    paint
                )
            }
        }
        return bitmap
    }

    companion object {
        const val ACTION_REFRESH = "com.suhasofficially.vault.widget.REFRESH_STREAKS"
        private const val TAG = "VaultStreakWidget"

        fun requestRefresh(context: Context) {
            context.sendBroadcast(Intent(context, StreakWidgetProvider::class.java).setAction(ACTION_REFRESH))
        }
    }
}
