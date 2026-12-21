package com.suhasofficially.vault.worker

import androidx.work.*
import androidx.room.withTransaction
import com.suhasofficially.vault.data.model.*
import java.time.*
import java.util.concurrent.TimeUnit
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

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("PlanningDailyWorker",
                ExistingPeriodicWorkPolicy.UPDATE, PeriodicWorkRequestBuilder<PlanningWorker>(12, TimeUnit.HOURS).build())
        }
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as VaultApplication
        val database = app.database
        val prefs = app.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val enabled = prefs.getBoolean("is_bill_reminder_enabled", true)
        val symbol = prefs.getString("currency_symbol", "₹")
        for (id in database.billDao().getAllBills().first().map { it.id }) {
            val bill = database.withTransaction {
                val row = database.billDao().byId(id) ?: return@withTransaction null
                if (!row.isActive) return@withTransaction null
                val paidOn = storedDate(row.lastPaidDate)
                val reset = row.isRecurring && row.isPaid &&
                    (paidOn?.let { YearMonth.from(it) < month } ?: (today.dayOfMonth == 1))
                if (reset) row.copy(isPaid = false).also { database.billDao().updateBill(it) } else row
            } ?: continue
            if (!enabled || bill.isPaid || storedDate(bill.lastNotified) == today) continue
            val due = month.day(bill.dayOfMonth)
            val early = today.plusDays(bill.reminderDaysBefore.coerceAtLeast(0).toLong())
            val target = when {
                due == today || bill.lastNotified == "snooze:$today" -> due
                early == due || early == month.plusMonths(1).day(bill.dayOfMonth) -> early
                else -> continue
            }
            val title = app.getString(if (target == today) R.string.bill_today else R.string.bill_soon, bill.name)
            val body = app.getString(R.string.bill_text, symbol, bill.amount, target.toString())
            showBillNotification(100 + id.hashCode(), id, title, body)
            database.billDao().notified(id, today.toString())
        }
        if (enabled) for (loan in database.loanDao().getAllActive().first()) {
            if (loan.reminder == true && month.day(loan.dayOfMonth) == today &&
                today >= (storedDate(loan.startDate) ?: LocalDate.MIN) && today <= (storedDate(loan.endDate) ?: LocalDate.MAX)) {
                app.alert(Alert.BILLS, loan.id.hashCode(), app.getString(R.string.bill_today, loan.name),
                    app.getString(R.string.bill_text, symbol, loan.emiAmount, today.toString()))
            }
        }
        return RecurringTransactionWorker.runDue(app)
    }

    private fun showBillNotification(notificationId: Int, billId: String, title: String, message: String) {
        val context = applicationContext
        val channelId = "planning_reminders"
        
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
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

        context.alert(Alert.BILLS, notificationId, title, message) {
            setContentIntent(pendingIntent)
            addAction(0, context.getString(R.string.mark_paid_action), markPaidPendingIntent)
            addAction(0, context.getString(R.string.snooze_action), snoozePendingIntent)
            addAction(0, context.getString(R.string.open_bill_action), pendingIntent)
        }
    }
}
