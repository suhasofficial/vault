package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.VaultTransaction
import org.junit.Assert.*
import com.suhasofficially.vault.ui.theme.netWorthReels
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReportsTest {
    private val day = LocalDate.parse("2026-12-26")
    private val zone = ZoneId.of("Asia/Kolkata")
    private val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
    private val debit = VaultTransaction("1","ATM","",500.0,"expense","Transfer","a",start.toString(),pairId="p")
    private val credit = debit.copy(id="2",type="income",accountId="b")
    private val expense = debit.copy(id="3",category="Lunch",amount=250.0,pairId=null)
    private fun index(vararg rows: VaultTransaction) = LedgerIndex(rows.toList(),LedgerDate(zone,day))
    private val both = setOf("a","b")

    @Test fun counterKeepsSeparatorsAndOnlySpinsChangedPlaces() {
        for ((before,after) in listOf("₹999.90" to "₹1,000.00","₹1,000.00" to "−₹99.50",
            "€१२,३४५.००" to "€१२,३०५.००","١٢٫٣٠" to "١٢٫٣١")) {
            for (rising in listOf(true,false)) {
                val reels = netWorthReels(before,after,rising)
                assertTrue(reels.isNotEmpty())
                for (reel in reels) {
                    assertEquals(rising,reel.travel > 0)
                    assertEquals(after[reel.offset].digitToInt(),reel.digit(kotlin.math.abs(reel.travel)))
                }
            }
        }
        assertEquals(1,netWorthReels("₹1,020.05","₹1,020.06",true).size)
        assertEquals(6,netWorthReels(null,"₹1,020.06",true).size)
        assertTrue(netWorthReels("₹1.00","₹1.00",true).isEmpty())
    }

    @Test fun internalTransfersAreVisibleInStatementsButNetOutInCashFlow() {
        val ledger = index(debit,credit,expense)
        val flow = ledger.movements(day,day,both,true)
        assertEquals(listOf(expense),flow.rows.map { it.row })
        assertEquals(-250.0,flow.net.toDouble(),0.0)
        assertEquals(750.0,ledger.movements(day,day,setOf("a"),true).outgoing.toDouble(),0.0)
        val statement = ledger.movements(day,day,both,false)
        assertEquals(3,statement.rows.size)
        assertEquals(500.0,statement.incoming.toDouble(),0.0)
        assertEquals(flow.net,statement.net)
    }

    @Test fun rangeIncludesBothLocalBoundariesAndHidesDeletedAndUnpostedRows() {
        val end = day.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val ledger = index(expense,expense.copy(id="before",date=(start-1).toString()),
            expense.copy(id="after",date=end.toString()),expense.copy(id="last",date=(end-1).toString()),
            expense.copy(id="deleted",deletedAt=10L),expense.copy(id="old",historyOnly=true),
            expense.copy(id="bad",date="unknown"),expense.copy(id="other",accountId="c"))
        val result = ledger.movements(day,day.plusDays(1),both,false)
        assertEquals(listOf("3","last"),result.rows.map { it.row.id })
        assertEquals(1,result.undated)
        assertTrue(ledger.movements(day,day,emptySet(),false).rows.isEmpty())
    }

    @Test fun aSplitShowsGrossBankPaymentButOnlyPersonalSpendingInMonth() {
        val ledger = index(expense.copy(sharedAmount=175.0))
        assertEquals(250.0,ledger.movements(day,day,both,false).outgoing.toDouble(),0.0)
        assertEquals(75.0,ledger.review(java.time.YearMonth.from(day),null,emptySet()).expense.toDouble(),0.0)
    }
}
