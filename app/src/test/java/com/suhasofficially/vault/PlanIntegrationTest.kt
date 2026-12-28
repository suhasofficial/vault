package com.suhasofficially.vault

import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.data.LedgerWriter
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.*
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class)
class PlanIntegrationTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val wallet = Account("a", "Everyday", "Savings", 5000.0, "bank", "#493985")
    private val debt = Debt("d", "Sam", 500.0, "lent", "1700000000000", "", "", "a", false, "")
    @Test fun migrate39PreservesBalancesAndLegacyTransaction() = verifyUpgrade(39)

    @Test fun upgradeFromProduction41KeepsExistingRecordsAcrossReopen() = verifyUpgrade(41)
    @Test fun upgradeFrom42PreservesLedger() = verifyUpgrade(42)

    @Test fun upgradeFrom43PreservesLedger() = verifyUpgrade(43)

    private fun verifyUpgrade(version: Int) {
        val name = "before-archive-$version.db"
        val file = app.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        val schema = java.io.File("schemas/com.suhasofficially.vault.data.AppDatabase/$version.json")
        val tables = org.json.JSONObject(schema.readText()).getJSONObject("database").getJSONArray("entities")
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            for (i in 0 until tables.length()) {
                val table = tables.getJSONObject(i)
                fun sql(obj: org.json.JSONObject) = obj.getString("createSql")
                    .replace("\${TABLE_NAME}", table.getString("tableName"))
                old.execSQL(sql(table))
                val indices = table.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) old.execSQL(sql(indices.getJSONObject(j)))
            }
            old.execSQL("INSERT INTO Account(id,name,type,balance,icon,color,category) VALUES('a','Cash','Cash',401,'wallet','#FFFFFF','Cash')")
            old.execSQL("INSERT INTO transactions(id,name,description,amount,type,category,accountId,date,isPassThrough) " +
                "VALUES('old','Coffee','',99,'expense','Food','a','1700000000000',0)")
            if (version >= 41) {
                old.execSQL("UPDATE transactions SET sourceIcon='receipt', historyOnly=1, principalPaid=12.5, recurringId='r'")
                old.execSQL("INSERT INTO transaction_templates VALUES ('t','Lunch','expense',20,'a','food','','',1)")
            }
            old.version = version
        }
        val upgraded = androidx.room.Room.databaseBuilder(app, com.suhasofficially.vault.data.AppDatabase::class.java, name)
            .addMigrations(com.suhasofficially.vault.data.AppDatabase.MIGRATION_39_40,
                com.suhasofficially.vault.data.AppDatabase.MIGRATION_40_41,
                com.suhasofficially.vault.data.AppDatabase.MIGRATION_41_42,
                com.suhasofficially.vault.data.AppDatabase.MIGRATION_42_43,
                com.suhasofficially.vault.data.AppDatabase.MIGRATION_43_44).build()
        try {
            runBlocking {
                assertEquals(401.0, upgraded.accountDao().getById("a")!!.balance, 0.0)
                val tx = upgraded.transactionDao().getAll().first().single()
                assertEquals(99.0, tx.spending, 0.0)
                assertFalse(upgraded.accountDao().getById("a")!!.isArchived)
                if (version == 39) assertNull(tx.sourceIcon)
                else {
                    assertEquals("receipt", tx.sourceIcon)
                    assertEquals("r", tx.recurringId)
                    assertEquals(true, tx.historyOnly)
                    assertEquals(12.5, tx.principalPaid!!, 0.0)
                    assertEquals("a", upgraded.templateDao().getAll().first().single().accountId)
                }
                upgraded.accountDao().setArchived("a", true)
            }
            upgraded.close()
            val reopened = androidx.room.Room.databaseBuilder(app, com.suhasofficially.vault.data.AppDatabase::class.java, name).build()
            try {
                runBlocking {
                    val closed = reopened.accountDao().getById("a")!!
                    assertTrue(closed.isArchived)
                    assertTrue(runCatching { reopened.accountDao().delete(closed) }.isFailure)
                    assertEquals(1, reopened.accountDao().links("a").entries)
                }
            } finally { reopened.close() }
        } finally {
            upgraded.close()
            app.deleteDatabase(name)
        }
    }


    private fun eventually(condition: suspend () -> Boolean) {
        rule.waitUntil(8000) { runBlocking { condition() } }
    }

    private fun balance(id: String = "a") = runBlocking { db.accountDao().getById(id)!!.balance }
    private fun history() = runBlocking { db.transactionDao().getAll().first() }

    @Test fun backupRoundTripIgnoresRetiredPreferencesAndKeepsTrialWithoutChargingIt() {
        val vm = MainViewModel(app)
        val prefs = app.getSharedPreferences("vault_prefs", 0)
        val due = java.time.LocalDate.now().plusDays(7)
        val trial = RecurringTransaction("service","Example",90.0,"expense","Video",wallet.id,"monthly",
            due.dayOfMonth,1,due.toString(),"",true,subscriptionKind="trial")
        val file = java.io.File(app.cacheDir,"trial.zip")
        prefs.edit().putString("payday.day", "15").putString("payday.buffer","125.25")
            .putStringSet("payday.accounts",setOf(wallet.id)).apply()
        runBlocking {
            db.accountDao().insert(wallet)
            db.recurringTransactionDao().insert(trial)
            file.outputStream().use { vm.writeZipBackupToStream(it,app) }
            db.recurringTransactionDao().delete(trial)
        }
        prefs.edit().remove("payday.day").putString("archive.account","old").apply()
        vm.restoreData(android.net.Uri.fromFile(file),app)
        // Room restores the rows on IO, then the profile and preferences on the main looper.
        rule.waitUntil(8000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            !vm.restoreInProgress.value && !prefs.contains("archive.account")
        }
        assertEquals("trial",runBlocking { db.recurringTransactionDao().getById(trial.id)?.subscriptionKind })
        assertFalse(prefs.contains("payday.day"))
        assertFalse(prefs.contains("archive.account"))
        assertEquals(wallet.balance,balance(),0.0)
        assertTrue(history().isEmpty())
    }

    @Test fun backupRetainsBinSplitAndCarry() {
        val vm = MainViewModel(app)
        val now = System.currentTimeMillis()
        val writer = LedgerWriter(db)
        val entry = VaultTransaction("meal","Meal","",100.0,"expense","Food","a",now.toString())
        val budget = Budget("b","Food",500.0,"both",now,50.0)
        val file = java.io.File(app.cacheDir,"roundtrip.zip")
        runBlocking {
            db.accountDao().insert(wallet)
            db.budgetDao().insert(budget)
            writer.postSplit(entry,SplitDraft(100.0,mapOf("Sam" to 5000L),""))
            val second = entry.copy(id="second")
            writer.post(second)
            writer.recycle(second,now)
            file.outputStream().use { vm.writeZipBackupToStream(it,app) }
            db.transactionDao().purge(now)
            db.budgetDao().delete(budget)
        }
        vm.restoreData(android.net.Uri.fromFile(file),app)
        rule.waitUntil(8000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            !vm.restoreInProgress.value && runBlocking { db.transactionDao().deleted("second") != null }
        }
        runBlocking {
            assertEquals(budget,db.budgetDao().getByCategory("Food"))
            assertEquals(50.0,db.transactionDao().getById("meal")!!.spending,0.0)
            assertEquals("meal",db.debtDao().getAllDebts().first().single().linkedTransactionId)
            writer.undo("second",now+1)
            assertEquals(4800.0,balance(),0.0)
        }
    }

    @Test fun lendingMovesCashOnceAndSettlementRestoresBothAccounts() {
        val vm = MainViewModel(app)
        runBlocking {
            db.accountDao().insert(wallet)
            db.accountDao().insert(wallet.copy(id = "b"))
        }
        vm.insertDebt(debt)
        eventually { db.debtDao().getDebtById("d") != null }
        assertEquals(4500.0, balance(), 0.0)
        val open = runBlocking { db.debtDao().getDebtById("d")!! }
        assertEquals(500.0, open.remainingAmount, 0.0)
        assertTrue(history().single().isOpening)
        assertTrue(runBlocking { db.debtDao().getPaymentHistory("d").first().isEmpty() })
        vm.updateDebt(open.copy(accountId = "b", amount = 600.0))
        eventually { db.debtDao().getDebtById("d")?.accountId == "b" }
        assertEquals(5000.0, balance(), 0.0)
        assertEquals(4400.0, balance("b"), 0.0)
        assertEquals(1, history().size)
        val moved = runBlocking { db.debtDao().getDebtById("d")!! }
        vm.addDebtPayment(moved, 100.0, "b", "cash")
        eventually { db.debtDao().getDebtById("d")?.remainingAmount == 500.0 }
        assertEquals(4500.0, balance("b"), 0.0)
        vm.settleDebt(runBlocking { db.debtDao().getDebtById("d")!! }, true, "b")
        eventually { db.debtDao().getDebtById("d")?.isSettled == true }
        assertEquals(5000.0, balance("b"), 0.0)
        assertEquals(2, runBlocking { db.transactionDao().getByDebtId("d").first().size })
        assertTrue(history().all { it.reportEntry() == null && it.ledgerIcon("food") == "handshake" })
    }

    @Test fun loanPaymentSeparatesPrincipalAndInterestAndPreservesHistory() {
        val vm = MainViewModel(app)
        runBlocking { db.accountDao().insert(wallet) }
        vm.addLoan("Study", "Bank", 1000.0, 1000.0, 105.0, 6.0,
            "2026-01-01", "2027-01-01", 5, "Education", "a", "", true)
        eventually { db.loanDao().getAll().first().isNotEmpty() }
        fun loan() = runBlocking { db.loanDao().getAll().first().single() }
        assertEquals(6000.0, balance(), 0.0)
        assertEquals(1000.0, loan().remainingAmount, 0.0)
        vm.recordLoanPayment(loan(), 105.0, "a", 5.0)
        eventually { db.loanDao().getById(history().first().loanId!!)?.remainingAmount == 900.0 }
        assertEquals(5895.0, balance(), 0.0)
        vm.recordLoanPayment(loan(), 900.0, "a", 0.0)
        eventually { db.loanDao().getAllActive().first().isEmpty() }
        assertEquals(4995.0, balance(), 0.0)
        assertTrue(history().all { it.ledgerIcon(null) == "bank" })
        assertEquals(5.0, history().sumOf { it.spending }, 0.0)
        vm.deleteLoan(loan())
        eventually { db.loanDao().getAll().first().isEmpty() }
        assertEquals(4995.0, balance(), 0.0)
        assertEquals(3, history().size)
        assertEquals(5.0, history().sumOf { it.spending }, 0.0)
    }

    @Test fun existingBalancesAndFailedWritesDoNotCreateCash() = runBlocking {
        val writer = LedgerWriter(db)
        db.accountDao().insert(wallet)
        writer.saveDebt(debt, true, false)
        writer.saveDebt(debt.copy(amount = 550.0), false, false)
        assertTrue(history().isEmpty())
        val borrowed = debt.copy(id = "borrow", type = "borrowed")
        assertTrue(runCatching { writer.saveDebt(borrowed.copy(accountId = "missing"), true, true) }.isFailure)
        assertNull(db.debtDao().getDebtById("borrow"))
        writer.saveDebt(borrowed, true, true)
        assertTrue(runCatching { writer.saveDebt(borrowed, true, true) }.isFailure)
        assertEquals(5500.0, balance(), 0.0)
        assertNull(history().single().reportEntry())
    }

    @Test fun savingWithAndWithoutDeductionAndUndo() {
        val vm = MainViewModel(app)
        runBlocking { db.accountDao().insert(wallet) }
        vm.addSavingsGoal("Trip", "travel", 500.0, 0.0, "", "a", "")
        eventually { db.savingsGoalDao().getAll().first().isNotEmpty() }
        val goal = runBlocking { db.savingsGoalDao().getAll().first().single() }
        vm.addMoneyToGoal(goal, 100.0, null, false)
        eventually { db.savingsGoalDao().getById(goal.id)?.currentAmount == 100.0 }
        assertTrue(history().isEmpty())
        vm.addMoneyToGoal(goal, 400.0, "a", true)
        eventually { db.savingsGoalDao().getById(goal.id)?.isCompleted == true }
        assertEquals(4600.0, balance(), 0.0)
        val row = history().single()
        assertEquals("travel", row.ledgerIcon(null))
        runBlocking { LedgerWriter(db).change(row.id, null) }
        assertEquals(5000.0, balance(), 0.0)
        assertEquals(100.0, runBlocking { db.savingsGoalDao().getById(goal.id)!!.currentAmount }, 0.0)
    }

    @Test fun serviceArtworkResolvesAndOverridesGenericCategories() {
        assertTrue(Services.featured.size >= 30)
        Services.art.forEach { (id, service) -> assertSame(service.vector, IconMapper.getIconById(id)) }
        val row = VaultTransaction("r", "Netflix", "", 99.0, "expense", "Movies", "a", "0", recurringId = "sub")
        assertEquals("netflix", row.ledgerIcon("food"))
        assertEquals("spotify", row.copy(sourceIcon = "spotify").ledgerIcon("food"))
        assertEquals("receipt", row.copy(id = "bill:one", recurringId = null).ledgerIcon("food"))
    }
}
