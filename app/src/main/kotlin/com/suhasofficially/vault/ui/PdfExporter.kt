package com.suhasofficially.vault.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.suhasofficially.vault.R
import java.io.OutputStream

/** Draw directly to a print-sized canvas. Keep the title, date and page number on every sheet. */
internal object PdfExporter {
    private const val WIDTH = 595
    private const val HEIGHT = 842
    private const val LIMIT = 782f
    private val black = Color.rgb(11,12,15)
    private val surface = Color.rgb(42,41,47)
    private val muted = Color.rgb(83,89,98)
    private val line = Color.rgb(226,229,232)

    fun write(context: Context, out: OutputStream, report: FinancialReport, accent: Int) {
        val doc = PdfDocument()
        var sheet: PdfDocument.Page? = null
        try {
            try {
                draw(context,report,accent) { number ->
                    val previous = sheet
                    sheet = null
                    previous?.let(doc::finishPage)
                    val page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH,HEIGHT,number).create())
                    sheet = page
                    page.canvas
                }
            } finally {
                sheet?.let(doc::finishPage)
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    internal fun draw(context: Context, report: FinancialReport, accent: Int, next: (Int) -> Canvas) {
        val logo = context.getDrawable(R.drawable.vault_)?.mutate()
        val text = Paint(Paint.ANTI_ALIAS_FLAG)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val regular = Typeface.create("sans-serif",Typeface.NORMAL)
        val bold = Typeface.create("sans-serif",Typeface.BOLD)
        var number = 0
        lateinit var canvas: Canvas
        var y = 0f
        fun style(size: Float, color: Int, heavy: Boolean = false) {
            text.color = color
            text.typeface = if (heavy) bold else regular
            text.textSize = size
        }
        fun box(x: Float, top: Float, w: Float, h: Float, color: Int, radius: Float = 0f) {
            fill.color = color
            canvas.drawRoundRect(x,top,x+w,top+h,radius,radius,fill)
        }
        fun put(value: String, x: Float, baseline: Float, width: Float, right: Boolean = false) {
            val size = text.textSize
            val length = text.measureText(value)
            if (length > width) text.textSize = size * width / length
            canvas.drawText(value, if (right) x + width - text.measureText(value) else x, baseline, text)
            text.textSize = size
        }
        fun page() {
            canvas = next(++number)
            canvas.drawColor(Color.WHITE)
            box(0f,0f,595f,115f,black)
            box(0f,112f,595f,3f,accent)
            logo?.apply { setBounds(16,-3,86,67); draw(canvas) }
            style(14f,Color.WHITE,true)
            put("Vault",78f,37f,110f)
            style(11f,Color.LTGRAY)
            put(report.period,206f,37f,353f,true)
            style(25f,Color.WHITE,true)
            put(report.title,36f,87f,523f)
            box(36f,797f,523f,1f,line)
            style(10f,muted)
            put("Vault  /  " + report.title,36f,818f,428f)
            put(number.toString().padStart(2,'0'),478f,818f,81f,true)
            y = 137f
        }
        fun room(h: Float) { if (y+h > LIMIT) page() }
        // Wrap names, notes and translated labels. Never truncate money or let it run into the next column.
        fun wrap(value: String, width: Float, size: Float, heavy: Boolean = false): List<String> {
            style(size,black,heavy)
            val body = value.replace('\n',' ').replace('\r',' ')
            return buildList {
                var start = 0
                while (start < body.length) {
                    var stop = start + text.breakText(body,start,body.length,true,width,null).coerceAtLeast(1)
                    if (stop < body.length) {
                        val space = body.lastIndexOf(' ',stop)
                        if (space > start) stop = space + 1
                        else if (Character.isLowSurrogate(body[stop])) stop--
                    }
                    if (stop == start) stop = body.offsetByCodePoints(start,1)
                    add(body.substring(start,stop).trimEnd())
                    start = stop
                }
            }
        }
        fun paragraph(value: String) {
            if (value.isBlank()) return
            for (part in wrap(value,523f,11f)) {
                room(16f)
                style(11f,muted)
                put(part,36f,y+11f,523f)
                y += 16f
            }
            y += 12f
        }
        page()
        paragraph(report.scope)
        val cells = report.highlights
        if (cells.isNotEmpty()) {
            room(86f)
            val width = 523f / cells.size
            box(36f,y,523f,72f,surface,13f)
            cells.forEachIndexed { i, stat ->
                val x = 36f + i * width
                if (i > 0) box(x,y+13f,1f,46f,Color.DKGRAY)
                style(11f,Color.LTGRAY)
                put(stat.label,x+12f,y+24f,width-24f)
                style(17f,if (i == cells.lastIndex) accent else Color.WHITE,true)
                put(stat.value,x+12f,y+51f,width-24f)
            }
            y += 89f
        }
        paragraph(report.note)
        for (row in report.lines) {
            val left = wrap(row.label,296f,12f,true).ifEmpty { listOf("") }
            val detail = wrap(row.detail,523f,10.5f)
            val height = left.size*16f + detail.size*14f + if (row.progress == null) 20f else 32f
            room(minOf(height,640f))
            y += 8f
            left.forEachIndexed { i, part ->
                room(16f)
                style(12f,black,true)
                put(part,36f,y+12f,296f)
                if (i == 0) put(row.value,344f,y+12f,215f,true)
                y += 16f
            }
            for (part in detail) {
                room(14f)
                style(10.5f,muted)
                put(part,36f,y+11f,523f)
                y += 14f
            }
            row.progress?.let {
                room(19f)
                box(36f,y+5f,523f,6f,surface,3f)
                if (it > 0f) box(36f,y+5f,523f*it,6f,accent,3f)
                y += 12f
            }
            box(36f,y+8f,523f,.7f,line)
            y += 12f
        }
    }
}
