package com.suhasofficially.vault.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.content.pm.PackageInstaller
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.suhasofficially.vault.worker.ReleaseAlerts
import com.suhasofficially.vault.worker.Alert
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.suhasofficially.vault.BuildConfig
import com.suhasofficially.vault.R
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private const val PROJECT = "suhasofficial/vault"
internal const val MAX_NOTES = 65_536
private const val MAX_APK = 350L * 1024 * 1024
internal data class Release(val tag: String, val notes: String, val url: String, val size: Long, val hash: String)

internal fun newerTag(remote: String, current: String): Boolean {
    fun parts(tag: String): List<Int> {
        val clean = if (tag.startsWith("v", ignoreCase = true)) tag.drop(1) else tag
        require(clean.matches(Regex("[0-9]+[.][0-9]+[.][0-9]+")))
        return clean.split('.').map { it.toInt() }
    }
    val a = parts(remote)
    val b = parts(current)
    for (i in a.indices) if (a[i] != b[i]) return a[i] > b[i]
    return false
}

internal fun releaseFor(json: JSONObject, installed: String): Release? {
    val tag = json.getString("tag_name")
    if (json.optBoolean("draft") || json.optBoolean("prerelease") || !newerTag(tag, installed)) return null
    val assets = json.getJSONArray("assets")
    val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.single {
        val name = it.getString("name").lowercase()
        name.endsWith(".apk") && "debug" !in name && "unsigned" !in name
    }
    val url = apk.getString("browser_download_url")
    val size = apk.getLong("size")
    val digest = apk.getString("digest")
    require(url.startsWith("https://github.com/$PROJECT/releases/download/$tag/") && size in 1..MAX_APK)
    require(digest.matches(Regex("sha256:[a-fA-F0-9]{64}")))
    return Release(tag, (if (json.isNull("body")) "" else json.getString("body")).take(MAX_NOTES), url, size, digest.substringAfter(':'))
}

private suspend fun <T> github(url: String, missing: (() -> T)? = null, read: suspend (HttpsURLConnection) -> T): T {
    var next = URL(url)
    repeat(5) {
        require(next.protocol == "https" && next.host in setOf("github.com", "api.github.com",
            "objects.githubusercontent.com", "release-assets.githubusercontent.com"))
        val request = next.openConnection() as HttpsURLConnection
        try {
            request.instanceFollowRedirects = false
            request.connectTimeout = 15000
            request.readTimeout = 45000
            request.setRequestProperty("User-Agent", "Vault-Android/" + BuildConfig.VERSION_NAME)
            when (request.responseCode) {
                200 -> return read(request)
                301,302,303,307,308 -> next = URL(next, request.getHeaderField("Location"))
                404 -> if (missing != null) return missing() else error("Asset unavailable")
                else -> throw java.io.IOException("Update request failed")
            }
        } finally { request.disconnect() }
    }
    error("Too many redirects")
}

// One release policy for user checks, launch checks and background notifications.
internal suspend fun latestRelease(): Release? = withContext(Dispatchers.IO) {
    github<Release?>("https://api.github.com/repos/$PROJECT/releases/latest", { null }) {
        val body = it.inputStream.bufferedReader().use { reader -> reader.readText() }
        releaseFor(JSONObject(body), BuildConfig.VERSION_NAME)
    }
}

private fun verifyArchive(context: Context, file: File, release: Release) {
    val pm = context.packageManager
    val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
    val current = pm.getPackageInfo(context.packageName, flags)
    val update = requireNotNull(pm.getPackageArchiveInfo(file.path, flags))
    require(compatibleUpdate(current.packageName, current.longVersionCode,
        requireNotNull(current.signingInfo).apkContentsSigners.toSet(),
        update.packageName, update.longVersionCode, update.versionName,
        requireNotNull(update.signingInfo).apkContentsSigners.toSet(), release.tag))
}

internal fun compatibleUpdate(
    packageName: String, code: Long, signers: Set<android.content.pm.Signature>,
    newPackage: String, newCode: Long, newVersion: String?,
    newSigners: Set<android.content.pm.Signature>, tag: String
): Boolean {
    val version = if (tag.startsWith("v", ignoreCase = true)) tag.drop(1) else tag
    return packageName == newPackage && newCode > code && newVersion == version &&
        signers.isNotEmpty() && signers == newSigners
}

class UpdateModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.updatePrefs
    private val file = File(app.cacheDir, "vault-update.apk")
    var enabled by mutableStateOf(prefs.getBoolean("automatic", false))
        private set
    var notifyReleases by mutableStateOf(ReleaseAlerts.enabled(app))
        private set
    fun notifications(value: Boolean) {
        ReleaseAlerts.configure(getApplication(), value)
        notifyReleases = value
    }
    var message by mutableIntStateOf(0)
        private set
    internal var release by mutableStateOf<Release?>(null)
        private set
    var progress by mutableIntStateOf(0)
        private set
    private var operation: Job? = null
    init {
        // Permission settings and Android's confirmation can outlive the process.
        // Cache only completed downloads. Restoration never commits an install on its own.
        val tag = prefs.getString("downloaded", null)
        if (tag != null) {
            val size = prefs.getLong("bytes", 0)
            val hash = prefs.getString("sha", "").orEmpty()
            val newer = runCatching { newerTag(tag, BuildConfig.VERSION_NAME) }.getOrDefault(false)
            if (!newer || size !in 1..MAX_APK || file.length() != size || hash.length != 64) {
                discardDownload()
            } else {
                release = Release(tag, prefs.getString("notes", null).orEmpty(), "", size, hash)
                message = when (prefs.getInt(RESULT, PackageInstaller.STATUS_PENDING_USER_ACTION)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> R.string.update_ready
                    PackageInstaller.STATUS_FAILURE_ABORTED -> R.string.ota_cancelled
                    else -> R.string.ota_failed
                }
            }
        }
    }

    private fun clearSession() {
        val id = prefs.getInt(SESSION, -1)
        prefs.edit().remove(SESSION).remove(RESULT).apply()
        if (id >= 0) viewModelScope.launch(Dispatchers.IO) {
            runCatching { getApplication<Application>().packageManager.packageInstaller.abandonSession(id) }
        }
    }

    private fun discardDownload() {
        clearSession()
        prefs.edit().remove("downloaded").remove("bytes").remove("sha").remove("notes").apply()
        file.delete()
    }

    fun automatic(value: Boolean) {
        prefs.edit().putBoolean("automatic", value).apply()
        enabled = value
    }
    fun close() {
        if (message == R.string.ota_installing) return
        operation?.cancel()
        discardDownload()
        release = null
        message = 0
    }
    internal fun check(auto: Boolean = false, fetch: suspend () -> Release? = ::latestRelease) {
        if (message != 0) return
        val now = System.currentTimeMillis()
        if (auto && (!enabled || now - prefs.getLong("last", 0) in 0 until 86_400_000L)) return
        if (!auto) message = R.string.update_checking
        // A manual tap can take over a silent check already in progress.
        if (operation?.isActive == true) return
        operation = viewModelScope.launch {
            try {
                val found = fetch()
                prefs.edit().putLong("last", now).apply()
                val silent = message == 0
                val show = ReleaseAlerts.reviewed(getApplication(), found, silent)
                release = found.takeIf { show }
                message = when {
                    show -> R.string.update_found
                    silent -> 0
                    else -> R.string.update_none
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (message != 0) message = R.string.update_error
            }
        }
    }

    fun download() {
        val info = release ?: return
        if (message != R.string.update_found) return
        progress = 0
        message = R.string.update_downloading
        operation = viewModelScope.launch {
            try {
                val temp = File.createTempFile("vault-", ".apk", file.parentFile)
                try {
                    withContext(Dispatchers.IO) {
                        github(info.url) { request ->
                            request.inputStream.use { input ->
                                temp.outputStream().use { output ->
                                    copyUpdate(input, output, info) { progress = it }
                                }
                            }
                        }
                        verifyArchive(getApplication(), temp, info)
                    }
                    ensureActive()
                    kotlin.check(temp.renameTo(file))
                    prefs.edit().putString("downloaded", info.tag).putString("sha", info.hash)
                        .putLong("bytes", info.size).putString("notes", info.notes).apply()
                    message = R.string.update_ready
                } finally { temp.delete() }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = R.string.update_invalid }
        }
    }

    fun retry() {
        close()
        check()
    }

    fun permissionUnavailable() {
        message = R.string.ota_permission
    }

    fun install(requestAccess: (Intent) -> Unit) {
        val info = release ?: return
        if (message !in installable) return
        val app = getApplication<Application>()
        if (!app.packageManager.canRequestPackageInstalls()) {
            permissionUnavailable()
            runCatching {
                requestAccess(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName)))
            }
            return
        }
        operation?.cancel()
        clearSession()
        message = R.string.ota_installing
        operation = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    verifyArchive(app, file, info)
                    submitUpdate(app, file, info)
                }
                // A broken or interrupted installer must never trap the user in this dialog.
                delay(90_000)
                if (message == R.string.ota_installing) message = R.string.ota_failed
            } catch (e: CancellationException) { throw e }
            catch (_: IllegalArgumentException) { discardDownload(); message = R.string.update_invalid }
            catch (_: java.io.FileNotFoundException) { discardDownload(); message = R.string.update_invalid }
            catch (_: Exception) { message = R.string.ota_failed }
        }
    }

    fun returnedFromSettings() {
        if (message in installable && getApplication<Application>().packageManager.canRequestPackageInstalls()) {
            install { permissionUnavailable() }
        } else if (message in installable) permissionUnavailable()
    }

    internal fun result(event: InstallResult, confirm: (Intent) -> Unit) {
        if (event.id != prefs.getInt(SESSION, -1) || event.id < 0) return
        when (event.status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val prompt = event.confirmation
                if (prompt == null || runCatching { confirm(prompt) }.isFailure) {
                    message = R.string.ota_failed
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                discardDownload()
                release = null
                message = R.string.ota_success
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> message = R.string.ota_cancelled
            else -> message = R.string.ota_failed
        }
    }
}

internal val installable = setOf(R.string.update_ready, R.string.ota_permission,
    R.string.ota_failed, R.string.ota_cancelled)

@Composable
internal fun UpdatePreference(model: UpdateModel = viewModel()) {
    SettingsDetailItemInGroup(Icons.Default.SystemUpdate, stringResource(R.string.update_check),
        stringResource(R.string.update_source)) { model.check() }
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.update_auto), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(model.enabled, model::automatic)
    }
    UpdateAlertPreference(model)
}

@Composable
internal fun UpdateAlertPreference(model: UpdateModel = viewModel()) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(ReleaseAlerts.allowed(context)) }
    LifecycleResumeEffect(context) {
        allowed = ReleaseAlerts.allowed(context)
        onPauseOrDispose { }
    }
    val label = stringResource(R.string.release_notify)
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = {
            Column {
                Text(stringResource(R.string.release_schedule))
                if (!allowed) TextButton(onClick = {
                    val appSettings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    val channelSettings = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .putExtra(Settings.EXTRA_CHANNEL_ID, Alert.RELEASE.channel)
                    val manager = context.getSystemService(android.app.NotificationManager::class.java)
                    val intent = if (manager?.areNotificationsEnabled() == true &&
                        channelSettings.resolveActivity(context.packageManager) != null) channelSettings else appSettings
                    if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
                }) { Text(stringResource(R.string.blocked_channel)) }
            }
        },
        trailingContent = {
            Switch(model.notifyReleases, model::notifications, Modifier.semantics { contentDescription = label })
        },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
    )
}

@Composable
internal fun UpdateDialog(requested: Boolean, consumed: () -> Unit, model: UpdateModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        model.returnedFromSettings()
    }
    LaunchedEffect(model, requested) {
        if (requested) {
            // A warm activity may still be showing yesterday’s result. Never interrupt
            // an active download, a verified APK or the Android installer.
            if (model.message in setOf(R.string.update_none, R.string.update_error, R.string.update_found,
                R.string.update_invalid, R.string.ota_success)) model.close()
            model.check()
            consumed()
        } else model.check(auto = true)
    }
    LaunchedEffect(model, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            for (event in installResults) model.result(event) { context.startActivity(it) }
        }
    }
    UpdatePrompt(model.message, model.release, model.progress, model::download, {
        model.install { settings.launch(it) }
    }, model::retry, model::close)
}
