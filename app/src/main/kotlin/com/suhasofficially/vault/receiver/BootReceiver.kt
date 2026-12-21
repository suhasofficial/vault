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
        com.suhasofficially.vault.worker.scheduleDaily(context, replace = true)
        PlanningWorker.schedule(context)
        com.suhasofficially.vault.worker.RecurringTransactionWorker.checkNow(context)
    }
}
