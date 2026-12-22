package com.suhasofficially.vault

import android.graphics.*
import android.view.View
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.os.Parcel
import android.util.SizeF
import android.widget.*
import com.suhasofficially.vault.data.model.*
import kotlinx.coroutines.runBlocking
import com.suhasofficially.vault.ui.BudgetSummary
import com.suhasofficially.vault.ui.streakSummaryFromActivity
import com.suhasofficially.vault.widget.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetSuiteTest {
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val today = LocalDate.now()
    @Test fun financialPanelsUseActivePlansAndReportAmounts() = runBlocking {
        val db = app.database
        val day = LocalDate.now()
        val stamp = day.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli().toString()
        db.accountDao().insert(Account("a", "Card", "Savings", 0.0, "bank", "#333333"))
        val tx = VaultTransaction("purchase", "Lunch", "", 150.0, "expense", "Food", "a", stamp)
        listOf(tx, tx.copy(id = "r", amount = 50.0, type = "income", refundOfTransactionId = tx.id),
            tx.copy(id = "pay", amount = 2000.0, type = "income", category = "Salary"),
            tx.copy(id = "loan", amount = 550.0, principalPaid = 500.0, loanId = "l", category = "Loan"),
            tx.copy(id = "cash", pairId = "move"), tx.copy(id = "other", type = "income", pairId = "move"),
            tx.copy(id = "older", date = "0")).forEach { db.transactionDao().insert(it) }
        val goal = SavingsGoal("g", "Bike", "", 500.0, 350.0, day.plusDays(8).toString(), "a", "", false, stamp)
        db.savingsGoalDao().insert(goal)
        db.savingsGoalDao().insert(goal.copy(id = "done", isCompleted = true))
        val bill = Bill("b", "Rent", "", 400.0, "Housing", 1, "09:00", false, true, "",
            firstDue = day.plusDays(2).toString())
        db.billDao().insertBill(bill)
        db.billDao().insertBill(bill.copy(id = "paid", isPaid = true))
        db.billDao().insertBill(bill.copy(id = "paused", isActive = false))
        db.budgetDao().insert(Budget("food", "Food", 200.0))
        db.budgetDao().insert(Budget("loan", "Loan", 25.0))
        for (i in 1..5) db.budgetDao().insert(Budget("other$i", "Limit $i", 20.0))
        val result = db.loadPanels(WidgetPage.entries.toSet(), 1, 500.0)
        val overview = (result.getValue(WidgetPage.OVERVIEW) as Panel.Overview).trend
        assertEquals(2000.0, overview.income.sum(), 0.0)
        assertEquals(150.0, overview.expenses.sum(), 0.0)
        val budget = result.getValue(WidgetPage.BUDGET) as Panel.Budget
        assertEquals(.7, budget.left, .00001)
        assertEquals(7, budget.rows.size)
        assertEquals("Loan", budget.rows.first().name)
        assertEquals(2.0, budget.rows.first().ratio, .00001)
        assertEquals(1.0, budget.rows.first().fraction, .00001)
        assertEquals(100.0, budget.rows[1].amount, 0.0)
        assertEquals(.5, budget.rows[1].fraction, .00001)
        assertTrue(budget.rows.drop(2).all { it.fraction == 0.0 })
        assertEquals(.7, (result.getValue(WidgetPage.GOALS) as Panel.Goals).rows.single().fraction, .00001)
        assertEquals(day.plusDays(2), (result.getValue(WidgetPage.BILLS) as Panel.Bills).rows.single().due)
    }

    private val panels = mapOf(
        WidgetPage.GOALS to Panel.Goals(listOf(GoalProgress("New laptop", 36000.0, 50000.0),
            GoalProgress("Holiday", 9000.0, 20000.0))),
        WidgetPage.BILLS to Panel.Bills(listOf(DueBill("Rent", 8000.0, today.plusDays(3)),
            DueBill("Wi-Fi", 799.0, today.plusDays(5))), today),
        WidgetPage.BUDGET to Panel.Budget(BudgetSummary(5000.0, 2104.0, 2896.0, .4208f, false, 10, true),
            listOf(CategorySpend("Food", 840.0, Category("1", "Food", "restaurant", "expense", "#FFA34E"), 1000.0),
                CategorySpend("Travel", 620.0, Category("2", "Travel", "flight", "expense", "#FF7394"), 1500.0),
                CategorySpend("Shopping", 490.0, Category("3", "Shopping", "bag", "expense", "#4EBAFA"), 1000.0),
                CategorySpend("Health", 154.0, Category("4", "Health", "health_pulse", "expense", "#91DE89"), 1000.0),
                CategorySpend("Books", 0.0, Category("5", "Books", "book", "expense", "#BE95FF"), 500.0))),
        WidgetPage.OVERVIEW to Panel.Overview(Trend(listOf(6200.0, 3800.0, 7400.0, 12849.0),
            listOf(2100.0, 6600.0, 1100.0, 2380.0)), LocalDate.of(2026, 12, 1))
    )

    // Exercise the serialized RemoteViews and Android's real collection adapter.
    private fun render(remote: RemoteViews, width: Int, height: Int): View {
        val parcel = Parcel.obtain()
        val copy = try {
            remote.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            RemoteViews.CREATOR.createFromParcel(parcel)
        } finally {
            parcel.recycle()
        }
        val host = AppWidgetHostView(app)
        // Exercise Android's host-side choice after parceling the complete
        // size map. The public two-argument apply has no host size.
        val selected = RemoteViews::class.java.getMethod("getRemoteViewsToApply",
            android.content.Context::class.java, SizeF::class.java)
            .invoke(copy, app, SizeF(width.toFloat(), height.toFloat())) as RemoteViews
        val root = selected.apply(app, host)
        host.addView(root)
        fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec(dp * 3, View.MeasureSpec.EXACTLY)
        root.measure(exact(width), exact(height))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        return root
    }

    @Test fun launcherReapplyClearsValuesAndBitmapsWhilePreservingDestinations() {
        val views = PanelViews(app)
        for ((page, panel) in panels.filterKeys { !it.isList }) {
            for (small in listOf(false, true)) {
                val size = if (small) WidgetSize(110, 108) else WidgetSize(158, 158)
                val root = render(views.card(page, panel, 7, size), size.width, size.height)
                views.card(page, Panel.Private, 7).reapply(app, root)
                assertNull(root.findViewById<ImageView>(R.id.panel_chart).drawable)
                for (field in listOf(R.id.panel_income, R.id.panel_expense)) {
                    assertTrue(root.findViewById<TextView>(field).text.isEmpty())
                }
                assertEquals(View.VISIBLE, root.findViewById<View>(R.id.panel_message).visibility)
                assertTrue(root.performClick())
                assertEquals(page, WidgetPage.fromAction(shadowOf(app).nextStartedActivity.action))
            }
        }
    }

    @Test fun listsRefreshFromRoomAfterProcessDeathAndRespectPrivacy() = runBlocking {
        val db = app.database
        val prefs = app.getSharedPreferences("vault_prefs", 0)
        db.accountDao().insert(Account("a", "Card", "Savings", 0.0, "bank", "#333333"))
        for (i in 8 downTo 1) {
            val due = today.plusDays(i.toLong()).toString()
            db.billDao().insertBill(Bill("b$i", "Bill $i", "", 34202.50, "Home", 1, "09:00",
                false, true, "", firstDue = due))
            db.savingsGoalDao().insert(SavingsGoal("g$i", "Goal $i", "", 50000.0, 30250.1, due,
                "a", "", false, "0"))
        }
        for (page in listOf(WidgetPage.BILLS, WidgetPage.GOALS)) {
            val intent = listIntent(app, page, 8)
            assertFalse(intent.filterEquals(listIntent(app, page, 9)))
            val factory = PanelListFactory(app, page)
            factory.onDataSetChanged()
            assertEquals(8, factory.count)
            val item = render(requireNotNull(factory.getViewAt(7)), 134, 62)
            val bills = page == WidgetPage.BILLS
            assertEquals(if (bills) "Bill 8" else "Goal 8", item.findViewById<TextView>(R.id.panel_name).text.toString())
            val amount = item.findViewById<TextView>(if (bills) R.id.panel_value else R.id.panel_detail)
            assertEquals(if (bills) "₹34,203" else "₹30,250 / ₹50,000", amount.text.toString())
            assertNull(factory.getViewAt(8))
            prefs.edit().putBoolean("is_balance_visible", false).commit()
            assertEquals(0, factory.count)
            assertNull(factory.getViewAt(1))
            prefs.edit().putBoolean("is_balance_visible", true).putBoolean("is_biometric_enabled", true).commit()
            factory.onDataSetChanged()
            assertEquals(0, factory.count)
            prefs.edit().putBoolean("is_biometric_enabled", false).commit()
            factory.onDestroy()
            val restarted = PanelListFactory(app, page)
            restarted.onDataSetChanged()
            assertEquals(8, restarted.count)
            if (bills) {
                val bill = requireNotNull(db.billDao().byId("b1"))
                db.billDao().updateBill(bill.copy(isPaid = true))
            } else {
                val goal = requireNotNull(db.savingsGoalDao().getById("g1"))
                db.savingsGoalDao().update(goal.copy(isCompleted = true))
            }
            restarted.onDataSetChanged()
            assertEquals(7, restarted.count)
        }
    }

    @Test fun listCardsStayAtTheTopAndAllowVerticalScrolling() {
        val views = PanelViews(app)
        for (page in listOf(WidgetPage.BILLS, WidgetPage.GOALS)) {
            fun withRows(n: Int, height: Int): View {
                val data = if (page == WidgetPage.BILLS)
                    Panel.Bills(List(n) { DueBill("Bill $it", 1200.0, today.plusDays(it.toLong())) }, today)
                else Panel.Goals(List(n) { GoalProgress("Goal $it", 1200.0, 5000.0) })
                return render(views.card(page, data, 2, WidgetSize(158, height)), 158, height)
            }
            val tall = withRows(1, 330)
            val first = tall.findViewById<ListView>(R.id.panel_list)
            assertEquals(0, first.getChildAt(0).top)
            assertTrue(first.getChildAt(0).height <= 68 * 3)
            assertTrue(first.top < 42 * 3)
            val many = withRows(12, 125).findViewById<ListView>(R.id.panel_list)
            assertTrue(many.canScrollVertically(1))
            many.scrollListBy(300)
            assertTrue(many.firstVisiblePosition > 0)
            assertTrue(tall.findViewById<View>(R.id.panel_header).performClick())
            assertEquals(page, WidgetPage.fromAction(shadowOf(app).nextStartedActivity.action))
            val hidden = render(views.card(page, Panel.Private, 2), 158, 158)
            assertNull(hidden.findViewById<View>(R.id.panel_list))
            assertEquals(app.getString(R.string.screen_amount_hidden), hidden.findViewById<TextView>(R.id.panel_message).text.toString())
        }
    }

    @Test fun headersAndAmountsUseWidgetFormattingWithoutChangingTheLedger() {
        val renderer = PanelViews(app)
        val overview = Panel.Overview(Trend(listOf(34202.50, 0.0, 0.0, 0.0),
            listOf(30250.23, 0.0, 0.0, 0.0)), today)
        val root = render(renderer.card(WidgetPage.OVERVIEW, overview, 4), 158, 158)
        assertEquals("Overview", root.findViewById<TextView>(R.id.panel_title).text.toString())
        assertEquals("₹34,203", root.findViewById<TextView>(R.id.panel_income).text.toString())
        assertEquals("₹30,250", root.findViewById<TextView>(R.id.panel_expense).text.toString())
        assertEquals(30250.23, overview.trend.expenses.first(), 0.0)
        val subtitle = root.findViewById<View>(R.id.panel_subtitle)
        assertTrue(root.findViewById<View>(R.id.panel_chart).top - subtitle.bottom >= 6 * 3)
        val summary = streakSummaryFromActivity(mapOf(today to 1), 1, today, emptySet())
        val streak = render(StreakWidgetProvider().streakViews(app, 3, summary, WidgetSize(246, 142)), 246, 142)
        assertEquals("1 day streak", streak.findViewById<TextView>(R.id.widget_streak_count).text.toString())
        assertTrue(streak.findViewById<View>(R.id.widget_streak_grid).height > 0)
    }

    @Test fun quickLogOpensOnlyTheRequestedDraftOrStreak() {
        val root = render(QuickTransactionWidgetProvider().quickViews(app, 2, 13), 246, 110)
        val widths = listOf(R.id.widget_income, R.id.widget_expense, R.id.widget_transfer)
            .map { root.findViewById<View>(it).width }
        assertTrue(widths.max() - widths.min() <= 1)
        for ((id, kind) in mapOf(R.id.widget_income to "income", R.id.widget_expense to "expense",
            R.id.widget_transfer to "transfer")) {
            assertTrue(root.findViewById<View>(id).performClick())
            assertEquals(kind, shadowOf(app).nextStartedActivity.getStringExtra(MainActivity.EXTRA_WIDGET_TRANSACTION_TYPE))
        }
        assertTrue(root.findViewById<View>(R.id.widget_quick_streak).performClick())
        assertTrue(shadowOf(app).nextStartedActivity.getBooleanExtra(MainActivity.EXTRA_WIDGET_SHOW_STREAKS, false))
    }

    @Test fun budgetScrollsFromSummaryThroughTheLastUnusedLimit() {
        val views = PanelViews(app)
        val page = WidgetPage.BUDGET
        val budget = panels.getValue(page) as Panel.Budget
        val root = render(views.card(page, budget, 2, WidgetSize(162, 126)), 162, 126)
        val list = root.findViewById<ListView>(R.id.panel_list)
        assertEquals(6, list.count)
        assertTrue(list.canScrollVertically(1))
        assertTrue(list.getChildAt(0).findViewById<TextView>(R.id.panel_primary).text.contains("2,104"))
        assertEquals("₹840 / ₹1,000", list.getChildAt(1).findViewById<TextView>(R.id.panel_value).text.toString())
        repeat(8) { list.scrollListBy(100) }
        assertEquals(5, list.lastVisiblePosition)
        assertEquals("Books", list.getChildAt(list.childCount - 1).findViewById<TextView>(R.id.panel_name).text.toString())
        assertTrue(root.findViewById<View>(R.id.panel_header).performClick())
        assertEquals(page, WidgetPage.fromAction(shadowOf(app).nextStartedActivity.action))
        val locked = render(views.card(page, Panel.Private, 2), 162, 126)
        assertNull(locked.findViewById<View>(R.id.panel_list))
    }

    @Test fun emptyAndMonthlyOnlyBudgetsKeepTheHeaderAndCorrectAction() {
        val page = WidgetPage.BUDGET
        val views = PanelViews(app)
        val monthly = (panels.getValue(page) as Panel.Budget).copy(rows = emptyList())
        val empty = monthly.copy(summary = monthly.summary.copy(totalBudget = 0.0))
        val narrow = WidgetSize(110, 104)
        val vacant = render(views.card(page, empty, 5, narrow), narrow.width, narrow.height)
        assertEquals(View.VISIBLE, vacant.findViewById<View>(R.id.panel_empty).visibility)
        assertTrue(vacant.findViewById<View>(R.id.panel_empty).performClick())
        assertEquals(page, WidgetPage.fromAction(shadowOf(app).nextStartedActivity.action))
        val saved = render(views.card(page, monthly, 5, narrow), narrow.width, narrow.height)
        val list = saved.findViewById<ListView>(R.id.panel_list)
        assertEquals(1, list.count)
        val first = list.getChildAt(0)
        assertEquals(View.GONE, first.findViewById<View>(R.id.panel_ring).visibility)
        assertEquals(View.VISIBLE, first.findViewById<View>(R.id.panel_primary).visibility)
    }

    @Test fun longBudgetAdapterReloadsEveryLimitAndRespectsPrivacy() = runBlocking {
        val db = app.database
        val prefs = app.getSharedPreferences("vault_prefs", 0)
        prefs.edit().putFloat("monthly_budget", 5000f).commit()
        for (i in 10..39) db.budgetDao().insert(Budget("b$i", "Limit $i", 100.0))
        val page = WidgetPage.BUDGET
        assertTrue(db.loadPanels(setOf(page), 1, 0.0).getValue(page).usesService)
        val factory = PanelListFactory(app, page)
        factory.onDataSetChanged()
        assertEquals(31, factory.count)
        assertEquals(2, factory.viewTypeCount)
        val summary = render(requireNotNull(factory.getViewAt(0)), 160, 44)
        assertTrue(summary.findViewById<TextView>(R.id.panel_secondary).text.contains("5,000"))
        val last = render(requireNotNull(factory.getViewAt(30)), 160, 50)
        assertEquals("Limit 39", last.findViewById<TextView>(R.id.panel_name).text.toString())
        assertNull(factory.getViewAt(31))
        prefs.edit().putBoolean("is_balance_visible", false).commit()
        assertEquals(0, factory.count)
        assertNull(factory.getViewAt(0))
        factory.onDestroy()
    }

    @Test fun everyStreakShapePreservesAllTwentySixWeeks() {
        for (layout in StreakWidgetProvider.GridLayout.entries) {
            val cells = (0..25).flatMap { week -> (0..6).map { day -> layout.cell(week, day) } }
            assertEquals(182, cells.toSet().size)
            assertTrue(cells.all { (x, y) -> x in 0 until layout.columns && y in 0 until layout.rows })
        }
    }

    @Test fun launcherSizesAndLegacyPortraitLandscapeRangesAreRespected() {
        val options = Bundle().apply {
            putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES,
                arrayListOf(SizeF(180f, 320f), SizeF(350f, 66f), SizeF(180f, 320f)))
        }
        val shapes = mutableListOf<WidgetSize>()
        fun capture(size: WidgetSize): RemoteViews {
            shapes.add(size)
            return QuickTransactionWidgetProvider().quickViews(app, 3, 1, size)
        }
        val fallback = WidgetSize(280, 110)
        widgetViews(options, fallback, ::capture)
        assertEquals(listOf(WidgetSize(180, 320), WidgetSize(350, 66)), shapes)
        shapes.clear()
        options.clear()
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 170)
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 340)
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 300)
        widgetViews(options, fallback, ::capture)
        assertEquals(listOf(WidgetSize(340, 64), WidgetSize(170, 300)), shapes)
    }

    @Test fun allProvidersAllowResizeOnBothAxes() {
        for (resource in listOf(R.xml.widget_bills_info, R.xml.widget_goals_info, R.xml.widget_budget_info,
            R.xml.widget_overview_info, R.xml.widget_quick_transaction_info, R.xml.widget_streaks_info)) {
            app.resources.getXml(resource).use { xml ->
                while (xml.next() != org.xmlpull.v1.XmlPullParser.START_TAG) {
                    assertNotEquals(org.xmlpull.v1.XmlPullParser.END_DOCUMENT, xml.eventType)
                }
                assertEquals("appwidget-provider", xml.name)
                val flags = xml.getAttributeIntValue("http://schemas.android.com/apk/res/android", "resizeMode", 0)
                assertEquals(android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH, flags)
            }
        }
    }

    @Test fun hostChoosesLayoutsWhenLauncherOptionsUnderstateHeight() {
        val quick = QuickTransactionWidgetProvider().adaptiveQuick(app, 1, 1)
        val streak = StreakWidgetProvider().adaptiveStreak(app, 2,
            streakSummaryFromActivity(mapOf(today to 1), 1, today, emptySet()))
        val page = WidgetPage.OVERVIEW
        val overview = PanelViews(app).responsive(page, panels.getValue(page), 3)
        assertEquals(View.GONE, render(quick, 444, 62).findViewById<View>(R.id.quick_header).visibility)
        val taller = render(quick, 444, 106)
        assertEquals(View.VISIBLE, taller.findViewById<View>(R.id.quick_header).visibility)
        assertTrue(taller.findViewById<TextView>(R.id.quick_expense_label).textSize >= 13 * 3)
        assertEquals(View.VISIBLE, render(streak, 444, 185).findViewById<View>(R.id.streak_best_badge).visibility)
        val card = render(overview, 214, 262)
        assertEquals(View.VISIBLE, card.findViewById<View>(R.id.panel_subtitle).visibility)
        val chart = card.findViewById<ImageView>(R.id.panel_chart)
        assertEquals(ImageView.ScaleType.FIT_CENTER, chart.scaleType)
        assertTrue(chart.drawable.intrinsicHeight > 100 * 3)
    }

    @Test fun widgetsReflowAcrossShortTallSquareAndWideHosts() {
        val summary = streakSummaryFromActivity(mapOf(today to 1), 1, today, setOf(today.minusDays(1)))
        for (size in listOf(WidgetSize(160, 60), WidgetSize(180, 310), WidgetSize(214, 143),
                WidgetSize(246, 110), WidgetSize(444, 143), WidgetSize(330, 330), WidgetSize(450, 96))) {
            val quick = render(QuickTransactionWidgetProvider().quickViews(app, 4, 12, size), size.width, size.height)
            assertEquals(!size.strip, quick.findViewById<View>(R.id.quick_header).visibility == View.VISIBLE)
            assertNotNull(quick.findViewById<ImageView>(R.id.quick_vault_logo).drawable)
            val caption = quick.findViewById<View>(R.id.quick_expense_caption)
            val label = quick.findViewById<View>(R.id.quick_expense_label)
            if (!size.strip) assertTrue((caption.visibility == View.VISIBLE) xor (label.visibility == View.VISIBLE))
            val actions = quick.findViewById<LinearLayout>(R.id.quick_actions)
            assertEquals(size.stacked, actions.orientation == LinearLayout.VERTICAL)
            for (id in listOf(R.id.widget_income, R.id.widget_expense, R.id.widget_transfer)) {
                val button = quick.findViewById<View>(id)
                assertTrue("touch target $size: ${button.width}x${button.height}", button.width >= 143 && button.height >= 143)
                assertTrue(button.bottom <= actions.height && button.right <= actions.width)
                assertTrue(button.hasOnClickListeners())
            }
        }
        for (size in listOf(WidgetSize(122, 92), WidgetSize(130, 370), WidgetSize(214, 260),
                WidgetSize(444, 223), WidgetSize(456, 102))) {
            val streak = render(StreakWidgetProvider().streakViews(app, 4, summary, size), size.width, size.height)
            val grid = streak.findViewById<ImageView>(R.id.widget_streak_grid)
            assertEquals(ImageView.ScaleType.FIT_CENTER, grid.scaleType)
            assertTrue(grid.height > 0 && grid.width > 0)
            assertTrue(streak.findViewById<View>(R.id.streak_legend).height > 0)
        }
        for (size in listOf(WidgetSize(110, 84), WidgetSize(152, 146), WidgetSize(310, 112), WidgetSize(214, 315))) {
            for ((page, data) in panels) {
                val root = render(PanelViews(app).card(page, data, 6, size), size.width, size.height)
                val content = root.findViewById<View>(if (page.isList) R.id.panel_list else R.id.panel_totals)
                assertTrue(content.height > 0 && content.bottom <= root.height)
                if (page.isList) assertTrue((content as ListView).childCount > 0)
            }
        }
    }

    @Test fun themeSwitchReappliesColorsAndPreservesTheLogo() {
        val prefs = app.getSharedPreferences("vault_prefs", 0)
        prefs.edit().putString("theme_mode", "DARK").commit()
        val provider = QuickTransactionWidgetProvider()
        val root = render(provider.quickViews(app, 3, 9), 310, 128)
        val title = root.findViewById<TextView>(R.id.quick_title)
        val old = title.currentTextColor
        assertEquals(0xff111418.toInt(), WidgetPalette(app).surface)
        prefs.edit().putString("theme_mode", "LIGHT").commit()
        provider.quickViews(app, 3, 9).reapply(app, root)
        assertNotEquals(old, title.currentTextColor)
        val light = WidgetPalette(app)
        assertEquals(Color.WHITE, light.surface)
        assertEquals(light.accent, title.currentTextColor)
        assertNotNull(root.findViewById<ImageView>(R.id.quick_vault_logo).drawable)
        prefs.edit().putString("theme_mode", "SYSTEM").commit()
        for (night in listOf(true, false)) {
            val config = android.content.res.Configuration(app.resources.configuration)
            config.uiMode = if (night) android.content.res.Configuration.UI_MODE_NIGHT_YES
                else android.content.res.Configuration.UI_MODE_NIGHT_NO
            assertEquals(night, WidgetPalette(app.createConfigurationContext(config)).dark)
        }
    }
    // Create the opt-in vault-widget-previews folder under java.io.tmpdir to
    // regenerate launcher previews with synthetic data and actual Android views.
    @Test fun renderAllLauncherLayouts() {
        val offsets = (0..12).toList() + listOf(15, 16, 18, 21, 22, 25, 26, 28, 32, 33, 36, 38)
        val activity = offsets.filterNot { it == 6 }.associate { today.minusDays(it.toLong()) to (1 + it * 5 % 8) }
        val summary = streakSummaryFromActivity(activity, activity.values.sum(), today, setOf(today.minusDays(6)))
        assertEquals(13, summary.currentStreak)
        val out = File(System.getProperty("java.io.tmpdir"), "vault-widget-previews")
        fun Bitmap.save(name: String) {
            if (out.isDirectory) File(out, "$name.png").outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        for (dark in listOf(true, false)) {
            val theme = if (dark) "Dark" else "Light"
            app.getSharedPreferences("vault_prefs", 0).edit().putString("theme_mode", theme.uppercase()).commit()
            val board = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(board)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            paint.shader = LinearGradient(0f, 0f, 900f, 2400f,
                if (dark) 0xff173238.toInt() else 0xffe0f0e4.toInt(),
                if (dark) 0xff050711.toInt() else 0xffc6d8eb.toInt(), Shader.TileMode.CLAMP)
            canvas.drawPaint(paint)
            paint.shader = null
            paint.color = 0x245eacaf
            for (x in 0..1080 step 24) for (y in 0..2400 step 24) canvas.drawCircle(x.toFloat(), y.toFloat(), 1.5f, paint)
            paint.alpha = 255
            canvas.scale(1080f / 460, 1080f / 460)
            fun draw(name: String, x: Int, y: Int, width: Int, height: Int, view: (WidgetSize) -> RemoteViews) {
                val root = render(view(WidgetSize(width, height)), width, height)
                val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bmp))
                val dest = RectF(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat())
                canvas.drawBitmap(bmp, null, dest, paint)
                assertEquals(WidgetPalette(app).surface, bmp.getPixel(bmp.width / 2, 4))
                if (dark) bmp.save("widget_preview_$name")
            }
            fun panel(page: WidgetPage, x: Int, y: Int, w: Int, h: Int) =
                draw(page.name.lowercase(), x, y, w, h) { if (page.isList) PanelViews(app).card(page, panels.getValue(page), page.ordinal + 3, it)
                    else PanelViews(app).responsive(page, panels.getValue(page), page.ordinal + 3) }
            if (dark) {
                draw("quick", 8, 540, 444, 106) { QuickTransactionWidgetProvider().adaptiveQuick(app, 2, 13) }
                draw("streak", 8, 61, 444, 185) { StreakWidgetProvider().adaptiveStreak(app, 1, summary) }
                panel(WidgetPage.BILLS, 8, 662, 214, 182)
                panel(WidgetPage.BUDGET, 8, 302, 214, 222)
                panel(WidgetPage.OVERVIEW, 238, 262, 214, 262)
                panel(WidgetPage.GOALS, 238, 662, 214, 182)
            } else {
                draw("quick", 8, 146, 214, 286) { QuickTransactionWidgetProvider().adaptiveQuick(app, 2, 13) }
                draw("streak", 238, 146, 214, 286) { StreakWidgetProvider().adaptiveStreak(app, 1, summary) }
                panel(WidgetPage.BUDGET, 8, 448, 214, 302)
                panel(WidgetPage.BILLS, 238, 448, 214, 143)
                panel(WidgetPage.GOALS, 238, 607, 214, 143)
                panel(WidgetPage.OVERVIEW, 8, 766, 444, 152)
            }
            board.save("Vault-Widgets-$theme")
            Bitmap.createScaledBitmap(board, 540, 1200, true).save("review-$theme")
        }
    }
}
