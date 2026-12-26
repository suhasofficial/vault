package com.suhasofficially.vault

import com.suhasofficially.vault.data.LedgerWriter
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.*

private val purchase = VaultTransaction("p","Swiggy","",1200.0,"expense","Food","a","1700000000000")

class PlanningTest {
    @Test fun preciseShares() {
        assertEquals(listOf(3334L,3333L,3333L),allocateShares(10000,listOf(1L,1L,1L)))
        assertTrue(runCatching { allocateShares(5,listOf(-1,1)) }.isFailure)
    }

    @Test fun rolloverIsCappedRepeatableAndHandlesOverspending() {
        val start = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli()
        val feb = Instant.parse("2026-02-01T00:00:00Z").toEpochMilli()
        val plan = Budget("f","Food",5000.0,"both",start)
        fun limit(amount: Double, cap: Double? = null) = effectiveLimits(listOf(plan.copy(rolloverCap = cap)),
            listOf(purchase.copy(date=start.toString(),amount=amount)),feb,ZoneOffset.UTC).single().limit
        repeat(2) {
            assertEquals(5800.0,limit(4200.0),0.0)
            assertEquals(5500.0,limit(4200.0,500.0),0.0)
            assertEquals(4700.0,limit(5300.0),0.0)
        }
    }

    @Test fun monthEndAndPausedRules() {
        val rule = RecurringTransaction("r","Rent",500.0,"expense","Housing","a","monthly",31,0,"2024-01-31","",true)
        val dates = upcoming(YearMonth.of(2024,2),LocalDate.of(2024,1,1),emptyList(),
            listOf(rule,rule.copy(id="paused",isActive=false)),emptyList(),emptyList(),emptyList())
        assertEquals(LocalDate.of(2024,2,29),dates.single().day)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class)
class EverydayTest {
    private val db get() = (RuntimeEnvironment.getApplication() as VaultApplication).database
    private val bank = Account("a","Bank","Savings",5000.0,"bank","#333333")
    private suspend fun balance() = db.accountDao().getById("a")!!.balance

    @Test fun recycleAndRestoreOnce() = runBlocking<Unit> {
        db.accountDao().insert(bank)
        val writer = LedgerWriter(db)
        val dao = db.transactionDao()
        val row = purchase.copy(amount=500.0,receiptImagePath="photo")
        writer.post(row)
        val now = row.date.toLong()
        assertEquals(4500.0,balance(),0.0)
        assertEquals(row,dao.merchants("swi","expense").single())
        assertEquals(row,dao.duplicate("a",500.0,"expense","swiggy",now))
        assertNull(dao.duplicate("a",500.0,"expense","swiggy",now+600001))
        writer.recycle(row,now)
        assertTrue(dao.getAll().first().isEmpty())
        assertTrue(dao.merchants("swi","expense").isEmpty())
        assertEquals(5000.0,balance(),0.0)
        repeat(2) { writer.undo("p",now+1) }
        assertEquals(row,dao.getAll().first().single())
        assertEquals(4500.0,balance(),0.0)
        writer.recycle(row,now)
        assertTrue(runCatching { writer.undo("p",now+BIN_LIFETIME) }.isFailure)
        dao.purge(now)
        assertTrue(dao.trash().first().isEmpty())
    }

    @Test fun pairedTransferUndo() = runBlocking<Unit> {
        db.accountDao().insert(bank)
        db.accountDao().insert(bank.copy(id="b",balance=0.0))
        val writer = LedgerWriter(db)
        val row = writer.post(purchase.copy(type="transfer"),"b")!!
        writer.recycle(row,500L)
        assertEquals(5000.0,balance(),0.0)
        assertEquals(0.0,db.accountDao().getById("b")!!.balance,0.0)
        writer.undo("p:in",501L)
        writer.undo("p",502L)
        assertEquals(2,db.transactionDao().getAll().first().size)
        assertEquals(3800.0,balance(),0.0)
        assertEquals(1200.0,db.accountDao().getById("b")!!.balance,0.0)
    }

    @Test fun draftSplitIsAtomicAndRetrySafe() = runBlocking<Unit> {
        db.accountDao().insert(bank)
        val writer = LedgerWriter(db)
        val draft = SplitDraft(1200.0,mapOf("A" to 120001L),"")
        assertTrue(runCatching { writer.postSplit(purchase,draft) }.isFailure)
        assertEquals(5000.0,balance(),0.0)
        assertTrue(db.transactionDao().getAll().first().isEmpty())
        val valid = draft.copy(shares=mapOf("A" to 30000L))
        assertEquals(900.0,writer.postSplit(purchase,valid)!!.spending,0.0)
        assertNull(writer.postSplit(purchase,valid))
        assertEquals(3800.0,balance(),0.0)
        assertEquals(1,db.debtDao().getAllDebts().first().size)
    }

    @Test fun fourWaySplitAndSettlement() = runBlocking<Unit> {
        db.accountDao().insert(bank)
        val writer = LedgerWriter(db)
        writer.post(purchase)
        val shares = listOf("Sam","Jo","Mo").associateWith { 30000L }
        writer.split(purchase,shares,"")
        assertTrue(runCatching { writer.split(purchase,shares,"") }.isFailure)
        assertEquals(3800.0,balance(),0.0)
        val debts = db.debtDao().getAllDebts().first()
        assertEquals(900.0,debts.sumOf { it.remainingAmount },0.0)
        debts.forEachIndexed { index, debt ->
            writer.post(purchase.copy(id="paid$index",debtId=debt.id,type="income",amount=300.0))
            assertEquals(600.0-index*300,db.debtDao().getAllDebts().first().sumOf { it.remainingAmount },0.0)
        }
        assertEquals(4700.0,balance(),0.0)
        assertEquals(300.0,db.transactionDao().getAll().first().sumOf { it.spending },0.0)
    }
}
