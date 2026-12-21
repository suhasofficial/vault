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
