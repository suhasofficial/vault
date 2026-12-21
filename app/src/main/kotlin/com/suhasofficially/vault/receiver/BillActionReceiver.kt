package com.suhasofficially.vault.receiver

import androidx.room.withTransaction
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.suhasofficially.vault.VaultApplication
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
                database.withTransaction {
                    val bill = database.billDao().byId(billId) ?: return@withTransaction
                    if (!bill.isPaid) when (action) {
                        "ACTION_MARK_PAID" -> database.billDao().updateBill(bill.copy(isPaid = true,
                            isActive = bill.isRecurring, lastPaidDate = System.currentTimeMillis().toString()))
                        "ACTION_SNOOZE" -> database.billDao().notified(billId, "snooze:" + java.time.LocalDate.now().plusDays(1))
                    }
                }
                notificationManager.cancel("planning_reminders", notificationId)
                notificationManager.cancel(notificationId)
            } finally { result.finish() }
        }
    }
}
