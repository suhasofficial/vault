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

    var lastBackupTime: Long
        get() = prefs.getLong("last_backup_time", 0L)
        set(value) = prefs.edit { putLong("last_backup_time", value) }

    var lastBackupSize: String?
        get() = prefs.getString("last_backup_size", null)
        set(value) = prefs.edit { putString("last_backup_size", value) }

    var lastBackupPath: String?
        get() = prefs.getString("last_backup_path", null)
        set(value) = prefs.edit { putString("last_backup_path", value) }

    var autoDeleteVersions: Int
        get() = prefs.getInt("auto_delete_versions", 0) // 0 means Off
        set(value) = prefs.edit { putInt("auto_delete_versions", value) }

    var googleAccountEmail: String?
        get() = prefs.getString("google_account_email", null)
        set(value) = prefs.edit { putString("google_account_email", value) }

    var useDrive: Boolean
        get() = prefs.getBoolean("use_drive", false)
        set(value) = prefs.edit { putBoolean("use_drive",value) }

    var driveAccount: String?
        get() = prefs.getString("connected_drive_account", null)
        set(value) = prefs.edit { putString("connected_drive_account",value) }

    fun clearFolder() {
        prefs.edit { remove("backup_folder_uri") }
    }
}
