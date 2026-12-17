package com.suhasofficially.vault.ui.theme

import android.accounts.AccountManager
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.suhasofficially.vault.data.ProManager
import com.suhasofficially.vault.utils.BackupPreferences
import com.suhasofficially.vault.utils.ReceiptImageManager
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.launch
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
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    
    // Choose accent color with proper fallback for light/dark mode
    val currentAccent = if (isDarkMode) accentColor else (if (accentColor == LimeGreen) Color(0xFF7AB800) else accentColor)
    
    // Contrast text color for any container filled with currentAccent
    val accentTextColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White
    
    val backupPrefs = remember { BackupPreferences(context) }
    val proManager = remember { ProManager(context) }
    
    var googleAccountEmail by remember { mutableStateOf(backupPrefs.googleAccountEmail) }
    var scheduledEnabled by remember { mutableStateOf(backupPrefs.isScheduledBackupEnabled) }
    var selectedFrequency by remember { mutableStateOf(backupPrefs.backupFrequency) }
    var backupHour by remember { mutableStateOf(backupPrefs.backupHour) }
    var backupMinute by remember { mutableStateOf(backupPrefs.backupMinute) }
    var folderUri by remember { mutableStateOf(backupPrefs.backupFolderUri) }
    var autoDeleteCount by remember { mutableStateOf(backupPrefs.autoDeleteVersions) }

    var receiptUsage by remember { mutableStateOf(ReceiptImageManager.getStorageUsage(context)) }
    
    val folderPath = remember(folderUri) {
        folderUri?.let { Uri.parse(it).path?.split(":")?.lastOrNull() } ?: "Not set"
    }

    val lastBackupTime = backupPrefs.lastBackupTime
    val lastBackupSize = backupPrefs.lastBackupSize
    val lastBackupInfo = if (lastBackupTime == 0L) "Never" else {
        val df = SimpleDateFormat("dd/MM/yyyy 'at' HH:mm", Locale.getDefault())
        "${df.format(Date(lastBackupTime))} • $lastBackupSize"
    }

    var showClearDataDialog by remember { mutableStateOf(false) }
    var showClearReceiptsDialog by remember { mutableStateOf(false) }

    // Google Account Picker Launcher
    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
                if (!accountName.isNullOrEmpty()) {
                    backupPrefs.googleAccountEmail = accountName
                    googleAccountEmail = accountName
                    Toast.makeText(context, "Connected Google Account: $accountName ✓", Toast.LENGTH_SHORT).show()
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
            Toast.makeText(context, "Unable to launch account picker: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // Google Drive Backup Intent Launcher (Pre-navigated to Google Drive)
    val driveBackupIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val uri = result.data?.data
                uri?.let {
                    viewModel.backupData(it, context)
                    backupPrefs.lastBackupTime = System.currentTimeMillis()
                    Toast.makeText(context, "Google Drive backup saved ✓", Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    // Google Drive Restore Intent Launcher (Pre-navigated to Google Drive)
    val driveRestoreIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val uri = result.data?.data
                uri?.let {
                    viewModel.restoreData(it, context)
                    Toast.makeText(context, "Restored data & receipts from Google Drive ✓", Toast.LENGTH_LONG).show()
                }
            }
        }
    )

    fun launchGoogleDriveBackup() {
        if (googleAccountEmail.isNullOrEmpty()) {
            Toast.makeText(context, "Please select your Google Account first", Toast.LENGTH_SHORT).show()
            pickGoogleAccount()
            return
        }
        val timeStamp = SimpleDateFormat("dd_MM_yyyy_HH_mm", Locale.getDefault()).format(Date())
        val fileName = "vault_backup_$timeStamp.vault"

        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, fileName)
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse("content://com.google.android.apps.docs.storage/"))
        }
        driveBackupIntentLauncher.launch(intent)
    }

    fun launchGoogleDriveRestore() {
        if (googleAccountEmail.isNullOrEmpty()) {
            Toast.makeText(context, "Please select your Google Account first", Toast.LENGTH_SHORT).show()
            pickGoogleAccount()
            return
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse("content://com.google.android.apps.docs.storage/"))
        }
        driveRestoreIntentLauncher.launch(intent)
    }

    // Local Backup Launcher (.vault package with data + receipts)
    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = { uri -> uri?.let { viewModel.backupData(it, context) } }
    )

    // Local Restore Launcher (.vault package)
    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> 
            uri?.let { 
                viewModel.restoreData(it, context)
                Toast.makeText(context, "Data and receipt photos restored successfully ✓", Toast.LENGTH_LONG).show()
            } 
        }
    )

    // Local Folder Launcher
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                backupPrefs.backupFolderUri = it.toString()
                folderUri = it.toString()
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
            uri?.let { viewModel.importFromCsv(it, context) }
        }
    )

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear All Data", color = Color.Red, fontWeight = FontWeight.Bold) },
            text = { Text("Permanently delete all accounts, transactions, categories, and settings. This cannot be undone.", color = MaterialTheme.colorScheme.onSurface) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllData()
                    showClearDataDialog = false
                    Toast.makeText(context, "All data cleared", Toast.LENGTH_SHORT).show()
                }) {
                    Text("CLEAR ALL", color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("CANCEL", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showClearReceiptsDialog) {
        AlertDialog(
            onDismissRequest = { showClearReceiptsDialog = false },
            title = { Text("Clear All Receipts", color = Color.Red, fontWeight = FontWeight.Bold) },
            text = { Text("This will delete all saved receipt photos. Transactions will not be deleted.", color = MaterialTheme.colorScheme.onSurface) },
            confirmButton = {
                TextButton(onClick = {
                    ReceiptImageManager.clearAllReceipts(context)
                    receiptUsage = ReceiptImageManager.getStorageUsage(context)
                    showClearReceiptsDialog = false
                    Toast.makeText(context, "Receipts cleared", Toast.LENGTH_SHORT).show()
                }) {
                    Text("CLEAR ALL", color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearReceiptsDialog = false }) {
                    Text("CANCEL", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Data & Backup", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // --- 1. GOOGLE DRIVE BACKUP & RESTORE ---
            item {
                BackupSectionHeader("GOOGLE DRIVE BACKUP", currentAccent)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(currentAccent.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = currentAccent, modifier = Modifier.size(22.dp))
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text("Google Drive Account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        googleAccountEmail ?: "Tap to select account",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (googleAccountEmail != null) currentAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (googleAccountEmail != null) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                            TextButton(onClick = { pickGoogleAccount() }) {
                                Text(if (googleAccountEmail == null) "Connect" else "Change", color = currentAccent, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { launchGoogleDriveBackup() },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = currentAccent, contentColor = accentTextColor),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Cloud, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("TO DRIVE", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = { launchGoogleDriveRestore() },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, currentAccent),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, tint = currentAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("FROM DRIVE", color = currentAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // --- 2. LOCAL BACKUP & RESTORE ---
            item {
                BackupSectionHeader("LOCAL BACKUP & RESTORE", currentAccent)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(currentAccent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null, tint = currentAccent, modifier = Modifier.size(22.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("Full Data Backup (.vault)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text("Includes transactions, accounts & receipt photos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { 
                                    val fileName = "vault_backup_${SimpleDateFormat("dd_MM_yyyy_HH_mm", Locale.getDefault()).format(Date())}.vault"
                                    backupLauncher.launch(fileName) 
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = currentAccent, contentColor = accentTextColor),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("EXPORT", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = { restoreLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, currentAccent),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, tint = currentAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("RESTORE", color = currentAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // --- 3. RECEIPT STORAGE ---
            item {
                BackupSectionHeader("RECEIPT STORAGE", currentAccent)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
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
                                Text("Receipt Photos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "${receiptUsage.first} receipts • ${formatFileSize(receiptUsage.second)} used",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = { showClearReceiptsDialog = true }) {
                            Text("Clear All", color = Color.Red, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // --- 4. SCHEDULED AUTOMATIC BACKUP ---
            item {
                BackupSectionHeader("SCHEDULED AUTOMATIC BACKUP", currentAccent)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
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
                                Text("Backup Destination Folder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(folderPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(onClick = { folderLauncher.launch(null) }) {
                                Text("Choose Folder", color = currentAccent, fontWeight = FontWeight.Bold)
                            }
                            if (folderUri != null) {
                                TextButton(onClick = { 
                                    backupPrefs.clearFolder()
                                    folderUri = null
                                }) {
                                    Text("Clear Folder", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Enable Scheduled Backup", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text("Auto-backs up data & receipts to folder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = scheduledEnabled,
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
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = currentAccent,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.surface
                                )
                            )
                        }

                        if (scheduledEnabled) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("BACKUP FREQUENCY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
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
                                                text = freq,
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
                                Text("Backup Time", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    String.format("%02d:%02d", backupHour, backupMinute),
                                    color = currentAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("AUTO DELETE OLD BACKUPS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0 to "Off", 3 to "3", 5 to "5", 7 to "7").forEach { (count, label) ->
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
                            Text("Last Backup Status", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text(lastBackupInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    try {
                                        val targetUri = folderUri?.let { Uri.parse(it) }
                                        if (targetUri != null) {
                                            val directory = DocumentFile.fromTreeUri(context, targetUri)
                                            if (directory != null) {
                                                val timeStamp = SimpleDateFormat("dd_MM_yyyy_HH_mm", Locale.getDefault()).format(Date())
                                                val fileName = "vault_backup_$timeStamp.vault"
                                                val file = directory.createFile("application/octet-stream", fileName)
                                                file?.let { docFile ->
                                                    val uri = docFile.uri
                                                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                                                        val writtenBytes = viewModel.writeZipBackupToStream(outputStream, context)
                                                        backupPrefs.lastBackupTime = System.currentTimeMillis()
                                                        backupPrefs.lastBackupSize = formatFileSize(writtenBytes)
                                                        backupPrefs.lastBackupPath = fileName
                                                    }
                                                    
                                                    val limit = backupPrefs.autoDeleteVersions
                                                    if (limit > 0) {
                                                        val backupFiles = directory.listFiles()
                                                            .filter { it.name?.startsWith("vault_backup_") == true && it.name?.endsWith(".vault") == true }
                                                            .sortedByDescending { it.lastModified() }
                                                        if (backupFiles.size > limit) {
                                                            backupFiles.drop(limit).forEach { it.delete() }
                                                        }
                                                    }

                                                    Toast.makeText(context, "Full backup (with receipts) saved to folder ✓", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        } else {
                                            Toast.makeText(context, "Please choose a backup folder first", Toast.LENGTH_SHORT).show()
                                        }
                                    } catch (e: Exception) { e.printStackTrace() }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = currentAccent, contentColor = accentTextColor),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("RUN BACKUP NOW", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // --- 5. IMPORT / EXPORT CSV ---
            item {
                BackupSectionHeader("IMPORT / EXPORT CSV", currentAccent)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BackupSettingItem(
                        icon = Icons.Default.FileDownload,
                        title = "Export Transactions to CSV",
                        subtitle = "Export readable spreadsheet file",
                        accentColor = currentAccent,
                        onClick = { 
                            val fileName = "vault_transactions_${System.currentTimeMillis()}.csv"
                            csvExportLauncher.launch(fileName)
                        }
                    )
                    BackupSettingItem(
                        icon = Icons.Default.FileUpload,
                        title = "Import Transactions from CSV",
                        subtitle = "Import exported Vault CSV files only",
                        accentColor = currentAccent,
                        onClick = { 
                            csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*"))
                        }
                    )
                }
            }

            // --- 6. HISTORY & DANGER ZONE ---
            item {
                BackupSectionHeader("HISTORY & RESET", Color.Red)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BackupSettingItem(
                        icon = Icons.Default.History,
                        title = "Backup History",
                        subtitle = "View and restore local backup files",
                        accentColor = currentAccent,
                        onClick = onNavigateToHistory
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { showClearDataDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.08f))
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.Red.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color.Red, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("Clear All Data", color = Color.Red, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("Permanently delete all app data. Cannot be undone.", style = MaterialTheme.typography.bodySmall, color = Color.Red.copy(alpha = 0.8f))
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
fun BackupSectionHeader(title: String, color: Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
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
