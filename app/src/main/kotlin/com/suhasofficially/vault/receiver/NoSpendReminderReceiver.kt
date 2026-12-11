package com.suhasofficially.vault.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.ui.NoSpendDayStore
import com.suhasofficially.vault.ui.transactionLocalDate
import com.suhasofficially.vault.widget.StreakWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class NoSpendReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? VaultApplication
                val today = LocalDate.now()
                val transactions = app?.database?.transactionDao()?.getAll()?.first().orEmpty()
                val hasExpenseToday = transactions.any {
                    it.type == "expense" && transactionLocalDate(it) == today
                }
                if (!hasExpenseToday) {
                    NoSpendDayStore.markToday(context, today)
                }
                StreakWidgetProvider.requestRefresh(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
