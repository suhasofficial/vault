package com.suhasofficially.vault.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.suhasofficially.vault.BuildConfig
import com.suhasofficially.vault.R
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

private const val PROJECT = "suhasofficial/vault"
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
    return Release(tag, json.optString("body").take(2000), url, size, digest.substringAfter(':'))
}

private fun <T> github(url: String, missing: (() -> T)? = null, read: (HttpsURLConnection) -> T): T {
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
                else -> error("Update request failed")
            }
        } finally { request.disconnect() }
    }
    error("Too many redirects")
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
    private val prefs = app.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val file = File(app.cacheDir, "vault-update.apk")
    var enabled by mutableStateOf(prefs.getBoolean("automatic", false))
        private set
    var message by mutableIntStateOf(0)
        private set
    internal var release by mutableStateOf<Release?>(null)
        private set
    var progress by mutableIntStateOf(0)
        private set
    private var operation: Job? = null
    fun automatic(value: Boolean) {
        prefs.edit().putBoolean("automatic", value).apply()
        enabled = value
    }
    fun close() {
        operation?.cancel()
        release = null
        message = 0
    }
    fun check(auto: Boolean = false) {
        if (message != 0 || operation?.isCompleted == false) return
        val now = System.currentTimeMillis()
        if (auto && (!enabled || now - prefs.getLong("last",0) in 0 until 86_400_000L)) return
        if (auto) prefs.edit().putLong("last", now).apply()
        else message = R.string.update_checking
        operation = viewModelScope.launch {
            try {
                val found = withContext(Dispatchers.IO) {
                    github<Release?>("https://api.github.com/repos/$PROJECT/releases/latest", { null }) {
                        val body = it.inputStream.bufferedReader().use { reader -> reader.readText() }
                        releaseFor(JSONObject(body), BuildConfig.VERSION_NAME)
                    }
                }
                prefs.edit().putLong("last",now).apply()
                release = found
                message = when {
                    found != null -> R.string.update_found
                    auto -> 0
                    else -> R.string.update_none
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = if (auto) 0 else R.string.update_error }
        }
    }

    fun download() {
        val info = release ?: return
        progress = 0
        message = R.string.update_downloading
        operation = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val temp = File.createTempFile("vault-", ".apk", file.parentFile)
                    try {
                        val sum = MessageDigest.getInstance("SHA-256")
                        github(info.url) { request ->
                            request.inputStream.use { input ->
                                temp.outputStream().use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    var size = 0L
                                    while (true) {
                                        ensureActive()
                                        val n = input.read(buffer)
                                        if (n < 0) break
                                        size += n
                                        require(size <= info.size)
                                        output.write(buffer, 0, n)
                                        sum.update(buffer, 0, n)
                                        progress = (100 * size / info.size).toInt()
                                    }
                                    require(size == info.size)
                                }
                            }
                        }
                        require(sum.digest().joinToString("") { "%02x".format(it) }.equals(info.hash, true))
                        verifyArchive(getApplication(),temp,info)
                        ensureActive()
                        kotlin.check(temp.renameTo(file))
                    } finally { temp.delete() }
                }
                message = R.string.update_ready
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = R.string.update_invalid }
        }
    }
    fun install(context: Context) {
        try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:" + context.packageName)))
                message = R.string.update_permission
                return
            }
            require(file.exists())
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            close()
        } catch (_: Exception) { message = R.string.update_invalid }
    }
}

@Composable
internal fun UpdatePreference(model: UpdateModel = viewModel()) {
    SettingsDetailItemInGroup(Icons.Default.SystemUpdate, stringResource(R.string.update_check),
        stringResource(R.string.update_source)) { model.check() }
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.update_auto), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(model.enabled, model::automatic)
    }
}

@Composable
internal fun UpdateDialog(model: UpdateModel = viewModel()) {
    val context = LocalContext.current
    LaunchedEffect(model) { model.check(auto = true) }
    val state = model.message
    if (state == 0) return
    AlertDialog(onDismissRequest = model::close,
        title = { Text(stringResource(R.string.update_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (state == R.string.update_ready || state == R.string.update_permission) reviewText(state)
                    else stringResource(state))
                if (state == R.string.update_found) model.release?.let {
                    Text(it.tag + " · " + android.text.format.Formatter.formatFileSize(context, it.size))
                    if (it.notes.isNotBlank()) Text(it.notes)
                }
                if (state == R.string.update_downloading) LinearProgressIndicator(progress = { model.progress / 100f })
            }
        },
        confirmButton = {
            when (state) {
                R.string.update_found -> Button(onClick = model::download) { Text(stringResource(R.string.update_download)) }
                R.string.update_ready, R.string.update_permission -> Button(onClick = { model.install(context) }) {
                    Text(stringResource(R.string.update_install))
                }
                else -> Unit
            }
        },
        dismissButton = { TextButton(onClick = model::close) { Text(stringResource(R.string.common_cancel)) } })
}
