package com.suhasofficially.vault.receiver

import androidx.room.withTransaction
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.*

class BillActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val billId = intent.getStringExtra("BILL_ID") ?: return
        val notificationId = intent.getIntExtra("NOTIFICATION_ID", -1)
        val action = intent.action

        val database = (context.applicationContext as VaultApplication).database
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val handled = database.withTransaction {
                    val bill = database.billDao().byId(billId) ?: return@withTransaction false
                    val today = java.time.LocalDate.now()
                    val target = bill.nextDue(today) ?: return@withTransaction false
                    if (intent.getStringExtra("BILL_DUE") != target.toString() ||
                        !bill.isActive || bill.covered(today)) return@withTransaction false
                    when (action) {
                        "ACTION_MARK_PAID" -> database.billDao().updateBill(bill.markCovered(today, System.currentTimeMillis()))
                        "ACTION_SNOOZE" -> database.billDao().notified(billId, "snooze:" + today.plusDays(1))
                        else -> return@withTransaction false
                    }
                    true
                }
                if (!handled) return@launch
                notificationManager.cancel("planning_reminders", notificationId)
                notificationManager.cancel(notificationId)
            } finally { result.finish() }
        }
    }
}
