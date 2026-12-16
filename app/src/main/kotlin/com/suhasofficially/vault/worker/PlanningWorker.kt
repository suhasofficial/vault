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
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.receiver.BillActionReceiver
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.*

class PlanningWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val database = (applicationContext as VaultApplication).database
        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_MONTH)
        val currentMonth = calendar.get(Calendar.MONTH) + 1 // 1-12
        val currentTimeMillis = System.currentTimeMillis()
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val todayStr = sdf.format(Date(currentTimeMillis))

        // 0. Reset Bills on 1st of month
        if (currentDay == 1) {
            val allBills = database.billDao().getAllBills().first()
            for (bill in allBills) {
                if (bill.isPaid) {
                    database.billDao().updateBill(bill.copy(isPaid = false))
                }
            }
        }

        // 1. Check Bills for notifications
        val bills = database.billDao().getAllBills().first()
        val currencySymbol = "₹"
        
        for (bill in bills.filter { it.isActive && !it.isPaid }) {
            val daysLeft = bill.dayOfMonth - currentDay
            
            // Notification logic: Always notify on "Day of" (daysLeft == 0)
            // Plus notify on the custom offset if one is set (daysLeft == bill.reminderDaysBefore)
            if (daysLeft == 0 || (bill.reminderDaysBefore > 0 && daysLeft == bill.reminderDaysBefore)) {
                val notificationId = 100 + bill.id.hashCode() + daysLeft // Unique ID per day/bill
                
                val title = if (daysLeft == 0) "Bill due today: ${bill.name}" else "Upcoming bill: ${bill.name}"
                val dateStr = SimpleDateFormat("MMM dd", Locale.getDefault()).format(Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, bill.dayOfMonth) }.time)
                val content = "${currencySymbol}${String.format(Locale.getDefault(), "%.2f", bill.amount)} due on $dateStr"
                
                showBillNotification(notificationId, bill.id, title, content)
            }
        }

        // 2. Check Recurring Transactions
        val recurring = database.recurringTransactionDao().getAll().first()
        for (rt in recurring.filter { it.isActive }) {
            if (rt.lastExecuted.isNotEmpty()) {
                try {
                    val lastDateStr = sdf.format(Date(rt.lastExecuted.toLong()))
                    if (lastDateStr == todayStr) continue
                } catch (e: Exception) { e.printStackTrace() }
            }

            var shouldExecute = false
            when (rt.frequency) {
                "daily" -> shouldExecute = true
                "weekly" -> {
                    val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
                    if (dayOfWeek == rt.dayOfWeek) shouldExecute = true
                }
                "monthly" -> {
                    if (currentDay == rt.dayOfMonth) shouldExecute = true
                }
                "yearly" -> {
                    if (currentDay == rt.dayOfMonth && currentMonth == rt.dayOfWeek) shouldExecute = true
                }
            }

            if (shouldExecute) {
                val tx = VaultTransaction(
                    id = UUID.randomUUID().toString(),
                    name = rt.name,
                    description = rt.note.ifEmpty { "Automated Recurring Transaction" },
                    amount = rt.amount,
                    type = rt.type,
                    category = rt.category,
                    accountId = rt.accountId,
                    date = currentTimeMillis.toString()
                )
                
                val account = database.accountDao().getById(rt.accountId)
                if (account != null) {
                    database.transactionDao().insert(tx)
                    val newBalance = if (rt.type == "income") account.balance + rt.amount else account.balance - rt.amount
                    database.accountDao().update(account.copy(balance = newBalance))
                    database.recurringTransactionDao().update(rt.copy(lastExecuted = currentTimeMillis.toString()))
                    
                    showSimpleNotification(200 + rt.id.hashCode(), "Auto Transaction Added", "${rt.name} added automatically ✓")
                }
            }
        }

        com.suhasofficially.vault.widget.StreakWidgetProvider.requestRefresh(applicationContext)
        return Result.success()
    }

    private fun showBillNotification(notificationId: Int, billId: String, title: String, message: String) {
        val context = applicationContext
        val channelId = "planning_reminders"
        
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("OPEN_BILL_ID", billId)
        }
        val pendingIntent = PendingIntent.getActivity(context, notificationId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val markPaidIntent = Intent(context, BillActionReceiver::class.java).apply {
            action = "ACTION_MARK_PAID"
            putExtra("BILL_ID", billId)
            putExtra("NOTIFICATION_ID", notificationId)
        }
        val markPaidPendingIntent = PendingIntent.getBroadcast(context, notificationId + 1, markPaidIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val snoozeIntent = Intent(context, BillActionReceiver::class.java).apply {
            action = "ACTION_SNOOZE"
            putExtra("BILL_ID", billId)
            putExtra("NOTIFICATION_ID", notificationId)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(context, notificationId + 2, snoozeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Planning Reminders", NotificationManager.IMPORTANCE_HIGH)
            notificationManager.createNotificationChannel(channel)
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .addAction(0, "Mark paid", markPaidPendingIntent)
            .addAction(0, "Snooze 1 day", snoozePendingIntent)
            .addAction(0, "Open bill", pendingIntent)

        notificationManager.notify(notificationId, builder.build())
    }

    private fun showSimpleNotification(id: Int, title: String, message: String) {
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "planning_reminders"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Planning Reminders", NotificationManager.IMPORTANCE_DEFAULT)
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(id, notification)
    }
}
