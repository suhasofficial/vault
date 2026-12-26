package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.calculateAmount
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class SmarterTest {
    private val today = LocalDate.of(2026,1,12)
    private val bank = Account("b","Cash","Cash",42500.0,"wallet","#ffffff")
    private val card = bank.copy(id="c",category="Credit Card",balance=-3500.0, billingDate=10,dueDate=27)
    private fun stamp(day: LocalDate) = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli().toString()
    private val rule = RecurringTransaction("r","Music",999.0,"expense","Fun","b","monthly",14,0,
        "2026-01-14","",true,subscriptionKind = "paid")
    private val rent = Bill("rent","Rent","",12000.0,"House",20,"08:00",true,true,"",firstDue="2026-01-20")
    private val tx = VaultTransaction("x","Lunch","",1200.0,"expense","Food","b",stamp(today))

    @Test fun decimalMathAndOperatorPrecedence() {
        assertEquals("250.00",calculateAmount("120 + 80 + 50")?.toPlainString())
        assertEquals("22.00",calculateAmount("2+5×4")?.toPlainString())
        assertEquals("0.30",calculateAmount("0,1+0.2")?.toPlainString())
        assertEquals("3.33",calculateAmount("10÷3")?.toPlainString())
        listOf("0.123","7/0","2+","2+*3","-5","1e8","1.2.3","1 2","1".repeat(97)).forEach { assertNull(it,calculateAmount(it)) }
    }

    @Test fun duplicatePlanReservationsRequireAChoice() {
        val same = rule.copy(name = "rent", amount = rent.amount, startDate = rent.firstDue!!)
        val book = CashBook(listOf(bank), listOf(rent), listOf(same), emptyList(), emptyList(), emptyList())
        val plan = book.plan(today,1,setOf(bank.id))!!
        assertEquals(2,plan.overlaps.size)
        assertEquals(30500.0,plan.left(0.toBigDecimal(),0.toBigDecimal(),setOf(plan.overlaps.first())).toDouble(),0.0)
    }

    @Test fun paydayDoesNotSpendCreditOrCountBothTransferSides() {
        val debt = Debt("d","Loan",5000.0,"borrowed","","2026-01-13","","b",false,"",remainingAmount=5000.0)
        val book = CashBook(listOf(bank,card, bank.copy(id="z",isArchived=true)),listOf(rent),
            listOf(rule,rule.copy(id="card",accountId="c"),rule.copy(id="pause",isActive=false),
                rule.copy(type="income"),rule.copy(type="transfer",destinationId="b")),
            listOf(debt),emptyList(),emptyList())
        val plan = book.plan(today,1,setOf("z","b","c"))!!
        assertEquals(20L,plan.days)
        val left = plan.left(0.toBigDecimal(),5000.toBigDecimal(),emptySet())
        assertEquals(16001.0,left.toDouble(),0.0)
        assertEquals("800.05",plan.daily(left).toPlainString())
        assertEquals(28001.0,plan.left(0.toBigDecimal(),5000.toBigDecimal(),
            setOf("bill:rent@2026-01-20")).toDouble(),0.0)
        assertNull(book.plan(today,1,setOf("c")))
        assertEquals(LocalDate.of(2026,2,12),book.plan(today,12,setOf("b"))!!.until)
        assertEquals(LocalDate.of(2026,2,28),book.plan(today.withDayOfMonth(31),31,setOf("b"))!!.until)
    }

    @Test fun payingReservedBillAndPartialCardPaymentKeepEstimateStable() {
        fun book(cash: Double, bill: Bill, payment: List<VaultTransaction>) = CashBook(
            listOf(bank.copy(balance=cash),card.copy(balance=-3500.0 + payment.sumOf { it.amount })),
            listOf(bill),emptyList(),emptyList(),emptyList(),payment
        ).plan(today,1,setOf("b"))!!
        val before = book(42500.0,rent,emptyList())
        val after = book(29500.0,rent.markCovered(today,stamp(today).toLong()),
            listOf(tx.copy(type="income",accountId="c",amount=1000.0,pairId="pay")))
        fun free(plan: CashPlan) = plan.left(0.toBigDecimal(),0.toBigDecimal(),emptySet())
        assertEquals(free(before),free(after))
        assertEquals(2500.0, after.items.single().amount.toDouble(),0.0)
    }

    @Test fun monthlyReportUsesOnlyPersonalAmounts() {
        val rows = listOf(tx.copy(sharedAmount=900.0),tx.copy(id="r",amount=30.0,type="income",refundOfTransactionId="x"),
            tx.copy(id="l",amount=550.0,loanId="loan",principalPaid=500.0),
            tx.copy(id="move",pairId="p"),tx.copy(id="bin",deletedAt=5),
            tx.copy(id="salary",type="income",amount=500.0),
            tx.copy(id="old",amount=160.0,date=stamp(today.minusMonths(1))),
            tx.copy(id="late",date=stamp(today.minusMonths(1).plusDays(2))))
        val report = LedgerIndex(rows,LedgerDate(ZoneOffset.UTC,today)).review(YearMonth.from(today),null,
            setOf(today,today.minusDays(1)))
        assertEquals(320.0,report.expense.toDouble(),0.0)
        assertEquals(180.0,report.surplus.toDouble(),0.0)
        assertEquals(1.0,report.change!!.toDouble(),0.0)
        assertEquals(setOf(today.minusDays(1)),report.confirmed)
        assertEquals(320.0,report.days[today]!!.toDouble(),0.0)
    }

    @Test fun subscriptionCalendarUsesActualOccurrencesAndTrialDates() {
        val rules = listOf(rule.copy(isActive=false),rule.copy(subscriptionKind=null),rule.copy(type="income"),
            rule.copy(subscriptionKind="trial",endDate="2026-03-14"))
        assertEquals(2997.0,subscriptionCost(rules,today).toDouble(),0.0)
        assertEquals(today.plusDays(2),rules.last().renewalReminder(today))
        assertNull(rule.renewalReminder(today.minusWeeks(1)))
        assertNull(rule.copy(isActive=false).renewalReminder(today))
        assertEquals(999.0,subscriptionCost(listOf(rule.copy(frequency="yearly")),today).toDouble(),0.0)
    }

    @Test fun exportEscapesFormulasAndProducesRealExcelSheets() {
        val rows = sequenceOf(listOf("Title","B","C","D","E","Value"),listOf(" =1+2","A&B","<x>","\"","", "12.25"))
        val csv = ByteArrayOutputStream()
        TransactionExporter.writeSheet(csv,rows,false)
        assertTrue(csv.toString("UTF-8").contains("\"' =1+2\""))
        val workbook = ByteArrayOutputStream()
        TransactionExporter.writeSheet(workbook,rows,true)
        val paths = mutableSetOf<String>()
        ZipInputStream(workbook.toByteArray().inputStream()).use { zip ->
            while (true) {
                val name = zip.nextEntry?.name ?: break
                paths += name
                val xml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(zip.readBytes().inputStream())
                if (name.endsWith("sheet1.xml")) {
                    assertEquals(0,xml.getElementsByTagName("f").length)
                    assertEquals("12.25",xml.getElementsByTagName("v").item(0).textContent)
                }
            }
        }
        assertEquals(5,paths.size)
    }

    @Test fun searchExcludesDeletedAndBoundsResults() = runBlocking {
        val rows = (0..80).map { tx.copy(id=it.toString(),date=it.toString(),deletedAt=if (it==80) 2L else null) }
        val results = matchingEntries(rows,"LUNCH")
        assertEquals(30,results.size)
        assertEquals("79",results.first().id)
    }
}
