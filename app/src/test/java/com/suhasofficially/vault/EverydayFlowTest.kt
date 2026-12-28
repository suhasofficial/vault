package com.suhasofficially.vault

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.data.LedgerWriter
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
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "en-rIN-w360dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EverydayFlowTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val bank = Account("a","SBI","Savings",5000.0,"bank","#333333")
    private val purchase = VaultTransaction("p","Lunch","",500.0,"expense","Food","a",System.currentTimeMillis().toString())

    private fun waitForText(id: Int) {
        rule.waitUntil(8000) { rule.onAllNodesWithText(app.getString(id)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun restoreFromProfileAfterReopening() {
        val vm = MainViewModel(app)
        runBlocking { db.accountDao().insert(bank); LedgerWriter(db).post(purchase) }
        vm.deleteTransaction(purchase)
        rule.waitUntil(8000) { runBlocking { db.transactionDao().deleted(purchase.id) != null } }
        val reopened = MainViewModel(app)
        rule.setContent { VaultTheme { androidx.compose.foundation.layout.Column { RecoveryPreference(reopened) } } }
        rule.onNodeWithText(app.getString(R.string.bin_title)).performClick()
        waitForText(R.string.bin_restore)
        rule.onNodeWithText("Lunch",substring=true).assertIsDisplayed()
        rule.onNodeWithText(app.getString(R.string.bin_restore)).performClick()
        waitForText(R.string.bin_empty)
        runBlocking {
            assertEquals(purchase,db.transactionDao().getAll().first().single())
            assertEquals(4500.0,db.accountDao().getById("a")!!.balance,0.0)
        }
    }


    @Test fun paymentsAreVisibleInSettingsAndRestoreOnlyOnce() {
        val vm = MainViewModel(app)
        val dao = db.transactionDao()
        val lender = Debt("d", "Mira", 500.0, "borrowed", purchase.date, "", "", "a", false, "",
            principalAmount = 500.0, remainingAmount = 500.0)
        val loan = Loan("l","Motorbike","Bank",2000.0,2000.0,550.0,8.0,
            "2026-01-01","",15,"Other","a",true,"","borrowed","MANUAL",false)
        val repayment = purchase.copy(id = "debt", name = "Mira payment", amount = 125.0, debtId = "d", category = "Debt")
        val emi = purchase.copy(id = "loan", name = "Bike payment", amount = 550.0, loanId = "l",
            category = "Loan", principalPaid = 500.0)
        runBlocking {
            db.accountDao().insert(bank)
            db.debtDao().insertDebt(lender)
            db.loanDao().insert(loan)
            vm.postPlanPayment(repayment, debt = lender)
            vm.postPlanPayment(emi, loan = loan)
            assertEquals(4325.0, db.accountDao().getById("a")!!.balance, 0.0)
        }
        listOf("debt", "loan").forEach { id -> vm.deleteTransaction(runBlocking { dao.getById(id)!! }) }
        rule.waitUntil(10000) { runBlocking { dao.trash().first().size == 2 } }
        runBlocking {
            assertTrue(dao.getAll().first().isEmpty())
            assertEquals(5000.0, db.accountDao().getById("a")!!.balance, 0.0)
            assertEquals(500.0, db.debtDao().getDebtById("d")!!.remainingAmount, 0.0)
            assertEquals(2000.0, db.loanDao().getById("l")!!.remainingAmount, 0.0)
        }
        val reopened = MainViewModel(app)
        rule.setContent { VaultTheme { androidx.compose.foundation.layout.Column { RecoveryPreference(reopened) } } }
        rule.onNodeWithText(app.getString(R.string.bin_title)).performClick()
        waitForText(R.string.bin_restore)
        listOf("debt", "loan").forEach { id ->
            val item = hasAnyAncestor(hasTestTag("deleted-" + id))
            rule.onNode(hasText(app.getString(R.string.bin_restore)) and item).performScrollTo().performClick()
            rule.waitUntil(8000) { runBlocking { dao.getById(id) != null } }
            rule.waitForIdle()
        }
        waitForText(R.string.bin_empty)
        runBlocking {
            reopened.restoreFromBin("debt")
            reopened.restoreFromBin("loan")
            assertEquals(2, dao.getAll().first().size)
            assertEquals(4325.0, db.accountDao().getById("a")!!.balance, 0.0)
            assertEquals(375.0, db.debtDao().getDebtById("d")!!.remainingAmount, 0.0)
            assertEquals(1500.0, db.loanDao().getById("l")!!.remainingAmount, 0.0)
            assertEquals(50.0, dao.getById("loan")!!.spending, 0.0)
        }
    }

    @Test fun ordinaryIncomeExpenseAndImportedHistoryAppearWhileTheBinIsOpen() {
        val vm = MainViewModel(app)
        val rows = listOf(purchase, purchase.copy(id = "salary", type = "income", name = "Payday"),
            purchase.copy(id = "old", name = "CSV", historyOnly = true))
        runBlocking {
            db.accountDao().insert(bank)
            rows.forEach { LedgerWriter(db).post(it) }
        }
        rule.setContent { VaultTheme { RecycleBin(vm) {} } }
        waitForText(R.string.bin_empty)
        for (row in rows) {
            vm.deleteTransaction(row)
            rule.waitUntil(8000) { rule.onAllNodesWithText(row.name).fetchSemanticsNodes().isNotEmpty() }
        }
        runBlocking {
            assertEquals(3, db.transactionDao().trash().first().size)
            assertEquals(5000.0, db.accountDao().getById("a")!!.balance, 0.0)
            rows.forEach { vm.restoreFromBin(it.id) }
            assertEquals(5000.0, db.accountDao().getById("a")!!.balance, 0.0)
        }
        waitForText(R.string.bin_empty)
    }

    @Test fun laterSettlementPreventsDoubleCollectionAndPreservesTheBin() = runBlocking<Unit> {
        val dao = db.transactionDao()
        val writer = LedgerWriter(db)
        db.accountDao().insert(bank)
        writer.saveDebt(Debt("d","Asha",500.0,"lent",purchase.date,"","","a",false,""),true,false)
        val row = purchase.copy(id = "first", type = "income", debtId = "d", isPassThrough = true)
        writer.post(row)
        writer.recycle(row, 10)
        writer.post(row.copy(id = "second"))
        assertTrue(runCatching { writer.undo(row.id, 20) }.isFailure)
        assertTrue(db.debtDao().getDebtById("d")!!.isSettled)
        assertEquals(5500.0, db.accountDao().getById("a")!!.balance, 0.0)
        assertEquals("first", dao.trash().first().single().id)
    }

    @Test fun refundedAndSavedMoneyReverseWithTheSource() = runBlocking<Unit> {
        val writer = LedgerWriter(db)
        db.accountDao().insert(bank)
        val dao = db.savingsGoalDao()
        val goal = SavingsGoal("target","Trip","plane",500.0,500.0,"","a","",true,purchase.date)
        dao.insert(goal)
        val saving = purchase.copy(id = "saving", linkedGoalId = goal.id)
        val refund = purchase.copy(id = "return", amount = 250.0, type = "income", refundOfTransactionId = purchase.id)
        listOf(purchase, saving, refund).forEach { writer.post(it) }
        writer.recycle(saving, 10)
        writer.recycle(refund, 11)
        assertFalse(dao.getById(goal.id)!!.isCompleted)
        assertEquals(0.0, dao.getById(goal.id)!!.currentAmount, 0.0)
        writer.undo("saving", 12)
        assertEquals(goal, dao.getById(goal.id))
        writer.post(refund.copy(id = "new", amount = 500.0))
        assertTrue(runCatching { writer.undo("return", 13) }.isFailure)
        assertEquals(4500.0, db.accountDao().getById("a")!!.balance, 0.0)
        assertEquals("return", db.transactionDao().trash().first().single().id)
    }

    @Test fun deleteFromAllTransactionsThenRestoreFromSettings() {
        val vm = MainViewModel(app)
        runBlocking { db.accountDao().insert(bank); LedgerWriter(db).post(purchase) }
        val profile = androidx.compose.runtime.mutableStateOf(false)
        rule.setContent {
            VaultTheme {
                if (profile.value) androidx.compose.foundation.layout.Column { RecoveryPreference(vm) }
                else TransactionArchiveScreen(vm)
            }
        }
        rule.waitUntil(10000) { rule.onAllNodesWithText(purchase.name).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(purchase.name).performClick()
        val delete = app.getString(R.string.ui_delete)
        waitForText(R.string.ui_delete)
        rule.onNodeWithText(delete).performClick()
        waitForText(R.string.ui_delete_transaction)
        rule.onAllNodesWithText(delete).onLast().performClick()
        rule.waitUntil(10000) { rule.onAllNodesWithText(purchase.name).fetchSemanticsNodes().isEmpty() }
        rule.runOnIdle { profile.value = true }
        val count = app.resources.getQuantityString(R.plurals.bin_available, 1, 1)
        rule.waitUntil(8000) { rule.onAllNodesWithText(count).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(app.getString(R.string.bin_title)).performClick()
        waitForText(R.string.bin_restore)
        rule.onNodeWithText(purchase.name).assertIsDisplayed()
        rule.onNodeWithText(app.getString(R.string.bin_restore)).performClick()
        waitForText(R.string.bin_empty)
        runBlocking {
            assertEquals(purchase, db.transactionDao().getAll().first().single())
            assertEquals(4500.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
        }
    }

    @Test fun individualCollectionStaysSeparateFromASubsequentlyDeletedSplit() = runBlocking<Unit> {
        val writer = LedgerWriter(db)
        val dao = db.transactionDao()
        val debts = db.debtDao()
        db.accountDao().insert(bank)
        val meal = writer.postSplit(purchase, SplitDraft(500.0, mapOf("Asha" to 20000L), ""))!!
        val share = debts.linkedShares(meal.id).single()
        val paid = purchase.copy(id = "paid", type = "income", amount = 100.0, debtId = share.id)
        writer.post(paid)
        writer.recycle(paid, 10L)
        writer.recycle(meal, 20L, debts.linkedShares(meal.id))
        assertEquals(listOf(meal.id,paid.id), dao.trash().first().map { it.id })
        assertTrue(runCatching { writer.undo(paid.id, 21L) }.isFailure)
        assertEquals(5000.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
        writer.undo(meal.id, 22L)
        assertEquals(paid.id, dao.trash().first().single().id)
        writer.undo(paid.id, 23L)
        assertEquals(4600.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
        assertEquals(100.0, debts.getDebtById(share.id)!!.remainingAmount, 0.0)
    }

    @Test fun editSplitAfterCollectionAndRestoreGroup() = runBlocking<Unit> {
        val writer = LedgerWriter(db)
        val tx = db.transactionDao()
        val debts = db.debtDao()
        db.accountDao().insert(bank)
        db.accountDao().insert(bank.copy(id="b",balance=0.0))
        val saved = writer.postSplit(purchase,SplitDraft(500.0,mapOf("Jo" to 20000L,"Lee" to 5000L),"",phones = mapOf("Jo" to "12345","Lee" to "23456")))!!
        val id = debts.linkedShares(saved.id).first { it.personName == "Jo" }.id
        val collection = purchase.copy(id="partial",type="income",amount=100.0,debtId=id,accountId="b")
        writer.post(collection)
        val shares = debts.linkedShares(saved.id)
        val revised = saved.copy(amount=600.0,name="Lunch for three")
        assertEquals("12345",debts.getDebtById(id)!!.phoneNumber)
        val draft = SplitDraft(600.0, mapOf("Jo" to 30000L,"Lee" to 5000L),"",phones = mapOf("Lee" to "98765"))
        assertTrue(runCatching { writer.editSplit(saved,revised,draft.copy(shares=mapOf("Jo" to 5000L)),shares) }.isFailure)
        assertTrue(runCatching { writer.editSplit(saved,revised,draft.copy(shares=mapOf("Lee" to 5000L)),shares) }.isFailure)
        assertEquals(4500.0,db.accountDao().getById("a")!!.balance,0.0)
        writer.editSplit(saved,revised,draft,shares)
        val edited = tx.getById(saved.id)!!
        assertEquals(250.0,edited.spending,0.0)
        assertEquals(200.0,debts.getDebtById(id)!!.remainingAmount,0.0)
        assertEquals(4400.0,db.accountDao().getById("a")!!.balance,0.0)
        val group = debts.linkedShares(saved.id)
        assertEquals("12345",group.first { it.id == id }.phoneNumber)
        assertEquals("98765",group.first { it.personName == "Lee" }.phoneNumber)
        assertTrue(runCatching { writer.recycle(edited,100L,shares) }.isFailure)
        writer.recycle(edited,100L,group)
        assertEquals(5000.0,db.accountDao().getById("a")!!.balance,0.0)
        assertEquals(0.0,db.accountDao().getById("b")!!.balance,0.0)
        assertNull(debts.getDebtById(id))
        assertTrue(debts.getAllDebts().first().isEmpty())
        assertEquals(2,debts.backupRows(99L).size)
        assertTrue(debts.backupRows(100L).isEmpty())
        assertEquals(edited.id,tx.trash().first().single().id)
        assertTrue(tx.getAll().first().isEmpty())
        assertTrue(tx.desktopRows().isEmpty())
        db.accountDao().setArchived("b",true)
        assertTrue(runCatching { writer.undo(edited.id,101L) }.isFailure)
        assertEquals(5000.0,db.accountDao().getById("a")!!.balance,0.0)
        db.accountDao().setArchived("b",false)
        repeat(2) { writer.undo(edited.id,101L) }
        assertEquals(4400.0,db.accountDao().getById("a")!!.balance,0.0)
        assertEquals(100.0,db.accountDao().getById("b")!!.balance,0.0)
        assertEquals(collection,tx.getById(collection.id))
        assertEquals(group,debts.linkedShares(edited.id))
        writer.recycle(edited,105L,group)
        tx.purge(105L)
        assertTrue(debts.linkedShares(edited.id).isEmpty())
        assertTrue(tx.backupRows(0L).isEmpty())
    }

    @Test fun restoreDeletedSplitWithCollectionFromZip() {
        val vm = MainViewModel(app)
        val writer = LedgerWriter(db)
        val file = java.io.File(app.cacheDir,"deleted-split.zip")
        val now = System.currentTimeMillis()
        val dao = db.transactionDao()
        val debts = db.debtDao()
        runBlocking {
            db.accountDao().insert(bank)
            val saved = writer.postSplit(purchase,SplitDraft(500.0,mapOf("Lee" to 20000L),"",
                phones = mapOf("Lee" to "12345")))!!
            val share = debts.linkedShares(saved.id).single()
            writer.post(purchase.copy(id="partial",type="income",amount=50.0,debtId=share.id))
            writer.recycle(saved,now,debts.linkedShares(saved.id))
            file.outputStream().use { vm.writeZipBackupToStream(it,app) }
            dao.purge(now)
            assertTrue(debts.linkedShares(saved.id).isEmpty())
        }
        vm.restoreData(android.net.Uri.fromFile(file),app)
        rule.waitUntil(8000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            !vm.restoreInProgress.value && runBlocking { dao.deleted(purchase.id) != null }
        }
        runBlocking {
            assertTrue(debts.getAllDebts().first().isEmpty())
            assertEquals(5000.0,db.accountDao().getById(bank.id)!!.balance,0.0)
            writer.undo(purchase.id,now + 1)
            val restored = debts.getAllDebts().first().single()
            assertEquals(150.0,restored.remainingAmount,0.0)
            assertEquals("12345",restored.phoneNumber)
            assertEquals(restored.id,dao.getById("partial")!!.debtId)
            assertEquals(4550.0,db.accountDao().getById(bank.id)!!.balance,0.0)
        }
    }

    @Test fun pickedNumberGoesOnlyToTheSelectedFriendsDebt() {
        val vm = MainViewModel(app)
        val uri = android.net.Uri.parse("content://com.android.contacts/data/phones/15")
        val result = org.robolectric.fakes.RoboCursor().apply {
            setColumnNames(listOf("display_name","data1"))
            setResults(arrayOf(arrayOf<Any>("Dana","+1 202 555 0130")))
        }
        org.robolectric.Shadows.shadowOf(app.contentResolver).setCursor(uri,result)
        val owner = object : androidx.activity.result.ActivityResultRegistryOwner {
            override val activityResultRegistry = object : androidx.activity.result.ActivityResultRegistry() {
                override fun <I,O> onLaunch(requestCode: Int,
                    contract: androidx.activity.result.contract.ActivityResultContract<I,O>,
                    input: I,options: androidx.core.app.ActivityOptionsCompat?) {
                    val request = input as android.content.Intent
                    assertEquals(android.content.Intent.ACTION_PICK,request.action)
                    assertEquals(android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,request.data)
                    dispatchResult(requestCode,android.app.Activity.RESULT_OK,android.content.Intent().setData(uri))
                }
            }
        }
        var draft: SplitDraft? = null
        rule.setContent { VaultTheme {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.activity.compose.LocalActivityResultRegistryOwner provides owner) {
                SplitExpense(vm,purchase,"₹",{}) { draft = it }
            }
        } }
        rule.onNodeWithText(app.getString(R.string.split_title)).performClick()
        rule.onNodeWithTag("friend0").performTextInput("Jo")
        rule.onNodeWithText(app.getString(R.string.split_add_friend)).performScrollTo().performClick()
        rule.onNodeWithTag("splitContact1").performScrollTo().performClick()
        rule.waitUntil(8000) { rule.onAllNodesWithText("+1 202 555 0130").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("splitConfirm").performClick()
        rule.waitUntil(5000) { draft != null }
        runBlocking {
            db.accountDao().insert(bank)
            val tx = LedgerWriter(db).postSplit(purchase,requireNotNull(draft))!!
            val shares = db.debtDao().linkedShares(tx.id)
            assertEquals("+1 202 555 0130",shares.single { it.personName == "Dana" }.phoneNumber)
            assertEquals("",shares.single { it.personName == "Jo" }.phoneNumber)
            assertEquals(4500.0,db.accountDao().getById(bank.id)!!.balance,0.0)
        }
    }

    @Test fun amountAndPercentageShowPayerRemainder() {
        val vm = MainViewModel(app)
        var draft: SplitDraft? = null
        rule.setContent { VaultTheme { SplitExpense(vm,purchase,"₹",{}) { draft = it } } }
        rule.onNodeWithText(app.getString(R.string.split_title)).performClick()
        rule.onNodeWithText(app.getString(R.string.split_custom)).performClick()
        rule.onNodeWithTag("friend0").performTextInput("Lee")
        rule.onNodeWithTag("share0").performTextInput("200")
        rule.onNodeWithText("₹300").assertExists()
        rule.onNodeWithTag("splitConfirm").assertIsEnabled()
        rule.onNodeWithTag("share0").performTextReplacement("501")
        rule.onNodeWithTag("splitConfirm").assertIsNotEnabled()
        rule.onNodeWithText(app.getString(R.string.split_percent)).performClick()
        rule.onNodeWithTag("share0").performTextInput("40")
        rule.onNodeWithText("₹300").assertExists()
        rule.onNodeWithTag("splitConfirm").performClick()
        rule.waitUntil(5000) { draft != null }
        assertEquals(mapOf("Lee" to 20000L),draft!!.shares)
        assertTrue(runBlocking { db.transactionDao().getAll().first().isEmpty() })
    }

    @Test fun editingRecordedSplitUpdatesSameRow() {
        val vm = MainViewModel(app)
        val saved = runBlocking {
            db.accountDao().insert(bank)
            LedgerWriter(db).postSplit(purchase,SplitDraft(500.0,mapOf("Lee" to 20000L),""))!!
        }
        rule.setContent { VaultTheme { EditTransactionDialog(vm,saved) {} } }
        waitForText(R.string.split_edit)
        rule.onNodeWithText(app.getString(R.string.split_edit)).assertIsDisplayed().performClick()
        rule.waitUntil(5000) { rule.onAllNodesWithTag("share0").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("splitContact0").assertIsDisplayed().assertHasClickAction()
        rule.onNodeWithTag("share0").assertTextContains("200").performTextReplacement("250")
        rule.onNodeWithTag("splitConfirm").assertIsDisplayed()
        rule.onNodeWithTag("splitConfirm").performClick()
        rule.onNodeWithTag("entrySave").assertIsEnabled().performClick()
        rule.waitUntil(8000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            runBlocking { db.transactionDao().getById(saved.id)?.sharedAmount == 250.0 }
        }
        runBlocking {
            assertEquals(4500.0,db.accountDao().getById(bank.id)!!.balance,0.0)
            assertEquals(1,db.transactionDao().getAll().first().size)
        }
    }

    @Test fun splitActionsReachableAndDeleteGoesToBin() {
        val vm = MainViewModel(app)
        val saved = runBlocking {
            db.accountDao().insert(bank)
            LedgerWriter(db).postSplit(purchase,SplitDraft(500.0,mapOf("Lee" to 20000L),""))!!
        }
        var deleted = false
        rule.setContent { VaultTheme {
            TransactionDetailBottomSheet(saved,null,bank,currencySymbol = "₹",onDismiss = {},onEdit = {},
                onDelete = { tx, shares, done ->
                    vm.deleteTransaction(tx,shares) { ok -> deleted = ok; done(ok) }
                },viewModel = vm,accounts = listOf(bank))
        } }
        waitForText(R.string.split_outstanding)
        rule.onNodeWithText(app.getString(R.string.ui_edit)).assertIsDisplayed().assertIsEnabled()
        val delete = app.getString(R.string.ui_delete)
        rule.onNodeWithText(delete).assertIsDisplayed().assertIsEnabled().performClick()
        waitForText(R.string.ui_delete_transaction)
        rule.onAllNodesWithText(delete).onLast().performClick()
        rule.waitUntil(8000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            deleted
        }
        assertEquals(purchase.id,runBlocking { db.transactionDao().trash().first().single().id })
        assertEquals(5000.0,runBlocking { db.accountDao().getById(bank.id)!!.balance },0.0)
    }
}

class SplitAllocationTest {
    @Test fun sharesExactlyConserveMinorUnits() {
        assertEquals(listOf(30000L,20000L),allocation(50000,ShareMode.AMOUNT,listOf(20000)).parts)
        assertEquals(listOf(30000L,20000L),allocation(50000,ShareMode.PERCENT,listOf(4000)).parts)
        assertEquals(listOf(0L,51L,50L),allocation(101,ShareMode.PERCENT,listOf(5000,5000)).parts)
        assertEquals(listOf(34L,33L,33L),allocation(100,ShareMode.EQUAL,listOf(0,0)).parts)
        assertEquals(1L,allocation(50000,ShareMode.PERCENT,listOf(9999,2)).excess)
        assertEquals(100L,allocation(50000,ShareMode.AMOUNT,listOf(50100)).excess)
    }
}
