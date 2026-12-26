package com.suhasofficially.vault

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.room.Room
import androidx.work.Configuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.suhasofficially.vault.data.AppDatabase

class VaultApplication : Application(), Configuration.Provider {

    internal val desktop by lazy { com.suhasofficially.vault.ui.DesktopSharing(this) }
    internal val panelUpdates by lazy { com.suhasofficially.vault.widget.PanelUpdates(this) }

    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            "vault_app_v2"
        )
            .addMigrations(
                AppDatabase.MIGRATION_21_22,
                AppDatabase.MIGRATION_22_23,
                AppDatabase.MIGRATION_29_30,
                AppDatabase.MIGRATION_30_31,
                AppDatabase.MIGRATION_31_32,
                AppDatabase.MIGRATION_32_33,
                AppDatabase.MIGRATION_33_34,
                AppDatabase.MIGRATION_34_35,
                AppDatabase.MIGRATION_35_36,
                AppDatabase.MIGRATION_36_37,
                AppDatabase.MIGRATION_37_38,
                AppDatabase.MIGRATION_38_39,
                AppDatabase.MIGRATION_39_40,
                AppDatabase.MIGRATION_40_41,
                AppDatabase.MIGRATION_41_42,
                AppDatabase.MIGRATION_42_43,
                AppDatabase.MIGRATION_43_44
            )
            .build()
    }

    private var nightMode = 0

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val mode = newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        if (nightMode != mode) {
            nightMode = mode
            if (getSharedPreferences("vault_prefs", MODE_PRIVATE).getString("theme_mode", "SYSTEM") == "SYSTEM")
                panelUpdates.themeChanged()
        }
    }

    override fun onCreate() {
        super.onCreate()
        nightMode = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        initializeLanguage()
        com.suhasofficially.vault.worker.registerChannels(this)
        CoroutineScope(Dispatchers.IO).launch {
            com.suhasofficially.vault.worker.PlanningWorker.schedule(this@VaultApplication)
            panelUpdates.refresh()
            com.suhasofficially.vault.worker.ReleaseAlerts.ensureScheduled(this@VaultApplication)
        }
    }

    internal fun initializeLanguage() {
        // Apply the initial default only once. A later choice of system language must survive restarts.
        val prefs = getSharedPreferences("vault_prefs", MODE_PRIVATE)
        if (!prefs.getBoolean("language_initialized", false)) {
            val manager = getSystemService(android.app.LocaleManager::class.java)
            if (manager?.applicationLocales?.isEmpty == true) {
                manager.applicationLocales = android.os.LocaleList.forLanguageTags("en")
            }
            prefs.edit().putBoolean("language_initialized", true).apply()
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()
}
