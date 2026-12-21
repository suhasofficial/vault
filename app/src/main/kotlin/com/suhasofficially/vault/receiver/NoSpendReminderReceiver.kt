package com.suhasofficially.vault.receiver

import android.app.NotificationManager
import android.content.*
import androidx.room.withTransaction
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.model.spending
import com.suhasofficially.vault.ui.NoSpendDayStore
import com.suhasofficially.vault.widget.StreakWidgetProvider
import com.suhasofficially.vault.worker.Alert
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.ZoneId

class NoSpendReminderReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION = "com.suhasofficially.vault.action.MARK_NO_SPEND"
        fun intent(context: Context, day: LocalDate): Intent =
            Intent(context, NoSpendReminderReceiver::class.java).setAction(ACTION).setIdentifier(day.toString())

        suspend fun hasExpense(app: VaultApplication, day: LocalDate, zone: ZoneId) =
            app.database.transactionDao().between(day.atStartOfDay(zone).toInstant().toEpochMilli(),
                day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()).any { it.spending > 0 }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION) return
        val app = context.applicationContext as? VaultApplication ?: return
        val zone = ZoneId.systemDefault()
        val day = LocalDate.now(zone)
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // A reminder left in the tray overnight must not silently mark a different day.
                if (intent.identifier == day.toString()) {
                    app.database.withTransaction {
                        if (!hasExpense(app, day, zone)) NoSpendDayStore.markToday(app, day, durable = true)
                    }
                    StreakWidgetProvider.requestRefresh(app)
                }
                val manager = app.getSystemService(NotificationManager::class.java)
                if (intent.identifier == null) manager?.cancel(1)
                else if (intent.identifier == day.toString()) manager?.cancel(Alert.DAILY.channel, 1)
            } catch (failure: Exception) {
                android.util.Log.e("Vault", "No-spend update failed", failure)
            } finally { result.finish() }
        }
    }
}
