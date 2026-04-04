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
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.*

class RecurringTransactionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val database = (applicationContext as VaultApplication).database
        val calendar = Calendar.getInstance()
        val today = calendar.get(Calendar.DAY_OF_MONTH)
        val month = calendar.get(Calendar.MONTH)
        val year = calendar.get(Calendar.YEAR)
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val currentTimeMillis = System.currentTimeMillis()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val todayStr = sdf.format(Date(currentTimeMillis))

        val activeRecurring = database.recurringTransactionDao().getAllActive().first()

        activeRecurring.forEach { rt ->
            // Prevent duplicate execution on the same day
            if (rt.lastExecuted.isNotEmpty()) {
                try {
                    val lastDate = sdf.parse(sdf.format(Date(rt.lastExecuted.toLong())))
                    val currentDate = sdf.parse(todayStr)
                    if (lastDate != null && !currentDate.after(lastDate)) {
                        return@forEach
                    }
                } catch (e: Exception) { e.printStackTrace() }
            }

            var isDue = false
            when (rt.frequency) {
                "daily" -> isDue = true
                "weekly" -> {
                    if (dayOfWeek == rt.dayOfWeek) isDue = true
                }
                "monthly" -> {
                    val lastDayOfMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                    if (rt.dayOfMonth == today || (rt.dayOfMonth > lastDayOfMonth && today == lastDayOfMonth)) {
                        isDue = true
                    }
                }
                "yearly" -> {
                    // Yearly check logic could be more complex, 
                    // for simplicity assuming dayOfMonth and dayOfWeek (repurposed or handled via startDate)
                    // Requirements say "Pick month and day". Let's assume dayOfMonth is day and dayOfWeek is month for yearly.
                    if (today == rt.dayOfMonth && (month + 1) == rt.dayOfWeek) {
                        isDue = true
                    }
                }
            }

            if (isDue) {
                val account = database.accountDao().getById(rt.accountId)
                if (account == null) {
                    showNotification(
                        rt.id.hashCode(),
                        "Recurring Skipped ⚠️",
                        "${rt.name} skipped — Account not found"
                    )
                    return@forEach
                }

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
                
                database.transactionDao().insert(tx)
                val newBalance = if (rt.type == "income") account.balance + rt.amount else account.balance - rt.amount
                database.accountDao().update(account.copy(balance = newBalance))
                database.recurringTransactionDao().update(rt.copy(lastExecuted = currentTimeMillis.toString()))

                val title = if (rt.type == "income") "Auto Income Added 💰" else "Auto Expense Deducted 💳"
                val message = if (rt.type == "income") 
                    "${rt.name} — ₹${rt.amount} added to ${account.name}" 
                    else "${rt.name} — ₹${rt.amount} deducted from ${account.name}"
                
                showNotification(rt.id.hashCode(), title, message)
            }
        }

        return Result.success()
    }

    private fun showNotification(id: Int, title: String, message: String) {
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "vault_recurring"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Recurring Transactions", NotificationManager.IMPORTANCE_DEFAULT)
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
