package com.suhasofficially.vault

import android.app.Application
import androidx.room.Room
import com.suhasofficially.vault.data.AppDatabase

class VaultApplication : Application() { // FIXED

    // FIXED: Moved database instantiation to Application class to follow singleton pattern
    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            "vault_db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }
}
