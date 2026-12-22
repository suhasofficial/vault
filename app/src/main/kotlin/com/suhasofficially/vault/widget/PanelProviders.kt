package com.suhasofficially.vault.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import androidx.room.InvalidationTracker
import com.suhasofficially.vault.R
import com.suhasofficially.vault.VaultApplication
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class GoalsWidgetProvider : PanelProvider(WidgetPage.GOALS)
class BillsWidgetProvider : PanelProvider(WidgetPage.BILLS)
class BudgetWidgetProvider : PanelProvider(WidgetPage.BUDGET)
class OverviewWidgetProvider : PanelProvider(WidgetPage.OVERVIEW)

abstract class PanelProvider(private val page: WidgetPage) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        dispatch(context, page)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager,
        appWidgetId: Int, newOptions: android.os.Bundle) {
        dispatch(context, page)
    }

    override fun onDisabled(context: Context) = dispatch(context, null)

    private fun dispatch(context: Context, selected: WidgetPage?) {
        val pending = goAsync()
        val app = context.applicationContext as VaultApplication
        app.panelUpdates.scope.launch {
            try {
                app.panelUpdates.refresh(selected)
            } finally {
                pending?.finish()
            }
        }
    }
}

// Live while the app is running. The launcher's own update interval handles
// overnight date changes and process death. Do not keep a second ledger cache.
internal class PanelUpdates(private val app: VaultApplication) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val changed = Channel<Unit>(Channel.CONFLATED)
    private val prefs by lazy { app.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE) }
    private val types = mapOf(
        WidgetPage.GOALS to GoalsWidgetProvider::class.java,
        WidgetPage.BILLS to BillsWidgetProvider::class.java,
        WidgetPage.BUDGET to BudgetWidgetProvider::class.java,
        WidgetPage.OVERVIEW to OverviewWidgetProvider::class.java
    )
    private val keys = setOf("is_biometric_enabled", "is_balance_visible", "currency_symbol",
        "monthly_budget", "budget_cycle_start_day")
    private var watching = false
    private val observer = object : InvalidationTracker.Observer("transactions", "bills", "Budget", "savings_goals", "categories") {
        override fun onInvalidated(tables: Set<String>) { changed.trySend(Unit) }
    }
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            null, "theme_mode", "accent_color" -> themeChanged()
            in keys -> changed.trySend(Unit)
        }
    }

    fun themeChanged() {
        changed.trySend(Unit)
        scope.launch { StreakWidgetProvider.requestRefresh(app) }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
        scope.launch {
            for (signal in changed) {
                // Coalesce the invalidations from a linked payment or a restore.
                delay(100)
                changed.tryReceive()
                refresh()
            }
        }
    }

    internal fun hidden() = prefs.getBoolean("is_biometric_enabled", false) ||
        !prefs.getBoolean("is_balance_visible", true)

    private fun observe(active: Boolean) {
        if (active == watching) return
        if (active) {
            app.database.invalidationTracker.addObserver(observer)
        } else {
            app.database.invalidationTracker.removeObserver(observer)
        }
        watching = active
    }

    @Suppress("DEPRECATION") // Service-backed ListView refresh, including Android 13 and 14.
    suspend fun refresh(only: WidgetPage? = null) = mutex.withLock {
        val manager = AppWidgetManager.getInstance(app) ?: return@withLock
        val active = try {
            types.mapValues { (_, type) -> manager.getAppWidgetIds(ComponentName(app, type)) }
                .filterValues { it.isNotEmpty() }
        } catch (_: RuntimeException) {
            // The widget host can be unavailable while Android is starting up.
            return@withLock
        }
        observe(active.isNotEmpty())
        val targets = active.filterKeys { only == null || it == only }
        if (targets.isEmpty()) return@withLock
        val cards = targets.keys
        val panels = try {
            if (hidden() || cards.isEmpty()) emptyMap() else app.database.loadPanels(cards,
                prefs.getInt("budget_cycle_start_day", 1), prefs.getFloat("monthly_budget", 0f).toDouble())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyMap()
        }
        val renderer = PanelViews(app)
        for ((page, ids) in targets) for (id in ids) {
            // Check again after asynchronous reads. Never send sensitive text
            // or chart bitmaps inside a hidden RemoteViews child.
            try {
                val panel = if (hidden()) Panel.Private else panels[page] ?: Panel.Unavailable
                val views = renderer.responsive(page, panel, id)
                if (hidden()) manager.updateAppWidget(id, renderer.card(page, Panel.Private, id))
                else {
                    manager.updateAppWidget(id, views)
                    if (panel.usesService) manager.notifyAppWidgetViewDataChanged(id, R.id.panel_list)
                }
            } catch (_: RuntimeException) {
                // A launcher can remove an instance during the update.
                runCatching { manager.updateAppWidget(id, renderer.card(page, Panel.Unavailable, id)) }
            }
        }
    }
}
