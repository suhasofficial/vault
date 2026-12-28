package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.ui.elasticScroll
import com.suhasofficially.vault.data.RestorePreview
import com.suhasofficially.vault.data.previewRestore
import com.suhasofficially.vault.data.restoreProblem
import com.suhasofficially.vault.data.CsvReview
import com.suhasofficially.vault.data.CsvWallet
import com.suhasofficially.vault.data.CsvDestination
import androidx.compose.foundation.lazy.items
import com.suhasofficially.vault.R as VaultRes
import com.suhasofficially.vault.worker.backupResult
import androidx.compose.ui.res.stringResource as vaultText
import android.accounts.AccountManager
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.LifecycleResumeEffect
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
    var pendingRestore by rememberSaveable { mutableStateOf<Uri?>(null) }
    var fromDrive by rememberSaveable { mutableStateOf(false) }
    var scheduleOnPick by rememberSaveable { mutableStateOf(false) }
    var pendingImport by rememberSaveable { mutableStateOf<Uri?>(null) }
    val recoveryAvailable by viewModel.recoveryAvailable.collectAsState()
    var writingBackup by remember { mutableStateOf(false) }

    val backupPrefs = remember { BackupPreferences(context) }
    
    var useDrive by remember { mutableStateOf(backupPrefs.useDrive) }
    var connected by remember { mutableStateOf(backupPrefs.driveAccount) }
    var googleAccountEmail by remember { mutableStateOf(backupPrefs.googleAccountEmail) }
    var pickerAccount by remember { mutableStateOf(backupPrefs.pickerAccount) }
    var pickingForSchedule by rememberSaveable { mutableStateOf(false) }
    var scheduledEnabled by remember { mutableStateOf(backupPrefs.isScheduledBackupEnabled) }
    var selectedFrequency by remember { mutableStateOf(backupPrefs.backupFrequency) }
    var backupHour by remember { mutableStateOf(backupPrefs.backupHour) }
    var backupMinute by remember { mutableStateOf(backupPrefs.backupMinute) }
    var folderUri by remember { mutableStateOf(backupPrefs.backupFolderUri) }
    var autoDeleteCount by remember { mutableStateOf(backupPrefs.autoDeleteVersions) }

    var receiptUsage by remember { mutableStateOf(0 to 0L) }
    LaunchedEffect(Unit) {
        receiptUsage = withContext(Dispatchers.IO) { ReceiptImageManager.getStorageUsage(context) }
    }
    
    var folderOptions by remember { mutableStateOf(false) }
    val tree = remember(folderUri) { folderUri?.let(Uri::parse) }
    val driveTree = backupPrefs.driveTree
    val providerName by produceState<String?>(null, tree, useDrive) {
        value = null
        if (tree != null && !useDrive) value = withContext(Dispatchers.IO) {
            runCatching { DocumentFile.fromTreeUri(context, tree)?.name }.getOrNull()
        }
    }
    val folderPath = when {
        useDrive -> listOfNotNull(googleAccountEmail, vaultText(VaultRes.string.drive_path)).joinToString("\n")
        tree == null -> vaultText(VaultRes.string.screen_not_set)
        driveTree -> listOfNotNull(vaultText(VaultRes.string.screen_google_drive), providerName).joinToString(" / ")
        else -> remember(tree, providerName) {
            val id = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull()
            if (id != null && ':' in id) id.replace(":", "/").replace("/", " / ").trim()
            else providerName ?: id ?: tree.authority.orEmpty()
        }
    }
    fun hasFolderGrant(value: String?): Boolean = value != null && runCatching {
        context.contentResolver.persistedUriPermissions.any {
            it.uri == Uri.parse(value) && it.isReadPermission && it.isWritePermission
        }
    }.getOrDefault(false)

    var hasAccess by remember { mutableStateOf(false) }
    LifecycleResumeEffect(folderUri) {
        hasAccess = hasFolderGrant(folderUri)
        onPauseOrDispose { }
    }

    var lastBackupTime by remember { mutableLongStateOf(backupPrefs.lastBackupTime) }
    val lastBackupSize = backupPrefs.lastBackupSize
    val lastBackupInfo = if (lastBackupTime == 0L) vaultText(VaultRes.string.backup_never) else {
        val df = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
        "${df.format(Date(lastBackupTime))} • $lastBackupSize"
    }

    var showClearDataDialog by remember { mutableStateOf(false) }
    var showClearReceiptsDialog by remember { mutableStateOf(false) }

    fun enableSchedule() {
        backupPrefs.isScheduledBackupEnabled = true
        scheduledEnabled = true
        viewModel.scheduleBackup(selectedFrequency, backupHour, backupMinute)
    }

    fun pauseSchedule() {
        if (!scheduledEnabled) return
        backupPrefs.isScheduledBackupEnabled = false
        scheduledEnabled = false
        viewModel.cancelBackup()
    }

    var pendingFolder by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingAccount by rememberSaveable { mutableStateOf<String?>(null) }
    var newGrant by rememberSaveable { mutableStateOf(false) }
    val grants = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    fun folderError() {
        Toast.makeText(context, VaultRes.string.ui_choose_a_folder_that_allows_read_and, Toast.LENGTH_LONG).show()
    }
    fun saveFolder(uri: Uri, start: Boolean = false) {
        if (!hasFolderGrant(uri.toString())) return folderError()
        if (useDrive || uri.toString() != folderUri) pauseSchedule()
        backupPrefs.chooseFolder(uri)
        useDrive = false
        folderUri = uri.toString()
        hasAccess = true
        if (start) enableSchedule()
    }
    fun selectDrive(account: String) {
        if (scheduledEnabled && (!useDrive || account != connected)) {
            pendingAccount = account
            return
        }
        backupPrefs.connectDrive(account, select = true)
        googleAccountEmail = account
        connected = account
        useDrive = true
    }
    fun cancelSwitch() {
        if (newGrant) pendingFolder?.let {
            runCatching { context.contentResolver.releasePersistableUriPermission(it, grants) }
        }
        newGrant = false
        pendingFolder = null
        pendingAccount = null
    }
    if (pendingFolder != null || pendingAccount != null) AlertDialog(
        onDismissRequest = ::cancelSwitch,
        title = { Text(vaultText(VaultRes.string.drive_scheduled)) },
        text = { Text(com.suhasofficially.vault.ui.reviewText(VaultRes.string.backup_pause_question)) },
        confirmButton = { TextButton(onClick = {
            pendingFolder?.let { saveFolder(it) }
            pendingAccount?.let {
                pauseSchedule()
                selectDrive(it)
            }
            newGrant = false
            pendingFolder = null
            pendingAccount = null
        }) { Text(vaultText(VaultRes.string.ui_continue)) } },
        dismissButton = { TextButton(onClick = ::cancelSwitch) { Text(vaultText(VaultRes.string.common_cancel)) } }
    )

    val drive = driveActions(viewModel, backupPrefs, googleAccountEmail,
        onConnected = ::selectDrive,
        onRestore = { fromDrive = true; pendingRestore = it },
        onSaved = { lastBackupTime = backupPrefs.lastBackupTime })
    val driveReady = !connected.isNullOrBlank() && connected == googleAccountEmail
    val ready = if (useDrive) driveReady else folderUri != null && hasAccess

    val accountPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val account = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            when {
                account.isNullOrBlank() -> Toast.makeText(context, VaultRes.string.drive_error, Toast.LENGTH_LONG).show()
                pickingForSchedule -> drive(DriveAction.CONNECT, account)
                else -> {
                    backupPrefs.pickerAccount = account
                    pickerAccount = account
                }
            }
        }
    }

    fun pickGoogleAccount(forSchedule: Boolean) {
        pickingForSchedule = forSchedule
        try {
            accountPickerLauncher.launch(AccountManager.newChooseAccountIntent(
                null, null, arrayOf("com.google"), null, null, null, null
            ))
        } catch (_: Exception) {
            Toast.makeText(context, VaultRes.string.backup_drive_services, Toast.LENGTH_LONG).show()
        }
    }

    fun connectDrive() {
        if (googleAccountEmail.isNullOrBlank()) pickGoogleAccount(forSchedule = true) else drive(DriveAction.CONNECT)
    }

    // Both manual destinations use Android's document picker. The provider decides
    // where to start and the user confirms the actual account and folder.
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { viewModel.backupData(it, context) }
        }
    }

    fun selectBackup(uri: Uri?) {
        if (uri == null) return
        fromDrive = false
        pendingRestore = uri
    }

    // A restore is a one-time read. Some providers supply only a temporary grant.
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) selectBackup(result.data?.data)
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), ::selectBackup)

    fun manualFile(restore: Boolean, driveFirst: Boolean) {
        val intent = if (restore) {
            Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
        } else {
            val stamp = SimpleDateFormat("dd_MM_yyyy_HH_mm_ss", Locale.ROOT).format(Date())
            Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream")
                .putExtra(Intent.EXTRA_TITLE, "vault_backup_$stamp.vault")
        }
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        if (driveFirst) intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
            Uri.parse("content://com.google.android.apps.docs.storage/"))
        try {
            if (restore) openFile.launch(intent) else saveFile.launch(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            if (restore) {
                try {
                    importFile.launch("*/*")
                    return
                } catch (_: android.content.ActivityNotFoundException) {
                    // No installed provider can open this file.
                }
            }
            Toast.makeText(context, VaultRes.string.backup_check, Toast.LENGTH_LONG).show()
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val startAfterSelection = scheduleOnPick
        scheduleOnPick = false
        if (uri != null) {
            val hadAccess = hasFolderGrant(uri.toString())
            val granted = runCatching {
                require(DocumentsContract.isTreeUri(uri))
                context.contentResolver.takePersistableUriPermission(uri, grants)
                hasFolderGrant(uri.toString())
            }.getOrDefault(false)
            when {
                !granted -> folderError()
                scheduledEnabled && (useDrive || uri.toString() != folderUri) -> {
                    newGrant = !hadAccess
                    pendingFolder = uri
                }
                else -> saveFolder(uri, startAfterSelection)
            }
        }
    }

    fun chooseFolder(startSchedule: Boolean = false) {
        scheduleOnPick = startSchedule
        try {
            // A saved URI may refer to an unmounted volume or a deleted directory.
            folderLauncher.launch(null)
        } catch (_: Exception) {
            scheduleOnPick = false
            folderError()
        }
    }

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

    pendingRestore?.let { uri ->
        RestoreConfirmation(uri,
            onCancel = {
                if (fromDrive) com.suhasofficially.vault.utils.discardDriveDownload(context, uri)
                pendingRestore = null
            },
            onConfirm = { stream ->
                pendingRestore = null
                viewModel.restoreData(uri, context.applicationContext, temporaryDriveFile = fromDrive, preview = stream)
            }
        )
    }
    pendingImport?.let { uri ->
        var review by remember(uri) { mutableStateOf<CsvReview?>(null) }
        LaunchedEffect(uri) {
            try {
                review = viewModel.reviewImport(uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                pendingImport = null
                Toast.makeText(context, VaultRes.string.csv_open_failed, Toast.LENGTH_LONG).show()
            }
        }
        var mapping by remember(uri) { mutableStateOf(false) }
        val reviewScope = rememberCoroutineScope()
        CsvReviewDialog(review, onCancel = { pendingImport = null }, busy = mapping, onMap = { source, target ->
            val current = review
            if (!mapping && current != null) {
                mapping = true
                reviewScope.launch {
                    try {
                        review = viewModel.mapWallet(current, source, target)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        Toast.makeText(context, VaultRes.string.csv_review_again, Toast.LENGTH_LONG).show()
                    } finally {
                        mapping = false
                    }
                }
            }
        }) {
            pendingImport = null
            viewModel.confirmImport(it)
        }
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
                    showClearReceiptsDialog = false
                    scope.launch(Dispatchers.Main.immediate) {
                        receiptUsage = withContext(Dispatchers.IO) {
                            ReceiptImageManager.clearAllReceipts(context)
                            ReceiptImageManager.getStorageUsage(context)
                        }
                        Toast.makeText(context, VaultRes.string.ui_receipts_cleared, Toast.LENGTH_SHORT).show()
                    }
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
                .padding(horizontal = 20.dp).elasticScroll(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (recoveryAvailable) item {
                VaultPanel {
                    Column(Modifier.padding(16.dp)) {
                        Text(vaultText(VaultRes.string.snapshot_recovery))
                        TextButton(onClick = { viewModel.dismissRecovery(); onNavigateToHistory() }) {
                            Text(vaultText(VaultRes.string.ui_backup_history))
                        }
                    }
                }
            }
            item {
                BackupSectionHeader(vaultText(VaultRes.string.screen_google_drive), currentAccent)
                VaultPanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            Modifier.fillMaxWidth().testTag("manualAccount")
                                .clickable { pickGoogleAccount(forSchedule = false) }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VaultIconTile(Icons.Default.Cloud, currentAccent)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(vaultText(VaultRes.string.ui_google_account), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    pickerAccount ?: vaultText(VaultRes.string.drive_account),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            VaultChevron()
                        }
                        Text(
                            vaultText(VaultRes.string.ui_in_the_file_picker_choose_google_drive),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        BackupActions("drive",
                            onBackup = { manualFile(restore = false, driveFirst = true) },
                            onRestore = { manualFile(restore = true, driveFirst = true) }
                        )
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
                        BackupActions("local",
                            onBackup = { manualFile(restore = false, driveFirst = false) },
                            onRestore = { manualFile(restore = true, driveFirst = false) }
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
                        Row(Modifier.fillMaxWidth().padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Row(Modifier.weight(1f).testTag("backupDestination")
                                .clickable { chooseFolder() }.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                VaultIconTile(if (useDrive || driveTree) Icons.Default.Cloud else Icons.Default.FolderSpecial, currentAccent)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(vaultText(VaultRes.string.ui_backup_folder), fontWeight = FontWeight.SemiBold)
                                    Text(folderPath, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            // Keep direct authorization available on devices without a Drive tree provider.
                            Box {
                                IconButton(onClick = { folderOptions = true }, modifier = Modifier.testTag("folderOptions")) {
                                    Icon(Icons.Default.MoreVert, vaultText(VaultRes.string.drive_scheduled))
                                }
                                DropdownMenu(expanded = folderOptions, onDismissRequest = { folderOptions = false }) {
                                    DropdownMenuItem(
                                        modifier = Modifier.testTag("scheduleDrive"),
                                        text = { Text(vaultText(when {
                                            useDrive && driveReady -> VaultRes.string.backup_reconnect
                                            driveReady -> VaultRes.string.drive_path
                                            else -> VaultRes.string.drive_access
                                        })) },
                                        onClick = {
                                            folderOptions = false
                                            if (!useDrive && driveReady) connected?.let(::selectDrive) else connectDrive()
                                        })
                                    if (googleAccountEmail != null) DropdownMenuItem(
                                        text = { Text(vaultText(VaultRes.string.backup_change)) },
                                        onClick = { folderOptions = false; pickGoogleAccount(forSchedule = true) })
                                    if (!useDrive && folderUri != null) DropdownMenuItem(
                                        text = { Text(vaultText(VaultRes.string.ui_forget_folder)) },
                                        onClick = {
                                            folderOptions = false
                                            pauseSchedule()
                                            backupPrefs.clearFolder()
                                            hasAccess = false
                                            folderUri = null
                                        })
                                }
                            }
                        }
                        if (!useDrive && !hasAccess) Text(
                            vaultText(if (folderUri == null) VaultRes.string.backup_pick_hint else VaultRes.string.backup_permission_lost),
                            Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { chooseFolder() },
                            modifier = Modifier.padding(horizontal = 8.dp).testTag("scheduleFolder")) {
                            Text(vaultText(VaultRes.string.ui_choose_folder), fontWeight = FontWeight.Bold)
                        }
                        if (useDrive && driveReady) TextButton(
                            onClick = { drive(DriveAction.RESTORE) },
                            modifier = Modifier.padding(horizontal = 8.dp).testTag("scheduledDriveRestore")
                        ) { Text(vaultText(VaultRes.string.drive_files)) }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(vaultText(VaultRes.string.ui_scheduled_backup), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(if (useDrive) vaultText(VaultRes.string.backup_drive_hint) else if (folderUri == null) vaultText(VaultRes.string.choice_choose_a_folder_to_enable_backups) else vaultText(VaultRes.string.choice_save_data_and_receipts_automatically), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                modifier = Modifier.testTag("backupSwitch"),
                                checked = scheduledEnabled,
                                onCheckedChange = {
                                    if (it && !ready) {
                                        chooseFolder(startSchedule = true)
                                    } else if (it) enableSchedule() else pauseSchedule()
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
                            Text(vaultText(VaultRes.string.backup_last), Modifier.weight(1f),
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
                                scope.launch(Dispatchers.Main.immediate) {
                                    val saved = try {
                                        withContext(Dispatchers.IO) {
                                            val directory = requireNotNull(DocumentFile.fromTreeUri(context, Uri.parse(target)))
                                            val stamp = SimpleDateFormat("dd_MM_yyyy_HH_mm_ss", Locale.getDefault()).format(Date())
                                            val fileName = "vault_backup_$stamp.vault"
                                            val file = requireNotNull(directory.createFile("application/octet-stream", fileName))
                                            val bytes = requireNotNull(context.contentResolver.openOutputStream(file.uri)).use {
                                                viewModel.writeZipBackupToStream(it, context)
                                            }
                                            backupPrefs.recordBackup(
                                                file.name ?: fileName,
                                                formatFileSize(file.length().takeIf { it > 0 } ?: bytes)
                                            )
                                            val limit = backupPrefs.autoDeleteVersions
                                            if (limit > 0) {
                                                directory.listFiles().filter {
                                                    it.uri != file.uri && it.name?.startsWith("vault_backup_") == true &&
                                                        it.name?.endsWith(".vault") == true
                                                }.sortedByDescending { it.lastModified() }.drop(limit - 1).forEach { it.delete() }
                                            }
                                        }
                                        true
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        false
                                    } finally {
                                        writingBackup = false
                                    }
                                    if (saved) lastBackupTime = backupPrefs.lastBackupTime
                                    context.backupResult(false, saved)
                                    Toast.makeText(context,
                                        if (saved) VaultRes.string.ui_backup_saved_to_folder
                                        else VaultRes.string.ui_check_your_backup_folder_and_available_storage,
                                        if (saved) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            enabled = ready && !writingBackup,
                            modifier = Modifier.fillMaxWidth().padding(12.dp).testTag("backupNow"),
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
                        subtitle = vaultText(VaultRes.string.snapshot_history),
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
internal fun CsvReviewDialog(
    review: CsvReview?,
    onCancel: () -> Unit,
    busy: Boolean = false,
    onMap: (String, String?) -> Unit = { _, _ -> },
    onConfirm: (CsvReview) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saveReport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null && review != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { out ->
                        review.issues.forEach { issue ->
                            out.appendLine(context.getString(VaultRes.string.csv_line, issue.line,
                                context.getString(issue.reason)))
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Toast.makeText(context, VaultRes.string.csv_write_failed, Toast.LENGTH_LONG).show()
            }
        }
    }
    val choices = remember(review) { review?.sources.orEmpty().filter { it.needsChoice } }
    val taken = remember(review) {
        if (review?.input?.keyed == true) review.sources.mapNotNull { it.target }.toSet() else emptySet()
    }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(vaultText(VaultRes.string.ui_import_transactions)) },
        text = {
            if (review == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text(vaultText(VaultRes.string.csv_summary, review.rows.size, review.issues.size),
                    style = MaterialTheme.typography.titleMedium) }
                item {
                    Text(vaultText(VaultRes.string.csv_counts, review.duplicates, review.issues.size - review.duplicates),
                        style = MaterialTheme.typography.bodySmall)
                }
                if (choices.isNotEmpty()) {
                    item { Text(vaultText(VaultRes.string.csv_map_hint)) }
                    items(choices, key = { it.source }) { wallet ->
                        CsvWalletPicker(wallet, review.wallets, taken, busy, onMap)
                    }
                }
                item { Text(vaultText(VaultRes.string.csv_history_only)) }
                if (review.legacy) item { Text(vaultText(VaultRes.string.csv_legacy)) }
                if (review.rows.isEmpty()) item { Text(vaultText(VaultRes.string.csv_nothing)) }
                if (review.issues.isNotEmpty()) item {
                    TextButton(onClick = { saveReport.launch("Vault-skipped-lines.txt") }, enabled = !busy) {
                        Text(vaultText(VaultRes.string.csv_save_report))
                    }
                }
                items(review.issues) { issue ->
                    Column {
                        Text(vaultText(VaultRes.string.csv_line, issue.line, vaultText(issue.reason)),
                            style = MaterialTheme.typography.bodyMedium)
                        if (issue.wallet.isNotBlank()) Text(issue.wallet,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(vaultText(VaultRes.string.ui_cancel)) } },
        confirmButton = {
            if (review != null && review.rows.isNotEmpty()) {
                Button(onClick = { onConfirm(review) }, enabled = !busy, modifier = Modifier.testTag("csvConfirm")) {
                    Text(vaultText(if (review.issues.isEmpty()) VaultRes.string.ui_import else VaultRes.string.csv_skip))
                }
            }
        }
    )
}

@Composable
private fun CsvWalletPicker(
    wallet: CsvWallet,
    accounts: List<CsvDestination>,
    taken: Set<String>,
    busy: Boolean,
    onMap: (String, String?) -> Unit
) {
    var expanded by remember(wallet.source) { mutableStateOf(false) }
    val selected = accounts.firstOrNull { it.id == wallet.target }
    val label = { account: CsvDestination -> "${account.name} · ${account.type} · …${account.code}" }
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(vaultText(VaultRes.string.csv_source, wallet.name, wallet.source.takeLast(6), wallet.count),
                fontWeight = FontWeight.SemiBold)
            Text(vaultText(VaultRes.string.csv_line, wallet.line, wallet.example),
                style = MaterialTheme.typography.bodySmall, maxLines = 2)
            Box {
                TextButton(onClick = { expanded = true }, enabled = !busy,
                    modifier = Modifier.testTag("mapWallet-${wallet.line}")) {
                    Text(selected?.let(label) ?: vaultText(VaultRes.string.csv_choose_wallet),
                        modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded, onDismissRequest = { expanded = false },
                    modifier = Modifier.heightIn(max = 260.dp)) {
                    accounts.forEach { account ->
                        DropdownMenuItem(
                            text = { Text(label(account)) },
                            modifier = Modifier.testTag("csvTarget-${account.code}"),
                            enabled = account.id !in taken || account.id == wallet.target,
                            onClick = { expanded = false; onMap(wallet.source, account.id) }
                        )
                    }
                    DropdownMenuItem(text = { Text(vaultText(VaultRes.string.csv_leave_out)) },
                        onClick = { expanded = false; onMap(wallet.source, null) })
                }
            }
        }
    }
}

@Composable
internal fun RestoreConfirmation(uri: Uri, onCancel: () -> Unit, onConfirm: (java.io.InputStream) -> Unit) {
    val context = LocalContext.current.applicationContext
    var preview by remember(uri) { mutableStateOf<RestorePreview?>(null) }
    var error by remember(uri) { mutableStateOf<Int?>(null) }
    var reviewing by remember(uri) { mutableStateOf(false) }
    var claimed by remember(uri) { mutableStateOf(false) }
    if (reviewing) LaunchedEffect(uri) {
        var opened: RestorePreview? = null
        try {
            withContext(Dispatchers.IO) { opened = context.previewRestore(uri) }
            preview = opened
            kotlinx.coroutines.awaitCancellation()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = restoreProblem(e)
        } finally {
            if (!claimed) opened?.stream?.close()
        }
    }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(vaultText(VaultRes.string.ui_restore_backup)) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val issue = error
                val file = preview
                when {
                    !reviewing -> item { Text(vaultText(VaultRes.string.snapshot_preview_note)) }
                    issue != null -> item { Text(vaultText(issue)) }
                    file == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    else -> {
                        item { Text(vaultText(VaultRes.string.snapshot_warning)) }
                        item {
                            val date = file.date?.let {
                                java.text.DateFormat.getDateTimeInstance().format(Date(it))
                            } ?: vaultText(VaultRes.string.snapshot_no_date)
                            Text(vaultText(VaultRes.string.snapshot_details, date, file.wallets, file.entries),
                                style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(vaultText(VaultRes.string.ui_cancel)) } },
        confirmButton = {
            if (!reviewing) {
                Button(onClick = { reviewing = true }, modifier = Modifier.testTag("reviewBackup")) {
                    Text(vaultText(VaultRes.string.snapshot_review))
                }
            }
            preview?.let { file ->
                Button(onClick = {
                    if (!claimed) {
                        claimed = true
                        onConfirm(file.stream)
                    }
                }, enabled = !claimed, modifier = Modifier.testTag("confirmRestore")) {
                    Text(vaultText(VaultRes.string.ui_restore))
                }
            }
        }
    )
}

@Composable
private fun BackupActions(destination: String, onBackup: () -> Unit, onRestore: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onBackup, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(destination + "Backup")) {
            Text(vaultText(VaultRes.string.ui_back_up))
        }
        OutlinedButton(onClick = onRestore, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(destination + "Restore")) {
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
