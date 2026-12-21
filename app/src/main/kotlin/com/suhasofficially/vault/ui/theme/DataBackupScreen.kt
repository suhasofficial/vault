package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import com.suhasofficially.vault.worker.backupResult
import androidx.compose.ui.res.stringResource as vaultText
import android.accounts.AccountManager
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.suhasofficially.vault.utils.BackupPreferences
import com.suhasofficially.vault.utils.ReceiptImageManager
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataBackupScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNavigateToHistory: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentAccent = MaterialTheme.colorScheme.primary
    val accentTextColor = MaterialTheme.colorScheme.onPrimary
    var pendingRestore by remember { mutableStateOf<Pair<Uri, Boolean>?>(null) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var writingBackup by remember { mutableStateOf(false) }

    val backupPrefs = remember { BackupPreferences(context) }
    
    var useDrive by remember { mutableStateOf(backupPrefs.useDrive) }
    var connected by remember { mutableStateOf(backupPrefs.driveAccount) }
    var googleAccountEmail by remember { mutableStateOf(backupPrefs.googleAccountEmail) }
    var scheduledEnabled by remember { mutableStateOf(backupPrefs.isScheduledBackupEnabled) }
    var selectedFrequency by remember { mutableStateOf(backupPrefs.backupFrequency) }
    var backupHour by remember { mutableStateOf(backupPrefs.backupHour) }
    var backupMinute by remember { mutableStateOf(backupPrefs.backupMinute) }
    var folderUri by remember { mutableStateOf(backupPrefs.backupFolderUri) }
    var autoDeleteCount by remember { mutableStateOf(backupPrefs.autoDeleteVersions) }

    var receiptUsage by remember { mutableStateOf(ReceiptImageManager.getStorageUsage(context)) }
    
    val folderPath = remember(folderUri) {
        folderUri?.let { Uri.parse(it).path?.split(":")?.lastOrNull() }
    } ?: vaultText(VaultRes.string.screen_not_set)

    var lastBackupTime by remember { mutableLongStateOf(backupPrefs.lastBackupTime) }
    val lastBackupSize = backupPrefs.lastBackupSize
    val lastBackupInfo = if (lastBackupTime == 0L) vaultText(VaultRes.string.backup_never) else {
        val df = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
        "${df.format(Date(lastBackupTime))} • $lastBackupSize"
    }

    var showClearDataDialog by remember { mutableStateOf(false) }
    var showClearReceiptsDialog by remember { mutableStateOf(false) }

    val drive = driveActions(viewModel,backupPrefs,googleAccountEmail,
        onConnected = { connected = it; backupPrefs.driveAccount = it },
        onRestore = { pendingRestore = it to true },
        onSaved = { lastBackupTime = backupPrefs.lastBackupTime })
    val driveReady = connected != null && connected == googleAccountEmail
    val ready = if (useDrive) driveReady else folderUri != null
    fun destination(remote: Boolean) {
        if (remote == useDrive) return
        if (scheduledEnabled) {
            viewModel.cancelBackup()
            scheduledEnabled = false
            backupPrefs.isScheduledBackupEnabled = false
        }
        backupPrefs.useDrive = remote
        useDrive = remote
    }

    // Google Account Picker Launcher
    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
                if (!accountName.isNullOrEmpty()) {
                    if (googleAccountEmail != accountName) {
                        if (useDrive && scheduledEnabled) {
                            viewModel.cancelBackup()
                            scheduledEnabled = false
                            backupPrefs.isScheduledBackupEnabled = false
                        }
                        backupPrefs.driveAccount = null
                        connected = null
                    }
                    backupPrefs.googleAccountEmail = accountName
                    googleAccountEmail = accountName
                    Toast.makeText(context, accountName, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    fun pickGoogleAccount() {
        try {
            val intent = AccountManager.newChooseAccountIntent(
                null, null, arrayOf("com.google"), true, null, null, null, null
            )
            accountPickerLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(context, context.getString(VaultRes.string.drive_error), Toast.LENGTH_SHORT).show()
        }
    }

    // Local Backup Launcher (.vault package with data + receipts)
    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = { uri -> uri?.let { viewModel.backupData(it, context) } }
    )

    // Local Restore Launcher (.vault package)
    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { pendingRestore = it?.let { uri -> uri to false } }
    )

    // Local Folder Launcher
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            uri?.let {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        it, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                    backupPrefs.backupFolderUri = it.toString()
                    folderUri = it.toString()
                } catch (_: SecurityException) {
                    Toast.makeText(context, context.getString(VaultRes.string.ui_choose_a_folder_that_allows_read_and), Toast.LENGTH_LONG).show()
                }
            }
        }
    )

    // CSV Export Launcher
    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri -> uri?.let { viewModel.exportToCsv(it, context) } }
    )

    // CSV Import Launcher (Strict Vault CSV Validation)
    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            pendingImport = uri
        }
    )

    pendingRestore?.let { (uri, fromDrive) ->
        RestoreConfirmation(
            onCancel = {
                if (fromDrive) com.suhasofficially.vault.utils.discardDriveDownload(context, uri)
                pendingRestore = null
            },
            onConfirm = {
                pendingRestore = null
                viewModel.restoreData(uri, context, temporaryDriveFile = fromDrive)
            }
        )
    }
    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(vaultText(VaultRes.string.ui_import_transactions)) },
            text = {
                Text(vaultText(VaultRes.string.ui_import_adds_entries_to_your_history_without))
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(vaultText(VaultRes.string.ui_cancel)) } },
            confirmButton = {
                Button(onClick = {
                    pendingImport = null
                    viewModel.importFromCsv(uri, context)
                }) { Text(vaultText(VaultRes.string.ui_import)) }
            }
        )
    }

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text(vaultText(VaultRes.string.ui_clear_all_data), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) },
            text = { Text(com.suhasofficially.vault.ui.reviewText(VaultRes.string.ui_this_permanently_deletes_vault_records_and_resets), color = MaterialTheme.colorScheme.onSurface) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllData()
                    showClearDataDialog = false
                    Toast.makeText(context, context.getString(VaultRes.string.ui_vault_reset_requested), Toast.LENGTH_SHORT).show()
                }) {
                    Text(vaultText(VaultRes.string.ui_clear_all), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text(vaultText(VaultRes.string.ui_cancel_alt), color = MaterialTheme.colorScheme.onSurface)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showClearReceiptsDialog) {
        AlertDialog(
            onDismissRequest = { showClearReceiptsDialog = false },
            title = { Text(vaultText(VaultRes.string.ui_clear_all_receipts), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) },
            text = { Text(vaultText(VaultRes.string.ui_this_deletes_saved_receipt_files_including_pdfs), color = MaterialTheme.colorScheme.onSurface) },
            confirmButton = {
                TextButton(onClick = {
                    ReceiptImageManager.clearAllReceipts(context)
                    receiptUsage = ReceiptImageManager.getStorageUsage(context)
                    showClearReceiptsDialog = false
                    Toast.makeText(context, context.getString(VaultRes.string.ui_receipts_cleared), Toast.LENGTH_SHORT).show()
                }) {
                    Text(vaultText(VaultRes.string.ui_clear_all), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearReceiptsDialog = false }) {
                    Text(vaultText(VaultRes.string.ui_cancel_alt), color = MaterialTheme.colorScheme.onSurface)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vaultText(VaultRes.string.ui_backup_and_restore), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = MaterialTheme.colorScheme.onSurface)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                BackupSectionHeader(vaultText(VaultRes.string.screen_google_drive), currentAccent)
                VaultPanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            Modifier.fillMaxWidth().clickable { pickGoogleAccount() }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VaultIconTile(Icons.Default.Cloud, currentAccent)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(vaultText(VaultRes.string.ui_google_account), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    googleAccountEmail ?: vaultText(VaultRes.string.drive_account),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            VaultChevron()
                        }
                        Text(vaultText(VaultRes.string.drive_path),
                            style = MaterialTheme.typography.titleMedium, color = currentAccent)
                        Text(vaultText(VaultRes.string.drive_hint), style = MaterialTheme.typography.bodySmall)
                        if (useDrive && scheduledEnabled) Text(vaultText(VaultRes.string.drive_switch),
                            style = MaterialTheme.typography.bodySmall)
                        if (driveReady) BackupActions({ drive(DriveAction.BACKUP) }, { drive(DriveAction.RESTORE) })
                        else Button(onClick = {
                            if (googleAccountEmail == null) pickGoogleAccount() else drive(DriveAction.CONNECT)
                        }) { Text(vaultText(VaultRes.string.drive_access)) }
                        TextButton(onClick = { restoreLauncher.launch(arrayOf("*/*")) }) {
                            Text(vaultText(VaultRes.string.drive_restore_old))
                        }
                    }
                }
            }

            item {
                BackupSectionHeader(vaultText(VaultRes.string.screen_local_backup), currentAccent)
                VaultPanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            vaultText(VaultRes.string.ui_save_accounts_transactions_and_receipt_photos_together),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        BackupActions(
                            onBackup = {
                                val stamp = SimpleDateFormat("dd_MM_yyyy_HH_mm", Locale.getDefault()).format(Date())
                                backupLauncher.launch("vault_backup_$stamp.vault")
                            },
                            onRestore = { restoreLauncher.launch(arrayOf("*/*")) }
                        )
                    }
                }
            }

            // --- 3. RECEIPT STORAGE ---
            item {
                BackupSectionHeader(vaultText(VaultRes.string.screen_receipt_storage), currentAccent)
                VaultPanel {
                    Row(
                        modifier = Modifier.padding(18.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(currentAccent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Receipt, contentDescription = null, tint = currentAccent, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(vaultText(VaultRes.string.ui_receipt_photos), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "${receiptUsage.first} receipts • ${formatFileSize(receiptUsage.second)} used",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (receiptUsage.first > 0) {
                            TextButton(onClick = { showClearReceiptsDialog = true }) {
                                Text(vaultText(VaultRes.string.ui_clear_all_alt), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // --- 4. SCHEDULED AUTOMATIC BACKUP ---
            item {
                BackupSectionHeader(vaultText(VaultRes.string.screen_automatic_backups), currentAccent)
                VaultPanel {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(vaultText(VaultRes.string.drive_scheduled), Modifier.padding(horizontal = 16.dp))
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(!useDrive, { destination(false) }, { Text(vaultText(VaultRes.string.drive_local)) })
                            FilterChip(useDrive, { destination(true) }, { Text("Google Drive") })
                        }
                        if (useDrive) {
                            Text((googleAccountEmail ?: vaultText(VaultRes.string.drive_account)) + "\n" +
                                vaultText(VaultRes.string.drive_path), Modifier.padding(16.dp))
                            if (!driveReady) TextButton(onClick = {
                                if (googleAccountEmail == null) pickGoogleAccount() else drive(DriveAction.CONNECT)
                            }) { Text(vaultText(VaultRes.string.drive_access)) }
                        } else {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(currentAccent.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.FolderSpecial, contentDescription = null, tint = currentAccent)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(vaultText(VaultRes.string.ui_backup_folder), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(folderPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(onClick = { folderLauncher.launch(null) }) {
                                    Text(vaultText(VaultRes.string.ui_choose_folder), color = currentAccent, fontWeight = FontWeight.Bold)
                                }
                                if (folderUri != null) {
                                    TextButton(onClick = {
                                        if (scheduledEnabled) viewModel.cancelBackup()
                                        scheduledEnabled = false
                                        backupPrefs.isScheduledBackupEnabled = false
                                        backupPrefs.clearFolder()
                                        folderUri = null
                                    }) {
                                        Text(vaultText(VaultRes.string.ui_forget_folder), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(vaultText(VaultRes.string.ui_scheduled_backup), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(if (useDrive) vaultText(VaultRes.string.drive_hint) else if (folderUri == null) vaultText(VaultRes.string.choice_choose_a_folder_to_enable_backups) else vaultText(VaultRes.string.choice_save_data_and_receipts_automatically), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = scheduledEnabled,
                                enabled = ready || scheduledEnabled,
                                onCheckedChange = {
                                    scheduledEnabled = it
                                    backupPrefs.isScheduledBackupEnabled = it
                                    if (it) {
                                        viewModel.scheduleBackup(selectedFrequency, backupHour, backupMinute)
                                    } else {
                                        viewModel.cancelBackup()
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = accentTextColor,
                                    checkedTrackColor = currentAccent,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.surface
                                )
                            )
                        }

                        if (scheduledEnabled) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(vaultText(VaultRes.string.ui_backup_frequency), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Daily", "Weekly", "Monthly").forEach { freq ->
                                        val isSelected = selectedFrequency == freq
                                        Surface(
                                            modifier = Modifier.clickable {
                                                selectedFrequency = freq
                                                backupPrefs.backupFrequency = freq
                                                viewModel.scheduleBackup(freq, backupHour, backupMinute)
                                            },
                                            shape = RoundedCornerShape(50),
                                            color = if (isSelected) currentAccent else MaterialTheme.colorScheme.surface,
                                            contentColor = if (isSelected) accentTextColor else MaterialTheme.colorScheme.onSurface
                                        ) {
                                            Text(
                                                text = when (freq) { "Daily" -> vaultText(VaultRes.string.screen_daily); "Weekly" -> vaultText(VaultRes.string.screen_weekly); else -> vaultText(VaultRes.string.screen_monthly) },
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        TimePickerDialog(
                                            context,
                                            { _, h, m ->
                                                backupHour = h
                                                backupMinute = m
                                                backupPrefs.backupHour = h
                                                backupPrefs.backupMinute = m
                                                viewModel.scheduleBackup(selectedFrequency, h, m)
                                            },
                                            backupHour,
                                            backupMinute,
                                            false
                                        ).show()
                                    }
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(vaultText(VaultRes.string.ui_backup_time), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    String.format("%02d:%02d", backupHour, backupMinute),
                                    color = currentAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(vaultText(VaultRes.string.ui_auto_delete_old_backups), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0 to vaultText(VaultRes.string.channel_off), 3 to "3", 5 to "5", 7 to "7").forEach { (count, label) ->
                                        val isSelected = autoDeleteCount == count
                                        Surface(
                                            modifier = Modifier.clickable {
                                                autoDeleteCount = count
                                                backupPrefs.autoDeleteVersions = count
                                            },
                                            shape = RoundedCornerShape(50),
                                            color = if (isSelected) currentAccent else MaterialTheme.colorScheme.surface,
                                            contentColor = if (isSelected) accentTextColor else MaterialTheme.colorScheme.onSurface
                                        ) {
                                            Text(
                                                text = label,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(vaultText(VaultRes.string.ui_last_folder_backup), Modifier.weight(1f),
                                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text(lastBackupInfo, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Button(
                            onClick = {
                                if (useDrive) {
                                    drive(DriveAction.BACKUP)
                                    return@Button
                                }
                                val target = folderUri ?: return@Button
                                writingBackup = true
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            val directory = requireNotNull(DocumentFile.fromTreeUri(context, Uri.parse(target)))
                                            val stamp = SimpleDateFormat("dd_MM_yyyy_HH_mm_ss", Locale.getDefault()).format(Date())
                                            val fileName = "vault_backup_$stamp.vault"
                                            val file = requireNotNull(directory.createFile("application/octet-stream", fileName))
                                            val bytes = requireNotNull(context.contentResolver.openOutputStream(file.uri)).use {
                                                viewModel.writeZipBackupToStream(it, context)
                                            }
                                            backupPrefs.lastBackupTime = System.currentTimeMillis()
                                            backupPrefs.lastBackupSize = formatFileSize(file.length().takeIf { it > 0 } ?: bytes)
                                            backupPrefs.lastBackupPath = file.name ?: fileName
                                            val limit = backupPrefs.autoDeleteVersions
                                            if (limit > 0) {
                                                directory.listFiles().filter {
                                                    it.uri != file.uri && it.name?.startsWith("vault_backup_") == true &&
                                                        it.name?.endsWith(".vault") == true
                                                }.sortedByDescending { it.lastModified() }.drop(limit - 1).forEach { it.delete() }
                                            }
                                        }
                                        lastBackupTime = backupPrefs.lastBackupTime
                                        context.backupResult(false, true)
                                        Toast.makeText(context, context.getString(VaultRes.string.ui_backup_saved_to_folder), Toast.LENGTH_SHORT).show()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        context.backupResult(false, false)
                                        Toast.makeText(context, context.getString(VaultRes.string.ui_check_your_backup_folder_and_available_storage), Toast.LENGTH_LONG).show()
                                    } finally {
                                        writingBackup = false
                                    }
                                }
                            },
                            enabled = ready && !writingBackup,
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = currentAccent, contentColor = accentTextColor),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (writingBackup) vaultText(VaultRes.string.choice_backing_up) else vaultText(VaultRes.string.choice_back_up_now), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // --- 5. IMPORT / EXPORT CSV ---
            item {
                BackupSectionHeader(vaultText(VaultRes.string.screen_csv_files), currentAccent)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BackupSettingItem(
                        icon = Icons.Default.FileDownload,
                        title = vaultText(VaultRes.string.ui_export_transactions),
                        subtitle = vaultText(VaultRes.string.ui_save_a_csv_for_your_spreadsheet),
                        accentColor = currentAccent,
                        onClick = { 
                            val fileName = "vault_transactions_${System.currentTimeMillis()}.csv"
                            csvExportLauncher.launch(fileName)
                        }
                    )
                    BackupSettingItem(
                        icon = Icons.Default.FileUpload,
                        title = vaultText(VaultRes.string.ui_import_transactions_alt),
                        subtitle = vaultText(VaultRes.string.ui_import_exported_vault_csv_files_only),
                        accentColor = currentAccent,
                        onClick = { 
                            csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*"))
                        }
                    )
                }
            }

            // --- 6. HISTORY & DANGER ZONE ---
            item {
                BackupSectionHeader(vaultText(VaultRes.string.screen_backup_history_and_reset), currentAccent)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BackupSettingItem(
                        icon = Icons.Default.History,
                        title = vaultText(VaultRes.string.ui_backup_history_alt),
                        subtitle = vaultText(VaultRes.string.ui_view_and_restore_local_backup_files),
                        accentColor = currentAccent,
                        onClick = onNavigateToHistory
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { showClearDataDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(vaultText(VaultRes.string.ui_clear_all_data), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(vaultText(VaultRes.string.ui_delete_records_and_reset_main_preferences_receipt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
internal fun RestoreConfirmation(onCancel: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(vaultText(VaultRes.string.ui_restore_backup)) },
        text = { Text(com.suhasofficially.vault.ui.reviewText(VaultRes.string.ui_restoring_can_overwrite_current_records_preferences_and)) },
        dismissButton = { TextButton(onClick = onCancel) { Text(vaultText(VaultRes.string.ui_cancel)) } },
        confirmButton = { Button(onClick = onConfirm) { Text(vaultText(VaultRes.string.ui_restore)) } }
    )
}

@Composable
private fun BackupActions(onBackup: () -> Unit, onRestore: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onBackup, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Text(vaultText(VaultRes.string.ui_back_up))
        }
        OutlinedButton(onClick = onRestore, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Text(vaultText(VaultRes.string.ui_restore))
        }
    }
}

@Composable
fun BackupSectionHeader(title: String, color: Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = color,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
fun BackupSettingItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatFileSize(size: Long): String {
    if (size <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format(Locale.getDefault(), "%.1f %s", size / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}
