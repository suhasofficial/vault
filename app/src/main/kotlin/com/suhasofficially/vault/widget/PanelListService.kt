package com.suhasofficially.vault.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.suhasofficially.vault.VaultApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

internal val WidgetPage.isList get() = this != WidgetPage.OVERVIEW

internal val Panel.itemCount: Int get() = when (this) {
    is Panel.Bills -> rows.size
    is Panel.Goals -> rows.size
    is Panel.Budget -> if (summary.totalBudget > 0) rows.size + 1 else 0
    else -> 0
}

// Keep large lists out of a single binder transaction. Both paths use the
// same row renderer, with no limit on the number of accessible items.
internal val Panel.usesService get() = itemCount > 12
internal val WidgetPage.rowTypes get() = if (this == WidgetPage.BUDGET) 2 else 1

// RemoteViewsService keys its factories by Intent.filterEquals(), which ignores
// extras. Give each placement an identity without putting financial data in the URI.
internal fun listIntent(context: Context, page: WidgetPage, widgetId: Int,
                        size: WidgetSize = WidgetSize(158, 158)) =
    Intent(context, PanelListService::class.java).apply {
        action = page.action
        data = Uri.Builder().scheme("vault").authority("widgets")
            .appendPath(page.name).appendPath(widgetId.toString())
            .appendPath(size.width.toString()).appendPath(size.height.toString()).build()
        putExtra("width", size.width)
        putExtra("height", size.height)
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
    }

class PanelListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val page = requireNotNull(WidgetPage.fromAction(intent.action)).also { require(it.isList) }
        val size = WidgetSize(intent.getIntExtra("width", 158), intent.getIntExtra("height", 158))
        return PanelListFactory(application as VaultApplication, page, size)
    }
}

// Android calls onDataSetChanged on a binder thread. Read Room once per update,
// including after process death. Scrolling never queries the ledger.
internal class PanelListFactory(
    private val app: VaultApplication,
    private val page: WidgetPage,
    private val size: WidgetSize = WidgetSize(158, 158)
) : RemoteViewsService.RemoteViewsFactory {
    private val prefs = app.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
    private var snapshot: Panel = Panel.Unavailable
    private var renderer = PanelViews(app)

    override fun onCreate() = Unit

    @Synchronized
    override fun onDataSetChanged() {
        snapshot = Panel.Unavailable
        if (app.panelUpdates.hidden()) return
        val next = try {
            runBlocking(Dispatchers.IO) {
                app.database.loadPanels(setOf(page), prefs.getInt("budget_cycle_start_day", 1),
                    prefs.getFloat("monthly_budget", 0f).toDouble())[page]
            }
        } catch (_: Exception) {
            null
        }
        renderer = PanelViews(app)
        snapshot = if (app.panelUpdates.hidden()) Panel.Private else next ?: Panel.Unavailable
    }

    @Synchronized
    override fun getCount(): Int {
        if (app.panelUpdates.hidden()) return 0
        return snapshot.itemCount
    }

    @Synchronized
    override fun getViewAt(position: Int): RemoteViews? {
        if (app.panelUpdates.hidden()) return null
        return renderer.listRow(snapshot, position, size)
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount() = page.rowTypes
    override fun hasStableIds() = false
    override fun getItemId(position: Int) = position.toLong()
    @Synchronized override fun onDestroy() { snapshot = Panel.Unavailable }
}
