package com.suhasofficially.vault.worker

import android.app.*
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.suhasofficially.vault.MainActivity
import com.suhasofficially.vault.R

internal enum class Alert(val channel: String, val label: Int) {
    DAILY("daily_reminders", R.string.daily_channel),
    BILLS("planning_reminders", R.string.bills_channel),
    BACKUP("backup_channel", R.string.backup_channel),
    RECURRING("recurring_updates", R.string.recurring_channel),
    SAVED("transaction_updates", R.string.saved_channel),
    RELEASE("vault_releases", R.string.update_title)
}

internal const val QUIET_BACKUP = "quiet_backup"
internal fun quietBackup(context: Context) =
    context.getSharedPreferences("vault_prefs", 0).getBoolean(QUIET_BACKUP, true)

internal fun registerChannels(context: Context) {
    val prefs = context.getSharedPreferences("vault_prefs", 0)
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    val channels = Alert.entries.map { group ->
        // Reuse existing ids. Recreating or rotating ids to change a tone bypasses user overrides.
        val channel = NotificationChannel(group.channel, context.getString(group.label),
            if (group == Alert.BILLS) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = context.getString(R.string.channel_description, channel.name)
        if (group != Alert.BACKUP) {
            if (!prefs.getBoolean("is_notification_sound_enabled", true)) channel.setSound(null, null)
            channel.enableVibration(prefs.getBoolean("is_notification_vibrate_enabled", true))
        }
        channel
    }
    manager.createNotificationChannels(channels)
}

internal fun Context.alert(group: Alert, id: Int, title: String, body: String,
    configure: NotificationCompat.Builder.() -> Unit = {}): Boolean {
    val manager = getSystemService(NotificationManager::class.java) ?: return false
    if (!manager.areNotificationsEnabled() || manager.getNotificationChannel(group.channel)?.importance == NotificationManager.IMPORTANCE_NONE) return false
    val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    val builder = NotificationCompat.Builder(this, group.channel)
        .setSmallIcon(R.drawable.ic_notification_small).setContentTitle(title).setContentText(body)
        .setContentIntent(PendingIntent.getActivity(this, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .setAutoCancel(true).setOnlyAlertOnce(true)
    if (group == Alert.BACKUP && quietBackup(this)) builder.setSilent(true)
    builder.configure()
    return try { manager.notify(group.channel, id, builder.build()); true }
    catch (_: SecurityException) { false }
}

internal fun Context.backupResult(restoring: Boolean, success: Boolean, detail: String = "") {
    val title = if (restoring) {
        if (success) R.string.restore_success else R.string.restore_failure
    } else if (success) R.string.backup_success else R.string.backup_failure
    alert(Alert.BACKUP, title, getString(title), detail.ifBlank { getString(if (success) R.string.backup_complete else R.string.backup_check) })
}
