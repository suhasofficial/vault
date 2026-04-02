package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query("SELECT * FROM `Transaction`")
    fun getAll(): Flow<List<Transaction>>

    // FIXED: Added getById to avoid fetching all transactions to find one
    @Query("SELECT * FROM `Transaction` WHERE id = :id")
    suspend fun getById(id: String): Transaction?

    // FIXED: Added getTotalSpentByCategory to avoid manual filtering and summing in ViewModel
    @Query("SELECT SUM(amount) FROM `Transaction` WHERE category = :category AND type = 'expense'")
    suspend fun getTotalSpentByCategory(category: String): Double?

    @Insert
    suspend fun insert(transaction: Transaction)

    @Update
    suspend fun update(transaction: Transaction)

    @Delete
    suspend fun delete(transaction: Transaction)

    @Query("DELETE FROM `Transaction` WHERE accountId = :accountId")
    suspend fun deleteByAccountId(accountId: String)

    @Query("SELECT * FROM `Transaction` WHERE debtId = :debtId ORDER BY date DESC")
    fun getByDebtId(debtId: String?): Flow<List<com.suhasofficially.vault.data.model.Transaction>>
}
