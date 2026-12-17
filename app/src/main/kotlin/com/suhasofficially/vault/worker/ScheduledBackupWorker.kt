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

        try {
            val viewModel = MainViewModel(applicationContext as android.app.Application)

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
                    savedUri = uri
                }

                // Auto-delete old backups if limit is set
                val limit = prefs.autoDeleteVersions
                if (limit > 0) {
                    val backupFiles = directory?.listFiles()
                        ?.filter { it.name?.startsWith("vault_backup_") == true && it.name?.endsWith(".vault") == true }
                        ?.sortedByDescending { it.lastModified() }
                    
                    if (backupFiles != null && backupFiles.size > limit) {
                        backupFiles.drop(limit).forEach { it.delete() }
                    }
                }
            } else {
                return@withContext Result.failure()
            }

            if (savedUri != null) {
                prefs.lastBackupTime = System.currentTimeMillis()
                prefs.lastBackupSize = fileSizeStr
                prefs.lastBackupPath = fileName

                sendNotification(fileName)
                Result.success()
            } else {
                Result.failure()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure()
        }
    }

    private fun formatFileSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt()
        return String.format(Locale.getDefault(), "%.1f %s", size / 1024.0.pow(digitGroups.toDouble()), units[digitGroups])
    }

    private fun sendNotification(fileName: String) {
        val channelId = "backup_channel"
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Backup Notifications", NotificationManager.IMPORTANCE_DEFAULT)
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle("Vault backup saved ✓")
            .setContentText(fileName)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }
}
