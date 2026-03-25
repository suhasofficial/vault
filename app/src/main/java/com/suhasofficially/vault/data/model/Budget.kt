package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class Budget(
    @PrimaryKey val id: String,
    val category: String,
    val limit: Double
)