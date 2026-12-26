package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurring_transactions")
data class RecurringTransaction(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Double,
    val type: String, // income or expense
    val category: String,
    val accountId: String,
    val frequency: String, // daily, weekly, monthly, yearly
    val dayOfMonth: Int,
    val dayOfWeek: Int,
    val startDate: String,
    val lastExecuted: String,
    val isActive: Boolean,
    val note: String = "",
    val destinationId: String? = null,
    val endDate: String? = null,
    val intervalCount: Int? = null,
    val intervalUnit: String? = null,
    val iconId: String? = null,
    val lastOccurrence: String? = null,
    val resumeFrom: String? = null,
    // Null for ordinary and legacy rules. A trial starts posting on the first paid date.
    val subscriptionKind: String? = null
)
