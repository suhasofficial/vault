package com.suhasofficially.vault

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.*
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "w360dp-h740dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TransactionDraftTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val bank = Account("a", "SBI", "Savings", 1000.0, "bank", "#493985")
    private var dismissed = false

    private fun waitForEditResult(done: () -> Boolean) {
        // Room posts the result to Dispatchers.Main. Drain Android's paused
        // looper as well as advancing Compose's virtual frame clock.
        rule.waitUntil(6000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            done()
        }
    }

    @Test fun editingUsesHomeFormAndUpdatesTheOriginalOnce() {
        val writer = com.suhasofficially.vault.data.LedgerWriter(db)
        val original = VaultTransaction("one", "Coffee", "Original", 100.0, "expense", "Old café",
            bank.id, "1700000000000", receiptImagePath = "/synthetic/receipt.pdf", recurringId = "rule",
            sourceIcon = "restaurant")
        runBlocking {
            db.accountDao().insert(bank)
            writer.post(original)
        }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { EditTransactionDialog(vm, original) { dismissed = true } } }
        rule.onNodeWithTag("entryViewport").assertExists()
        rule.onNodeWithText(app.getString(R.string.ui_edit_transaction)).assertExists()
        waitFor(hasText(bank.name) and isSelected())
        rule.onNodeWithText(app.getString(R.string.screen_date)).performScrollTo().performClick()
        rule.onNodeWithTag("pickerCancel").performClick()
        rule.onNodeWithText("Coffee").performTextReplacement("Breakfast")
        rule.onAllNodes(hasSetTextAction())[1].performTextReplacement("125")
        rule.onNodeWithTag("entrySave").assertIsEnabled().performClick()
        waitForEditResult { dismissed }
        runBlocking {
            assertEquals(original.copy(name = "Breakfast", amount = 125.0), db.transactionDao().getAll().first().single())
            assertEquals(875.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
            assertTrue(runCatching { vm.saveTransactionEdit(original, original.copy(amount = 80.0)) }.isFailure)
            assertEquals(875.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
        }
    }

    @Test fun invalidEditStaysOpenAndLeavesBothTransferLegsIntact() {
        val vm = MainViewModel(app)
        val other = bank.copy(id = "b", name = "Pocket", balance = 0.0)
        val debit = runBlocking {
            db.accountDao().insert(bank)
            db.accountDao().insert(other)
            com.suhasofficially.vault.data.LedgerWriter(db).post(
                VaultTransaction("move", "Transfer", "", 200.0, "transfer", "Transfer", bank.id,
                    "1700000000000"), other.id)!!
        }
        rule.setContent { VaultTheme { EditTransactionDialog(vm, debit) { dismissed = true } } }
        waitFor(hasText(bank.name) and isSelected())
        rule.onNodeWithText(other.name).performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.onNodeWithTag("entrySave").assertIsEnabled().performClick()
        waitForEditResult {
            org.robolectric.shadows.ShadowToast.getTextOfLatestToast() == app.getString(R.string.post_failed)
        }
        assertFalse(dismissed)
        rule.onNodeWithTag("entrySave").assertIsEnabled()
        runBlocking {
            assertEquals(2, db.transactionDao().getAll().first().size)
            assertEquals(800.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
            assertEquals(200.0, db.accountDao().getById(other.id)!!.balance, 0.0)
        }
    }

    @Test fun archiveRetainsMonthAndFilterWithoutExportOrPhotoButton() {
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { TransactionArchiveScreen(vm) } }
        rule.onNodeWithContentDescription(app.getString(R.string.ui_export)).assertDoesNotExist()
        rule.onNodeWithContentDescription(app.getString(R.string.ui_receipts)).assertDoesNotExist()
        rule.onNodeWithText(app.getString(R.string.extra_all_time)).assertIsDisplayed()
        rule.onNodeWithText(app.getString(R.string.ui_filter)).performClick()
        rule.onNodeWithText(app.getString(R.string.ui_filter_transactions)).assertExists()
    }


    private fun editor(vm: MainViewModel, type: String = "expense") {
        rule.setContent {
            VaultTheme {
                AddTransactionDialog(vm, vm.accounts.collectAsState().value, initialType = type,
                    onDismiss = { dismissed = true },
                    onAdd = { id, name, note, amount, kind, category, account, date, goal, loan, debt, path, principal, split ->
                        vm.addTransaction(name, note, amount, kind, category, account, date,
                            goal, loan, debt, path, id, principal, split)
                    })
            }
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        rule.waitUntil(6000) { rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    // Compose scrolls a target to the edge of its scroll container. On a small
    // display, swipe it above the floating button before tapping its coordinates.
    private fun scrollToChip(tag: String): SemanticsNodeInteraction {
        val chip = rule.onNodeWithTag(tag).performScrollTo()
        val save = rule.onNodeWithTag("entrySave")
        if (chip.getUnclippedBoundsInRoot().bottom > save.getUnclippedBoundsInRoot().top) {
            rule.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag(tag))).performTouchInput {
                swipeUp(startY = height * .65f, endY = height * .4f, durationMillis = 450)
            }
        }
        assertTrue(chip.getUnclippedBoundsInRoot().bottom <= save.getUnclippedBoundsInRoot().top)
        return chip.assertIsDisplayed()
    }

    private fun fill() {
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Lunch")
        fields[1].performTextInput("125")
        fields[2].performTextInput("Office")
    }

    @Test fun duplicateWarningDoesNotPostUntilConfirmed() {
        val original = VaultTransaction("previous","Lunch","",125.0,"expense","Food","a",System.currentTimeMillis().toString())
        runBlocking {
            db.accountDao().insert(bank)
            com.suhasofficially.vault.data.LedgerWriter(db).post(original)
        }
        editor(MainViewModel(app))
        waitFor(hasText("SBI") and isSelected())
        fill()
        rule.onNodeWithTag("entrySave").assertIsEnabled().performClick()
        val confirm = app.getString(R.string.save_anyway)
        waitFor(hasText(confirm))
        assertEquals(1,runBlocking { db.transactionDao().getAll().first().size })
        rule.onNodeWithText(confirm).performClick()
        rule.waitUntil(6000) { runBlocking { db.transactionDao().getAll().first().size == 2 } }
        assertEquals(750.0,runBlocking { db.accountDao().getById("a")!!.balance },0.0)
    }

    @Test fun firstAccountAndCategoryReturnToTheSameDraftAndPostOnce() {
        val vm = MainViewModel(app)
        editor(vm)
        fill()
        scrollToChip("addAccount").performClick()
        rule.onNodeWithText(app.getString(R.string.ui_account_name)).performScrollTo().performTextInput("New bank")
        rule.onNodeWithTag("accountSave").assertIsEnabled().performClick()
        waitFor(hasText("New bank") and isSelected())
        assertFalse(dismissed)
        scrollToChip("addCategory").performClick()
        rule.onNodeWithTag("categoryName").performScrollTo().performTextInput("Canteen")
        rule.onNodeWithTag("categorySave").assertIsEnabled().performClick()
        waitFor(hasText("Canteen") and isSelected())
        rule.onNodeWithText("Lunch").assertExists()
        rule.onNodeWithText("125").assertExists()
        rule.onNodeWithText("Office").assertExists()
        assertFalse(dismissed)
        assertTrue(runBlocking { db.transactionDao().getAll().first().isEmpty() })
        rule.onNodeWithTag("entrySave").assertIsEnabled().performClick()
        rule.waitUntil(6000) { runBlocking { db.transactionDao().getAll().first().isNotEmpty() } }
        val tx = runBlocking { db.transactionDao().getAll().first().single() }
        assertEquals("Canteen", tx.category)
        assertEquals("New bank", runBlocking { db.accountDao().getById(tx.accountId)!!.name })
        assertEquals(-125.0, runBlocking { db.accountDao().getById(tx.accountId)!!.balance }, 0.0)
    }

    @Test fun backFromSetupKeepsDraftAndBothChipsAlign() {
        runBlocking { db.accountDao().insert(bank) }
        editor(MainViewModel(app))
        fill()
        waitFor(hasText("SBI"))
        val chip = scrollToChip("addAccount")
        val bankChip = rule.onNodeWithText("SBI").getUnclippedBoundsInRoot()
        val addChip = chip.getUnclippedBoundsInRoot()
        assertEquals(bankChip.top, addChip.top)
        assertEquals(bankChip.bottom, addChip.bottom)
        chip.performClick()
        rule.onAllNodesWithContentDescription(app.getString(R.string.ui_back)).onLast().performClick()
        scrollToChip("addCategory").performClick()
        rule.onAllNodesWithContentDescription(app.getString(R.string.ui_back)).onLast().performClick()
        assertFalse(dismissed)
        rule.onNodeWithText("Lunch").assertExists()
        rule.onNodeWithText("SBI").assertIsSelected()
        rule.onNodeWithTag("entrySave").assertIsDisplayed()
    }

    @Test fun secondAccountFillsTransferDestination() {
        runBlocking { db.accountDao().insert(bank) }
        editor(MainViewModel(app), "transfer")
        fill()
        waitFor(hasText("SBI") and isSelected())
        scrollToChip("addDestination").performClick()
        rule.onNodeWithText(app.getString(R.string.ui_account_name)).performScrollTo().performTextInput("Cash box")
        rule.onNodeWithTag("accountSave").performClick()
        waitFor(hasText("Cash box") and isSelected())
        rule.onNodeWithText("SBI").assertIsSelected()
        rule.onNodeWithTag("entrySave").performClick()
        rule.waitUntil(6000) { runBlocking { db.transactionDao().getAll().first().size == 2 } }
        assertEquals(875.0, runBlocking { db.accountDao().getById("a")!!.balance }, 0.0)
    }

    @Test fun templateCreationIsSeparateFromSavingMoney() {
        runBlocking { db.accountDao().insert(bank) }
        editor(MainViewModel(app))
        waitFor(hasText("SBI") and isSelected())
        waitFor(hasText("Food"))
        rule.onNodeWithText("Food").performScrollTo().performClick()
        fill()
        rule.onNodeWithContentDescription("Templates").performClick()
        rule.onNodeWithText("Save as template").performClick()
        rule.onAllNodesWithTag("entrySave").onLast().assertIsEnabled().performClick()
        rule.waitUntil(6000) { runBlocking { db.templateDao().getAll().first().isNotEmpty() } }
        val saved = runBlocking { db.templateDao().getAll().first().single() }
        assertEquals("Lunch", saved.name)
        assertEquals("Office", saved.note)
        assertEquals(125.0, saved.amount!!, 0.0)
        assertEquals("a", saved.accountId)
        assertEquals(saved, TransactionTemplate.fromJson(saved.toJson()))
        assertTrue(runBlocking { db.transactionDao().getAll().first().isEmpty() })
        assertEquals(1000.0, runBlocking { db.accountDao().getById("a")!!.balance }, 0.0)
    }

    @Test fun templateWithDeletedAccountNeedsExplicitReplacement() {
        val template = TransactionTemplate(name = "Metro", type = "expense", amount = 50.0,
            categoryId = "2", accountId = "missing")
        runBlocking {
            db.accountDao().insert(bank)
            db.templateDao().save(template)
        }
        editor(MainViewModel(app))
        waitFor(hasText("SBI") and isSelected())
        waitFor(hasText("Metro"))
        rule.onNodeWithText("Metro").performClick()
        rule.onNodeWithTag("entrySave").assertIsNotEnabled()
        rule.onNodeWithText("SBI").performScrollTo().performClick()
        waitFor(hasText("Travel") and isSelected())
        rule.onNodeWithTag("entrySave").assertIsEnabled()
        assertTrue(runBlocking { db.transactionDao().getAll().first().isEmpty() })
    }

    @Test fun templateReplacementNeedsConfirmationAndExplicitSave() {
        val template = TransactionTemplate(name = "Monthly transfer", type = "transfer",
            accountId = "a", destinationId = "b", amount = 200.0)
        runBlocking {
            db.accountDao().insert(bank)
            db.accountDao().insert(bank.copy(id = "b", name = "Cash"))
            db.templateDao().save(template)
        }
        editor(MainViewModel(app))
        waitFor(hasText("Monthly transfer"))
        fill()
        rule.onNodeWithText("Monthly transfer").performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.ui_cancel)).performClick()
        rule.onNodeWithText("Lunch").assertExists()
        rule.onNodeWithText("Monthly transfer").performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.draft_use_template)).performClick()
        rule.onNodeWithText("Transfer").assertIsSelected()
        rule.onNodeWithText("200").assertExists()
        // Room can deliver templates before accounts, even when both rows were inserted first.
        waitForEditResult {
            rule.onAllNodes(hasText("Cash") and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNode(hasText("Cash") and isSelected()).assertExists()
        rule.onNode(hasText("SBI") and isSelected()).assertExists()
        assertTrue(runBlocking { db.transactionDao().getAll().first().isEmpty() })
        rule.onNodeWithTag("entrySave").performClick()
        rule.waitUntil(6000) { runBlocking { db.transactionDao().getAll().first().size == 2 } }
        assertEquals(800.0, runBlocking { db.accountDao().getById("a")!!.balance }, 0.0)
        assertEquals(1200.0, runBlocking { db.accountDao().getById("b")!!.balance }, 0.0)
    }

    @Test fun transferTemplateKeepsBothIdsWhenAccountsArriveLater() {
        val template = TransactionTemplate(name = "Later transfer", type = "transfer",
            accountId = "a", destinationId = "b", amount = 200.0)
        runBlocking { db.templateDao().save(template) }
        val accounts = androidx.compose.runtime.mutableStateOf(emptyList<Account>())
        val vm = MainViewModel(app)
        rule.setContent {
            VaultTheme {
                AddTransactionDialog(vm, accounts.value, onDismiss = {},
                    onAdd = { _,_,_,_,_,_,_,_,_,_,_,_,_, _ -> fail("A template must never save automatically") })
            }
        }
        waitFor(hasText("Later transfer"))
        rule.onNodeWithText("Later transfer").performScrollTo().performClick()
        rule.onNodeWithText("Transfer").assertIsSelected()
        rule.onNodeWithTag("entrySave").assertIsNotEnabled()
        // Put the destination first to catch accidental first-account defaults.
        rule.runOnIdle { accounts.value = listOf(bank.copy(id = "b", name = "Cash"), bank) }
        rule.onNode(hasText("SBI") and isSelected()).assertExists()
        rule.onNode(hasText("Cash") and isSelected()).assertExists()
        rule.onNodeWithTag("entrySave").assertIsEnabled()
    }

    @Test fun dateAndTimeConfirmActionsAreVisible() {
        editor(MainViewModel(app))
        for (field in listOf(R.string.screen_date, R.string.draft_time)) {
            rule.onNodeWithText(app.getString(field)).performScrollTo().performClick()
            rule.mainClock.advanceTimeBy(800)
            rule.onNodeWithText(app.getString(R.string.ui_done)).assertIsDisplayed().performClick()
            rule.onNodeWithTag("entrySave").assertIsDisplayed()
        }
    }
}
