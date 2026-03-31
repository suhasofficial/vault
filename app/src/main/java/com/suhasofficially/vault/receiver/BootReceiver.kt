package com.suhasofficially.vault.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.suhasofficially.vault.worker.PlanningWorker
import java.util.concurrent.TimeUnit

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val workRequest = PeriodicWorkRequestBuilder<PlanningWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(1, TimeUnit.HOURS) // Start after an hour to avoid boot congestion
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "PlanningDailyWorker",
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        }
    }
}
