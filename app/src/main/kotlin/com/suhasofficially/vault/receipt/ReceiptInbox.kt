package com.suhasofficially.vault.receipt

import com.suhasofficially.vault.R as VaultRes
import android.app.Application
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Holds incoming grants across configuration changes. Reading starts after Vault unlocks. */
internal class ReceiptInbox(application: Application) : AndroidViewModel(application) {
    private val context = application
    private val waiting = ArrayDeque<ReceiptShare>()
    private var reading: Job? = null
    private var unlocked = false
    var current by mutableStateOf<ReceiptShare?>(null)
        private set
    var draft by mutableStateOf<ReceiptDraft?>(null)
        private set
    var saving by mutableStateOf(false)
        private set

    fun receive(intent: Intent) {
        val share = ReceiptShare.from(intent) ?: return
        if (current == null) current = share else waiting.addLast(share)
        readIfReady()
    }

    fun setUnlocked(value: Boolean) {
        unlocked = value
        readIfReady()
    }

    private fun folder(share: ReceiptShare) = File(context.cacheDir, "shared-receipt-" + share.id)

    private fun readIfReady() {
        val share = current ?: return
        if (!unlocked || reading != null || draft != null) return
        val dir = folder(share)
        reading = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { ReceiptReader.read(context, share, dir) }
            if (current === share) draft = result
        }
    }

    fun dismiss() {
        if (saving) return
        val share = current ?: return
        clearFiles(share)
        draft = null
        current = waiting.removeFirstOrNull()
        readIfReady()
    }

    fun confirm(reviewed: ReceiptDraft, path: String?, add: suspend (String?) -> Unit) {
        if (draft !== reviewed || saving) return
        saving = true
        viewModelScope.launch {
            val saved = if (path == null) null else withContext(Dispatchers.IO) {
                val source = File(path)
                val receipts = File(context.filesDir, "receipts")
                val destination = File(receipts, "receipt_" + reviewed.id + "." + source.extension)
                if (source.parentFile == reviewed.folder && source.isFile &&
                    (receipts.isDirectory || receipts.mkdirs()) && source.renameTo(destination)
                ) destination.absolutePath else null
            }
            if (path != null && saved == null) {
                saving = false
                Toast.makeText(context, context.getString(VaultRes.string.ui_couldn_t_keep_the_receipt_replace_or), Toast.LENGTH_LONG).show()
                return@launch
            }
            try {
                add(saved)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A rejected plan payment must leave its receipt available for a retry.
                if (saved != null && path != null) withContext(Dispatchers.IO) {
                    File(saved).renameTo(File(path))
                }
                Toast.makeText(context, VaultRes.string.post_failed, Toast.LENGTH_LONG).show()
                return@launch
            } finally {
                saving = false
            }
            dismiss()
        }
    }

    private fun clearFiles(share: ReceiptShare) {
        val dir = folder(share)
        val job = reading
        reading = null
        if (job == null) dir.deleteRecursively() else {
            job.invokeOnCompletion { dir.deleteRecursively() }
            job.cancel()
        }
    }

    override fun onCleared() {
        current?.let(::clearFiles)
        super.onCleared()
    }
}
