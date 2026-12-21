package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val amount: Double,
    val category: String,
    val dayOfMonth: Int,
    val time: String,
    val isRecurring: Boolean,
    val isActive: Boolean,
    val lastNotified: String,
    val isPaid: Boolean = false,
    val lastPaidDate: String = "",
    val reminderDaysBefore: Int = 0, // 0 for day of, 1 for 1 day before, etc.
    val billImagePath: String? = null,
    val firstDue: String? = null,
    val cycle: String? = null,
    val every: Int? = null,
    val unit: String? = null,
    val untilDate: String? = null,
    val coveredThrough: String? = null
)
