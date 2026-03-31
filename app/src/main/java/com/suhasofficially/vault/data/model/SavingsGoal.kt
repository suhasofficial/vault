package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "savings_goals")
data class SavingsGoal(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val targetAmount: Double,
    val currentAmount: Double,
    val deadline: String,
    val linkedAccountId: String,
    val notes: String,
    val isCompleted: Boolean,
    val createdDate: String
)
