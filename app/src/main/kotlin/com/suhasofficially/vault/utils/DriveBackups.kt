package com.suhasofficially.vault.utils

import android.accounts.Account
import android.content.Context
import android.net.Uri
import android.text.format.Formatter
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import com.suhasofficially.vault.viewmodel.MainViewModel
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

internal fun discardDriveDownload(context: Context, uri: Uri) {
    if (uri.scheme != "file") return
    val file = File(uri.path ?: return)
    if (file.parentFile == context.cacheDir && file.name.startsWith("drive-") && file.extension == "vault") {
        file.delete()
    }
}

internal data class DriveFile(val id: String, val name: String, val size: Long, val scheduled: Boolean)
internal class DriveConsentRequired : Exception()

/** Call on IO. Tokens are obtained from Google Play services for each operation and never persisted. */
internal class DriveBackups(private val token: String, private val account: String) {
    companion object {
        private const val ROOT = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id,size"
        private const val FOLDER = "application/vnd.google-apps.folder"
        fun authorize(context: Context, email: String) = Identity.getAuthorizationClient(context).authorize(
            AuthorizationRequest.builder().setAccount(Account(email, "com.google"))
                .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.file"))).build())

        fun background(context: Context, email: String): DriveBackups {
            val result = Tasks.await(authorize(context,email),45,TimeUnit.SECONDS)
            return DriveBackups(result.accessToken ?: throw DriveConsentRequired(),email)
        }
    }

    private fun <T> call(url: String, method: String = "GET", body: JSONObject? = null, file: File? = null,
                         read: (HttpsURLConnection) -> T): T {
        val address = URL(url)
        require(address.protocol == "https" && address.host == "www.googleapis.com" && address.port == -1)
        val conn = address.openConnection() as HttpsURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000
            conn.readTimeout = 90000
            conn.requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            conn.setRequestProperty("Authorization","Bearer $token")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type","application/json; charset=UTF-8")
                if (url == UPLOAD) conn.setRequestProperty("X-Upload-Content-Type","application/octet-stream")
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
            } else if (file != null) {
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(file.length())
                conn.setRequestProperty("Content-Type","application/octet-stream")
                conn.outputStream.use { out -> file.inputStream().use { it.copyTo(out) } }
            }
            when (conn.responseCode) {
                200,201,204 -> return read(conn)
                401 -> throw DriveConsentRequired()
                else -> throw IOException("Drive HTTP " + conn.responseCode)
            }
        } finally { conn.disconnect() }
    }

    private fun json(url: String, body: JSONObject? = null) =
        call(url, if (body == null) "GET" else "POST", body) { it.json() }
    private fun HttpsURLConnection.json() = inputStream.bufferedReader().use { JSONObject(it.readText()) }

    private fun list(query: String): List<JSONObject> = buildList {
        var next = ""
        do {
            val url = Uri.parse("$ROOT/files").buildUpon().appendQueryParameter("q", "trashed=false and $query")
                .appendQueryParameter("fields","nextPageToken,files(id,name,size,appProperties)")
                .appendQueryParameter("orderBy","createdTime desc").appendQueryParameter("pageSize","100")
            if (next.isNotBlank()) url.appendQueryParameter("pageToken", next)
            val response = json(url.build().toString())
            val rows = response.getJSONArray("files")
            for (i in 0 until rows.length()) add(rows.getJSONObject(i))
            next = response.optString("nextPageToken")
        } while (next.isNotBlank())
    }

    fun folder(create: Boolean): String? {
        val user = json("$ROOT/about?fields=user(emailAddress)").getJSONObject("user")
        require(account.equals(user.getString("emailAddress"), ignoreCase = true))
        val query = "'root' in parents and mimeType='$FOLDER' and name='Vault' and " +
            "appProperties has { key='vaultFolder' and value='1' }"
        val existing = list(query).lastOrNull()
        if (existing != null || !create) return existing?.getString("id")
        return json("$ROOT/files", JSONObject().put("name","Vault").put("mimeType",FOLDER)
            .put("appProperties",JSONObject().put("vaultFolder","1"))).getString("id")
    }

    fun files(folder: String) = list("'$folder' in parents and name contains 'vault_backup_'").mapNotNull {
        val name = it.getString("name")
        if (!name.startsWith("vault_backup_") || !name.endsWith(".vault")) return@mapNotNull null
        DriveFile(it.getString("id"), name, it.optLong("size"),
            it.optJSONObject("appProperties")?.optString("scheduled") == "true")
    }

    fun download(context: Context, remote: DriveFile): File {
        val temp = File.createTempFile("drive-", ".vault", context.cacheDir)
        try {
            require(remote.size > 0 && remote.size < context.cacheDir.usableSpace)
            call("$ROOT/files/" + Uri.encode(remote.id) + "?alt=media") { conn ->
                temp.outputStream().use { out -> conn.inputStream.use { it.copyTo(out) } }
            }
            require(temp.length() == remote.size)
            return temp
        } catch (e: Exception) { temp.delete(); throw e }
    }

    fun upload(context: Context, vm: MainViewModel, scheduled: Boolean): String {
        val folder = requireNotNull(folder(true))
        val prefs = BackupPreferences(context)
        val time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy_MM_dd_HH_mm_ss"))
        val name = "vault_backup_$time.vault"
        val temp = File.createTempFile("backup-", ".vault", context.cacheDir)
        try {
            temp.outputStream().use { vm.writeZipBackupToStream(it, context) }
            require(temp.length() > 0)
            val metadata = JSONObject().put("name",name).put("parents",org.json.JSONArray().put(folder))
                .put("appProperties", JSONObject().put("scheduled",scheduled.toString()))
            if (scheduled) require(prefs.driveAccount == account && prefs.useDrive && prefs.isScheduledBackupEnabled)
            val session = call(UPLOAD, "POST", metadata) { requireNotNull(it.getHeaderField("Location")) }
            val saved = call(session,"PUT",file = temp) { it.json() }
            require(saved.getLong("size") == temp.length())
            prefs.lastBackupTime = System.currentTimeMillis()
            prefs.lastBackupSize = Formatter.formatFileSize(context,temp.length())
            prefs.lastBackupPath = "Google Drive / Vault / $name"
            val limit = prefs.autoDeleteVersions
            if (scheduled && limit > 0) runCatching {
                files(folder).filter { it.scheduled && it.id != saved.getString("id") }.drop(limit - 1).forEach {
                    // Keep removed versions recoverable in Drive trash.
                    call("$ROOT/files/" + Uri.encode(it.id), "PATCH",
                        JSONObject().put("trashed",true)) { Unit }
                }
            }
            return name
        } finally { temp.delete() }
    }
}
