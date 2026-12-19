package com.suhasofficially.vault.receipt

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Runs the bundled recognizer and Android's native decoders on a device, using synthetic payments. */
@RunWith(AndroidJUnit4::class)
class ReceiptReaderTest {
    private fun drawReceipt(canvas: Canvas) {
        canvas.drawColor(Color.WHITE)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 48f; color = Color.BLACK }
        canvas.drawText("Paid to Metro Travel", 64f, 140f, text)
        canvas.drawText("Amount paid: INR 250.50", 64f, 260f, text)
    }

    @Test fun image() = checkScan("image/png") { file ->
        val image = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        drawReceipt(Canvas(image))
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }

    @Test fun firstPdfPage() = checkScan("application/pdf") { file ->
        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(900, 1200, 1).create())
            drawReceipt(page.canvas)
            pdf.finishPage(page)
            file.outputStream().use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
    }

    private fun checkScan(mime: String, create: (File) -> Unit) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val share = ReceiptShare(Uri.parse("content://test.payment/receipt"), mime, "")
        val folder = File(app.cacheDir, share.id).apply { mkdirs() }
        val original = File(folder, "fixture")
        try {
            create(original)
            val provider = object : ContentProvider() {
                override fun onCreate() = true
                override fun getType(uri: Uri) = mime
                override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
                    require(uri == share.uri && mode == "r")
                    return ParcelFileDescriptor.open(original, ParcelFileDescriptor.MODE_READ_ONLY)
                }
                override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
                override fun insert(uri: Uri, values: ContentValues?): Uri? = null
                override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
                override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
            }
            val context = object : ContextWrapper(app) {
                override fun getContentResolver(): ContentResolver = ContentResolver.wrap(provider)
                override fun checkUriPermission(uri: Uri, pid: Int, uid: Int, flags: Int) =
                    if (uri == share.uri) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
            }
            val draft = runBlocking(Dispatchers.IO) { ReceiptReader.read(context, share, folder) }
            assertEquals("250.5", draft.fields.amount)
            assertTrue(draft.fields.name.contains("Metro Travel", ignoreCase = true))
            assertTrue(original.readBytes().contentEquals(requireNotNull(draft.attachment).readBytes()))
        } finally {
            folder.deleteRecursively()
        }
    }
}
