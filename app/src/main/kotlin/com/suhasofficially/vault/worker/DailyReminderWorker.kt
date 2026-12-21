package com.suhasofficially.vault.worker

import androidx.work.*
import java.util.Calendar
import java.util.concurrent.TimeUnit
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.suhasofficially.vault.MainActivity
import com.suhasofficially.vault.R
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.receiver.NoSpendReminderReceiver
import com.suhasofficially.vault.ui.NoSpendDayStore
import java.time.LocalDate
import java.time.ZoneId

class DailyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as VaultApplication
        val prefs = app.getSharedPreferences("vault_prefs", 0)
        val zone = ZoneId.systemDefault()
        val date = LocalDate.now(zone)
        if (!prefs.getBoolean("is_daily_reminder_enabled", true) || date in NoSpendDayStore.read(app)) return Result.success()
        val showAction = !NoSpendReminderReceiver.hasExpense(app, date, zone)
        val action = NoSpendReminderReceiver.intent(app, date)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = Intent(app, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_WIDGET_SHOW_STREAKS, true)
        }
        app.alert(Alert.DAILY, 1, app.getString(R.string.daily_channel),
            app.getString(if (showAction) R.string.daily_review else R.string.daily_logged)) {
            setTimeoutAfter((date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() -
                System.currentTimeMillis()).coerceAtLeast(1L))
            setContentIntent(PendingIntent.getActivity(app, 2040, open, flags))
            if (showAction) addAction(R.drawable.ic_notification_small, app.getString(R.string.no_spend),
                PendingIntent.getBroadcast(app, 2041, action, flags))
        }
        return Result.success()
    }
}

internal fun scheduleDaily(context: Context, replace: Boolean) {
    val prefs = context.getSharedPreferences("vault_prefs", 0)
    val isEnabled = prefs.getBoolean("is_daily_reminder_enabled", true)
    val time = prefs.getString("reminder_time", "20:00") ?: "20:00"
    if (!isEnabled) {
        WorkManager.getInstance(context).cancelUniqueWork("DailyReminderWorker")
        return
    }

    val parts = time.split(":")
    val hour = parts.firstOrNull()?.toIntOrNull()?.takeIf { it in 0..23 } ?: 20
    val minute = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 } ?: 0

    val calendar = Calendar.getInstance()
    val now = calendar.timeInMillis
    calendar.set(Calendar.HOUR_OF_DAY, hour)
    calendar.set(Calendar.MINUTE, minute)
    calendar.set(Calendar.SECOND, 0)

    if (calendar.timeInMillis <= now) {
        calendar.add(Calendar.DAY_OF_YEAR, 1)
    }

    val initialDelay = calendar.timeInMillis - now

    val workRequest = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
        .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "DailyReminderWorker",
        if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
        workRequest
    )
}
