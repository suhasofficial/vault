package com.suhasofficially.vault.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.Color
import com.suhasofficially.vault.R
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.model.*
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.zip.ZipInputStream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "en-rIN")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReportPreviewTest {
    private val context get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val day = LocalDate.of(2026, 12, 28)
    private val start = day.withDayOfMonth(1)
    private val bank = Account("a", "SBI Savings", "Savings", 12000.0, "wallet", "#305430")
    private val cash = bank.copy(id = "b", name = "Cash")
    private val accounts = listOf(bank, cash)
    private val accent = 0xffc6ff00.toInt()

    private fun entry(id: Int, name: String, category: String, amount: Double, income: Boolean = false,
                      account: Account = bank): VaultTransaction {
        val date = start.plusDays(id.toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return VaultTransaction(id.toString(), name, "Private memo", amount,
            if (income) "income" else "expense", category, account.id, date.toString())
    }

    private val transactions = listOf(
        entry(1, "December salary", "Salary", 52500.0, true),
        entry(2, "Rent", "Housing", 13500.0),
        entry(3, "Metro pass", "Transport", 850.0),
        entry(5, "Corner café", "Food", 235.50, account = cash),
        entry(6, "Bookshop", "Education", 678.0),
        entry(9, "Freelance project", "Freelance", 7200.0, true),
        entry(13, "Fresh vegetables", "Groceries", 425.0, account = cash),
        entry(14, "Mobile recharge", "Utilities", 349.0),
        entry(21, "Dinner with friends", "Food", 1240.0)
    )
    private val ledger = LedgerIndex(transactions, LedgerDate(today = day))

    private fun statement(rows: List<VaultTransaction> = transactions, notes: Boolean = false) =
        ReportBuilder(context, "₹").movementReport(ReportKind.STATEMENT, Movements(rows.map {
            Movement(storedDate(it.date)!!, it)
        }, 0), start, day, accounts, notes)

    @Test fun statementUsesTheSameSignedMovementsAndPrivacyOptionsForBothFormats() {
        val report = statement()
        val sheet = report.spreadsheet!!
        val pages = PdfExporter.layout(context, report, accent)
        val text = pages.first().description
        listOf("Date", "Description", "Category", "Account", "Amount", "December salary", "Corner café",
            "Food", "Cash", "SBI Savings", "+₹", "−₹").forEach { assertTrue(it, text.contains(it)) }
        assertEquals("+₹52,500.00", report.lines[0].value)
        assertEquals("−₹235.50", report.lines[3].value)
        assertEquals("₹42,422.50", report.highlights.last().value)
        assertEquals(ReportTone.IN, report.lines[0].tone)
        assertEquals(ReportTone.OUT, report.lines[1].tone)
        assertEquals("2026-12-06", sheet[4][0])
        assertEquals("-235.5", sheet[4][5])
        assertEquals("52500.0", sheet[1][5])
        assertFalse(text.contains("Private memo"))
        assertFalse(sheet.flatten().contains("Private memo"))
        assertEquals(2, reportAccountNames(listOf(bank, cash.copy(name = bank.name))).values.toSet().size)

        val bytes = ByteArrayOutputStream()
        TransactionExporter.writeSheet(bytes, sheet.asSequence(), true)
        val files = ZipInputStream(bytes.toByteArray().inputStream()).use { zip ->
            buildMap {
                while (true) {
                    val file = zip.nextEntry ?: break
                    put(file.name, zip.readBytes().decodeToString())
                }
            }
        }
        val xml = files.getValue("xl/worksheets/sheet1.xml")
        assertTrue(xml.contains("""r="F2" s="2"><v>52500.0"""))
        assertTrue(xml.contains("""r="F5" s="3"><v>-235.5"""))
        assertTrue(xml.contains("state=\"frozen\""))
        assertTrue(xml.contains("autoFilter ref=\"A1:F10\""))
        assertFalse(xml.contains("Private memo"))
        val styles = files.getValue("xl/styles.xml")
        assertTrue(styles.contains("FF006F4A") && styles.contains("FFB72436"))
    }

    @Test fun allReportTypesHaveAPreviewWithTheirOwnColumns() {
        val builder = ReportBuilder(context, "₹")
        val stats = StatsRequest(ledger, StatsPeriod.MONTH, start, day, StatsKind.EXPENSE,
            null, emptyList(), 0.0, emptyList(), Color(0xFF618EE5)).calculate()
        val now = System.currentTimeMillis().toString()
        val reports = mapOf(
            builder.monthly(ledger.review(YearMonth.from(day), null, emptySet()), "All accounts") to R.string.fr_metric,
            builder.categories(stats, StatsKind.EXPENSE, start, day, "All accounts") to R.string.fr_share,
            builder.budget(BudgetSnapshot(listOf(transactions.last().copy(date = now)), listOf(
                Budget("food", "Food", 1200.0), Budget("books", "Education", 800.0)), 0.0, 1, emptyList())) to R.string.fr_budget_used,
            builder.movementReport(ReportKind.CASH, ledger.movements(start, day, setOf("a","b"), true),
                start, day, accounts, false) to R.string.fr_net,
            builder.goals(listOf(SavingsGoal("g","Holiday","",30000.0,18500.0,"","","",false,now)), day) to R.string.fr_goal_saved,
            statement() to R.string.pdf_description
        )
        assertEquals(ReportKind.entries.toSet(), reports.keys.map { it.kind }.toSet())
        for ((report, column) in reports) {
            val pages = PdfExporter.layout(context, report, accent)
            assertTrue(report.title, pages.first().description.contains(context.getString(column)))
            assertEquals(report.kind == ReportKind.STATEMENT, report.spreadsheet != null)
            val bitmap = Bitmap.createBitmap(595,842,Bitmap.Config.ARGB_8888)
            pages.first().draw(context, Canvas(bitmap))
            assertEquals(accent, bitmap.getPixel(10,113))
            bitmap.recycle()
        }
    }

    @Test fun longNotesWrapAcrossSheetsWithoutRepeatingTheAmount() {
        val row = transactions[0].copy(description = "Travel receipt ".repeat(300) + "EndOfNote")
        val report = statement(listOf(row), notes = true)
        val pages = PdfExporter.layout(context, report, accent)
        assertTrue(pages.size > 1)
        assertTrue(pages.all { it.description.contains("Description") && it.description.contains("Account") })
        assertEquals(1, pages.count { it.description.contains(report.lines.single().value) })
        assertTrue(pages.last().description.contains("EndOfNote"))
        assertEquals(row.description, report.spreadsheet!!.last().last())
    }
}
