package com.suhasofficially.vault

import android.app.NotificationManager
import android.os.Looper
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.net.Inet4Address
import java.net.InetAddress
import java.time.LocalDate

internal class LoopbackDesktopService : DesktopService() {
    override fun network() = null to (InetAddress.getByName("127.0.0.1") as Inet4Address)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class)
class DesktopDraftTest {
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val bank = Account("bank","Savings","Savings",5000.0,"bank","#333333")
    private val food = Category("ct","Food","food","expense")
    private val today = LocalDate.now()
    private suspend fun start(): DesktopBook {
        db.accountDao().insert(bank)
        db.categoryDao().insert(food)
        return db.desktopBooks().first()
    }

    private fun newRequest(book: DesktopBook) = JSONObject().put("action","new")
        .put("type","expense").put("amount","20.50").put("name","Lunch")
        .put("wallet",book.accounts.indexOf(bank)).put("category",book.categories.indexOf(food))
        .put("day",today.toString())

    @Test fun draftsNeedConfirmationAndConcurrentChangesRollBack() = runBlocking<Unit> {
        val book = start()
        val draft = book.parseDraft(newRequest(book))
        assertEquals(0,db.transactionDao().desktopRows().size)
        var connected = true
        assertTrue(runCatching { draft.commit(db) { connected.also { connected = false } } }.isFailure)
        assertEquals(bank,db.accountDao().getById(bank.id))
        assertEquals(0,db.transactionDao().desktopRows().size)
        val row = draft.commit(db) { true }
        assertTrue(runCatching { draft.commit(db) { true } }.isFailure)
        val next = db.desktopBooks().first()
        val edit = next.parseDraft(newRequest(book).put("action","edit").put("ref",next.rows.indexOf(row))
            .put("amount","25"))
        val changed = edit.commit(db) { true }
        assertEquals(row.id,changed.id)
        assertEquals(4975.0,db.accountDao().getById(bank.id)!!.balance,0.0)
        assertEquals(1,db.transactionDao().desktopRows().size)
        assertTrue(runCatching { edit.commit(db) { true } }.isFailure)
    }

    @Test fun partialMoneyAndMismatchedOrArchivedAccountsAreRejected() = runBlocking<Unit> {
        val book = start()
        for (value in listOf("0","-1","NaN","1e6","2.001")) {
            assertTrue(runCatching { book.parseDraft(newRequest(book).put("amount",value)) }.isFailure)
        }
        assertTrue(runCatching { book.parseDraft(newRequest(book).put("type","income")) }.isFailure)
        assertTrue(runCatching { book.parseDraft(newRequest(book).put("day",today.plusDays(1).toString())) }.isFailure)
        assertTrue(runCatching { book.parseDraft(newRequest(book).put("type","transfer").put("destination",0)) }.isFailure)
        val draft = book.parseDraft(newRequest(book))
        db.accountDao().setArchived(bank.id,true)
        assertTrue(runCatching { draft.commit(db) { true } }.isFailure)
        assertEquals(5000.0,db.accountDao().getById(bank.id)!!.balance,0.0)
    }

    @Test fun templateTransferAndBillUseLocalMetadataOnce() = runBlocking<Unit> {
        val bill = Bill("b","Rent","private",1200.0,"Bills",today.dayOfMonth,"09:00",false,true,"")
        db.billDao().insertBill(bill)
        db.accountDao().insert(bank.copy(id="cash",name="Cash",balance=0.0))
        val template = TransactionTemplate("t","Move","transfer",500.0,"bank",destinationId="cash",note="private")
        db.templateDao().save(template)
        val book = start()
        val raw = desktopReport(book.accounts,book.rows,book.categories,"₹",book=book).decodeToString()
        assertFalse(raw.contains("private"))
        val transfer = book.parseDraft(newRequest(book).put("action","template").put("ref",0)
            .put("type","transfer").put("amount","500").put("destination",book.accounts.indexOfFirst { it.id == "cash" }))
        assertEquals("private",transfer.commit(db) { true }.description)
        assertEquals(500.0,db.accountDao().getById("cash")!!.balance,0.0)
        assertEquals(2,db.transactionDao().desktopRows().size)
        assertTrue(db.transactionDao().desktopRows().none { it.desktopEditable })
        val request = newRequest(book).put("action","bill").put("ref",0).put("amount","0.01")
        val payment = db.desktopBooks().first().parseDraft(request)
        assertEquals(1200.0,payment.commit(db) { true }.amount,0.0)
        assertTrue(runCatching { payment.commit(db) { true } }.isFailure)
        assertEquals(3300.0,db.accountDao().getById(bank.id)!!.balance,0.0)
        assertTrue(db.desktopBooks().first().bills.isEmpty())
    }

    @Test fun sessionNotificationStopsOnlyItsOwnService() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val manager = app.getSystemService(NotificationManager::class.java)
        val sharing = app.desktop
        val controller = Robolectric.buildService(LoopbackDesktopService::class.java).create()
        val service = controller.get()
        try {
            sharing.start()
            assertTrue(sharing.state.value.background)
            service.onStartCommand(shadowOf(app).nextStartedService,0,1)
            shadowOf(Looper.getMainLooper()).idle()
            val notice = manager.activeNotifications.single { it.id == 70629 }.notification
            assertEquals(DesktopService.OPEN,shadowOf(notice.contentIntent).savedIntent.action)
            val stop = shadowOf(notice.actions.single().actionIntent).savedIntent
            service.onStartCommand(android.content.Intent(stop).setIdentifier("stale"),0,2)
            assertSame(service,sharing.service)
            service.onStartCommand(stop,0,3)
            assertNull(sharing.state.value.id)
            assertNull(sharing.service)
            assertTrue(manager.activeNotifications.none { it.id == 70629 })
        } finally { sharing.stop(); controller.destroy() }
    }
}
