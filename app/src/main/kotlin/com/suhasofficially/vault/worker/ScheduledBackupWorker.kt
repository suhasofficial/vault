package com.suhasofficially.vault.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.suhasofficially.vault.utils.BackupPreferences
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.log10
import kotlin.math.pow

class ScheduledBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = BackupPreferences(applicationContext)
        if (!prefs.isScheduledBackupEnabled) return@withContext Result.success()

        val folderUriStr = prefs.backupFolderUri
        val folderUri = folderUriStr?.toUri()

        fun failure(): Result {
            applicationContext.backupResult(false, false)
            return Result.failure()
        }
        val store = androidx.lifecycle.ViewModelStore()
        try {
            val viewModel = withContext(Dispatchers.Main.immediate) {
                val factory = androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(applicationContext as android.app.Application)
                androidx.lifecycle.ViewModelProvider(store, factory)[MainViewModel::class.java]
            }

            if (prefs.useDrive) {
                val email = prefs.driveAccount?.takeIf { it == prefs.googleAccountEmail }
                    ?: return@withContext failure()
                val drive = com.suhasofficially.vault.utils.DriveBackups.background(applicationContext,email)
                val name = drive.upload(applicationContext,viewModel,true)
                applicationContext.backupResult(false,true,name)
                return@withContext Result.success()
            }

            val timeStamp = SimpleDateFormat("dd_MM_yyyy_HH_mm", Locale.getDefault()).format(Date())
            val fileName = "vault_backup_$timeStamp.vault"

            var savedUri: Uri? = null
            var fileSizeStr = "0 B"
            if (folderUri != null) {
                val directory = DocumentFile.fromTreeUri(applicationContext, folderUri)
                val file = directory?.createFile("application/octet-stream", fileName)
                file?.let { docFile ->
                    val uri = docFile.uri
                    applicationContext.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        val bytesWritten = viewModel.writeZipBackupToStream(outputStream, applicationContext)
                        fileSizeStr = formatFileSize(bytesWritten)
                    }
                    if (fileSizeStr != "0 B") savedUri = uri
                }

                // Auto-delete old backups if limit is set
                val limit = prefs.autoDeleteVersions
                if (limit > 0 && savedUri != null) {
                    val backupFiles = directory?.listFiles()
                        ?.filter { it.name?.startsWith("vault_backup_") == true && it.name?.endsWith(".vault") == true }
                        ?.sortedByDescending { it.lastModified() }
                    
                    if (backupFiles != null && backupFiles.size > limit) {
                        backupFiles.filter { it.uri != savedUri }.drop(limit - 1).forEach { it.delete() }
                    }
                }
            } else {
                return@withContext failure()
            }

            if (savedUri != null) {
                prefs.lastBackupTime = System.currentTimeMillis()
                prefs.lastBackupSize = fileSizeStr
                prefs.lastBackupPath = fileName

                applicationContext.backupResult(false, true, fileName)
                Result.success()
            } else {
                failure()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: com.suhasofficially.vault.utils.DriveConsentRequired) {
            applicationContext.backupResult(false,false,applicationContext.getString(com.suhasofficially.vault.R.string.drive_reconnect))
            Result.failure()
        } catch (e: Exception) {
            failure()
        } finally {
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main.immediate) { store.clear() }
        }
    }

    private fun formatFileSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt()
        return String.format(Locale.getDefault(), "%.1f %s", size / 1024.0.pow(digitGroups.toDouble()), units[digitGroups])
    }

}
