package com.suhasofficially.vault.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.suhasofficially.vault.R
import java.io.OutputStream

// A preview stores vector instructions, never a file or a bitmap for every page. The export
// replays the exact same pages, even if the ledger changes while the file picker is open.
internal object PdfExporter {
    const val WIDTH = 595
    const val HEIGHT = 842
    private const val LEFT = 26f
    private const val BODY = 543f
    private const val BOTTOM = 786f
    private const val LINE = 15f
    private val ink = Color.rgb(24, 27, 34)
    private val dark = Color.rgb(17, 20, 24)
    private val surface = Color.rgb(42, 41, 47)
    private val muted = Color.rgb(85, 94, 105)
    private val divider = Color.rgb(223, 228, 232)
    private val pale = Color.rgb(245, 247, 249)
    private val green = Color.rgb(0, 111, 74)
    private val red = Color.rgb(183, 36, 54)
    private fun tone(value: ReportTone) = when (value) {
        ReportTone.IN -> green
        ReportTone.OUT -> red
        ReportTone.DEFAULT -> ink
    }

    private fun Paint.font(size: Float, bold: Boolean) {
        textSize = size
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    internal class Page {
        private val marks = mutableListOf<(Canvas, Paint) -> Unit>()
        private val words = StringBuilder()
        val description get() = words.toString()

        fun box(x: Float, y: Float, w: Float, h: Float, color: Int, radius: Float = 0f) {
            marks.add { canvas, paint ->
                paint.color = color
                canvas.drawRoundRect(x, y, x+w, y+h, radius, radius, paint)
            }
        }

        fun text(value: String, x: Float, y: Float, width: Float, size: Float,
                 color: Int, bold: Boolean = false, right: Boolean = false) {
            if (value.isBlank()) return
            words.appendLine(value)
            marks.add { canvas, paint ->
                paint.font(size, bold)
                paint.color = color
                val length = paint.measureText(value)
                if (length > width) paint.textSize = size * width / length
                canvas.drawText(value, if (right) x+width-paint.measureText(value) else x, y, paint)
            }
        }

        fun draw(context: Context, canvas: Canvas) {
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            marks.forEach { it(canvas, paint) }
            context.getDrawable(R.drawable.vault_)?.mutate()?.apply {
                setBounds(10, -1, 76, 65)
                draw(canvas)
            }
        }
    }

    fun layout(context: Context, report: FinancialReport, accent: Int): List<Page> =
        Layout(context, report, accent).build()

    fun write(context: Context, out: OutputStream, report: FinancialReport, accent: Int) =
        write(context, out, layout(context, report, accent))

    fun write(context: Context, out: OutputStream, pages: List<Page>) {
        val doc = PdfDocument()
        try {
            pages.forEachIndexed { i, page ->
                val sheet = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, i+1).create())
                try { page.draw(context, sheet.canvas) } finally { doc.finishPage(sheet) }
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    internal fun draw(context: Context, report: FinancialReport, accent: Int, next: (Int) -> Canvas) {
        layout(context, report, accent).forEachIndexed { i, page -> page.draw(context, next(i+1)) }
    }

    private data class Column(val title: Int, val width: Float, val right: Boolean = false)
    private data class Cell(val text: String, val color: Int = ink, val bold: Boolean = false,
                            val caption: String = "")

    private class Layout(val context: Context, val report: FinancialReport, val accent: Int) {
        private val pages = mutableListOf<Page>()
        private val page get() = pages.last()
        private val measure = Paint(Paint.ANTI_ALIAS_FLAG)
        private var y = 0f
        private val columns = when (report.kind) {
            ReportKind.STATEMENT -> listOf(Column(R.string.fr_date, 84f), Column(R.string.pdf_description, 149f),
                Column(R.string.pdf_category, 99f), Column(R.string.v_account, 105f), Column(R.string.pdf_amount, 106f, true))
            ReportKind.CASH -> listOf(Column(R.string.v_account, 159f), Column(R.string.fr_in, 122f, true),
                Column(R.string.fr_out, 122f, true), Column(R.string.fr_net, 140f, true))
            ReportKind.MONTH -> listOf(Column(R.string.fr_metric, 201f), Column(R.string.fr_detail, 204f),
                Column(R.string.fr_result, 138f, true))
            ReportKind.CATEGORIES -> listOf(Column(R.string.pdf_category, 198f), Column(R.string.fr_share, 193f),
                Column(R.string.pdf_amount, 152f, true))
            ReportKind.BUDGET -> listOf(Column(R.string.pdf_category, 161f), Column(R.string.fr_progress, 180f),
                Column(R.string.fr_budget_used, 202f, true))
            ReportKind.GOALS -> listOf(Column(R.string.fr_goal, 161f), Column(R.string.fr_progress, 180f),
                Column(R.string.fr_goal_saved, 202f, true))
        }

        private fun newPage() {
            pages.add(Page())
            page.box(0f, 0f, WIDTH.toFloat(), 115f, dark)
            page.box(0f, 112f, WIDTH.toFloat(), 3f, accent)
            page.text("Vault", 67f, 37f, 104f, 15f, Color.WHITE, true)
            page.text(report.period, 175f, 37f, 394f, 12f, accent, true, true)
            page.text(report.title, LEFT, 86f, BODY, 26f, Color.WHITE, true)
            y = 132f
        }

        private fun wrap(input: String, width: Float, size: Float, bold: Boolean = false): List<String> {
            if (input.isBlank()) return emptyList()
            measure.font(size, bold)
            val value = input.replace('\n',' ').replace('\r',' ').replace('\t',' ')
            return buildList {
                var start = 0
                while (start < value.length) {
                    var stop = start + measure.breakText(value, start, value.length, true, width, null)
                    if (stop < value.length) {
                        val space = value.lastIndexOf(' ', stop)
                        if (space > start) stop = space + 1
                        else if (stop > start && value[stop].isLowSurrogate()) stop--
                    }
                    if (stop <= start) stop = value.offsetByCodePoints(start, 1)
                    add(value.substring(start, stop).trimEnd())
                    start = stop
                }
            }
        }

        private fun paragraph(text: String, size: Float) {
            if (text.isBlank()) return
            for (line in wrap(text, BODY, size)) {
                if (y + LINE > BOTTOM) newPage()
                page.text(line, LEFT, y+11f, BODY, size, muted)
                y += LINE
            }
            y += 12f
        }

        private fun highlights() {
            val items = report.highlights
            if (items.isEmpty()) return
            if (y + 84f > BOTTOM) newPage()
            val width = (BODY + 9f) / items.size - 9f
            items.forEachIndexed { i, stat ->
                val x = LEFT + i * (width+9f)
                val color = when (stat.tone) {
                    ReportTone.IN -> Color.rgb(229, 247, 239)
                    ReportTone.OUT -> Color.rgb(255, 237, 239)
                    ReportTone.DEFAULT -> pale
                }
                page.box(x, y, width, 68f, color, 10f)
                page.text(stat.label, x+13f, y+22f, width-26f, 10.5f, muted, true)
                page.text(stat.value, x+13f, y+49f, width-26f, 18f, tone(stat.tone), true)
            }
            y += 84f
        }

        private fun header() {
            page.box(LEFT, y, BODY, 30f, surface, 6f)
            var x = LEFT
            for (col in columns) {
                page.text(context.getString(col.title), x+8f, y+19f, col.width-16f, 10.5f,
                    if (col === columns.last()) accent else Color.WHITE, true, col.right)
                x += col.width
            }
            y += 31f
        }

        private fun cells(row: ReportLine): List<Cell> {
            val result = Cell(row.value, tone(row.tone), true)
            val tx = row.statement
            val cash = row.cash
            return when {
                tx != null -> listOf(Cell(tx.date, muted), Cell(row.label, ink, true,
                    listOf(tx.type, tx.note).filter(String::isNotBlank).joinToString(" · ")),
                    Cell(tx.category), Cell(tx.account), result)
                cash != null -> listOf(Cell(row.label, ink, true), Cell(cash.incoming, green),
                    Cell(cash.outgoing, red), result)
                report.kind == ReportKind.STATEMENT -> listOf(Cell(""), Cell(row.label, ink, true, row.detail),
                    Cell(""), Cell(""), result)
                else -> listOf(Cell(row.label, ink, true), Cell(row.detail, muted), result)
            }
        }

        private fun tableRow(index: Int, row: ReportLine) {
            val cells = cells(row)
            val lines = cells.mapIndexed { i, cell ->
                val col = columns[i]
                if (col.right) listOf(cell.text) else wrap(cell.text, col.width-16f, 10.5f, cell.bold)
            }
            val captions = cells.mapIndexed { i, cell -> wrap(cell.caption, columns[i].width-16f, 9.5f) }
            val count = cells.indices.maxOf { lines[it].size + captions[it].size }.coerceAtLeast(1)
            val padding = if (row.progress == null) 16f else 30f
            // Keep regular rows together. Only a row taller than a fresh page can span sheets.
            var start = 0
            while (start < count) {
                val headerHeight = if (index == 0 && start == 0) 31f else 0f
                val remaining = padding + (count-start)*LINE
                val fitsFreshPage = remaining <= BOTTOM - 132f - 31f
                val required = if (fitsFreshPage) remaining else padding + 2*LINE
                if (y + headerHeight + required > BOTTOM || start > 0) {
                    newPage()
                    header()
                } else if (headerHeight > 0f) header()
                val stop = minOf(count, start + ((BOTTOM-y-padding)/LINE).toInt().coerceAtLeast(1))
                val height = padding + (stop-start)*LINE
                if (index % 2 == 1) page.box(LEFT, y, BODY, height, pale)
                var x = LEFT
                cells.forEachIndexed { i, cell ->
                    val col = columns[i]
                    for (line in start until stop) {
                        val caption = line >= lines[i].size
                        val text = if (caption) captions[i].getOrNull(line - lines[i].size) else lines[i][line]
                        if (text != null) page.text(text, x+8f, y+19f+(line-start)*LINE, col.width-16f,
                            if (caption) 9.5f else 10.5f, if (caption) muted else cell.color,
                            !caption && cell.bold, col.right)
                    }
                    x += col.width
                }
                if (stop == count && row.progress != null) {
                    val w = columns.first().width-16f
                    val top = y+height-16f
                    page.box(LEFT+8f, top, w, 5f, divider, 2.5f)
                    val color = row.barColor ?: if (row.tone == ReportTone.OUT) red else green
                    page.box(LEFT+8f, top, w*row.progress.coerceIn(0f, 1f), 5f, color, 2.5f)
                }
                y += height
                page.box(LEFT, y-0.6f, BODY, 0.6f, divider)
                start = stop
            }
        }

        fun build(): List<Page> {
            newPage()
            paragraph(report.scope, 11.5f)
            highlights()
            paragraph(report.note, 10f)
            if (report.lines.isEmpty() && report.kind != ReportKind.BUDGET) {
                paragraph(context.getString(R.string.v_none), 11f)
            }
            report.lines.forEachIndexed(::tableRow)
            pages.forEachIndexed { i, sheet ->
                sheet.box(LEFT, 798f, BODY, 1f, divider)
                sheet.text("Vault   /   " + report.title, LEFT, 819f, 370f, 10f, muted, true)
                sheet.text(context.getString(R.string.fr_page, i+1, pages.size), 405f, 819f, 164f, 10f, muted, right = true)
            }
            return pages
        }
    }
}
