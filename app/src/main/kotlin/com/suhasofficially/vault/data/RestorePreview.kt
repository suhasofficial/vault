package com.suhasofficially.vault.data

import android.content.Context
import android.net.Uri
import com.suhasofficially.vault.R
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONException
import org.json.JSONObject

internal fun restoreProblem(error: Exception, committed: Boolean = false): Int = when {
    committed -> R.string.snapshot_partial
    error is ZipException || error is JSONException || error is IllegalArgumentException ->
        R.string.snapshot_invalid
    error is IOException || error is SecurityException -> R.string.snapshot_storage
    else -> R.string.snapshot_unchanged
}

internal fun InputStream.readVaultSnapshot(receipt: ((String, InputStream) -> Unit)? = null): JSONObject =
    buffered().use { input ->
        input.mark(4)
        val archive = input.read() == 0x50 && input.read() == 0x4b
        input.reset()
        if (!archive) return@use JSONObject(input.bufferedReader().readText().removePrefix("\uFEFF"))
        var data: JSONObject? = null
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "backup_data.json") {
                    require(data == null)
                    data = JSONObject(zip.readBytes().decodeToString().removePrefix("\uFEFF"))
                    if (receipt == null) break
                } else if (!entry.isDirectory && entry.name.startsWith("receipts/")) {
                    receipt?.invoke(entry.name.substringAfterLast('/'), zip)
                }
                zip.closeEntry()
            }
        }
        requireNotNull(data)
    }

internal class RestorePreview(
    val stream: FileInputStream, val date: Long?, val wallets: Int, val entries: Int
)

// A document provider can supply a one-use pipe. Preview and restore exactly the same bytes.
// Unlink before writing any data, so even process death leaves no backup file on disk.
internal suspend fun Context.previewRestore(uri: Uri): RestorePreview {
    val temp = File.createTempFile("preview-", ".tmp", noBackupFilesDir)
    val input = temp.inputStream()
    try {
        temp.outputStream().use { out ->
            if (!temp.delete()) throw IOException()
            val source = contentResolver.openInputStream(uri) ?: throw IOException()
            source.use {
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = it.read(buffer)
                    if (count < 0) break
                    out.write(buffer, 0, count)
                }
            }
        }
        val json = object : FilterInputStream(input) {
            override fun close() = Unit
        }.readVaultSnapshot()
        json.validateSnapshot()
        input.channel.position(0)
        return RestorePreview(input, json.optLong("createdAt").takeIf { it > 0 },
            json.getJSONArray("accounts").length(), json.getJSONArray("transactions").length())
    } catch (e: Throwable) {
        input.close()
        throw e
    } finally {
        temp.delete()
    }
}
