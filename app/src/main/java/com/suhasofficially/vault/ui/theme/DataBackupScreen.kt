package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
    val currentAccent = if (isDarkMode) accentColor else Color(0xFF7AB800)
    
    val backupPrefs = remember { BackupPreferences(context) }
    val proManager = remember { ProManager(context) }
    
    // Defaulting to false for demonstration of Pro lock
    // val isPro = proManager.isProUser()
    var isPro by remember { mutableStateOf(false) }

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

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = { uri -> uri?.let { viewModel.backupData(it, context) } }
    )

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> 
            uri?.let { 
                viewModel.restoreData(it, context)
                // Add warning toast about receipts during restore
                android.widget.Toast.makeText(context, "Note: Receipt photos are not included in backup file. Only transaction data is restored.", android.widget.Toast.LENGTH_LONG).show()
            } 
        }
    )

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

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri -> uri?.let { viewModel.exportToCsv(it, context) } }
    )

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear All Data", color = Color.Red) },
            text = { Text("Permanently delete everything. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllData()
                    showClearDataDialog = false
                }) {
                    Text("CLEAR ALL", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("CANCEL")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showClearReceiptsDialog) {
        AlertDialog(
            onDismissRequest = { showClearReceiptsDialog = false },
            title = { Text("Clear All Receipts", color = Color.Red) },
            text = { Text("This will delete all receipt photos. Transactions will not be affected.") },
            confirmButton = {
                TextButton(onClick = {
                    ReceiptImageManager.clearAllReceipts(context)
                    receiptUsage = ReceiptImageManager.getStorageUsage(context)
                    showClearReceiptsDialog = false
                }) {
                    Text("CLEAR ALL", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearReceiptsDialog = false }) {
                    Text("CANCEL")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Data & Backup", color = MaterialTheme.colorScheme.onSurface) },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                BackupSectionHeader("LOCAL BACKUP", currentAccent)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Backup creates a .vault file with your accounts, categories, transactions, budgets, planning data and settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { 
                                    val fileName = "vault_backup_${SimpleDateFormat("dd_MM_yyyy_HH_mm", Locale.getDefault()).format(Date())}.vault"
                                    backupLauncher.launch(fileName) 
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = currentAccent),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("CREATE BACKUP", color = if (isDarkMode) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Restore will replace all your local data with the contents of a .vault backup file.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedButton(
                                onClick = { restoreLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("RESTORE BACKUP", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }

            item {
                BackupSectionHeader("RECEIPT STORAGE", currentAccent)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Receipt Photos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "${receiptUsage.first} receipts • ${formatFileSize(receiptUsage.second)} used",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { showClearReceiptsDialog = true }) {
                                Text("Clear All", color = Color.Red)
                            }
                        }
                    }
                }
            }

            item {
                BackupSectionHeader("SCHEDULED BACKUP", currentAccent)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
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
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(currentAccent.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = currentAccent)
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Backup Folder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(folderPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(onClick = { folderLauncher.launch(null) }) {
                                Text("Choose Folder", color = currentAccent)
                            }
                            TextButton(onClick = { 
                                backupPrefs.clearFolder()
                                folderUri = null
                            }) {
                                Text("Clear", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Scheduled Backup", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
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
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = currentAccent)
                            )
                        }

                        if (scheduledEnabled) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("BACKUP FREQUENCY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(12.dp))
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
                                            contentColor = if (isSelected) (if (isDarkMode) Color.Black else Color.White) else MaterialTheme.colorScheme.onSurface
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

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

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
                                Text("Backup Time", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    String.format("%02d:%02d", backupHour, backupMinute),
                                    color = currentAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("AUTO DELETE OLD BACKUPS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(12.dp))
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
                                            contentColor = if (isSelected) (if (isDarkMode) Color.Black else Color.White) else MaterialTheme.colorScheme.onSurface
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
                                if (autoDeleteCount > 0) {
                                    Text(
                                        "Keep only the last $autoDeleteCount backup files.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Last Backup", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                            Text(lastBackupInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        TextButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        val backupData = viewModel.getBackupData()
                                        val timeStamp = SimpleDateFormat("dd_MM_yyyy_HH_mm", Locale.getDefault()).format(Date())
                                        val fileName = "vault_backup_$timeStamp.vault"
                                        
                                        val targetUri = folderUri?.let { Uri.parse(it) }
                                        if (targetUri != null) {
                                            val directory = DocumentFile.fromTreeUri(context, targetUri)
                                            if (directory != null) {
                                                val file = directory.createFile("application/octet-stream", fileName)
                                                file?.let { docFile ->
                                                    val uri = docFile.uri
                                                    context.contentResolver.openOutputStream(uri)?.use { it.write(backupData.toByteArray()) }
                                                    backupPrefs.lastBackupTime = System.currentTimeMillis()
                                                    backupPrefs.lastBackupSize = formatFileSize(backupData.length.toLong())
                                                    backupPrefs.lastBackupPath = fileName
                                                    
                                                    // Handle auto-delete for manual backup as well
                                                    val limit = backupPrefs.autoDeleteVersions
                                                    if (limit > 0) {
                                                        val backupFiles = directory.listFiles()
                                                            .filter { it.name?.startsWith("vault_backup_") == true && it.name?.endsWith(".vault") == true }
                                                            .sortedByDescending { it.lastModified() }
                                                        if (backupFiles.size > limit) {
                                                            backupFiles.drop(limit).forEach { it.delete() }
                                                        }
                                                    }

                                                    android.widget.Toast.makeText(context, "Backup saved to folder ✓", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        } else {
                                            android.widget.Toast.makeText(context, "Please choose a backup folder first", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    } catch (e: Exception) { e.printStackTrace() }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(8.dp)
                        ) {
                            Text("Run Backup Now", color = currentAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                BackupSectionHeader("CLOUD BACKUP", currentAccent)
                BackupSettingItem(
                    icon = Icons.Default.CloudQueue,
                    title = "Google Drive Backup",
                    subtitle = "Backup and restore to Google Drive",
                    isPro = true,
                    isProUser = isPro,
                    onClick = { /* Pro logic */ }
                )
            }

            item {
                BackupSectionHeader("IMPORT / EXPORT", currentAccent)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackupSettingItem(
                        icon = Icons.Default.FileDownload,
                        title = "Export to CSV",
                        subtitle = "Export data to spreadsheet",
                        isPro = true,
                        isProUser = isPro,
                        onClick = { 
                            val fileName = "vault_transactions_${System.currentTimeMillis()}.csv"
                            csvExportLauncher.launch(fileName)
                        }
                    )
                    BackupSettingItem(
                        icon = Icons.Default.FileUpload,
                        title = "Import from CSV",
                        subtitle = "Import from other apps",
                        isPro = true,
                        isProUser = isPro,
                        onClick = { /* TODO: CSV Import */ }
                    )
                }
            }

            item {
                BackupSectionHeader("DANGER ZONE", Color.Red)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { showClearDataDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.05f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color.Red)
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text("Clear All Data", color = Color.Red, fontWeight = FontWeight.Bold)
                                Text("Permanently delete everything. Cannot be undone.", style = MaterialTheme.typography.bodySmall, color = Color.Red.copy(alpha = 0.7f))
                            }
                        }
                    }

                    BackupSettingItem(
                        icon = Icons.Default.History,
                        title = "History",
                        subtitle = "View backup history",
                        isPro = false,
                        isProUser = isPro,
                        onClick = onNavigateToHistory
                    )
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
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
fun BackupSettingItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isPro: Boolean,
    isProUser: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    if (isPro && !isProUser) {
                        Spacer(modifier = Modifier.width(8.dp))
                        // Professional crown icon
                        Icon(Icons.Default.Stars, contentDescription = "Pro", tint = Color(0xFFFFD740), modifier = Modifier.size(16.dp))
                    }
                }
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
