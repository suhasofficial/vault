package com.suhasofficially.vault.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.data.model.RecurringTransaction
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
        for (bill in bills.filter { it.isActive && !it.isPaid }) {
            val daysLeft = bill.dayOfMonth - currentDay
            if (daysLeft == 0) {
                showNotification(100 + bill.id.hashCode(), "Bill Due Today", "${bill.name} is due today — ${bill.amount}")
            } else if (daysLeft == 3) {
                showNotification(100 + bill.id.hashCode(), "Bill Due in 3 Days", "${bill.name} due in 3 days — ${bill.amount}")
            }
        }

        // 2. Check Recurring Transactions
        val recurring = database.recurringTransactionDao().getAll().first()
        for (rt in recurring.filter { it.isActive }) {
            // Prevent duplicates if already executed today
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
                    
                    showNotification(200 + rt.id.hashCode(), "Auto Transaction Added", "${rt.name} added automatically ✓")
                }
            }
        }

        return Result.success()
    }

    private fun showNotification(id: Int, title: String, message: String) {
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "planning_reminders"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Planning Reminders", NotificationManager.IMPORTANCE_DEFAULT)
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(id, notification)
    }
}
