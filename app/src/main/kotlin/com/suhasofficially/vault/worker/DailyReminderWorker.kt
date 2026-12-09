package com.suhasofficially.vault.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.suhasofficially.vault.MainActivity
import com.suhasofficially.vault.R
import com.suhasofficially.vault.receiver.NoSpendReminderReceiver

class DailyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("is_daily_reminder_enabled", true)
        
        if (!isEnabled) return Result.success()

        showNotification()
        return Result.success()
    }

    private fun showNotification() {
        val context = applicationContext
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "daily_reminders"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Daily Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Daily transaction reminders"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val noSpendIntent = Intent(context, NoSpendReminderReceiver::class.java).apply {
            action = "com.suhasofficially.vault.action.MARK_NO_SPEND"
        }
        val noSpendPendingIntent = PendingIntent.getBroadcast(
            context,
            2041,
            noSpendIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setContentTitle("Daily Review")
            .setContentText("Log today's transactions or mark a no-spend day.")
            .addAction(R.drawable.ic_notification_small, "No spend today", noSpendPendingIntent)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(1, notification)
    }
}
