package com.suhasofficially.vault

import android.app.LocaleManager
import android.app.NotificationManager
import android.os.Looper
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.data.LedgerWriter
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.receiver.NoSpendReminderReceiver
import com.suhasofficially.vault.ui.NoSpendDayStore
import com.suhasofficially.vault.ui.theme.RecurringEditor
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.worker.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "w411dp-h915dp-xhdpi")
class VaultIntegrationTest {
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val writer get() = LedgerWriter(db)
    private val bank = Account("a","Everyday","Savings",5000.0,"bank","#493985")
    private val purchase = VaultTransaction("p","Lunch","",500.0,"expense","Food","b","2024-01-31")

    @Test fun migrateRealVersion37SchemaAndPreserveSignedBalances() {
        app.getDatabasePath("vault_app_v2").parentFile!!.mkdirs()
        val sqlite = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(app.getDatabasePath("vault_app_v2"), null)
        sqlite.use {
            val schema = java.io.File("schemas/com.suhasofficially.vault.data.AppDatabase/37.json")
            val tables = org.json.JSONObject(schema.readText()).getJSONObject("database").getJSONArray("entities")
            for (index in 0 until tables.length()) {
                val entity = tables.getJSONObject(index)
                fun create(o: org.json.JSONObject) {
                    sqlite.execSQL(o.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
                }
                create(entity)
                entity.optJSONArray("indices")?.let { indices ->
                    for (i in 0 until indices.length()) create(indices.getJSONObject(i))
                }
            }
            sqlite.execSQL("INSERT INTO Account(id,name,type,balance,icon,color,category) VALUES('old','Old','Visa',-123.45,'','', 'Credit Card')")
            sqlite.execSQL("INSERT INTO transactions(id,name,description,amount,type,category,accountId,date,isPassThrough) VALUES('legacy','Lunch','',123.45,'expense','Food','old','123456',0)")
            sqlite.execSQL("INSERT INTO bills VALUES('electricity','Electricity','',400,'Utilities',31,'09:00',1,1,'',0,'',3,NULL)")
            sqlite.version = 37
        }
        runBlocking {
            assertEquals(-123.45,db.accountDao().getById("old")!!.balance,0.0)
            assertEquals(123.45,db.transactionDao().getById("legacy")!!.amount,0.0)
            assertNull(db.transactionDao().getById("legacy")!!.pairId)
            val legacy = db.billDao().byId("electricity")!!
            assertNull(legacy.firstDue)
            assertEquals(31,legacy.dayOfMonth)
            assertEquals(3,legacy.reminderDaysBefore)
        }
    }

    @Test fun cardPartialPaymentRefundAndUndo() = runBlocking {
        db.accountDao().insert(bank)
        db.accountDao().insert(bank.copy(id="b",category="Credit Card",balance=0.0))
        writer.post(purchase)
        val pay = purchase.copy(id="pay",accountId="a",type="transfer",amount=300.0)
        writer.post(pay,"b")
        assertNull(writer.post(pay,"b"))
        writer.post(purchase.copy(id="refund",type="income",refundOfTransactionId="p",amount=100.0))
        assertEquals(4700.0,db.accountDao().getById("a")!!.balance,0.0)
        assertEquals(100.0,db.accountDao().getById("b")!!.outstanding,0.0)
        assertEquals(400.0,db.transactionDao().getAll().first().sumOf { it.spending },0.0)
        writer.change("pay:in",null)
        db.accountDao().insert(bank)
        assertEquals(5000.0,db.accountDao().getById("a")!!.balance,0.0)
        assertEquals(400.0,db.accountDao().getById("b")!!.outstanding,0.0)
        assertEquals(2,db.transactionDao().getAll().first().size)
    }

    @Test fun partialAndFullLoanPaymentsAndDebt() = runBlocking {
        db.accountDao().insert(bank)
        db.loanDao().insert(Loan("l","Loan","Bank",500.0,500.0,110.0,10.0,"","",1,"home","a",true,""))
        val payment = purchase.copy(accountId="a",amount=110.0,loanId="l",principalPaid=100.0)
        writer.post(payment)
        assertEquals(400.0,db.loanDao().getById("l")!!.remainingAmount,0.0)
        assertEquals(10.0,payment.spending,0.0)
        assertTrue(runCatching { writer.post(payment.copy(id="bad",amount=501.0,principalPaid=501.0)) }.isFailure)
        assertEquals(4890.0,db.accountDao().getById("a")!!.balance,0.0)
        writer.post(payment.copy(id="full",amount=400.0,principalPaid=400.0))
        assertFalse(db.loanDao().getById("l")!!.isActive)
        writer.change("full",null)
        assertTrue(db.loanDao().getById("l")!!.isActive)
        db.debtDao().insertDebt(Debt("d","Sam",500.0,"lent","","","","a",false,"",remainingAmount=500.0))
        writer.post(purchase.copy(id="debt",type="income",accountId="a",debtId="d"))
        assertTrue(db.debtDao().getDebtById("d")!!.isSettled)
        assertEquals(10.0,db.transactionDao().getAll().first().sumOf { it.spending },0.0)
    }

    @Test fun concurrentCatchUpStopsAtEnd() = runBlocking {
        db.accountDao().insert(bank)
        db.accountDao().insert(bank.copy(id="b",balance=0.0))
        db.recurringTransactionDao().insert(RecurringTransaction("r","Move",100.0,"transfer","Transfer","a",
            "monthly",31,1,"2024-01-31","",true,destinationId="b",endDate="2024-03-31"))
        val today = LocalDate.parse("2024-04-01")
        val posts = List(6) { async(Dispatchers.IO) { writer.runOne("r",today,ZoneId.of("Asia/Kolkata")) } }.awaitAll()
        assertEquals(3,posts.count { it })
        assertEquals(6,db.transactionDao().getAll().first().size)
        assertEquals(300.0,db.accountDao().getById("b")!!.balance,0.0)
        assertEquals(4700.0,db.accountDao().getById("a")!!.balance,0.0)
        assertFalse(db.recurringTransactionDao().getById("r")!!.isActive)
    }

    @Test fun recurringTransferAndCategorySurviveZipRestore() {
        val vm = MainViewModel(app)
        val rule = RecurringTransaction("auto","Move",30.0,"transfer","Transfer","a","monthly",
            31,1,"2024-01-31","",true,destinationId="b",endDate="2024-01-31",iconId="extra_icloud")
        val bill = Bill("power","Power","",500.0,"Bills",31,"09:00",true,true,"",true,
            firstDue="2024-01-31",cycle="custom",every=2,unit="months",untilDate="2027-01-31",
            coveredThrough="2024-03-31")
        val category = Category("cloud","Cloud","extra_icloud","expense")
        val catalogue = com.suhasofficially.vault.ui.theme.IconMapper
        assertEquals(catalogue.icons.size, catalogue.icons.distinctBy { it.id }.size)
        assertNotNull(catalogue.getIconOptionById(category.icon))
        val template = TransactionTemplate(name = "Monthly transfer", type = "transfer",
            accountId = "a", destinationId = "b", pinned = false, note = "Choose amount")
        val backup = java.io.File(app.cacheDir,"roundtrip.vault")
        runBlocking {
            db.accountDao().insert(bank)
            db.accountDao().insert(bank.copy(id="b",balance=-100.0,category="Credit Card",minimumDue=10.0))
            db.categoryDao().insert(category)
            vm.saveTemplate(template)
            db.billDao().insertBill(bill)
            db.recurringTransactionDao().insert(rule)
            assertTrue(writer.runOne(rule.id,LocalDate.parse("2024-01-31"),ZoneId.of("UTC")))
            withContext(Dispatchers.IO) {
                vm.writeZipBackupToStream(backup.outputStream(),app)
                db.clearAllTables()
            }
        }
        vm.restoreData(android.net.Uri.fromFile(backup),app)
        val deadline = System.nanoTime() + 8_000_000_000L
        while (System.nanoTime() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (!vm.restoreInProgress.value && runBlocking { db.recurringTransactionDao().getById(rule.id) } != null) break
            Thread.sleep(25)
        }
        runBlocking {
            val restored = db.recurringTransactionDao().getById(rule.id)!!
            assertEquals("2024-01-31",restored.lastOccurrence)
            assertEquals(rule.iconId,restored.iconId)
            assertEquals(bill,db.billDao().byId(bill.id))
            assertEquals(category,db.categoryDao().getAll().first().single { it.id == category.id })
            assertEquals(template, db.templateDao().getAll().first().single())
            assertEquals(70.0,db.accountDao().getById("b")!!.outstanding,0.0)
            assertEquals(10.0,db.accountDao().getById("b")!!.minimumDue!!,0.0)
            val rows = db.transactionDao().getAll().first()
            assertEquals(2,rows.size)
            assertTrue(rows.all { it.pairId != null && it.recurringId == rule.id && it.sourceIcon == rule.iconId })
        }
    }

    @Test fun sameLocalDayExpensePreventsNoSpend() = runBlocking {
        db.accountDao().insert(bank)
        val zone = ZoneId.of("America/New_York")
        val day = LocalDate.parse("2025-11-02")
        val late = day.plusDays(1).atStartOfDay(zone).minusMinutes(1)
        writer.post(purchase.copy(accountId="a",date=late.toInstant().toEpochMilli().toString()))
        assertTrue(NoSpendReminderReceiver.hasExpense(app,day,zone))
        assertFalse(NoSpendReminderReceiver.hasExpense(app,day.plusDays(1),zone))
    }

    @Test fun languageSelectionSurvivesInitialization() {
        val manager = app.getSystemService(LocaleManager::class.java)!!
        manager.applicationLocales = android.os.LocaleList.forLanguageTags("hi")
        app.initializeLanguage()
        assertEquals("hi",manager.applicationLocales.toLanguageTags())
        manager.applicationLocales = android.os.LocaleList.getEmptyLocaleList()
        app.initializeLanguage()
        assertTrue(manager.applicationLocales.isEmpty)
    }

    @Test fun preferencesAndChannels() {
        assertEquals("en",app.getSystemService(LocaleManager::class.java)!!.applicationLocales.toLanguageTags())
        val manager = app.getSystemService(NotificationManager::class.java)!!
        Alert.entries.forEach { assertNotNull(manager.getNotificationChannel(it.channel)) }
        assertTrue(quietBackup(app))
        app.backupResult(false,true)
        app.backupResult(false,false)
        val notifications = manager.activeNotifications.filter { it.notification.channelId == Alert.BACKUP.channel }
        assertEquals(2, notifications.size)
        assertTrue(notifications.all { it.notification.sound == null && it.notification.vibrate == null })
        app.getSharedPreferences("vault_prefs",0).edit().putBoolean(QUIET_BACKUP,false).commit()
        registerChannels(app)
        assertFalse(quietBackup(app))
    }

    @Test fun repeatedActionRecordsOnlyToday() {
        val today = LocalDate.now()
        for (date in listOf(today.minusDays(1),today,today)) {
            app.sendBroadcast(NoSpendReminderReceiver.intent(app,date))
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        val limit = System.nanoTime() + 5_000_000_000L
        while (NoSpendDayStore.read(app).isEmpty() && System.nanoTime() < limit) {
            Thread.sleep(20)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        assertEquals(setOf(today),NoSpendDayStore.read(app))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "w411dp-h915dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RecurringEditorTest {
    @get:Rule val rule = createComposeRule()
    @Test fun saveCreatesAnEntryFromTheFullScreenForm() {
        val app = RuntimeEnvironment.getApplication() as VaultApplication
        runBlocking {
            app.database.accountDao().insert(Account("a","Everyday","Savings",5000.0,"bank","#493985"))
            app.database.categoryDao().insert(Category("c","Streaming","netflix","expense"))
        }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { RecurringEditor(vm,null) {} } }
        rule.waitUntil(5000) { rule.onAllNodesWithText("Everyday").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Movies")
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("99")
        rule.onNodeWithText("Everyday").performScrollTo().performClick()
        rule.onNodeWithText("Streaming").performScrollTo().performClick()
        rule.onNodeWithText("Save Entry").assertIsEnabled().performClick()
        rule.waitUntil(5000) {
            runBlocking { app.database.recurringTransactionDao().getAll().first().any { it.name == "Movies" && it.amount == 99.0 } }
        }
    }

    @Test fun calendarControlsFollowCycle() {
        val app = RuntimeEnvironment.getApplication() as VaultApplication
        runBlocking { app.database.accountDao().insert(Account("a","Everyday","Savings",5000.0,"bank","#493985")) }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { RecurringEditor(vm,null) {} } }
        rule.waitForIdle()
        rule.onNodeWithText("Yearly").performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.rule_yearly)).assertExists()
        rule.onNodeWithText("Custom").performScrollTo().performClick()
        rule.onNodeWithText("Weeks").assertExists()
    }
}
