package com.suhasofficially.vault.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ReceiptImageManager {

    private const val RECEIPTS_DIR = "receipts"
    private const val MAX_SIZE_BYTES = 1024 * 1024 // 1MB
    private const val COMPRESSION_QUALITY = 80
    private const val MAX_DIMENSION = 2000

    fun saveFileFromUri(context: Context, uri: Uri, transactionId: String, directory: File? = null): String? {
        val contentResolver = context.contentResolver
        val mimeType = contentResolver.getType(uri) ?: getMimeType(uri)
        
        return if (mimeType?.startsWith("image/") == true) {
            saveImageFromUri(context, uri, transactionId, directory)
        } else if (mimeType == "application/pdf") {
            saveGeneralFileFromUri(context, uri, transactionId, ".pdf", directory)
        } else {
            saveGeneralFileFromUri(context, uri, transactionId, directory = directory)
        }
    }

    private fun getMimeType(uri: Uri): String? {
        val extension = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase())
    }

    private fun saveGeneralFileFromUri(context: Context, uri: Uri, transactionId: String, extension: String? = null, directory: File? = null): String? {
        return try {
            val receiptsDir = directory ?: File(context.filesDir, RECEIPTS_DIR)
            if (!receiptsDir.exists()) receiptsDir.mkdirs()

            val actualExtension = extension ?: getExtensionFromUri(context, uri) ?: ""
            val fileName = "receipt_$transactionId$actualExtension"
            val file = File(receiptsDir, fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output ->
                    input.copyTo(output)
                }
            }
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun getExtensionFromUri(context: Context, uri: Uri): String? {
        val mimeType = context.contentResolver.getType(uri)
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.let { ".$it" }
    }

    fun saveImageFromUri(context: Context, uri: Uri, transactionId: String, directory: File? = null): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri), null, options)
            
            var inSampleSize = 1
            if (options.outHeight > MAX_DIMENSION || options.outWidth > MAX_DIMENSION) {
                val halfHeight = options.outHeight / 2
                val halfWidth = options.outWidth / 2
                while (halfHeight / inSampleSize >= MAX_DIMENSION || halfWidth / inSampleSize >= MAX_DIMENSION) {
                    inSampleSize *= 2
                }
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
            }
            val bitmap = BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri), null, decodeOptions)
            inputStream?.close()
            
            if (bitmap != null) {
                saveBitmap(context, bitmap, transactionId, directory)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun saveBitmap(context: Context, bitmap: Bitmap, transactionId: String, directory: File? = null): String? {
        val receiptsDir = directory ?: File(context.filesDir, RECEIPTS_DIR)
        if (!receiptsDir.exists()) {
            receiptsDir.mkdirs()
        }

        val fileName = "receipt_$transactionId.jpg"
        val file = File(receiptsDir, fileName)

        return try {
            var currentBitmap = bitmap
            if (currentBitmap.width > MAX_DIMENSION || currentBitmap.height > MAX_DIMENSION) {
                val ratio = currentBitmap.width.toFloat() / currentBitmap.height.toFloat()
                val newWidth: Int
                val newHeight: Int
                if (ratio > 1) {
                    newWidth = MAX_DIMENSION
                    newHeight = (MAX_DIMENSION / ratio).toInt()
                } else {
                    newHeight = MAX_DIMENSION
                    newWidth = (MAX_DIMENSION * ratio).toInt()
                }
                currentBitmap = Bitmap.createScaledBitmap(currentBitmap, newWidth, newHeight, true)
            }

            val out = FileOutputStream(file)
            currentBitmap.compress(Bitmap.CompressFormat.JPEG, COMPRESSION_QUALITY, out)
            out.flush()
            out.close()

            if (file.length() > MAX_SIZE_BYTES) {
                val reducedOut = FileOutputStream(file)
                currentBitmap.compress(Bitmap.CompressFormat.JPEG, 60, reducedOut)
                reducedOut.flush()
                reducedOut.close()
            }

            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun isPdf(path: String?): Boolean {
        return path?.lowercase()?.endsWith(".pdf") == true
    }

    fun openFile(context: Context, path: String) {
        try {
            val file = File(path)
            if (!file.exists()) return
            
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val extension = MimeTypeMap.getFileExtensionFromUrl(path)
            val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase()) ?: "application/octet-stream"
            
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open File"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun deleteReceipt(path: String?): Boolean {
        if (path == null) return false
        val file = File(path)
        return if (file.exists()) {
            file.delete()
        } else {
            false
        }
    }
    
    fun clearAllReceipts(context: Context): Long {
        val receiptsDir = File(context.filesDir, RECEIPTS_DIR)
        var deletedCount = 0L
        if (receiptsDir.exists() && receiptsDir.isDirectory) {
            receiptsDir.listFiles()?.forEach {
                if (it.delete()) deletedCount++
            }
        }
        return deletedCount
    }

    fun getStorageUsage(context: Context): Pair<Int, Long> {
        val receiptsDir = File(context.filesDir, RECEIPTS_DIR)
        var count = 0
        var size = 0L
        if (receiptsDir.exists() && receiptsDir.isDirectory) {
            receiptsDir.listFiles()?.forEach {
                count++
                size += it.length()
            }
        }
        return Pair(count, size)
    }
}
