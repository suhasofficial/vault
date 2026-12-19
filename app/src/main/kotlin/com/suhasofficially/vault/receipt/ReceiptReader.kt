package com.suhasofficially.vault.receipt

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Process
import android.webkit.MimeTypeMap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

internal class ReceiptShare(val uri: Uri?, val mime: String, val text: String) {
    val id = UUID.randomUUID().toString()

    companion object {
        fun from(intent: Intent): ReceiptShare? {
            if (intent.action != Intent.ACTION_SEND ||
                intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
            ) return null
            val mime = intent.type?.substringBefore(';')?.lowercase() ?: return null
            if (!mime.startsWith("image/") && mime != "application/pdf" && mime != "text/plain") return null
            return runCatching {
                val clip = intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)
                val uri = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) ?: clip?.uri
                val text = (intent.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: clip?.text)
                    ?.take(32_000)?.toString().orEmpty()
                if (text.isBlank() && uri == null) null else ReceiptShare(uri, mime, text)
            }.getOrNull()
        }
    }
}

internal data class ReceiptDraft(
    val id: String,
    val fields: ReceiptFields,
    val folder: File,
    val attachment: File?,
    val attachmentFailed: Boolean
)

/** Called on Dispatchers.IO. Keep the attachment in private cache until the user confirms. */
internal object ReceiptReader {
    private const val MAX_BYTES = 12 * 1024 * 1024
    private const val MAX_EDGE = 2048

    suspend fun read(
        context: Context,
        share: ReceiptShare,
        folder: File,
        recognize: (Bitmap) -> String = ::recognizeText
    ): ReceiptDraft {
        var attachment: File? = null
        var scanned = ""
        if (share.uri != null && share.mime != "text/plain") {
            try {
                val uri = share.uri
                require(uri.scheme == "content" && !uri.authority.isNullOrBlank())
                require(uri.authority?.substringAfterLast('@') != context.packageName + ".fileprovider")
                require(context.checkUriPermission(
                    uri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION
                ) == PackageManager.PERMISSION_GRANTED)
                check(folder.isDirectory || folder.mkdirs())
                val source = File(folder, "incoming")
                requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    source.outputStream().use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var total = 0
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            require(total <= MAX_BYTES)
                            output.write(buffer, 0, n)
                        }
                    }
                }
                val (bitmap, suffix) = if (share.mime == "application/pdf") {
                    firstPage(source) to "pdf"
                } else decodeImage(source)
                val staged = File(folder, "shared." + suffix)
                check(source.renameTo(staged))
                attachment = staged
                currentCoroutineContext().ensureActive()
                scanned = recognize(bitmap)
                // On timeout ML Kit may still be using the pixels.
                bitmap.recycle()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A missing grant, unsupported file or OCR failure still permits manual entry.
            }
        }
        val fields = ReceiptParser.parse(scanned + "\n" + share.text)
        return ReceiptDraft(share.id, fields, folder, attachment, share.mime != "text/plain" && attachment == null)
    }

    private fun decodeImage(source: File): Pair<Bitmap, String> {
        var suffix = "img"
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            suffix = MimeTypeMap.getSingleton().getExtensionFromMimeType(info.mimeType) ?: "img"
            val width = info.size.width
            val height = info.size.height
            val scale = MAX_EDGE.toDouble() / maxOf(width, height)
            if (scale < 1) decoder.setTargetSize((width * scale).roundToInt().coerceAtLeast(1),
                (height * scale).roundToInt().coerceAtLeast(1))
        }
        return bitmap to suffix
    }

    private fun firstPage(source: File): Bitmap {
        ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                renderer.openPage(0).use { page ->
                    val scale = MAX_EDGE.toDouble() / maxOf(page.width, page.height)
                    val bitmap = Bitmap.createBitmap(
                        (page.width * scale).roundToInt().coerceIn(1, MAX_EDGE),
                        (page.height * scale).roundToInt().coerceIn(1, MAX_EDGE),
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bitmap
                }
            }
        }
    }

    private fun recognizeText(bitmap: Bitmap): String {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { recognizer ->
            val result = recognizer.process(InputImage.fromBitmap(bitmap, 0))
            return Tasks.await(result, 20, TimeUnit.SECONDS).text
        }
    }
}
