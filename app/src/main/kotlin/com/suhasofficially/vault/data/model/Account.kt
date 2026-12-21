package com.suhasofficially.vault.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class Account(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val balance: Double,
    val icon: String,
    val color: String,
    val category: String = "Bank Account", // Bank Account, Debit Card, Credit Card, Wallet
    val accountNumber: String? = null,
    val creditLimit: Double? = null,
    val billingDate: Int? = null, // Day of month (1-31)
    val dueDate: Int? = null,     // Day of month (1-31)
    val cardNumber: String? = null,
    val validThru: String? = null,
    val cardNetwork: String? = null,
    val statementDate: String? = null,
    val statementDue: String? = null,
    val statementTotal: Double? = null,
    val minimumDue: Double? = null,
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false
)
