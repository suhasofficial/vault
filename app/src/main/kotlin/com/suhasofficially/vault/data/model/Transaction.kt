package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Account::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.NO_ACTION
        )
    ],
    indices = [Index("accountId")]
)
data class VaultTransaction(
    @PrimaryKey val id: String,
    val name: String, // This will be the Title
    val description: String = "", // This will be the payment notes
    val amount: Double,
    val type: String,
    val category: String,
    val accountId: String,
    val date: String,
    val linkedGoalId: String? = null,
    val loanId: String? = null,
    val debtId: String? = null,
    val receiptImagePath: String? = null,
    val refundOfTransactionId: String? = null,
    val isPassThrough: Boolean = false,
    val pairId: String? = null,
    val principalPaid: Double? = null,
    val recurringId: String? = null,
    val historyOnly: Boolean? = null,
    val sourceIcon: String? = null,
    val deletedAt: Long? = null,
    val sharedAmount: Double? = null
)
