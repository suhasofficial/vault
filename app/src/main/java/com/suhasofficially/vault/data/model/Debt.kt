package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey val id: String,
    val personName: String,
    val amount: Double,
    val type: String, // "lent" or "borrowed"
    val date: String,
    val dueDate: String,
    val description: String,
    val accountId: String,
    val isSettled: Boolean,
    val settledDate: String
)
