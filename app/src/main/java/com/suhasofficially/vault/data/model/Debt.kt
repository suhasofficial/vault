package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey val id: String,
    val personName: String, // Or Bank Name
    val amount: Double, // Principal Amount
    val type: String, // "lent" or "borrowed"
    val date: String, // Start Date (millis)
    val dueDate: String,
    val description: String,
    val accountId: String,
    val isSettled: Boolean,
    val settledDate: String,
    val isBank: Boolean = false,
    val interestRate: Double = 0.0, // Annual percentage
    val interestType: String = "simple", // "simple" or "compound"
    val compoundingFrequency: String = "monthly", // "monthly", "quarterly", "annually"
    val repaymentFrequency: String = "none", // "weekly", "monthly", "quarterly", "none"
    // New fields
    val principalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val notes: String = ""
)
