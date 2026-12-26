package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.R
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "en-rIN-w360dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmarterUiTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private fun node(id: Int) = rule.onNodeWithText(app.getString(id))
    private fun waitText(id: Int) = rule.waitUntil(10000) {
        rule.onAllNodesWithText(app.getString(id)).fetchSemanticsNodes().isNotEmpty()
    }
    private val bank = Account("bank","Everyday","Savings",1500.0,"wallet","#305430")


    @Test fun supportCardAndSavedPngUseTheSameRecipient() {
        val png = java.io.ByteArrayOutputStream().also { writeSupportQr(supportQrBitmap(), it) }.toByteArray()
        val image = android.graphics.BitmapFactory.decodeByteArray(png, 0, png.size)
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        val source = com.google.zxing.RGBLuminanceSource(image.width, image.height, pixels)
        val bits = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source))
        val payload = com.google.zxing.qrcode.QRCodeReader().decode(bits).text
        assertEquals("upi://pay?pa=suhaskuthnikar0p-1@okaxis&pn=Suhas%20K%20M&aid=uGICAgIDrnKOkCQ", payload)
        val uri = android.net.Uri.parse(payload)
        val id = requireNotNull(uri.getQueryParameter("pa"))
        val name = requireNotNull(uri.getQueryParameter("pn"))
        assertNull(uri.getQueryParameter("am"))
        rule.setContent { VaultTheme { SupportVaultLink() } }
        node(R.string.tip_title).performClick()
        rule.onNodeWithContentDescription(app.getString(R.string.tip_qr_label, name)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(name).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(id).performScrollTo().assertIsDisplayed()
        node(R.string.tip_pay).performScrollTo().assertIsDisplayed().performClick()
        val intent = org.robolectric.Shadows.shadowOf(app).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_VIEW, intent.action)
        assertEquals("upi", intent.data?.scheme)
        assertEquals("pay", intent.data?.authority)
        assertEquals(setOf("pa", "pn", "cu"), intent.data?.queryParameterNames)
        assertEquals(id, intent.data?.getQueryParameter("pa"))
        assertEquals(name, intent.data?.getQueryParameter("pn"))
        assertEquals("INR", intent.data?.getQueryParameter("cu"))
        node(R.string.tip_save).performScrollTo().assertIsEnabled().assertHasClickAction()
        node(R.string.tip_copy).performScrollTo().performClick()
        val clip = app.getSystemService(android.content.ClipboardManager::class.java)!!.primaryClip!!
        assertEquals(id,clip.getItemAt(0).text.toString())
        rule.onNodeWithContentDescription(app.getString(R.string.tip_done)).performScrollTo().performClick()
        rule.onNodeWithText(id).assertDoesNotExist()
    }

    @Test fun counterExposesOneCurrentAmountAndConcealsChangesWhileHidden() {
        val amount = androidx.compose.runtime.mutableDoubleStateOf(999.50)
        val show = androidx.compose.runtime.mutableStateOf(true)
        val ink = androidx.compose.ui.graphics.Color.White
        rule.setContent { VaultTheme { NetWorthCounter(amount.doubleValue,"₹",show.value,ink) } }
        val before = formatCurrency(999.50,"₹").text
        val after = formatCurrency(-1000.0,"₹").text
        rule.onNodeWithText(before).assertIsDisplayed()
        rule.runOnIdle { amount.doubleValue = -1000.0 }
        rule.onNodeWithText(before).assertDoesNotExist()
        rule.onNodeWithText(after).assertIsDisplayed()
        rule.runOnIdle { show.value = false }
        rule.onNodeWithText(after).assertDoesNotExist()
        rule.onNodeWithText("₹••••").assertIsDisplayed()
        rule.runOnIdle { amount.doubleValue = 999.50 }
        rule.onNodeWithText(before).assertDoesNotExist()
        rule.runOnIdle { show.value = true }
        rule.onNodeWithText(before).assertIsDisplayed()
    }

    @Test fun bundledGuideLinksGoToTheirPrintedTopics() {
        val pages = app.assets.open(VaultDocument.GUIDE.asset + ".md").bufferedReader().use { readSections(it.readText()) }
        assertEquals(36, pages.size)
        assertEquals(35, guideLink(0, pages.size, 25f, 692f))
        assertEquals(1, guideLink(0, pages.size, 125f, 692f))
        assertNull(guideLink(0, pages.size, 125f, 500f))
        assertEquals(0, guideLink(35, pages.size, 25f, 692f))
        listOf(1, 5, 9, 13, 17, 19, 22, 26, 29, 31, 33).forEachIndexed { row, start ->
            assertEquals(start - 1, guideLink(35, pages.size, 120f, 208f + row * 43))
        }
    }

    @Test fun guideOpensAsOfflineTextAndMovesBetweenTopics() {
        val guide = VaultDocument.GUIDE
        val sections = app.assets.open(guide.asset + ".md").bufferedReader().use { readSections(it.readText()) }
        rule.setContent { VaultTheme { DocumentLink(guide, androidx.compose.material.icons.Icons.Default.MenuBook) } }
        node(guide.title).performClick()
        rule.waitUntil(8000) { rule.onAllNodesWithText(sections.first().title).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(sections.first().title).assertIsDisplayed()
        rule.onNodeWithContentDescription(app.getString(R.string.ui_next_page)).performClick()
        rule.onNodeWithText(sections[1].title).assertIsDisplayed()
        node(R.string.choice_pdf).assertIsDisplayed()
        rule.onNodeWithTag("guidePages").performScrollToIndex(2)
        rule.onNodeWithText(sections[2].title).assertIsDisplayed()
        rule.onNodeWithContentDescription(app.getString(R.string.ui_choose_a_topic)).performClick()
        rule.onNode(hasSetTextAction()).performTextInput(sections.last().title.take(10))
        rule.onNodeWithText(sections.last().title).performClick()
        rule.onNodeWithText(sections.last().title).assertIsDisplayed()
        rule.onNodeWithContentDescription(app.getString(R.string.ui_next_page)).assertIsNotEnabled()
        rule.onNodeWithContentDescription(app.getString(R.string.ui_previous_page)).performClick()
        rule.onNodeWithText(sections[sections.lastIndex - 1].title).assertIsDisplayed()
    }

    @Test fun budgetOverspendAndIndividualGoalsDoNotCancelOneAnother() {
        val builder = ReportBuilder(app,"₹")
        val now = System.currentTimeMillis().toString()
        val lunch = VaultTransaction("1","Lunch","",250.0,"expense","Food",bank.id,now)
        val snapshot = BudgetSnapshot(listOf(lunch),listOf(Budget("b","Food",200.0)),0.0,1,emptyList())
        val budget = builder.budget(snapshot)
        assertEquals(app.getString(R.string.fr_over),budget.highlights.last().label)
        assertEquals("₹50",budget.highlights.last().value)
        assertEquals(1f,budget.lines.single().progress!!,0.001f)
        assertNull(budget.spreadsheet)
        val goal = SavingsGoal("g","Trip","",500.0,200.0,"","","",false,now)
        val goals = builder.goals(listOf(goal,goal.copy(id="g2",currentAmount=600.0,isCompleted=true)),LocalDate.now())
        assertEquals("₹300",goals.highlights.last().value)
        assertEquals(0.4f,goals.lines.first().progress!!,0.001f)
        assertNull(goals.spreadsheet)
    }

    @Test fun reportLayoutPaginatesAndKeepsOptionalNotesPrivate() {
        val date = LocalDate.of(2026,12,26)
        val rows = List(70) { i ->
            Movement(date,VaultTransaction(i.toString(),"Lunch $i","Personal note",10.5,"expense","Food",bank.id,"0"))
        }
        val builder = ReportBuilder(app,"₹")
        val data = builder.movementReport(ReportKind.STATEMENT,Movements(rows,0),date,date,listOf(bank),false)
        assertFalse(data.lines.first().detail.contains("Personal note"))
        assertEquals("-10.5",data.spreadsheet!!.drop(1).first()[5])
        assertEquals(6,data.spreadsheet.first().size)
        val withNotes = builder.movementReport(ReportKind.STATEMENT,Movements(rows,0),date,date,listOf(bank),true)
        assertEquals("Personal note",withNotes.spreadsheet!!.drop(1).first().last())
        val pages = mutableListOf<android.graphics.Bitmap>()
        PdfExporter.draw(app,data,0xffc6ff00.toInt()) {
            val bitmap = android.graphics.Bitmap.createBitmap(595,842,android.graphics.Bitmap.Config.ARGB_8888)
            pages.add(bitmap)
            android.graphics.Canvas(bitmap)
        }
        assertTrue(pages.size >= 3)
        pages.forEach {
            assertEquals(0xffc6ff00.toInt(),it.getPixel(10,113))
            it.recycle()
        }
    }
    @Test fun keypadReturnsOnlyAValidResult() {
        var amount = ""
        rule.setContent { VaultTheme { EntryCalculator("10", {}, { amount = it }) } }
        rule.onNodeWithText("÷").performClick()
        node(R.string.v_use_amount).assertIsNotEnabled()
        rule.onNodeWithText("4").performClick()
        node(R.string.v_use_amount).performScrollTo().performClick()
        assertEquals("2.5",amount)
    }

    @Test fun paletteSupportsChoosingAndRevertingOnAShortScreen() {
        val vm = MainViewModel(app)
        val names = app.resources.getStringArray(R.array.v_accents)
        rule.setContent { VaultTheme { PersonalisationScreen(vm) {} } }
        rule.onNodeWithText(names.last()).performScrollTo().performClick()
        rule.runOnIdle { assertNotEquals(LimeGreen,vm.accentColor.value) }
        node(R.string.v_rest_default).performScrollTo().performClick()
        rule.runOnIdle { assertEquals(LimeGreen, vm.accentColor.value) }
    }

    private fun checkExportClearance(vararg actions: Int) {
        val decor = rule.runOnIdle { android.view.inspector.WindowInspector.getGlobalWindowViews().last() }
        val bars = WindowInsetsCompat.Type.navigationBars()
        val gestures = WindowInsetsCompat.Type.mandatorySystemGestures()
        // Exercise both visible and temporarily hidden system bars in the report dialog.
        for ((type, height) in listOf(bars to 48.dp, gestures to 24.dp, bars to 0.dp)) {
            val inset = Insets.of(0, 0, 0, with(rule.density) { height.roundToPx() })
            val values = WindowInsetsCompat.Builder()
                .setInsetsIgnoringVisibility(type, inset)
                .setInsets(type, if (type == bars) Insets.NONE else inset)
                .setVisible(type, type != bars)
                .build()
            rule.runOnIdle { ViewCompat.dispatchApplyWindowInsets(decor, values) }
            rule.waitForIdle()
            val bottom = rule.onNode(isDialog()).getUnclippedBoundsInRoot().bottom
            actions.forEach { action ->
                val button = node(action).assertIsEnabled().assertIsDisplayed().assertHasClickAction()
                val bounds = button.getUnclippedBoundsInRoot()
                assertTrue("Export action overlaps the system area", bottom - bounds.bottom >= height + 16.dp)
                assertTrue("Export tap target is too small", bounds.bottom - bounds.top >= 48.dp)
            }
        }
    }

    @Test fun reportAndInsightsOpenForARealLedger() {
        runBlocking {
            app.database.accountDao().insert(bank)
            app.database.transactionDao().insert(VaultTransaction("coffee","Coffee","",50.0,"expense","Food",bank.id,
                System.currentTimeMillis().toString()))
        }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { StatsScreen(vm) {} } }
        node(R.string.v_insights).assertDoesNotExist()
        node(R.string.v_reports).assertDoesNotExist()
        val list = rule.onNodeWithTag("statsList")
        val key = androidx.compose.ui.semantics.SemanticsProperties.IndexForKey
        rule.waitUntil(8000) { list.fetchSemanticsNode().config[key]("spending-calendar") >= 0 }
        list.performScrollToNode(hasText(app.getString(R.string.v_daily)))
        node(R.string.v_daily).assertIsDisplayed()
        list.performScrollToKey("financial-reports")
        node(R.string.fr_month).performScrollTo().assertIsDisplayed().performClick()
        waitText(R.string.fr_pdf)
        rule.onNodeWithContentDescription(app.getString(R.string.fr_prev)).assertIsDisplayed()
        node(R.string.fr_excel).assertDoesNotExist()
        checkExportClearance(R.string.fr_pdf)
        rule.onNodeWithContentDescription(app.getString(R.string.common_back)).performClick()
        list.performScrollToKey("financial-reports")
        node(R.string.fr_statement).performScrollTo().assertIsDisplayed().performClick()
        waitText(R.string.fr_excel)
        node(R.string.fr_period).assertIsDisplayed()
        checkExportClearance(R.string.fr_pdf, R.string.fr_excel)
        node(R.string.fr_accounts).performClick()
        rule.onNode(hasText(app.getString(R.string.extra_all_wallets)) and isToggleable())
            .performScrollTo().performClick()
        rule.onNode(hasScrollToIndexAction() and hasAnyAncestor(isDialog()))
            .performScrollToNode(hasText(app.getString(R.string.fr_select)))
        node(R.string.fr_pdf).assertDoesNotExist()
        node(R.string.fr_excel).assertDoesNotExist()
    }

    @Test fun groupedProfileLinksOpenTheExpectedActionsInLightMode() {
        val vm = MainViewModel(app)
        val tapped = mutableListOf<String>()
        rule.setContent {
            VaultTheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ProfileSections(vm, accounts = { tapped.add("accounts") }, categories = {},
                        personalisation = { tapped.add("theme") }, alerts = { tapped.add("alerts") },
                        backup = { tapped.add("backup") }, currency = {}, language = {})
                }
            }
        }
        for (group in listOf(R.string.v_organise, R.string.v_appearance, R.string.v_protection, R.string.v_tools))
            node(group).performScrollTo().assertIsDisplayed()
        for (link in listOf(R.string.wallet_manage, R.string.display_personalisation,
            R.string.display_backup_restore, R.string.display_notifications_reminders))
            node(link).performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf("accounts","theme","backup","alerts"), tapped) }
    }

    @Test fun safeToSpendSummarisesReservesAndHidesAmountsWithBalances() {
        runBlocking { app.database.accountDao().insert(bank) }
        val today = LocalDate.of(2026,12,22)
        val prefs = app.getSharedPreferences("vault_prefs",0)
        prefs.edit().putString("payday.day","1").putString("payday.buffer","150")
            .putString("payday.savings","100").putStringSet("payday.accounts",setOf(bank.id)).commit()
        val vm = MainViewModel(app)
        val visible = androidx.compose.runtime.mutableStateOf(true)
        val daily = app.getString(R.string.safe_today,displayMoney(125.0,"₹"))
        rule.setContent { VaultTheme { PaydayCard(vm,today,"₹",visible.value) } }
        rule.waitUntil(10000) { rule.onAllNodesWithText(daily).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(daily).assertIsDisplayed()
        node(R.string.safe_extra).assertDoesNotExist()
        rule.runOnIdle { visible.value = false }
        waitText(R.string.v_hidden)
        node(R.string.v_hidden).assertIsDisplayed()
        rule.onNodeWithText(daily).assertDoesNotExist()
        assertEquals("150",prefs.getString("payday.buffer",null))
    }

    @Test fun cashBookOnlyLoadsLiveCardRows() {
        val vm = MainViewModel(app)
        runBlocking {
            val card = bank.copy(id="card", category="Credit Card")
            val accounts = app.database.accountDao()
            accounts.insert(bank)
            accounts.insert(card)
            val rows = app.database.transactionDao()
            val live = VaultTransaction("active","Tea","",50.0,"expense","Food",card.id,"1700000000000")
            rows.insert(live)
            rows.insert(live.copy(id="bank", accountId=bank.id))
            rows.insert(live.copy(id="void", deletedAt=1L))
            rows.insert(live.copy(id="old", historyOnly=true))
            assertEquals(listOf(live), vm.cashBook.first().history)
        }
    }

    @Test fun recentWalletHonoursPreferenceAndIgnoresArchivedAccounts() {
        val vm = MainViewModel(app)
        val recent = bank.copy(id="b")
        app.getSharedPreferences("vault_prefs", 0).edit().putString("last.wallet.expense",recent.id).apply()
        val wallets = listOf(bank, recent)
        assertEquals(recent.id, vm.preferredWallet("expense", wallets))
        assertEquals(bank.id, vm.preferredWallet("income", wallets))
        assertEquals(bank.id, vm.preferredWallet("expense", listOf(bank, recent.copy(isArchived=true))))
        vm.suggestionsEnabled(false)
        assertEquals(bank.id, vm.preferredWallet("expense", wallets))
        vm.suggestionsEnabled(true)
        assertEquals(bank.id, vm.preferredWallet("expense", wallets))
    }

    @Test fun paidPlanIsStoredWithTheRuleAndIncludedInBackup() {
        val vm = MainViewModel(app)
        runBlocking {
            app.database.accountDao().insert(bank)
            val due = LocalDate.now().plusDays(3)
            val plan = RecurringTransaction("x","Streaming",99.0,"expense","Video","bank","monthly",
                due.dayOfMonth,1,due.toString(),"",true,subscriptionKind="trial")
            app.database.recurringTransactionDao().insert(plan)
            val book = vm.cashBook.first()
            assertEquals(plan,book.rules.single())
            app.getSharedPreferences("vault_prefs", 0).edit().putString("payday.day","12")
                .putStringSet("payday.accounts",setOf(bank.id)).apply()
            val json = org.json.JSONObject(vm.getBackupData())
            val payday = json.getJSONObject("settings").getJSONObject("payday")
            assertEquals("12",payday.getString("day"))
            assertEquals(bank.id,payday.getJSONArray("accounts").getString(0))
            val saved = json.getJSONArray("recurring_transactions")
            assertEquals("trial",saved.getJSONObject(0).getString("subscriptionKind"))
        }
    }
}
