package com.suhasofficially.vault.receiver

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

        when (action) {
            "ACTION_MARK_PAID" -> {
                CoroutineScope(Dispatchers.IO).launch {
                    val bills = database.billDao().getAllBills().first()
                    val bill = bills.find { it.id == billId }
                    if (bill != null) {
                        // Mark as paid and potentially add a transaction
                        // In a real app, you might want to ask for which account, 
                        // but here we can use a default or just mark the bill state.
                        database.billDao().updateBill(bill.copy(isPaid = true))
                        notificationManager.cancel(notificationId)
                    }
                }
            }
            "ACTION_SNOOZE" -> {
                CoroutineScope(Dispatchers.IO).launch {
                    val bills = database.billDao().getAllBills().first()
                    val bill = bills.find { it.id == billId }
                    if (bill != null) {
                        // Logic to snooze - maybe just clear notification and notify later?
                        // Or update lastNotified so it doesn't trigger again today.
                        database.billDao().updateBill(bill.copy(lastNotified = System.currentTimeMillis().toString()))
                        notificationManager.cancel(notificationId)
                    }
                }
            }
        }
    }
}
