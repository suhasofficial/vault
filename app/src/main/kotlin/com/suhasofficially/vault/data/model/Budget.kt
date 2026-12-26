package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class Budget(
    @PrimaryKey val id: String,
    val category: String,
    val limit: Double,
    val rollover: String? = null,
    val rolloverSince: Long? = null,
    val rolloverCap: Double? = null
)