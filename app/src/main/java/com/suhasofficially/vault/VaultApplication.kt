package com.suhasofficially.vault

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.room.Room
import androidx.work.Configuration
import com.suhasofficially.vault.data.AppDatabase

class VaultApplication : Application(), Configuration.Provider {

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
                AppDatabase.MIGRATION_36_37
            )
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            // Planning Channel
            val planningChannel = NotificationChannel(
                "planning_reminders",
                "Planning Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for bills and recurring transactions"
            }
            
            // Daily Reminder Channel
            val dailyChannel = NotificationChannel(
                "daily_reminders",
                "Daily Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily transaction review reminders"
            }
            
            val transactionChannel = NotificationChannel(
                "transaction_updates",
                "Transaction Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Confirmation notifications after saving transactions"
            }

            notificationManager.createNotificationChannel(planningChannel)
            notificationManager.createNotificationChannel(dailyChannel)
            notificationManager.createNotificationChannel(transactionChannel)
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()
}
