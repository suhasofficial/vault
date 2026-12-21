package com.suhasofficially.vault

import com.suhasofficially.vault.data.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FinanceTest {
    private val rule = RecurringTransaction("a","Rent",50.0,"expense","Rent","bank","monthly",
        31,2,"2024-01-31","",true)
    private val day = LocalDate.parse("2024-02-01")
    private val loan = Loan("l","House","Bank",12000.0,12000.0,1100.0,12.0,"2024-01-31",
        "2025-01-31",31,"home","bank",true,"",interestMethod="REDUCING")
    @Test fun monthEndAndLeapDayReturnToAnchor() {
        assertEquals("2024-02-29",rule.copy(lastOccurrence=rule.startDate).nextDate(day).toString())
        assertEquals("2024-03-31",rule.copy(lastOccurrence="2024-02-29").nextDate(day).toString())
        val yearly = rule.copy(frequency="yearly",startDate="2024-02-29")
        assertEquals("2025-02-28",yearly.copy(lastOccurrence=yearly.startDate).nextDate(day).toString())
        assertEquals("2028-02-29",yearly.copy(lastOccurrence="2027-02-28").nextDate(day).toString())
    }
    @Test fun intervalsEndAndResume() {
        val start = rule.copy(lastOccurrence=rule.startDate)
        assertEquals("2024-02-05",start.copy(frequency="weekly").nextDate(day).toString())
        assertEquals("2024-02-14",start.copy(frequency="biweekly").nextDate(day).toString())
        assertEquals("2024-04-30",start.copy(frequency="quarterly").nextDate(day).toString())
        val custom = start.copy(frequency="custom",intervalCount=3,intervalUnit="weeks")
        assertEquals("2024-02-21",custom.copy(endDate="2024-02-21").nextDate(day).toString())
        assertNull(custom.copy(endDate="2024-02-20").nextDate(day))
        assertNull(custom.copy(isActive=false).nextDate(day))
        assertEquals("2024-03-13",custom.copy(resumeFrom="2024-02-25").nextDate(day).toString())
    }
    @Test fun interestAndPrincipalAreSeparate() {
        assertEquals(1066.19,monthlyEmi(12000.0,12.0,12,false),0.01)
        assertEquals(1120.0,monthlyEmi(12000.0,12.0,12,true),0.0)
        assertEquals(1000.0,monthlyEmi(12000.0,0.0,12,false),0.0)
        assertEquals(110.2,loan.schedule()[1].interest,0.0)
        assertEquals(120.0,loan.copy(interestMethod="FLAT").schedule()[1].interest,0.0)
        assertEquals("income", loan.copy(direction="lent").repaymentType)
        assertEquals(0.0,loan.schedule().last().remaining,0.0)
    }
    @Test fun issuerMinimumIsNeverGuessed() {
        val card = Account("c","Card","Visa",-800.0,"","", "Credit Card",creditLimit=1000.0,billingDate=31,dueDate=15)
        val payment = VaultTransaction("p","Pay","",200.0,"income","Transfer","c","2024-02-01",pairId="p")
        val charge = payment.copy(amount=300.0,type="expense",pairId=null,category="Food")
        val history = listOf(payment,charge,payment.copy(accountId="other"))
        val result = card.statement(history,day)!!
        assertEquals(700.0,result.total,0.0)
        assertEquals(500.0,result.remaining,0.0)
        assertEquals("2024-02-15",result.due.toString())
        assertNull(result.minimum)
        assertNull(payment.reportEntry())
        assertEquals(80.0,card.utilization!!,0.0)
        assertEquals(200.0,card.availableCredit!!,0.0)
        val confirmed = card.copy(statementTotal=650.0,statementDate="2024-01-31",minimumDue=50.0).statement(history,day)!!
        assertEquals(450.0,confirmed.remaining,0.0)
        assertEquals(50.0,confirmed.minimum!!,0.0)
    }
}
