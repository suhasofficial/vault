package com.suhasofficially.vault.worker

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.work.*
import com.suhasofficially.vault.BuildConfig
import com.suhasofficially.vault.MainActivity
import com.suhasofficially.vault.R
import com.suhasofficially.vault.ui.Release
import com.suhasofficially.vault.ui.latestRelease
import com.suhasofficially.vault.ui.newerTag
import com.suhasofficially.vault.ui.updatePrefs
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.util.concurrent.TimeUnit

internal object ReleaseAlerts {
    const val OPEN = "com.suhasofficially.vault.OPEN_UPDATE"
    const val WORK = "vault.github.release.alert"
    private const val ID = 28541
    private const val ENABLED = "release_alerts"
    private const val SEEN = "last_release_seen"

    fun enabled(context: Context) = context.updatePrefs.getBoolean(ENABLED, false)

    fun allowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        val channel = manager.getNotificationChannel(Alert.RELEASE.channel) ?: return false
        return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            manager.areNotificationsEnabled() && channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    @Synchronized
    fun configure(context: Context, value: Boolean) {
        context.updatePrefs.edit().putBoolean(ENABLED, value).apply()
        if (value) ensureScheduled(context) else {
            WorkManager.getInstance(context).cancelUniqueWork(WORK)
            dismiss(context)
        }
    }

    @Synchronized
    fun ensureScheduled(context: Context) {
        if (!enabled(context)) return
        val work = PeriodicWorkRequestBuilder<ReleaseCheckWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, work)
    }

    private fun dismiss(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(Alert.RELEASE.channel, ID)
    }

    // A foreground check can finish while the worker is waiting for GitHub.
    // Only move the marker forwards, including when a tag is rolled back.
    private fun unseen(context: Context, tag: String): Boolean {
        val previous = context.updatePrefs.getString(SEEN, null) ?: return true
        return newerTag(tag, previous)
    }

    @Synchronized
    fun reviewed(context: Context, release: Release?, automatic: Boolean): Boolean {
        val first = release != null && unseen(context, release.tag)
        if (first) context.updatePrefs.edit().putString(SEEN, requireNotNull(release).tag).apply()
        if (automatic && !first) return false
        dismiss(context)
        return release != null
    }

    @Synchronized
    fun post(context: Context, release: Release): Boolean {
        if (!enabled(context) || !allowed(context) || !newerTag(release.tag, BuildConfig.VERSION_NAME) ||
            !unseen(context, release.tag)) return false
        // No download URL or install action in the intent. Refresh the release after unlocking.
        val open = Intent(context, MainActivity::class.java).setAction(OPEN)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val action = PendingIntent.getActivity(context, ID, open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val posted = context.alert(Alert.RELEASE, ID, context.getString(R.string.release_available, release.tag),
            context.getString(R.string.release_open)) {
            setContentIntent(action)
            setOnlyAlertOnce(false)
        }
        if (posted) context.updatePrefs.edit().putString(SEEN, release.tag).apply()
        return posted
    }
}

class ReleaseCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        if (!ReleaseAlerts.enabled(app) || !ReleaseAlerts.allowed(app)) return Result.success()
        return try {
            latestRelease()?.let { ReleaseAlerts.post(app, it) }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        } catch (_: Exception) {
            // A malformed or incomplete public release is never an update notification.
            Result.success()
        }
    }
}
