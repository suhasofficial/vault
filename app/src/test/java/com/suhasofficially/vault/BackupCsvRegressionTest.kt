package com.suhasofficially.vault

import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.data.*
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.BackupHistoryScreen
import com.suhasofficially.vault.ui.theme.CsvReviewDialog
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "en-rIN-w360dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackupCsvRegressionTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val bank = Account("bank", "Everyday", "Savings", 1000.0, "wallet", "#305430")
    private val lunch = VaultTransaction("lunch", "Lunch \"team\"", " line 1, tea\r\n# line 2\n\"OK\" ",
        100.0, "expense", "Food", bank.id, "1700000000000")
    private val refund = lunch.copy(id = "refund", type = "income", amount = 40.0,
        name = "Refund", refundOfTransactionId = lunch.id)
    private val v1 = "# VAULT_APP_TRANSACTIONS_CSV_V1\r\nDate,Title,Description,Amount,Type,Category,Account\r\n"

    private fun csv(vararg rows: VaultTransaction, wallets: List<Account> = listOf(bank)): ByteArray =
        ByteArrayOutputStream().apply { writeVaultCsv(this, rows.toList(), wallets) }.toByteArray()

    private fun restore(vm: MainViewModel, file: File) {
        vm.restoreData(Uri.fromFile(file), app)
        rule.waitUntil(10000) {
            shadowOf(Looper.getMainLooper()).idle()
            !vm.restoreInProgress.value
        }
    }

    @Test fun olderSnapshotReplacesNewerRowsAndHistoryCanRecoverThemWithoutFolderAccess() {
        val vm = MainViewModel(app)
        val first = File(app.cacheDir, "initial.vault")
        val later = lunch.copy(amount = 200.0)
        runBlocking {
            db.accountDao().insert(bank)
            first.outputStream().use { vm.writeZipBackupToStream(it, app) }
            LedgerWriter(db).post(later)
            db.budgetDao().insert(Budget("new", "Food", 500.0))
            db.accountDao().insert(bank.copy(id = "later"))
            assertEquals(800.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
        }
        restore(vm, first)
        runBlocking {
            assertEquals(bank.balance, db.accountDao().getById(bank.id)!!.balance, 0.0)
            assertNull(db.accountDao().getById("later"))
            assertTrue(db.transactionDao().getAll().first().isEmpty())
            assertNull(db.budgetDao().getByCategory("Food"))
        }
        ZipFile(app.beforeRestore).use { assertNotNull(it.getEntry("backup_data.json")) }
        rule.setContent { VaultTheme { BackupHistoryScreen(vm) {} } }
        val recoveryLabel = app.getString(R.string.snapshot_previous)
        rule.waitUntil(8000) { rule.onAllNodesWithText(recoveryLabel).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(recoveryLabel).assertIsDisplayed()
        rule.onNodeWithText(app.getString(R.string.ui_restore)).performClick()
        rule.onNodeWithTag("reviewBackup").performClick()
        rule.waitUntil(8000) { rule.onAllNodesWithTag("confirmRestore").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(app.getString(R.string.snapshot_warning)).assertExists()
        rule.onNodeWithTag("confirmRestore").performClick()
        rule.waitUntil(10000) {
            shadowOf(Looper.getMainLooper()).idle()
            !vm.restoreInProgress.value
        }
        runBlocking {
            assertEquals(800.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
            assertEquals(later, db.transactionDao().getById(later.id))
            assertNotNull(db.budgetDao().getByCategory("Food"))
        }
    }

    @Test fun brokenAndIncompleteBackupsLeaveTheWholeLedgerIntact() {
        val vm = MainViewModel(app)
        val file = File(app.cacheDir, "broken.json")
        val good = runBlocking {
            db.accountDao().insert(bank)
            LedgerWriter(db).post(lunch)
            vm.getBackupData()
        }
        val bad = listOf(
            JSONObject(good).apply { remove("loans") },
            JSONObject(good).apply { getJSONArray("accounts").put(getJSONArray("accounts").getJSONObject(0)) },
            JSONObject(good).apply { getJSONArray("transactions").getJSONObject(0).put("accountId", "other") },
            // Fails in fromJson after the account and transaction inserts, exercising rollback.
            JSONObject(good).apply {
                getJSONArray("accounts").getJSONObject(0).put("balance", 32.0)
                put("transactions", JSONArray())
                put("templates", JSONArray().put(JSONObject().put("id", "missing-name")))
            }
        )
        for (invalid in bad) {
            file.writeText(invalid.toString())
            restore(vm, file)
            runBlocking {
                assertEquals(900.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
                assertEquals(lunch, db.transactionDao().getById(lunch.id))
            }
        }
    }

    @Test fun quoteNewlineAndRefundSurviveEvenWhenRefundComesFirst() = runBlocking {
        db.accountDao().insert(bank)
        val data = csv(refund, lunch)
        val review = db.reviewCsv(data.inputStream())
        assertTrue(review.issues.toString(), review.issues.isEmpty())
        assertEquals(2, db.commitCsv(review))
        val rows = db.transactionDao().getAll().first()
        val purchase = rows.single { it.type == "expense" }
        assertEquals(lunch.name, purchase.name)
        assertEquals(lunch.description, purchase.description)
        assertEquals(purchase.id, rows.single { it.type == "income" }.refundOfTransactionId)
        val report = rows.mapNotNull { it.reportEntry() }
        assertEquals(60.0, report.filter { it.type == "expense" }.sumOf { it.amount }, 0.0)
        assertEquals(0.0, report.filter { it.type == "income" }.sumOf { it.amount }, 0.0)
        assertEquals(bank.balance, db.accountDao().getById(bank.id)!!.balance, 0.0)
        assertEquals(2, db.reviewCsv(data.inputStream()).issues.count { it.reason == R.string.csv_duplicate })
        assertTrue(db.reviewCsv(csv(*rows.toTypedArray()).inputStream()).rows.isEmpty())
    }

    @Test fun existingPurchaseCanReceiveOneRefundButOrphansAndOverpaymentsAreRejected() = runBlocking {
        db.accountDao().insert(bank)
        assertEquals(R.string.csv_bad_refund, db.reviewCsv(csv(refund).inputStream()).issues.single().reason)
        LedgerWriter(db).post(lunch)
        val review = db.reviewCsv(csv(lunch, refund, refund.copy(id = "too much", amount = 61.0)).inputStream())
        assertEquals(listOf(R.string.csv_duplicate, R.string.csv_bad_refund), review.issues.map { it.reason })
        assertEquals(lunch.id, review.rows.single().refundOfTransactionId)
        assertEquals(1, db.commitCsv(review))
        assertEquals(900.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
    }

    @Test fun reviewShowsArchivedAndMalformedLinesBeforeImportingTheValidRow() {
        val input = v1 + "1700000000000,Tea,,125,expense,Food,Everyday\r\n" +
            "1700000000001,Train,,50,expense,Travel,Old\r\n" +
            "bad,Book,,50,expense,Books,Everyday\r\n" +
            "1700000000003,Bag,,-40,expense,Clothes,Everyday\r\n" +
            "1700000000004,Bag,,40,expense,Clothes,Missing\r\n" +
            "1700000000005,\"Unclosed"
        val review = runBlocking {
            db.accountDao().insert(bank)
            db.accountDao().insert(bank.copy(id = "old", name = "Old", isArchived = true))
            db.reviewCsv(input.byteInputStream())
        }
        assertEquals(listOf(4, 5, 6, 7, 8), review.issues.map { it.line })
        assertEquals(listOf(R.string.csv_archived, R.string.csv_bad_date, R.string.csv_bad_amount,
            R.string.csv_no_wallet, R.string.csv_bad_columns), review.issues.map { it.reason })
        assertTrue(runBlocking { db.transactionDao().getAll().first().isEmpty() })
        var chosen: CsvReview? = null
        rule.setContent { VaultTheme { CsvReviewDialog(review, {}) { chosen = it } } }
        rule.onNodeWithText(app.getString(R.string.csv_summary, 1, 5)).assertIsDisplayed()
        rule.onNodeWithTag("csvConfirm").assertIsDisplayed().performClick()
        assertEquals(1, runBlocking { db.commitCsv(requireNotNull(chosen)) })
        assertEquals("Tea", runBlocking { db.transactionDao().getAll().first().single().name })
    }

    @Test fun reExportDoesNotTreatOldPrincipalMetadataAsACsvDeduction() = runBlocking {
        db.accountDao().insert(bank)
        val legacy = lunch.copy(amount = 99.0, historyOnly = true, principalPaid = 12.5, recurringId = "r")
        assertEquals(99.0, legacy.spending, 0.0)
        val review = db.reviewCsv(csv(legacy).inputStream())
        assertEquals(99.0, review.rows.single().spending, 0.0)
        db.transactionDao().insert(legacy)
        val v1Row = "1700000000000,Tea,,125,expense,Food,Everyday"
        db.transactionDao().insert(legacy.copy(id = "random", name = "Tea", description = "", amount = 125.0))
        assertEquals(R.string.csv_duplicate, db.reviewCsv((v1 + v1Row).byteInputStream()).issues.single().reason)
    }

    @Test fun legacyRetryAndConcurrentSaveDoNotDoublePostOrCollapseTwoRealRows() = runBlocking {
        db.accountDao().insert(bank)
        val line = "1700000000000,Tea,,125,expense,Food,Everyday\n"
        val text = "\uFEFF" + v1 + line + line
        val review = db.reviewCsv(text.byteInputStream())
        assertEquals(2, review.rows.size)
        val counts = List(2) { async(Dispatchers.IO) { db.commitCsv(review) } }.awaitAll()
        assertEquals(listOf(0, 2), counts.sorted())
        assertTrue(db.reviewCsv(text.byteInputStream()).rows.isEmpty())
        assertEquals(250.0, db.transactionDao().getAll().first().sumOf { it.amount }, 0.0)
        assertEquals(bank, db.accountDao().getById(bank.id))
    }

    @Test fun archiveAfterReviewAbortsWithoutPartialInsert() = runBlocking {
        db.accountDao().insert(bank)
        val review = db.reviewCsv(csv(lunch).inputStream())
        db.accountDao().update(bank.copy(isArchived = true))
        assertTrue(runCatching { db.commitCsv(review) }.isFailure)
        assertTrue(db.transactionDao().getAll().first().isEmpty())
    }

    @Test fun nullWriteAndCloseFailuresCannotReturnExportSuccess() {
        val failedWrite = object : OutputStream() {
            override fun write(value: Int) { throw IOException() }
        }
        val failedClose = object : ByteArrayOutputStream() {
            override fun close() { throw IOException() }
        }
        for (out in listOf(null, failedWrite, failedClose)) {
            assertTrue(runCatching { writeVaultCsv(out, listOf(lunch), listOf(bank)) }.isFailure)
        }
    }

    @Test fun csvProviderClosingWithAnErrorNeverShowsSuccess() {
        val vm = MainViewModel(app)
        val document = Uri.parse("content://synthetic.document/broken.csv")
        val stream = object : ByteArrayOutputStream() {
            override fun close() { throw IOException("No space") }
        }
        shadowOf(app.contentResolver).registerOutputStreamSupplier(document) { stream }
        vm.exportToCsv(document, app)
        rule.waitUntil(6000) {
            shadowOf(Looper.getMainLooper()).idle()
            org.robolectric.shadows.ShadowToast.getTextOfLatestToast() == app.getString(R.string.csv_write_failed)
        }
        assertTrue(stream.size() > 0)
        assertFalse(org.robolectric.shadows.ShadowToast.showedToast(app.getString(R.string.ui_csv_exported)))
    }

    @Test fun importedHistoryDoesNotTurnTransferDebtAndLoanPrincipalIntoSpending() = runBlocking {
        db.accountDao().insert(bank)
        val rows = listOf(
            lunch.copy(id = "debit", pairId = "move"),
            lunch.copy(id = "credit", pairId = "move", type = "income"),
            lunch.copy(id = "borrowed", type = "income", debtId = "debt"),
            lunch.copy(id = "instalment", amount = 550.0, loanId = "loan", principalPaid = 500.0),
            lunch.copy(id = "dinner", amount = 1200.0, sharedAmount = 900.0)
        )
        val parsed = db.reviewCsv(csv(*rows.toTypedArray()).inputStream())
        assertEquals(5, db.commitCsv(parsed))
        val posted = db.transactionDao().getAll().first()
        assertEquals(350.0, posted.sumOf { it.spending }, 0.0)
        assertTrue(posted.mapNotNull { it.reportEntry() }.none { it.type == "income" })
        assertEquals(bank, db.accountDao().getById(bank.id))
    }

    @Test fun priorLedgerReceiptsAreInRecoveryOnlyAndCanBeRestored() {
        val vm = MainViewModel(app)
        val initial = File(app.cacheDir, "before-receipt.vault")
        val after = File(app.cacheDir, "after-restore.vault")
        val receipt = File(app.filesDir, "receipts/demo.jpg")
        receipt.parentFile!!.mkdirs()
        runBlocking {
            db.accountDao().insert(bank)
            initial.outputStream().use { vm.writeZipBackupToStream(it, app) }
            receipt.writeText("example")
            LedgerWriter(db).post(lunch.copy(receiptImagePath = receipt.absolutePath))
        }
        restore(vm, initial)
        runBlocking { after.outputStream().use { vm.writeZipBackupToStream(it, app) } }
        ZipFile(after).use { assertNull(it.getEntry("receipts/demo.jpg")) }
        ZipFile(app.beforeRestore).use { assertNotNull(it.getEntry("receipts/demo.jpg")) }
        restore(vm, app.beforeRestore)
        val recovered = runBlocking { db.transactionDao().getById(lunch.id)!! }
        assertEquals("example", File(requireNotNull(recovered.receiptImagePath)).readText())
    }

    @Test fun exactWalletKeysSeparateSameNamesAndSurviveRenamesAndRetry() = runBlocking {
        val one = bank.copy(name = "Cash")
        val two = bank.copy(id = "second", name = " cash ")
        db.accountDao().insert(one)
        db.accountDao().insert(two.copy(name = "Cash"))
        val file = csv(lunch, lunch.copy(id = "tea", accountId = two.id), wallets = listOf(one, two))
        assertTrue(file.decodeToString().contains("WalletKey"))
        val review = db.reviewCsv(file.inputStream())
        assertEquals(listOf(one.id, two.id), review.rows.map { it.accountId })
        assertTrue(review.sources.none { it.needsChoice })
        assertEquals(2, db.commitCsv(review))
        db.accountDao().update(one.copy(name = "Purse"))
        assertEquals(2, db.reviewCsv(file.inputStream()).duplicates)
        assertEquals(2, db.transactionDao().getAll().first().size)
    }

    @Test fun mapTwoCashWalletsIntoNewLedgerAndRetryAfterRestart() = runBlocking {
        val one = bank.copy(name = "Cash")
        val two = bank.copy(id = "second", name = "Cash")
        val a = one.copy(id = "local1")
        val b = two.copy(id = "local2", name = " cash ")
        db.accountDao().insert(a)
        db.accountDao().insert(b)
        val file = File(app.cacheDir, "cash.csv")
        file.writeBytes(csv(lunch, lunch.copy(id = "tea", accountId = two.id), wallets = listOf(one, two)))
        val uri = Uri.fromFile(file)
        val vm = MainViewModel(app)
        val initial = vm.reviewImport(uri)
        assertEquals(2, initial.issues.count { it.reason == R.string.csv_no_wallet })
        val (first, second) = initial.sources
        val half = vm.mapWallet(initial, first.source, a.id)
        assertEquals(1, half.rows.size)
        assertTrue(runCatching { vm.mapWallet(half, second.source, a.id) }.isFailure)
        val ready = vm.mapWallet(half, second.source, b.id)
        val reopened = MainViewModel(app).reviewImport(uri)
        assertEquals(ready.sources, reopened.sources)
        assertEquals(listOf(a.id, b.id), reopened.rows.map { it.accountId })
        assertTrue(db.transactionDao().getAll().first().isEmpty())
        assertEquals(2, db.commitCsv(reopened))
        assertEquals(2, vm.reviewImport(uri).duplicates)
        assertEquals(0, db.commitCsv(ready))
        assertEquals(a, db.accountDao().getById(a.id))
        db.accountDao().update(b.copy(isArchived = true))
        assertNull(vm.reviewImport(uri).sources.last().target)
    }

    @Test fun v2AndV1AmbiguousNamesCanBeMappedWithoutCombiningRows() = runBlocking {
        db.accountDao().insert(bank)
        val other = bank.copy(id = "other")
        db.accountDao().insert(other)
        val v2 = csv(lunch.copy(name = "Tea", description = "")).decodeToString()
            .trimEnd().lines().mapIndexed { index, line ->
                if (index == 0) line.replace("_V3", "_V2") else line.substringBeforeLast(',')
            }.joinToString("\n")
        val old = db.reviewCsv(v2.byteInputStream())
        assertEquals(R.string.csv_no_wallet, old.issues.single().reason)
        val mapped = db.reviewCsv(old.input, mapOf(old.sources.single().source to other.id))
        assertEquals(1, db.commitCsv(mapped))
        val text = v1 + "1700000000000,Coffee,,25,expense,Food,Everyday\n".repeat(2)
        val legacy = db.reviewCsv(text.byteInputStream())
        val assigned = db.reviewCsv(legacy.input, legacy.sources.map { it.source }.zip(listOf(bank.id, other.id)).toMap())
        assertEquals(listOf(bank.id, other.id), assigned.rows.map { it.accountId })
        assertEquals(2, db.commitCsv(assigned))
    }

    @Test fun reviewWalletPickerEnablesImportOnlyAfterUserChooses() {
        val file = v1 + "1700000000000,Coffee,,25,expense,Food,Everyday"
        val review = runBlocking {
            db.accountDao().insert(bank)
            db.accountDao().insert(bank.copy(id = "two"))
            db.reviewCsv(file.byteInputStream())
        }
        val current = androidx.compose.runtime.mutableStateOf(review)
        var accepted: CsvReview? = null
        rule.setContent {
            VaultTheme {
                CsvReviewDialog(current.value, {}, onMap = { source, target ->
                    current.value = runBlocking { db.reviewCsv(review.input, mapOf(source to requireNotNull(target))) }
                }) { accepted = it }
            }
        }
        rule.onNodeWithTag("csvConfirm").assertDoesNotExist()
        rule.onNodeWithTag("mapWallet-3").performScrollTo().performClick()
        val target = review.wallets.last()
        rule.onNodeWithTag("csvTarget-${target.code}").performClick()
        rule.onNodeWithTag("csvConfirm").performClick()
        assertEquals(target.id, accepted!!.rows.single().accountId)
        assertTrue(runBlocking { db.transactionDao().getAll().first().isEmpty() })
    }

    @Test fun emptyJsonShowsIntactLedgerErrorBeforeAnyReplacement() {
        val file = File(app.cacheDir, "empty.json").apply { writeText("{}") }
        val vm = MainViewModel(app)
        runBlocking {
            db.accountDao().insert(bank)
            LedgerWriter(db).post(lunch)
        }
        restore(vm, file)
        val message = app.getString(R.string.snapshot_invalid)
        assertEquals(message, org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        assertEquals(R.string.snapshot_partial, restoreProblem(java.io.IOException(), committed = true))
        rule.setContent {
            VaultTheme {
                com.suhasofficially.vault.ui.theme.RestoreConfirmation(Uri.fromFile(file), {}) {
                    fail("Invalid backup reached the restore action")
                }
            }
        }
        rule.onNodeWithTag("reviewBackup").performClick()
        rule.waitUntil(8000) { rule.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("confirmRestore").assertDoesNotExist()
        assertEquals(lunch, runBlocking { db.transactionDao().getById(lunch.id) })
        assertEquals(900.0, runBlocking { db.accountDao().getById(bank.id)!!.balance }, 0.0)
    }
}
