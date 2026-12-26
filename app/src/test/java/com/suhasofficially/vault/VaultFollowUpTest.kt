package com.suhasofficially.vault

import android.app.LocaleManager
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import com.suhasofficially.vault.ui.theme.RecurringEditor
import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.*
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.utils.BackupPreferences
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.*
import java.util.Locale

class BillingTest {
    private val day = LocalDate.parse("2024-01-31")
    private val bill = Bill("gas","Gas","",30.0,"Bills",31,"09:00",true,true,"",
        firstDue = day.toString(), cycle = "monthly", reminderDaysBefore = 3)

    @Test fun missedBillStaysDueAndFebruaryDoesNotShiftMarch() {
        assertEquals(day,bill.nextDue(day.plusMonths(3)))
        val next = bill.markCovered(day,1L)
        assertEquals(day.plusMonths(1),next.nextDue(day))
        assertTrue(next.covered(day))
        assertFalse(next.covered(LocalDate.parse("2024-02-26")))
        assertEquals(day.plusMonths(2),next.markCovered(day.plusMonths(1),2L).nextDue(day))
        assertEquals(day,next.reopen().nextDue(day))
    }

    @Test fun alertsAreNotRepeatedOrLostAcrossYearBoundary() {
        val due = LocalDate.parse("2027-01-01")
        val once = bill.copy(firstDue=due.toString(),isRecurring=false)
        assertFalse(once.shouldNotify(due.minusDays(4)))
        assertTrue(once.shouldNotify(due.minusDays(3)))
        val sent = once.copy(lastNotified=due.minusDays(3).toString())
        assertFalse(sent.shouldNotify(due.minusDays(2)))
        assertTrue(sent.shouldNotify(due))
        assertFalse(sent.copy(lastNotified=due.toString()).shouldNotify(due))
        assertTrue(sent.copy(lastNotified="snooze:$due").shouldNotify(due.plusDays(1)))
        assertNull(once.markCovered(due,2L).nextDue(due))
        assertFalse(once.copy(isActive=false).shouldNotify(due))
    }

    @Test fun intervalsAndEndDateDriveTheLedgerCalendar() {
        val month = YearMonth.of(2024,2)
        val weeks = bill.copy(cycle="weekly",untilDate="2024-02-21")
        assertEquals(listOf(7,14,21),weeks.calendarDates(month,day).map { it.dayOfMonth })
        assertEquals(listOf(14,28), bill.copy(cycle="biweekly").calendarDates(month,day).map { it.dayOfMonth })
        assertEquals(listOf(10,20),bill.copy(cycle="custom",every=10,unit="days")
            .calendarDates(month,day).map { it.dayOfMonth })
        assertEquals(day.plusMonths(3),bill.copy(cycle="quarterly").markCovered(day,1).nextDue(day))
        assertEquals(day.plusYears(1),bill.copy(cycle="yearly").markCovered(day,1).nextDue(day))
    }

}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], application=VaultApplication::class, qualifiers="w360dp-h740dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VaultFollowUpTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication

    @Test fun onlyAcceptAnUnambiguousGitHubAssetWithDigest() {
        val url = "https://github.com/suhasofficial/Vault-releases/releases/download/v2.0.0/Vault.apk"
        val remote = JSONObject().put("versionName","2.0.0").put("versionCode",10)
            .put("sizeBytes",123).put("sha256","a".repeat(64)).put("apkUrl",url)
        assertEquals(123L, releaseFor(remote,9)!!.size)
        assertNull(releaseFor(remote,10))
        assertNull(releaseFor(remote,11))
        for ((key, value) in listOf("sha256" to "bad", "versionCode" to 10.5, "sizeBytes" to 0,
            "apkUrl" to url.replace("https:", "http:"), "apkUrl" to url.replace("Vault-releases", "vault"),
            "apkUrl" to url.replace("github.com", "github.com.example.org"), "apkUrl" to url + "?x")) {
            assertTrue(runCatching { releaseFor(JSONObject(remote.toString()).put(key, value),9) }.isFailure)
        }
    }

    @Test fun selectedEmailAloneDoesNotEnableCloudTransfers() {
        val prefs = BackupPreferences(app)
        prefs.backupFolderUri = "content://test/local"
        prefs.googleAccountEmail = "a@example.org"
        assertNull(prefs.driveAccount)
        assertFalse(prefs.useDrive)
        prefs.driveAccount = prefs.googleAccountEmail
        prefs.useDrive = true
        val saved = BackupPreferences(app)
        assertTrue(saved.useDrive)
        assertEquals("a@example.org", saved.driveAccount)
        assertEquals("content://test/local", saved.backupFolderUri)
    }

    @Test fun allPacksLoadWithoutChangingTemplateArguments() {
        val tags = listOf("kn","ta","te","ml","hi","mr","gu","pa","bn","es","fr","de","pt","ru","zh","ja","ar")
        for (tag in tags) {
            val conf = Configuration(app.resources.configuration)
            conf.setLocale(Locale.forLanguageTag(tag))
            val context = app.createConfigurationContext(conf)
            assertNotEquals(tag,"App language",context.getString(R.string.app_language))
            assertTrue(tag,context.getString(R.string.language_switch,"TEST").contains("TEST"))
            for (id in listOf(R.string.wallet_manage, R.string.wallet_retire, R.string.wallet_restore,
                R.string.wallet_history, R.string.wallet_pause, R.string.wallet_keep,
                R.string.wallet_safety, R.string.wallet_backup_failed)) {
                assertNotEquals("$tag ${context.resources.getResourceEntryName(id)}", app.getString(id), context.getString(id))
            }
            assertTrue(tag, context.getString(R.string.wallet_verified, "Sample").contains("Sample"))
            for (count in listOf(1, 2, 5, 12, 21)) {
                val bills = context.resources.getQuantityString(R.plurals.wallet_pending, count, count)
                assertFalse(tag, bills.contains("%"))
                assertTrue(tag, bills.any { it.isDigit() })
            }
            assertEquals(tag,7,context.resources.getStringArray(R.array.rule_cycles).distinct().size)
            for ((doc, text) in listOf(VaultDocument.GUIDE to R.string.reading_guide,
                VaultDocument.PRIVACY to R.string.reading_privacy, VaultDocument.CHANGELOG to R.string.reading_changes)) {
                val original = app.assets.open(doc.asset + ".md").bufferedReader().use { it.readText() }
                val localized = readSections(context.getString(text))
                val source = readSections(original)
                if (doc == VaultDocument.GUIDE) {
                    // Existing locale previews must retain all original topics. New material
                    // stays readable in English pending reviewed translations.
                    assertTrue("$tag guide", localized.size in 12..source.size)
                    assertEquals(localized + source.drop(localized.size), guideWithPreview(source, localized))
                } else assertEquals("$tag $doc",source.size,localized.size)
                if (doc == VaultDocument.CHANGELOG) {
                    assertEquals("$tag version", readSections(original).first().title, localized.first().title)
                }
                assertTrue(localized.all { it.body.isNotBlank() && it.title.isNotBlank() })
            }
            assertEquals(tag,3,context.resources.getStringArray(R.array.rule_types).size)
            assertTrue(context.getString(R.string.bill_date_cycle,"A","B").contains("B"))
        }
    }

    @Test fun languageChangeRequiresConfirmationAndCanBeReverted() {
        val manager = app.getSystemService(LocaleManager::class.java)!!
        rule.setContent { VaultTheme { LanguageScreen {} } }
        rule.onNodeWithText("App language").assertIsDisplayed()
        val kannada = Locale.forLanguageTag("kn").getDisplayName(Locale.forLanguageTag("kn"))
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(kannada))
        rule.onNodeWithText(kannada).performClick()
        assertEquals("en",manager.applicationLocales.toLanguageTags())
        rule.onNodeWithText("Change language").performClick()
        rule.waitForIdle()
        assertEquals("kn",manager.applicationLocales.toLanguageTags())
        assertEquals("en",app.getSharedPreferences("language_change",0).getString("previous",null))
    }

    @Test fun revertUsesThePreviousLocaleIncludingSystemDefault() {
        val manager = app.getSystemService(LocaleManager::class.java)!!
        app.getSharedPreferences("language_change",0).edit().putString("selected","en")
            .putString("previous","").putString("revert","Go back").commit()
        rule.setContent { VaultTheme { LanguageRevertDialog() } }
        rule.onNodeWithText("Go back").performClick()
        rule.waitForIdle()
        assertTrue(manager.applicationLocales.isEmpty)
        assertFalse(app.getSharedPreferences("language_change",0).contains("previous"))
    }

    @Test fun billEditorSavesCycleInsteadOfOnlyDayNumber() {
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { AddBillBottomSheet(vm,null) {} } }
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Membership")
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("100")
        rule.onNodeWithText("Yearly").performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.rule_yearly)).assertExists()
        rule.onNodeWithText("Save Reminder").assertIsEnabled().performClick()
        rule.waitUntil(5000) { runBlocking {
            app.database.billDao().getAllBills().first().any { it.cycle=="yearly" && it.firstDue != null }
        } }
    }

    @Test fun debtSaveRemainsAccessibleWithoutTheFloatingBar() {
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { MainScreen(vm) } }
        rule.onNodeWithText("Plan").performClick()
        rule.onNodeWithText("Debt tracker").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Add debt").performClick()
        rule.onNodeWithText("Ledger").assertDoesNotExist()
        val save = rule.onNodeWithTag("entrySave").assertTextContains("Save Debt").assertIsDisplayed()
        val bounds = save.getUnclippedBoundsInRoot()
        assertTrue(bounds.right - bounds.left >= 320.dp)
    }

    private fun checkSaveGap() {
        rule.onNodeWithTag("entrySave").assertIsDisplayed()
        val viewport = rule.onNodeWithTag("entryViewport").getUnclippedBoundsInRoot()
        val save = rule.onNodeWithTag("entrySave").getUnclippedBoundsInRoot()
        val gap = viewport.bottom - save.bottom
        assertTrue("Unexpected save button gap: $gap", gap in 7.dp..9.dp)
        assertTrue("Save action should span the form", save.right - save.left >= viewport.right - viewport.left - 37.dp)
        val form = rule.onNode(hasScrollAction() and hasAnyDescendant(hasSetTextAction()))
        assertTrue("Scroll viewport should continue behind Save, including with IME visible",
            form.getUnclippedBoundsInRoot().bottom > save.bottom)
    }

    @Test fun categoryBudgetKeypadLeavesTheFullSaveActionReachable() {
        val vm = MainViewModel(app)
        val category = Category("food", "Food", "fastfood", "expense", "#EE6A28")
        var dismissed = false
        rule.setContent {
            VaultTheme {
                com.suhasofficially.vault.ui.theme.CategoryBudgetsBottomSheet(
                    vm, listOf(category), emptyList(), "₹", { dismissed = true }, category
                )
            }
        }
        rule.onNodeWithText("4").performScrollTo().performClick()
        rule.onNodeWithText("2").performScrollTo().performClick()
        val save = rule.onNodeWithTag("entrySave").assertIsDisplayed().assertIsEnabled()
        val bounds = save.getUnclippedBoundsInRoot()
        assertTrue(bounds.right - bounds.left >= 320.dp)
        save.performClick()
        rule.waitUntil(5000) { runBlocking { app.database.budgetDao().getByCategory("Food")?.limit == 42.0 } }
        assertTrue(dismissed)
    }

    @Test fun recurringSaveClearsNavigationBarAndKeyboard() {
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { RecurringEditor(vm,null) {} } }
        rule.waitForIdle()
        checkSystemInsets()
        rule.onNodeWithText("Yearly").performScrollTo().performClick()
        checkSaveGap()
    }

    @Test fun saveLentLoanFromEditorAffectsOnlyTheSelectedAccount() {
        val db = app.database
        val a = Account("a", "Everyday", "Savings", 5000.0, "bank", "#493985")
        runBlocking {
            db.accountDao().insert(a)
            db.accountDao().insert(a.copy(id = "b", name = "Other bank"))
        }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { AddLoanBottomSheet(vm) {} } }
        rule.onNodeWithText(app.getString(R.string.loan_lent)).performClick()
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Books")
        fields[1].performTextInput("Sam")
        fields[2].performTextInput("300")
        rule.waitUntil(5000) { rule.onAllNodesWithText("Other bank").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Other bank").performScrollTo().performClick()
        fields[4].performScrollTo().performTextInput("50")
        rule.onNodeWithTag("entrySave").assertIsEnabled().performClick()
        rule.waitUntil(5000) { runBlocking { db.loanDao().getAll().first().isNotEmpty() } }
        runBlocking {
            assertEquals(5000.0, db.accountDao().getById("a")!!.balance, 0.0)
            assertEquals(4700.0, db.accountDao().getById("b")!!.balance, 0.0)
            assertEquals("lent", db.loanDao().getAll().first().single().direction)
            assertTrue(db.transactionDao().getAll().first().single().isOpening)
        }
    }

    @Test fun loanEditorClearsNavigationBarAndKeyboard() {
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { AddLoanBottomSheet(vm) {} } }
        checkSystemInsets()
    }

    @Test fun addMoneyToGoalHasTransactionButtonAndSavesOnlyOnce() {
        val goal = SavingsGoal("g", "Holiday", "target", 5000.0, 1200.0, "", "", "", false, "2026-01-01")
        val dao = app.database.savingsGoalDao()
        runBlocking { dao.insert(goal) }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { AddMoneyBottomSheet(goal, vm) {} } }
        rule.onNodeWithTag("entrySave").assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextInput("90")
        checkSystemInsets()
        rule.onNodeWithTag("entrySave").assertIsEnabled().performClick()
        rule.waitUntil(5000) { runBlocking { dao.getById("g")?.currentAmount == 1290.0 } }
        assertTrue(runBlocking { app.database.transactionDao().getAll().first().isEmpty() })
    }

    @Test fun startupKeepsCustomCategoriesAndOnlyCleansDuplicateBudgets() {
        val db = app.database
        val custom = Category("1", "Coffee", "coffee", "expense", "#123456")
        val small = Budget("small", "Coffee", 200.0)
        val large = small.copy(id = "large", limit = 450.0)
        val unique = Budget("travel", "Travel", 100.0)
        runBlocking {
            db.categoryDao().insert(custom)
            listOf(small, large, unique).forEach { db.budgetDao().insert(it) }
            assertEquals(setOf(small, large), db.budgetDao().duplicateCategories().toSet())
        }
        MainViewModel(app)
        rule.waitUntil(5000) { runBlocking { db.budgetDao().duplicateCategories().isEmpty() } }
        runBlocking {
            assertEquals(listOf(custom), db.categoryDao().getAll().first())
            assertEquals(setOf(large, unique), db.budgetDao().getAll().first().toSet())
        }
    }

    @Test fun goalsEditorClearsNavigationBarAndKeyboard() {
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { AddGoalBottomSheet(vm) {} } }
        checkSystemInsets()
    }

    @Test fun editGoalScrollsBehindSaveAndLastFieldCanBeSaved() {
        val goal = SavingsGoal("g", "Holiday", "target", 5000.0, 1200.0, "", "", "Trip", false, "2026-01-31")
        val dao = app.database.savingsGoalDao()
        runBlocking { dao.insert(goal) }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { AddGoalBottomSheet(vm, goal) {} } }
        checkSaveGap()
        val save = rule.onNodeWithTag("entrySave").assertTextContains(app.getString(R.string.goal_action_save))
        val form = rule.onNode(hasScrollAction() and hasAnyDescendant(hasSetTextAction()))
        assertTrue("Save should float over the scrolling form",
            form.getUnclippedBoundsInRoot().bottom > save.getUnclippedBoundsInRoot().bottom)
        form.performTouchInput { swipeUp() }
        val note = rule.onNodeWithText("Trip").assertIsDisplayed()
        assertTrue("Final field should clear Save", note.getUnclippedBoundsInRoot().bottom <= save.getUnclippedBoundsInRoot().top)
        note.performTextReplacement("Summer trip")
        save.assertIsEnabled().performClick()
        rule.waitUntil(5000) { runBlocking { dao.getById(goal.id)?.note == "Summer trip" } }
        assertEquals(goal.copy(note = "Summer trip"), runBlocking { dao.getById(goal.id) })
    }

    private fun checkSystemInsets() {
        checkSaveGap()
        val before = rule.onNodeWithTag("entrySave").getUnclippedBoundsInRoot()
        val decor = rule.runOnIdle { android.view.inspector.WindowInspector.getGlobalWindowViews().last() }
        for ((type, pixels) in listOf(WindowInsetsCompat.Type.navigationBars() to 96, WindowInsetsCompat.Type.ime() to 520)) {
            rule.runOnIdle {
                val inset = androidx.core.graphics.Insets.of(0,0,0,pixels)
                val builder = WindowInsetsCompat.Builder().setInsets(type,inset).setVisible(type,true)
                if (type != WindowInsetsCompat.Type.ime()) builder.setInsetsIgnoringVisibility(type,inset)
                androidx.core.view.ViewCompat.dispatchApplyWindowInsets(decor,builder.build())
            }
            rule.waitForIdle()
            checkSaveGap()
            val after = rule.onNodeWithTag("entrySave").getUnclippedBoundsInRoot()
            assertTrue("Save should move up: $before $after", before.bottom - after.bottom >= (pixels / 2 - 5).dp)
        }
    }

    @Test fun transactionEditorUsesSelectableTabsAndKeepsSaveInView() {
        val vm = MainViewModel(app)
        rule.setContent {
            VaultTheme {
                AddTransactionDialog(vm, emptyList(), onDismiss = {}, onAdd = { _,_,_,_,_,_,_,_,_,_,_,_,_, _ -> })
            }
        }
        rule.onNodeWithText("Expense").assertIsSelected()
        rule.onNodeWithText("Transfer").performClick().assertIsSelected()
        rule.onNodeWithText("Expense").assertIsNotSelected()
        rule.onNodeWithText("Expense").performClick()
        val note = rule.onAllNodes(hasSetTextAction())[2]
        note.performTextInput("Office")
        checkSystemInsets()
        note.assertIsFocused().assertIsDisplayed()
        assertTrue("Focused note should remain above the floating button",
            note.getUnclippedBoundsInRoot().bottom <= rule.onNodeWithTag("entrySave").getUnclippedBoundsInRoot().top)
    }

    @Test fun oneTimeBillHidesCycleFieldsAndCanSwitchBack() {
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { AddBillBottomSheet(vm,null) {} } }
        rule.onNodeWithText("One time").performClick().assertIsSelected()
        rule.onNodeWithText("Yearly").assertDoesNotExist()
        rule.onNodeWithText("Repeat").performClick().assertIsSelected()
        rule.onNodeWithText("Yearly").assertExists()
        checkSaveGap()
    }

    @Test fun onlyStagedDownloadsCanBeDiscarded() {
        val local = java.io.File(app.cacheDir, "keep.vault").apply { writeText("local") }
        val download = java.io.File.createTempFile("drive-", ".vault", app.cacheDir)
        listOf(local,download).forEach {
            com.suhasofficially.vault.utils.discardDriveDownload(app,android.net.Uri.fromFile(it))
        }
        assertTrue(local.exists())
        assertFalse(download.exists())
    }

    @Test fun updateRequiresMatchingPackageVersionAndExactSigningSet() {
        val key = android.content.pm.Signature(byteArrayOf(1,2,3))
        val other = android.content.pm.Signature(byteArrayOf(1,2,4))
        fun allowed(id: String = app.packageName, code: Long = 6, name: String = "1.4.1",
                    signedBy: Set<android.content.pm.Signature> = setOf(key)) =
            compatibleUpdate(app.packageName,5,setOf(key),id,code,name,signedBy,"v1.4.1")
        assertTrue(allowed())
        assertFalse(allowed(id = "com.example.other"))
        assertFalse(allowed(name = "1.5.0"))
        assertFalse(allowed(code = 4))
        assertFalse(allowed(code = 5))
        assertFalse(allowed(signedBy = emptySet()))
        assertFalse(allowed(signedBy = setOf(other)))
        assertFalse(allowed(signedBy = setOf(key,other)))
    }

    @Test fun oneTimeBillPaymentIsVisibleAndDoubleTapCannotChargeTwice() {
        val db = app.database
        val date = LocalDate.now()
        val bill = Bill("internet","Internet","",100.0,"Bills",date.dayOfMonth,"09:00",
            false,true,"",firstDue = date.toString())
        runBlocking {
            db.accountDao().insert(Account("bank","Everyday","Savings",700.0,"bank","#493985"))
            db.billDao().insertBill(bill)
        }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { BillsScreen(vm) {} } }
        rule.onNodeWithText("Paid").performClick()
        repeat(2) { vm.markBillAsPaid(bill,"bank") }
        rule.waitUntil(6000) { rule.onAllNodesWithText("Internet").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Mark unpaid").assertExists()
        rule.onNodeWithText("Unpaid").performClick()
        rule.onNodeWithText("Internet").assertDoesNotExist()
        runBlocking {
            assertEquals(600.0,db.accountDao().getById("bank")!!.balance,0.0)
            assertEquals(1,db.transactionDao().getAll().first().size)
            val paid = db.billDao().byId("internet")!!
            assertTrue(paid.isPaid)
            assertFalse(paid.isActive)
            assertFalse(paid.shouldNotify(date))
        }
    }

    @Test fun pausedRecurringEntriesCanBeFoundWithTheMatchingTabs() {
        val db = app.database
        val ruleEntry = RecurringTransaction("on","Electricity",30.0,"expense","Bills","a","monthly",
            12,1,LocalDate.now().plusMonths(1).toString(),"",true)
        runBlocking {
            db.recurringTransactionDao().insert(ruleEntry)
            db.recurringTransactionDao().insert(ruleEntry.copy(id="off",name="Gym",isActive=false))
        }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { RecurringScreen(vm) {} } }
        rule.waitUntil(5000) { rule.onAllNodesWithText("Gym").fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(hasText("Paused") and isSelectable()).performClick().assertIsSelected()
        rule.onNodeWithText("Gym").assertExists()
        rule.onNodeWithText("Electricity").assertDoesNotExist()
        rule.onNodeWithText("Active").performClick()
        rule.onNodeWithText("Gym").assertDoesNotExist()
        rule.onNodeWithText("Electricity").assertExists()
    }
}
