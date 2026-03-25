package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class Transaction(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Double,
    val type: String,
    val category: String,
    val accountId: String,
    val date: String
)