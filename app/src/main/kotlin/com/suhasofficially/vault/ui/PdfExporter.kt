package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import android.content.ContentValues
import android.content.Context
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.reportEntry
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import com.suhasofficially.vault.data.model.VaultTransaction
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object PdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val ROW_HEIGHT = 22f

    fun exportTransactions(
        context: Context,
        transactions: List<VaultTransaction>,
        currencySymbol: String
    ): File? {
        val pdfDocument = PdfDocument()
        val paint = Paint()
        val titlePaint = Paint()

        // Sort: Old to New (Excel style)
        val sortedTransactions = transactions.sortedBy { it.date.toLongOrNull() ?: 0L }

        var yPosition = 40f
        var pageNumber = 1
        var myPage: PdfDocument.Page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas: Canvas = myPage.canvas
        canvas.drawColor(AndroidColor.WHITE)

        // Header
        titlePaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        titlePaint.textSize = 18f
        titlePaint.color = AndroidColor.BLACK
        canvas.drawText(context.getString(R.string.pdf_title), MARGIN, yPosition, titlePaint)
        yPosition += 25f

        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        paint.textSize = 9f
        paint.color = AndroidColor.BLACK
        canvas.drawText(context.getString(R.string.pdf_generated, sdf.format(Date())), MARGIN, yPosition, paint)
        yPosition += 12f
        canvas.drawText(context.resources.getQuantityString(R.plurals.ledger_rows, sortedTransactions.size, sortedTransactions.size), MARGIN, yPosition, paint)
        yPosition += 25f

        // Table Headers
        yPosition = drawTableHeader(context, canvas, yPosition, paint)

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 9f
        val dateSdf = SimpleDateFormat("dd/MM/yy", Locale.getDefault())

        sortedTransactions.forEachIndexed { index, tx ->
            if (yPosition > PAGE_HEIGHT - 60) {
                pdfDocument.finishPage(myPage)
                pageNumber++
                myPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = myPage.canvas
                canvas.drawColor(AndroidColor.WHITE)
                yPosition = 40f
                yPosition = drawTableHeader(context, canvas, yPosition, paint)
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                paint.textSize = 9f
            }

            // Alternating row background for Excel look
            if (index % 2 != 0) {
                paint.color = AndroidColor.rgb(245, 245, 245)
                paint.style = Paint.Style.FILL
                canvas.drawRect(MARGIN, yPosition, PAGE_WIDTH - MARGIN, yPosition + ROW_HEIGHT, paint)
            }

            yPosition = drawTableRow(canvas, yPosition, tx, paint, dateSdf, currencySymbol)
        }

        // Summary Section at the Bottom
        if (yPosition > PAGE_HEIGHT - 250) { // Check if enough space for summary, else new page
            pdfDocument.finishPage(myPage)
            pageNumber++
            myPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = myPage.canvas
            canvas.drawColor(AndroidColor.WHITE)
            yPosition = 40f
        } else {
            yPosition += 30f
        }

        drawSummarySection(context, canvas, yPosition, sortedTransactions.mapNotNull { it.reportEntry() }, currencySymbol)

        pdfDocument.finishPage(myPage)

        val fileName = "Vault_Report_${System.currentTimeMillis()}.pdf"
        val tempFile = File(context.cacheDir, fileName)

        return try {
            pdfDocument.writeTo(FileOutputStream(tempFile))
            tempFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            pdfDocument.close()
        }
    }

    private fun drawTableHeader(context: Context, canvas: Canvas, yPos: Float, paint: Paint): Float {
        val top = yPos
        val bottom = yPos + ROW_HEIGHT
        
        paint.color = AndroidColor.rgb(220, 230, 241) // Excel light blue header
        paint.style = Paint.Style.FILL
        canvas.drawRect(MARGIN, top, PAGE_WIDTH - MARGIN, bottom, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = AndroidColor.DKGRAY
        canvas.drawRect(MARGIN, top, PAGE_WIDTH - MARGIN, bottom, paint)
        
        // Vertical lines
        canvas.drawLine(MARGIN + 70f, top, MARGIN + 70f, bottom, paint)
        canvas.drawLine(MARGIN + 250f, top, MARGIN + 250f, bottom, paint)
        canvas.drawLine(PAGE_WIDTH - MARGIN - 100f, top, PAGE_WIDTH - MARGIN - 100f, bottom, paint)

        paint.style = Paint.Style.FILL
        paint.color = AndroidColor.BLACK
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 10f
        val textY = yPos + 15f
        canvas.drawText(context.getString(R.string.pdf_date), MARGIN + 5f, textY, paint)
        canvas.drawText(context.getString(R.string.pdf_description), MARGIN + 75f, textY, paint)
        canvas.drawText(context.getString(R.string.pdf_category), MARGIN + 255f, textY, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(context.getString(R.string.pdf_amount), PAGE_WIDTH - MARGIN - 5f, textY, paint)
        paint.textAlign = Paint.Align.LEFT
        
        return bottom
    }

    private fun drawTableRow(canvas: Canvas, yPos: Float, tx: VaultTransaction, paint: Paint, dateSdf: SimpleDateFormat, currencySymbol: String): Float {
        val top = yPos
        val bottom = yPos + ROW_HEIGHT
        
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.5f
        paint.color = AndroidColor.LTGRAY
        canvas.drawRect(MARGIN, top, PAGE_WIDTH - MARGIN, bottom, paint)
        
        canvas.drawLine(MARGIN + 70f, top, MARGIN + 70f, bottom, paint)
        canvas.drawLine(MARGIN + 250f, top, MARGIN + 250f, bottom, paint)
        canvas.drawLine(PAGE_WIDTH - MARGIN - 100f, top, PAGE_WIDTH - MARGIN - 100f, bottom, paint)

        paint.style = Paint.Style.FILL
        paint.color = AndroidColor.BLACK
        val textY = yPos + 15f
        
        val timestamp = tx.date.toLongOrNull() ?: 0L
        val dateStr = if (timestamp != 0L) dateSdf.format(Date(timestamp)) else "N/A"
        canvas.drawText(dateStr, MARGIN + 5f, textY, paint)
        
        val displayName = if (tx.name.length > 35) tx.name.substring(0, 32) + "..." else tx.name
        canvas.drawText(displayName, MARGIN + 75f, textY, paint)
        
        val categoryName = if (tx.category.length > 25) tx.category.substring(0, 22) + "..." else tx.category
        canvas.drawText(categoryName, MARGIN + 255f, textY, paint)
        
        val amountStr = "${if (tx.type == "expense") "-" else "+"}$currencySymbol${String.format(Locale.getDefault(), "%.2f", tx.amount)}"
        if (tx.type == "expense") paint.color = AndroidColor.RED else paint.color = AndroidColor.parseColor("#2E7D32")
        
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(amountStr, PAGE_WIDTH - MARGIN - 5f, textY, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.color = AndroidColor.BLACK
        
        return bottom
    }

    private fun drawSummarySection(context: Context, canvas: Canvas, yPos: Float, transactions: List<VaultTransaction>, currencySymbol: String) {
        val paint = Paint()
        var currentY = yPos

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 14f
        canvas.drawText(context.getString(R.string.pdf_summary), MARGIN, currentY, paint)
        currentY += 25f

        val income = transactions.filter { it.type == "income" }.sumOf { it.amount }
        val expense = transactions.filter { it.type == "expense" }.sumOf { it.amount }
        
        // Income vs Expense Bars
        val barHeight = 15f
        val maxBarWidth = 200f
        val total = (income + expense.coerceAtLeast(0.0)).coerceAtLeast(1.0)
        
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        
        // Income Bar
        paint.color = AndroidColor.parseColor("#4CAF50")
        val incWidth = (income / total * maxBarWidth).toFloat().coerceAtLeast(2f)
        canvas.drawRect(MARGIN, currentY, MARGIN + incWidth, currentY + barHeight, paint)
        paint.color = AndroidColor.BLACK
        canvas.drawText(context.getString(R.string.pdf_income, currencySymbol, income), MARGIN + incWidth + 10f, currentY + 12f, paint)
        currentY += 25f

        // Expense Bar
        paint.color = AndroidColor.parseColor("#F44336")
        val expWidth = (expense / total * maxBarWidth).toFloat().coerceAtLeast(2f)
        canvas.drawRect(MARGIN, currentY, MARGIN + expWidth, currentY + barHeight, paint)
        paint.color = AndroidColor.BLACK
        canvas.drawText(context.getString(R.string.pdf_expense, currencySymbol, expense), MARGIN + expWidth + 10f, currentY + 12f, paint)
        currentY += 35f

        // Category Pie Chart (Simplified)
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 12f
        canvas.drawText(context.getString(R.string.pdf_top), MARGIN, currentY, paint)
        currentY += 20f

        val categoryExpenses = transactions.filter { it.type == "expense" }
            .groupBy { it.category }
            .mapValues { it.value.sumOf { tx -> tx.amount } }
            .toList()
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(5)

        if (categoryExpenses.isNotEmpty()) {
            val chartRect = RectF(MARGIN, currentY, MARGIN + 120f, currentY + 120f)
            val totalExp = categoryExpenses.sumOf { it.second }.coerceAtLeast(1.0)
            var startAngle = 0f
            
            val colors = listOf("#2196F3", "#FF9800", "#9C27B0", "#00BCD4", "#4CAF50")
            
            categoryExpenses.forEachIndexed { i, (cat, amt) ->
                val sweepAngle = (amt / totalExp * 360f).toFloat()
                paint.color = AndroidColor.parseColor(colors[i % colors.size])
                paint.style = Paint.Style.FILL
                canvas.drawArc(chartRect, startAngle, sweepAngle, true, paint)
                
                // Legend
                val legendX = MARGIN + 140f
                val legendY = currentY + (i * 20f) + 15f
                canvas.drawRect(legendX, legendY - 10f, legendX + 10f, legendY, paint)
                
                paint.color = AndroidColor.BLACK
                paint.textSize = 9f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText("$cat: $currencySymbol${String.format(Locale.getDefault(), "%.0f", amt)}", legendX + 15f, legendY, paint)
                
                startAngle += sweepAngle
            }
        } else {
            canvas.drawText(context.getString(R.string.pdf_empty), MARGIN, currentY, paint)
        }
    }
    
    fun saveToDownloads(context: Context, sourceFile: File): Boolean {
        val fileName = sourceFile.name
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            return if (uri != null) {
                try {
                    resolver.openOutputStream(uri).use { output ->
                        sourceFile.inputStream().use { input -> input.copyTo(output!!) }
                    }
                    Toast.makeText(context, context.getString(VaultRes.string.ui_pdf_saved_to_downloads), Toast.LENGTH_LONG).show()
                    true
                } catch (e: Exception) {
                    e.printStackTrace()
                    false
                }
            } else false
        } else {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val destinationFile = File(downloadsDir, fileName)
            return try {
                sourceFile.inputStream().use { input ->
                    destinationFile.outputStream().use { output -> input.copyTo(output) }
                }
                Toast.makeText(context, context.getString(VaultRes.string.ui_pdf_saved_to_downloads), Toast.LENGTH_LONG).show()
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }
}
