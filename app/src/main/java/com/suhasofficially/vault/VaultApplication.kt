package com.suhasofficially.vault

import android.app.Application
import androidx.room.Room
import com.suhasofficially.vault.data.AppDatabase

class VaultApplication : Application() {

    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            "vault_app_v2"
        )
            .addMigrations(AppDatabase.MIGRATION_21_22, AppDatabase.MIGRATION_22_23)
            .fallbackToDestructiveMigration(true)
            .build()
    }
}
