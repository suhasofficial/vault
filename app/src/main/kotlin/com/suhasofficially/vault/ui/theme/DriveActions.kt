package com.suhasofficially.vault.ui.theme

import android.app.Activity
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.google.android.gms.auth.api.identity.Identity
import com.suhasofficially.vault.R
import com.suhasofficially.vault.utils.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.worker.backupResult
import kotlinx.coroutines.*

internal enum class DriveAction { CONNECT, BACKUP, RESTORE }

@Composable
internal fun driveActions(vm: MainViewModel, prefs: BackupPreferences, account: String?,
                         onConnected: (String) -> Unit, onRestore: (Uri) -> Unit,
                         onSaved: () -> Unit): (DriveAction) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var request by rememberSaveable { mutableStateOf<DriveAction?>(null) }
    var email by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var files by remember { mutableStateOf<List<DriveFile>?>(null) }
    var download by remember { mutableStateOf<DriveFile?>(null) }
    var failed by remember { mutableStateOf(false) }
    fun error() {
        if (request == DriveAction.BACKUP) context.backupResult(false, false)
        request = null
        busy = false
        failed = true
        download = null
    }
    fun perform(token: String?) {
        val action = request ?: return
        if (token == null || email != prefs.googleAccountEmail) return error()
        val selected = email
        val drive = DriveBackups(token,selected)
        scope.launch {
            try {
                when (action) {
                    DriveAction.BACKUP -> {
                        val saved = withContext(Dispatchers.IO) { drive.upload(context,vm,false) }
                        context.backupResult(false,true,saved)
                        Toast.makeText(context,R.string.backup_success,Toast.LENGTH_SHORT).show()
                        onSaved()
                    }
                    DriveAction.CONNECT -> withContext(Dispatchers.IO) { drive.folder(true) }
                    DriveAction.RESTORE -> {
                        val chosen = download
                        if (chosen != null) {
                            val archive = withContext(Dispatchers.IO) {
                                requireNotNull(drive.folder(false))
                                drive.download(context,chosen)
                            }
                            onRestore(Uri.fromFile(archive))
                        } else {
                            files = withContext(Dispatchers.IO) { drive.folder(false)?.let { drive.files(it) }.orEmpty() }
                        }
                    }
                }
                if (prefs.googleAccountEmail == selected) onConnected(selected)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error() }
            finally { download = null; request = null; busy = false }
        }
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            try { perform(Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(it.data).accessToken) }
            catch (_: Exception) { error() }
        } else { request = null; busy = false; download = null }
    }
    fun authorize(action: DriveAction) {
        if (account == null || busy) return
        email = account
        request = action
        busy = true
        scope.launch {
            try {
                val auth = withContext(Dispatchers.IO) {
                    com.google.android.gms.tasks.Tasks.await(DriveBackups.authorize(context,account),45,
                        java.util.concurrent.TimeUnit.SECONDS)
                }
                if (auth.hasResolution()) {
                    consent.launch(IntentSenderRequest.Builder(requireNotNull(auth.pendingIntent)).build())
                } else perform(auth.accessToken)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error() }
        }
    }
    if (busy) AlertDialog(onDismissRequest = {}, confirmButton = {},
        text = { Column { Text(stringResource(R.string.drive_loading)); LinearProgressIndicator() } })
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.drive_confirm,account.orEmpty())) },
        text = { Text(stringResource(R.string.drive_path) + "\n" + com.suhasofficially.vault.ui.reviewText(R.string.drive_hint)) },
        confirmButton = { Button(onClick = { confirm = false; authorize(DriveAction.BACKUP) }) {
            Text(stringResource(R.string.drive_start))
        } }, dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.common_cancel)) } })
    if (failed) AlertDialog(onDismissRequest = { failed = false },
        text = { Text(stringResource(R.string.drive_error)) },
        confirmButton = { TextButton(onClick = { failed = false }) { Text(stringResource(android.R.string.ok)) } })
    files?.let { list ->
        AlertDialog(onDismissRequest = { files = null }, title = { Text(stringResource(R.string.drive_files)) },
            text = {
                if (list.isEmpty()) Text(stringResource(R.string.drive_empty))
                else LazyColumn { items(list, key = { it.id }) { file ->
                    TextButton(onClick = { files = null; download = file; authorize(DriveAction.RESTORE) }) {
                        Text(file.name + "\n" + Formatter.formatFileSize(context,file.size))
                    }
                } }
            },
            confirmButton = { TextButton(onClick = { files = null }) { Text(stringResource(R.string.common_cancel)) } })
    }
    return { if (it == DriveAction.BACKUP) confirm = true else authorize(it) }
}
