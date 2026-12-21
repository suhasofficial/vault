package com.suhasofficially.vault.ui.theme

import android.app.Activity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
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

internal class DriveCommands(private val run: (DriveAction, String?) -> Unit) {
    operator fun invoke(action: DriveAction, selected: String? = null) = run(action, selected)
}

@Composable
internal fun driveActions(vm: MainViewModel, prefs: BackupPreferences, account: String?,
                         onConnected: (String) -> Unit, onRestore: (Uri) -> Unit,
                         onSaved: () -> Unit): DriveCommands {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var request by rememberSaveable { mutableStateOf<DriveAction?>(null) }
    var email by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var files by remember { mutableStateOf<List<DriveFile>?>(null) }
    var download by remember { mutableStateOf<DriveFile?>(null) }
    var failure by remember { mutableIntStateOf(0) }
    fun error(reason: Throwable? = null) {
        if (request == DriveAction.BACKUP) context.backupResult(false, false)
        request = null
        busy = false
        failure = when (val cause = (reason as? java.util.concurrent.ExecutionException)?.cause ?: reason) {
            is ApiException -> when (cause.statusCode) {
                CommonStatusCodes.DEVELOPER_ERROR -> R.string.backup_drive_setup
                CommonStatusCodes.NETWORK_ERROR -> R.string.backup_drive_network
                else -> R.string.drive_error
            }
            is java.net.UnknownHostException, is java.net.SocketTimeoutException -> R.string.backup_drive_network
            else -> R.string.drive_error
        }
        download = null
    }
    fun perform(token: String?) {
        val action = request ?: return
        if (token.isNullOrBlank() || (action != DriveAction.CONNECT && email != prefs.googleAccountEmail)) return error()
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
                // A completed transfer must never reselect a destination changed during the upload.
                if (action == DriveAction.CONNECT) onConnected(selected)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error(e) }
            finally { download = null; request = null; busy = false }
        }
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            try { perform(Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(it.data).accessToken) }
            catch (e: Exception) { error(e) }
        } else { request = null; busy = false; download = null }
    }
    fun authorize(action: DriveAction, target: String? = account) {
        if (target.isNullOrBlank() || busy) return
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) {
            failure = R.string.backup_drive_services
            return
        }
        email = target
        request = action
        busy = true
        scope.launch {
            try {
                val auth = withContext(Dispatchers.IO) {
                    com.google.android.gms.tasks.Tasks.await(DriveBackups.authorize(context, target),45,
                        java.util.concurrent.TimeUnit.SECONDS)
                }
                if (auth.hasResolution()) {
                    consent.launch(IntentSenderRequest.Builder(requireNotNull(auth.pendingIntent)).build())
                } else perform(auth.accessToken)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error(e) }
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
    if (failure != 0) AlertDialog(onDismissRequest = { failure = 0 },
        text = { Text(stringResource(failure)) },
        confirmButton = { TextButton(onClick = { failure = 0 }) { Text(stringResource(android.R.string.ok)) } })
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
    return DriveCommands { action, selected ->
        if (action == DriveAction.BACKUP) confirm = true else authorize(action, selected ?: account)
    }
}
