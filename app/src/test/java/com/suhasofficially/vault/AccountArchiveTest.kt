package com.suhasofficially.vault

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import com.suhasofficially.vault.data.*
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.*
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "w360dp-h740dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AccountArchiveTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val sbi = Account("sbi", "SBI", "Savings", 1000.25, "bank", "#356298")
    private val other = sbi.copy(id = "other", name = "Cash", balance = 25.0)
    private val today = LocalDate.now()
    private fun expense(id: String) = VaultTransaction(id, "Tea", "", 2.0, "expense",
        "Food", sbi.id, "1704000000000")
    private fun recurring(id: String) = RecurringTransaction(id, "Mobile", 50.0, "expense",
        "Bills", sbi.id, "monthly", 1, 2, today.plusDays(2).toString(), "", true)

    private fun waitForTag(tag: String) {
        rule.waitUntil(8000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private suspend fun fixture() {
        val ledger = LedgerWriter(db)
        db.accountDao().insert(sbi)
        db.accountDao().insert(other)
        repeat(41) { ledger.post(expense("tea-" + it)) }
        ledger.post(expense("move").copy(type = "transfer", amount = 100.0), other.id)
        db.savingsGoalDao().insert(SavingsGoal("holiday", "Holiday", "target", 500.0, 50.0,
            "", sbi.id, "", false, "1704000000000"))
        db.billDao().insertBill(Bill("bill", "Electricity", "", 80.0, "Bills", 5, "09:00", false,
            true, "", firstDue = today.plusDays(1).toString()))
        db.recurringTransactionDao().insert(recurring("out"))
        db.recurringTransactionDao().insert(recurring("in").copy(accountId = other.id,
            type = "transfer", destinationId = sbi.id))
        db.recurringTransactionDao().insert(recurring("unrelated").copy(accountId = other.id))
    }

    @Test fun sbiKeeps42EntriesBothTransferLegsAndNetWorthAfterRestore() = runBlocking {
        fixture()
        val vm = MainViewModel(app)
        val writer = LedgerWriter(db)
        val before = db.transactionDao().getAll().first().associateBy { it.id }
        val total = db.accountDao().getAll().first().sumOf { it.balance }
        val impact = vm.accountImpact(sbi.id)
        assertEquals(42, impact.links.entries)
        assertEquals(1, impact.links.transfers)
        assertEquals(1, impact.links.goals)
        assertEquals(0, impact.links.trashed)
        assertEquals(listOf("in", "out"), impact.activeRules)
        assertFalse(impact.canDelete)
        assertTrue(runCatching { vm.archiveAccount(impact, false, true) }.isFailure)
        assertTrue(runCatching { vm.archiveAccount(impact, true, false) }.isFailure)
        assertEquals(impact, vm.accountImpact(sbi.id))
        vm.archiveAccount(impact, true, true)
        assertTrue(runCatching { vm.archiveAccount(impact, true, true) }.isFailure)
        val after = vm.accountImpact(sbi.id)
        assertTrue(after.account.isArchived)
        assertEquals(impact.account.balance, after.account.balance, 0.0)
        assertEquals(total, db.accountDao().getAll().first().sumOf { it.balance }, 0.0)
        assertEquals(listOf("unrelated"), db.recurringTransactionDao().getAllActive().first().map { it.id })
        assertFalse(writer.runOne("in", today.plusMonths(1), ZoneId.systemDefault(), true))
        assertTrue(runCatching { writer.post(expense("new")) }.isFailure)
        assertTrue(runCatching { writer.post(expense("into").copy(type = "transfer", accountId = other.id), sbi.id) }.isFailure)
        assertTrue(runCatching { writer.change("move:in", null) }.isFailure)
        assertTrue(runCatching { db.accountDao().delete(after.account) }.isFailure)
        assertEquals(before, db.transactionDao().getAll().first().associateBy { it.id })
        assertEquals(sbi.id, db.savingsGoalDao().getById("holiday")!!.linkedAccountId)
        assertFalse(db.billDao().getAllBills().first().single().isPaid)
        vm.restoreAccount(after)
        assertEquals(impact.account, db.accountDao().getById(sbi.id))
        assertTrue(vm.accountImpact(sbi.id).activeRules.isEmpty())
        assertEquals(before, db.transactionDao().getAll().first().associateBy { it.id })
        assertEquals(82.0, before.values.sumOf { it.spending }, 0.0)
    }

    @Test fun stalePreviewCannotPauseNewRulesOrDeleteAChangedWallet() = runBlocking {
        val vm = MainViewModel(app)
        db.accountDao().insert(sbi.copy(balance = 0.0))
        val review = vm.accountImpact(sbi.id)
        val file = File(app.cacheDir, "recovery.vault")
        val proof = vm.saveRecovery(review, Uri.fromFile(file))
        db.recurringTransactionDao().insert(recurring("new"))
        assertTrue(runCatching { vm.archiveAccount(review, true, true) }.exceptionOrNull() is AccountChanged)
        assertTrue(runCatching { vm.deleteAccount(proof) }.exceptionOrNull() is AccountChanged)
        assertTrue(db.recurringTransactionDao().getById("new")!!.isActive)
        assertEquals(review.account, db.accountDao().getById(sbi.id))
        val blocked = vm.accountImpact(sbi.id)
        assertFalse(blocked.canDelete)
        assertTrue(runCatching { vm.saveRecovery(blocked, Uri.fromFile(file)) }.isFailure)
    }

    @Test fun corruptedBackupBlocksDeletionAndVerifiedBackupRestoresTheAccount() {
        val vm = MainViewModel(app)
        val file = File(app.cacheDir, "restore.vault")
        val uri = Uri.fromFile(file)
        runBlocking {
            val account = sbi.copy(balance = 0.0, isArchived = true)
            db.accountDao().insert(account)
            val review = vm.accountImpact(sbi.id)
            val first = vm.saveRecovery(review, uri)
            file.writeText("truncated")
            assertTrue(runCatching { vm.deleteAccount(first) }.exceptionOrNull() is RecoveryFailed)
            assertEquals(account, db.accountDao().getById(sbi.id))
            val proof = vm.saveRecovery(review, uri)
            ZipFile(file).use { zip ->
                val data = JSONObject(zip.getInputStream(zip.getEntry("backup_data.json")).bufferedReader().readText())
                assertTrue(data.getJSONArray("accounts").getJSONObject(0).getBoolean("isArchived"))
            }
            vm.deleteAccount(proof)
            assertNull(db.accountDao().getById(sbi.id))
            assertTrue(runCatching { vm.deleteAccount(proof) }.isFailure)
        }
        vm.restoreData(uri, app)
        rule.waitUntil(8000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            !vm.restoreInProgress.value && runBlocking { db.accountDao().getById(sbi.id)?.isArchived == true }
        }
    }

    @Test fun manageAccountsRequiresBothDecisionsThenRestoresInPlace() {
        runBlocking { fixture() }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { ManageWallets(vm) {} } }
        waitForTag("manageWallet-sbi")
        val row = rule.onNodeWithTag("manageWallet-sbi")
        row.performScrollTo().performClick()
        waitForTag("walletConfirm")
        val submit = rule.onNodeWithTag("walletConfirm")
        submit.assertIsNotEnabled()
        rule.onNodeWithText("42").assertExists()
        rule.onNodeWithTag("requestDelete").assertDoesNotExist()
        rule.onNodeWithTag("keepBalance").performScrollTo().performClick()
        submit.assertIsNotEnabled()
        rule.onNodeWithTag("pauseRules").performScrollTo().performClick()
        submit.assertIsEnabled().performClick()
        rule.waitUntil(5000) { runBlocking { db.accountDao().getById("sbi")?.isArchived == true } }
        rule.waitUntil(8000) {
            rule.onAllNodesWithText("Archived").fetchSemanticsNodes().isNotEmpty() &&
                rule.onAllNodesWithTag("walletConfirm").fetchSemanticsNodes().isEmpty()
        }
        row.performScrollTo().performClick()
        waitForTag("walletConfirm")
        submit.assertTextContains("Restore").performClick()
        rule.waitUntil(5000) { runBlocking { db.accountDao().getById("sbi")?.isArchived == false } }
    }

    @Test fun closedAndPausedLinksStillBlockDeletion() = runBlocking {
        val wallet = sbi.copy(balance = 0.0)
        val vm = MainViewModel(app)
        db.accountDao().insert(wallet)
        db.accountDao().insert(other)
        db.loanDao().insert(Loan("loan", "Home", "Private", 50.0, 0.0, 10.0, 0.0, "2026-01-01",
            "2026-06-01", 1, "home", sbi.id, false, ""))
        db.debtDao().insertDebt(Debt("debt", "A", 2.0, "lent", "", "", "", sbi.id, true, ""))
        db.recurringTransactionDao().insert(recurring("paused").copy(type = "transfer",
            accountId = other.id, destinationId = sbi.id, isActive = false))
        vm.saveTemplate(TransactionTemplate(name = "Move", type = "transfer", accountId = other.id, destinationId = sbi.id))
        val impact = vm.accountImpact(sbi.id)
        assertEquals(1, impact.links.loans)
        assertEquals(1, impact.links.debts)
        assertEquals(1, impact.links.schedules)
        assertEquals(1, impact.links.templates)
        assertTrue(impact.activeRules.isEmpty())
        assertFalse(impact.canDelete)
        assertTrue(runCatching { vm.saveRecovery(impact, Uri.fromFile(File(app.cacheDir, "blocked"))) }.isFailure)
    }

    @Test fun releaseMetadataUpgradesBuildSevenOnlyWithMatchingIdentity() {
        val version = BuildConfig.VERSION_NAME
        val code = BuildConfig.VERSION_CODE.toLong()
        val tag = "v" + version
        val name = "Vault-" + version + ".apk"
        val json = JSONObject().put("versionCode", code).put("versionName", version)
            .put("sizeBytes", 125).put("sha256", "c".repeat(64))
            .put("apkUrl", "https://github.com/suhasofficial/Vault-releases/releases/download/$tag/$name")
        val update = requireNotNull(releaseFor(json, 7))
        val signature = setOf(android.content.pm.Signature(byteArrayOf(1, 2, 3)))
        assertTrue(compatibleUpdate(app.packageName, 7L, signature, app.packageName, code, version, signature, update.tag))
        assertFalse(compatibleUpdate(app.packageName, 7L, signature, app.packageName, code, version, emptySet(), update.tag))
        assertNull(releaseFor(json, code.toInt()))
        assertNull(releaseFor(json, code.toInt() + 1))
    }

    @Test fun transferPickerExcludesArchivedWallets() {
        val vm = MainViewModel(app)
        val wallets = listOf(other, sbi.copy(isArchived = true))
        rule.setContent {
            VaultTheme { AddTransactionDialog(vm, wallets, onDismiss = {},
                onAdd = { _,_,_,_,_,_,_,_,_,_,_,_,_, _ -> }) }
        }
        rule.onNodeWithText("Transfer").performClick()
        rule.onNodeWithText("SBI").assertDoesNotExist()
        rule.onNodeWithText("Cash").assertExists()
        rule.onNodeWithTag("entrySave").assertIsNotEnabled()
    }

    @Test fun archivedZeroBalanceCanBeDeletedEvenWithAnUnrelatedBill() {
        val vm = MainViewModel(app)
        val wallet = sbi.copy(balance = 0.1 + 0.2 - 0.3, isArchived = true)
        runBlocking {
            db.accountDao().insert(wallet)
            db.billDao().insertBill(Bill("pending","Rent","",500.0,"Bills",5,"09:00",false,true,"",
                firstDue = today.toString()))
            assertTrue(vm.accountImpact(wallet.id).canDelete)
        }
        val file = File(app.cacheDir,"archived.vault")
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                    input: I, options: ActivityOptionsCompat?) {
                    dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
                }
            }
        }
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                VaultTheme { ManageWallets(vm) {} }
            }
        }
        waitForTag("manageWallet-sbi")
        rule.onNodeWithTag("manageWallet-sbi").performClick()
        waitForTag("requestDelete")
        rule.onNodeWithText(app.resources.getQuantityString(R.plurals.wallet_pending,1,1)).assertDoesNotExist()
        rule.onNodeWithTag("requestDelete").assertIsDisplayed().performClick()
        rule.onNodeWithTag("walletConfirm").assertTextContains("Save recovery backup").performClick()
        rule.waitUntil(10000) { rule.onAllNodesWithText("Delete permanently").fetchSemanticsNodes().size >= 2 }
        rule.onNodeWithTag("walletConfirm").assertTextContains("Delete permanently").performClick()
        rule.waitUntil(8000) { runBlocking { db.accountDao().getById(wallet.id) == null } }
        assertTrue(file.length() > 0)
        assertEquals("pending",runBlocking { db.billDao().getAllBills().first().single().id })
    }

    @Test fun archivedWalletExplainsTrashAndKeepsRecoverableHistory() {
        val vm = MainViewModel(app)
        runBlocking {
            db.accountDao().insert(sbi.copy(balance = 0.01, isArchived = true))
            assertFalse(vm.accountImpact(sbi.id).canDelete)
            db.accountDao().insert(sbi.copy(balance = 0.0, isArchived = true))
            db.transactionDao().insert(expense("recoverable").copy(deletedAt = System.currentTimeMillis()))
            val impact = vm.accountImpact(sbi.id)
            assertEquals(1, impact.links.trashed)
            assertEquals(0, impact.links.entries)
            assertFalse(impact.canDelete)
        }
        rule.setContent { VaultTheme { AccountReview(vm, sbi.id, {}, {}) } }
        waitForTag("requestDelete")
        rule.onNodeWithTag("requestDelete").assertIsDisplayed().performClick()
        rule.onNodeWithTag("deleteBlocked").assertExists()
        rule.onNodeWithText(app.getString(R.string.wallet_trash_block)).assertExists()
        rule.onNodeWithTag("walletConfirm").performClick()
        assertNotNull(runBlocking { db.transactionDao().deleted("recoverable") })
    }

    @Test fun databaseRefusalKeepsEditorOpenWithoutSuccessToast() {
        val vm = MainViewModel(app)
        val wallet = sbi.copy(balance = 0.0)
        runBlocking {
            db.accountDao().insert(wallet)
            db.openHelper.writableDatabase.execSQL("""CREATE TRIGGER reject_delete BEFORE DELETE ON Account
                BEGIN SELECT RAISE(ABORT, 'rejected'); END""")
        }
        val file = File(app.cacheDir, "before.vault")
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                    input: I, options: ActivityOptionsCompat?) {
                    dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
                }
            }
        }
        var exited = false
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                VaultTheme { EditAccountScreen(wallet.id, vm) { exited = true } }
            }
        }
        waitForTag("accountReview")
        rule.onNodeWithTag("accountReview").performClick()
        waitForTag("requestDelete")
        rule.onNodeWithTag("requestDelete").assertIsDisplayed().performClick()
        rule.onNodeWithTag("walletConfirm").assertTextContains("Save recovery backup").performClick()
        rule.waitUntil(8000) { rule.onAllNodesWithText("Delete permanently").fetchSemanticsNodes().size >= 2 }
        rule.onNodeWithTag("walletConfirm").assertTextContains("Delete permanently").performClick()
        rule.waitUntil(8000) { rule.onAllNodesWithTag("walletFailure").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("walletFailure").assertIsDisplayed()
        assertFalse(exited)
        assertNotEquals(app.getString(R.string.wallet_deleted), ShadowToast.getTextOfLatestToast())
        assertEquals(wallet, runBlocking { db.accountDao().getById(wallet.id) })
    }
}
