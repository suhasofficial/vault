package com.suhasofficially.vault.ui

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.VaultTransaction
import java.time.LocalDate
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonthPdfTest {
    @Test fun exportAndReopenMultiplePages() {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val file = File.createTempFile("report", ".pdf", cache)
        try {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val day = LocalDate.of(2026, 12, 18)
            val bank = Account("a", "Everyday", "Savings", 0.0, "wallet", "#305430")
            val rows = List(65) { n ->
                val income = n % 2 == 0
                Movement(day, VaultTransaction(n.toString(), "Example $n", "Optional note", 10.50,
                    if (income) "income" else "expense", if (income) "Pay" else "Food", bank.id, day.toString()))
            }
            val report = ReportBuilder(context, "₹").movementReport(ReportKind.STATEMENT,
                Movements(rows, 0), day, day, listOf(bank), true)
            val pages = PdfExporter.layout(context, report, android.graphics.Color.GREEN)
            file.outputStream().use { PdfExporter.write(context, it, pages) }
            val pdf = PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
            try {
                assertEquals(pages.size, pdf.pageCount)
                org.junit.Assert.assertTrue(pdf.pageCount >= 3)
                val page = pdf.openPage(2)
                try {
                    assertEquals(595, page.width)
                } finally {
                    page.close()
                }
            } finally {
                pdf.close()
            }
        } finally {
            file.delete()
        }
    }
}
