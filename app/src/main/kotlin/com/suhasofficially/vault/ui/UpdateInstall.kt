package com.suhasofficially.vault.ui

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

// The download and the exact bytes handed to PackageInstaller must both match the release.
internal suspend fun copyUpdate(
    input: InputStream, output: OutputStream, info: Release, progress: (Int) -> Unit = {}
) {
    val sum = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var copied = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = input.read(buffer)
        if (count < 0) break
        copied += count
        require(copied <= info.size)
        output.write(buffer, 0, count)
        sum.update(buffer, 0, count)
        progress((100 * copied / info.size).toInt())
    }
    require(copied == info.size && copied > 0)
    require(sum.digest().joinToString("") { "%02x".format(it) }.equals(info.hash, true))
}

internal const val SESSION = "install_session"
internal const val RESULT = "install_status"
internal val Context.updatePrefs get() = getSharedPreferences("updates", Context.MODE_PRIVATE)
internal data class InstallResult(val id: Int, val status: Int, val confirmation: Intent?)
internal val installResults = Channel<InstallResult>(Channel.UNLIMITED)
private const val CALLBACK = "com.suhasofficially.vault.INSTALL_RESULT"

internal fun installCallback(context: Context, id: Int) =
    Intent(context, UpdateInstallReceiver::class.java).setAction(CALLBACK)
        .setData(Uri.parse("vault-update://session/$id"))

/** The installer can send more than one result. Only a resumed Vault activity may open its prompt. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.updatePrefs
        val id = prefs.getInt(SESSION, -1)
        if (id < 0 || intent.action != CALLBACK || intent.data != installCallback(context, id).data ||
            intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, id) != id) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val prompt = if (status == PackageInstaller.STATUS_PENDING_USER_ACTION)
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) else null
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            prefs.edit().putInt(RESULT, status).apply()
        }
        installResults.trySend(InstallResult(id, status, prompt))
    }
}

internal suspend fun submitUpdate(context: Context, apk: File, release: Release) {
    val installer = context.packageManager.packageInstaller
    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
        setAppPackageName(context.packageName)
        setSize(release.size)
        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
    }
    val id = installer.createSession(params)
    try {
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, release.size).use { output ->
                apk.inputStream().use { copyUpdate(it, output, release) }
                session.fsync(output)
            }
            // Android supplies status extras, so the sender must be mutable. Target a private
            // explicit receiver and bind the session identity in the immutable data URI.
            val callback = PendingIntent.getBroadcast(context, id, installCallback(context, id),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            currentCoroutineContext().ensureActive()
            check(context.updatePrefs.edit().putInt(SESSION, id).remove(RESULT).commit())
            session.commit(callback.intentSender)
        }
    } catch (failure: Exception) {
        runCatching { installer.abandonSession(id) }
        if (context.updatePrefs.getInt(SESSION, -1) == id) context.updatePrefs.edit().remove(SESSION).apply()
        throw failure
    }
}
