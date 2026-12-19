package com.suhasofficially.vault.receipt

import com.suhasofficially.vault.data.model.Account
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class ReceiptParserTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val sbi = Account("sbi", "SBI Bank", "Savings", 0.0, "bank", "#3949AB", accountNumber = "4321")
    private val other = sbi.copy(id = "other", accountNumber = "1234")

    @Test fun phonePeStyleImage() {
        val fields = ReceiptParser.parse("""
            Transaction Successful
            02:18 PM on 19 Dec 2026
            Paid to
            Metro Travel
            ₹1,250.50
            Transfer Details
            Transaction ID
            T261219102930
            Debited from
            XXXXXX4321
            ₹1,250.50
            UTR: 123456789012
        """.trimIndent(), zone)
        assertEquals("Metro Travel", fields.name)
        assertEquals("1250.5", fields.amount)
        assertEquals("expense", fields.type)
        assertEquals("Payment ref T261219102930", fields.note)
        assertEquals("sbi", fields.matchingAccount(listOf(other, sbi)))
        assertEquals(LocalDateTime.of(2026, 12, 19, 14, 18), Instant.ofEpochMilli(fields.dateMillis!!).atZone(zone).toLocalDateTime())
    }

    @Test fun googlePayStyleAndReference() {
        val fields = ReceiptParser.parse("""
            ₹450
            Completed
            19 December 2026, 12:35 AM
            UPI transaction ID
            123456789012
            To: Green Cafe
            From: Personal
        """.trimIndent(), zone)
        assertEquals("Green Cafe", fields.name)
        assertEquals("450", fields.amount)
        assertEquals("Payment ref 123456789012", fields.note)
        assertEquals(0, Instant.ofEpochMilli(fields.dateMillis!!).atZone(zone).hour)
        assertNull(fields.matchingAccount(listOf(sbi, other)))
    }

    @Test fun inlineTextAndIndianGrouping() {
        val fields = ReceiptParser.parse("I paid Rs. 1,23,456.78 to Green Cafe via UPI on 19/12/2026 at 18:15", zone)
        assertEquals("Green Cafe", fields.name)
        assertEquals("123456.78", fields.amount)
        assertEquals("expense", fields.type)
        assertEquals(LocalDateTime.of(2026, 12, 19, 18, 15), Instant.ofEpochMilli(fields.dateMillis!!).atZone(zone).toLocalDateTime())
    }

    @Test fun receivedMoneySelectsSenderAndCreditedAccount() {
        val fields = ReceiptParser.parse("Received INR 640.00 from Sam\nCredited to A/C XX1234\nUTR: 111222333444")
        assertEquals("income", fields.type)
        assertEquals("Sam", fields.name)
        assertEquals("640", fields.amount)
        assertEquals("other", fields.matchingAccount(listOf(sbi, other)))
        assertNull(fields.matchingAccount(listOf(other, other.copy(id = "duplicate"))))
        assertNull(fields.matchingAccount(listOf(sbi)))
    }

    @Test fun conflictingAmountsAreLeftBlankUnlessClearlyLabelled() {
        assertEquals("", ReceiptParser.parse("₹100\n₹200\nRef 123456789").amount)
        assertEquals("315", ReceiptParser.parse("Amount paid: ₹315\nCashback ₹10").amount)
        assertEquals("320", ReceiptParser.parse("Amount\n320.00\nUTR: 123456789012").amount)
    }

    @Test fun handlesUnreadableAndFailedPayments() {
        listOf("", "UPI transaction ID 123456789012", "A/c XX4321\n12/10/2026 13:54",
            "INR 0.00", "₹12.345", "Amount: 123456789012", "Paid on 25 Dec 2026").forEach {
            assertEquals(it, "", ReceiptParser.parse(it).amount)
        }
        listOf("Failed", "Pending", "Cancelled", "Payment declined").forEach {
            val fields = ReceiptParser.parse(it + "\nPaid to Sam\n₹700")
            assertTrue(fields.unconfirmed)
            assertEquals("", fields.amount)
        }
        assertNull(ReceiptParser.parse("Paid to: Sam\n31 Feb 2026").dateMillis)
    }

    @Test fun paytmAndInlineReceipts() {
        val receipt = ReceiptParser.parse("Money paid to Local Bakery ₹ 125.00\n19/12/2026\nPaytm")
        assertEquals("Local Bakery", receipt.name)
        assertEquals("125", receipt.amount)
        val inline = ReceiptParser.parse("Payment of INR119.90 to Sunrise Books via UPI")
        assertEquals("Sunrise Books", inline.name)
        assertEquals("119.9", inline.amount)
    }

    @Test fun doesNotUseRecipientsAccountOrUpiAddressForTheSender() {
        val receipt = ReceiptParser.parse("Paid to\nstore@upi\nTo account XX4321\n₹450")
        assertEquals("", receipt.name)
        assertNull(receipt.accountEnding)
        assertNull(receipt.matchingAccount(listOf(sbi, other)))
    }
}
