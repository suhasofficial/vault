package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "loans")
data class Loan(
    @PrimaryKey val id: String,
    val name: String,
    val bankName: String,
    val totalAmount: Double,
    val remainingAmount: Double,
    val emiAmount: Double,
    val interestRate: Double,
    val startDate: String,
    val endDate: String,
    val dayOfMonth: Int,
    val type: String, // home/car/personal/education/other
    val accountId: String,
    val isActive: Boolean,
    val note: String,
    val direction: String? = null,
    val interestMethod: String? = null,
    val reminder: Boolean? = null
)
