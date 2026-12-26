package com.suhasofficially.vault.ui

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
            val report = FinancialReport(ReportKind.STATEMENT, "Account statement", "December", "Everyday",
                listOf(ReportLine("Net", "₹10.50")), List(65) { n -> ReportLine("Example $n","₹1.00","Food") }, "")
            file.outputStream().use { PdfExporter.write(context,it,report,android.graphics.Color.GREEN) }
            val pdf = PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
            try {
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
