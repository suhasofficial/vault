package com.suhasofficially.vault.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class BackupPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("backup_prefs", Context.MODE_PRIVATE)

    var backupFolderUri: String?
        get() = prefs.getString("backup_folder_uri", null)
        set(value) = prefs.edit { putString("backup_folder_uri", value) }

    var isScheduledBackupEnabled: Boolean
        get() = prefs.getBoolean("scheduled_backup_enabled", false)
        set(value) = prefs.edit { putBoolean("scheduled_backup_enabled", value) }

    var backupFrequency: String
        get() = prefs.getString("backup_frequency", "Daily") ?: "Daily"
        set(value) = prefs.edit { putString("backup_frequency", value) }

    var backupHour: Int
        get() = prefs.getInt("backup_hour", 2)
        set(value) = prefs.edit { putInt("backup_hour", value) }

    var backupMinute: Int
        get() = prefs.getInt("backup_minute", 0)
        set(value) = prefs.edit { putInt("backup_minute", value) }

    val lastBackupTime: Long get() = prefs.getLong("last_backup_time", 0L)
    val lastBackupSize: String? get() = prefs.getString("last_backup_size", null)
    val lastBackupPath: String? get() = prefs.getString("last_backup_path", null)

    // Publish all three fields together so a new timestamp never refers to an older file.
    fun recordBackup(path: String, size: String) {
        prefs.edit {
            putString("last_backup_path", path)
            putString("last_backup_size", size)
            putLong("last_backup_time", System.currentTimeMillis())
        }
    }

    var autoDeleteVersions: Int
        get() = prefs.getInt("auto_delete_versions", 0) // 0 means Off
        set(value) = prefs.edit { putInt("auto_delete_versions", value) }

    var googleAccountEmail: String?
        get() = prefs.getString("google_account_email", null)
        set(value) = prefs.edit { putString("google_account_email", value) }

    // A picker hint is independent of the authorized account used by automatic backups.
    var pickerAccount: String?
        get() = prefs.getString("picker_account", googleAccountEmail)
        set(value) = prefs.edit { putString("picker_account", value) }

    var useDrive: Boolean
        get() = prefs.getBoolean("use_drive", false)
        set(value) = prefs.edit { putBoolean("use_drive",value) }

    var driveAccount: String?
        get() = prefs.getString("connected_drive_account", null)
        set(value) = prefs.edit { putString("connected_drive_account",value) }

    // A Drive document tree is still a folder grant. Only the legacy direct
    // destination uses the Drive API and the separately authorized account.
    val driveTree: Boolean
        get() = backupFolderUri?.let { android.net.Uri.parse(it).authority } ==
            "com.google.android.apps.docs.storage"

    fun chooseFolder(uri: android.net.Uri) {
        prefs.edit {
            putString("backup_folder_uri", uri.toString())
            putBoolean("use_drive", false)
        }
    }

    fun connectDrive(verifiedAccount: String, select: Boolean = false) {
        require(verifiedAccount.isNotBlank())
        prefs.edit {
            putString("google_account_email", verifiedAccount)
            putString("connected_drive_account", verifiedAccount)
            if (select) putBoolean("use_drive", true)
        }
    }

    fun clearFolder() {
        prefs.edit { remove("backup_folder_uri") }
    }
}
