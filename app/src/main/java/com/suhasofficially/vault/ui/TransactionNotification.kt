package com.suhasofficially.vault.ui

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.suhasofficially.vault.MainActivity
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.VaultTransaction

fun postTransactionNotification(
    context: Context,
    transaction: VaultTransaction,
    accountName: String,
    currencySymbol: String,
    amountLeftThisMonth: Double
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return

    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return

    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        transaction.id.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val amount = String.format(java.util.Locale("en", "IN"), "%,.2f", transaction.amount)
    val title = "${transaction.category} ${if (transaction.type.equals("income", true)) "Added" else "Logged"}"
    val detail = "$currencySymbol$amount from $accountName"
    val remaining = " · $currencySymbol${String.format(java.util.Locale("en", "IN"), "%,.2f", amountLeftThisMonth.coerceAtLeast(0.0))} left this month"

    runCatching {
        manager.notify(
            transaction.id.hashCode(),
            NotificationCompat.Builder(context, "transaction_updates")
                .setSmallIcon(R.drawable.ic_notification_small)
                .setContentTitle(title)
                .setContentText(detail + remaining)
                .setStyle(NotificationCompat.BigTextStyle().bigText(detail + remaining))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
        )
    }
}
