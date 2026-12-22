package com.suhasofficially.vault

import android.content.Intent
import android.content.pm.PackageInstaller
import com.suhasofficially.vault.ui.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class)
class VaultUpdateTest {
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val bytes = ByteArray(144000) { it.toByte() }
    private val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val info = Release("v99.0.0", "", "", bytes.size.toLong(), digest)

    @Test fun onlyTheExactDownloadedBytesAreAccepted() = runBlocking<Unit> {
        val output = ByteArrayOutputStream()
        val progress = mutableListOf<Int>()
        copyUpdate(bytes.inputStream(), output, info) { progress += it }
        assertArrayEquals(bytes, output.toByteArray())
        assertEquals(100, progress.last())
        assertEquals(progress.sorted(), progress)
        listOf(bytes.copyOf(140000), bytes + 42.toByte(), bytes.reversedArray()).forEach {
            assertTrue(runCatching { copyUpdate(it.inputStream(), ByteArrayOutputStream(), info) }
                .exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun corruptSessionIsAbandonedBeforeCommit() = runBlocking<Unit> {
        val file = File(app.cacheDir, "bad.apk")
        file.writeBytes(bytes.reversedArray())
        val installer = app.packageManager.packageInstaller
        val before = installer.mySessions.map { it.sessionId }
        val failure = runCatching { submitUpdate(app, file, info) }.exceptionOrNull()
        assertTrue(failure.toString(), failure is IllegalArgumentException)
        assertEquals(before, installer.mySessions.map { it.sessionId })
        assertFalse(app.updatePrefs.contains(SESSION))
    }

    @Test fun installUsesAPrivateSessionAndRejectsUnrelatedResults() = runBlocking<Unit> {
        val file = File(app.cacheDir, "sample.apk")
        file.writeBytes(bytes)
        submitUpdate(app, file, info)
        val id = app.updatePrefs.getInt(SESSION, -1)
        assertTrue(id >= 0)
        val active = app.packageManager.packageInstaller.getSessionInfo(id)
        assertEquals(app.packageName, active!!.appPackageName)
        val receiver = UpdateInstallReceiver()
        val result = installCallback(app, id)
            .putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE_ABORTED)
        val receiverInfo = app.packageManager.getReceiverInfo(result.component!!, 0)
        assertFalse(receiverInfo.exported)
        receiver.onReceive(app, installCallback(app, id + 1))
        receiver.onReceive(app, result.putExtra(PackageInstaller.EXTRA_SESSION_ID, id + 1))
        assertFalse(app.updatePrefs.contains(RESULT))
        receiver.onReceive(app, result.putExtra(PackageInstaller.EXTRA_SESSION_ID, id))
        assertEquals(PackageInstaller.STATUS_FAILURE_ABORTED, app.updatePrefs.getInt(RESULT, -1))
        assertEquals(id, installResults.tryReceive().getOrThrow().id)
    }

    @Test fun returningWithoutInstallerAccessDoesNotSubmitTheApk() {
        val file = File(app.cacheDir, "vault-update.apk")
        file.writeBytes(bytes)
        app.updatePrefs.edit().putString("downloaded", info.tag).putString("sha", digest)
            .putLong("bytes", info.size).apply()
        val model = UpdateModel(app)
        var settings: Intent? = null
        model.install { settings = it }
        assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, settings?.action)
        assertEquals("package:" + app.packageName, settings?.dataString)
        model.returnedFromSettings()
        assertEquals(R.string.ota_permission, model.message)
        assertFalse(app.updatePrefs.contains(SESSION))
        assertTrue(file.exists())
        model.close()
        assertFalse(file.exists())
    }

    @Test fun promptRequiresUserActionAndCancelAllowsRetryWithoutDownloadingAgain() {
        val file = File(app.cacheDir, "vault-update.apk")
        file.writeBytes(bytes)
        app.updatePrefs.edit().putString("downloaded", info.tag).putString("sha", digest)
            .putLong("bytes", info.size).putInt(SESSION, 81).apply()
        val model = UpdateModel(app)
        assertEquals(R.string.update_ready, model.message)
        val intent = Intent("sample.confirm")
        var opened = 0
        model.result(InstallResult(82, PackageInstaller.STATUS_PENDING_USER_ACTION, intent)) { fail() }
        model.result(InstallResult(81, PackageInstaller.STATUS_PENDING_USER_ACTION, intent)) {
            assertSame(intent, it)
            opened++
        }
        assertEquals(1, opened)
        model.result(InstallResult(81, PackageInstaller.STATUS_FAILURE_ABORTED, null)) { fail() }
        assertEquals(R.string.ota_cancelled, model.message)
        assertTrue(file.exists())
        model.result(InstallResult(81, PackageInstaller.STATUS_SUCCESS, null)) { fail() }
        assertEquals(R.string.ota_success, model.message)
        assertFalse(file.exists())
        assertFalse(app.updatePrefs.contains(SESSION))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class)
class ReleaseAlertTest {
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val alerts get() = com.suhasofficially.vault.worker.ReleaseAlerts
    private val manager get() = app.getSystemService(android.app.NotificationManager::class.java)!!
    private val next = Release("v99.1.0", "notes", "", 1234, "f".repeat(64))
    private val active get() = manager.activeNotifications.filter { it.notification.channelId == "vault_releases" }

    @Test fun backgroundChecksRequireConsentAndPermissionAndDeduplicateByVersion() {
        val shadow = org.robolectric.Shadows.shadowOf(app)
        shadow.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(alerts.enabled(app))
        assertFalse(alerts.post(app, next))
        alerts.configure(app, true)
        alerts.ensureScheduled(app)
        val work = androidx.work.WorkManager.getInstance(app).getWorkInfosForUniqueWork(alerts.WORK)
            .get(8, java.util.concurrent.TimeUnit.SECONDS).filterNot { it.state.isFinished }
        assertEquals(1, work.size)
        assertEquals(androidx.work.NetworkType.CONNECTED, work.single().constraints.requiredNetworkType)
        shadow.denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(alerts.post(app, next))
        shadow.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(alerts.post(app, next.copy(tag = "v" + BuildConfig.VERSION_NAME)))
        assertTrue(alerts.post(app, next))
        assertFalse(alerts.post(app, next.copy(tag = "99.1.0")))
        assertEquals(1, active.size)
        val action = active.single().notification.contentIntent
        val intent = org.robolectric.Shadows.shadowOf(action).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component!!.className)
        assertEquals(alerts.OPEN, intent.action)
        assertTrue(action.isImmutable)
        assertNull(intent.data)
        assertFalse(alerts.reviewed(app, next, automatic = true))
        assertEquals(1, active.size)
        assertTrue(alerts.reviewed(app, next, automatic = false))
        assertTrue(active.isEmpty())
        assertFalse(alerts.post(app, next))
        assertTrue(alerts.post(app, next.copy(tag = "v99.2.0")))
        assertEquals(1, active.size)
        alerts.configure(app, false)
        assertTrue(active.isEmpty())
        assertFalse(alerts.post(app, next.copy(tag = "v99.3.0")))
    }

    @Test fun manualAndSilentChecksHandleNoUpdateAndOfflineSeparately() {
        val vm = UpdateModel(app)
        vm.check { null }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(R.string.update_none, vm.message)
        vm.close()
        vm.check { throw java.io.IOException() }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(R.string.update_error, vm.message)
        vm.close()
        vm.check { next }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(R.string.update_found, vm.message)
        vm.close()
        vm.automatic(true)
        app.updatePrefs.edit().remove("last").commit()
        vm.check(auto = true) { next }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(0, vm.message)
    }

    @Test fun missingAndLongReleaseBodiesAreHandled() {
        val asset = org.json.JSONObject().put("name", "app-release.apk").put("size", 1234)
            .put("digest", "sha256:" + "f".repeat(64))
            .put("browser_download_url","https://github.com/suhasofficial/vault/releases/download/v99.1.0/app-release.apk")
        val doc = org.json.JSONObject().put("tag_name", next.tag).put("assets", org.json.JSONArray().put(asset))
        assertEquals("", releaseFor(doc.put("body", org.json.JSONObject.NULL), "1.5.1")!!.notes)
        val body = "• Content\n".repeat(350) + "## Last section"
        assertEquals(body, releaseFor(doc.put("body", body), "1.5.1")!!.notes)
    }
}
