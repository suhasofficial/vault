package com.suhasofficially.vault.worker

import android.content.Context
import androidx.work.*
import com.suhasofficially.vault.R
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.LedgerWriter
import com.suhasofficially.vault.widget.StreakWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

// Also handles already-enqueued requests from earlier versions.
class RecurringTransactionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = runDue(applicationContext)

    companion object {
        fun checkNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork("RecurringCatchUp", ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<RecurringTransactionWorker>().build())
        }

        suspend fun runDue(context: Context): Result {
            val app = context.applicationContext as VaultApplication
            val writer = LedgerWriter(app.database)
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            var backlog = false
            for (rule in app.database.recurringTransactionDao().getAllActive().first()) {
                var count = 0
                try {
                    while (count < 100 && writer.runOne(rule.id, today, zone)) count++
                    if (count == 100) backlog = true
                } catch (e: CancellationException) { throw e }
                catch (_: IllegalArgumentException) {
                    app.alert(Alert.RECURRING, rule.id.hashCode(), rule.name, app.getString(R.string.check_wallet))
                }
                if (count > 0) {
                    app.alert(Alert.RECURRING, rule.id.hashCode(), rule.name,
                        app.resources.getQuantityString(R.plurals.recurring_posted, count, count))
                }
            }
            StreakWidgetProvider.requestRefresh(app)
            return if (backlog) Result.retry() else Result.success()
        }
    }
}
