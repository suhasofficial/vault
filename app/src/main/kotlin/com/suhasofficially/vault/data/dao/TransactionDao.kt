package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.VaultTransaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions")
    fun getAll(): Flow<List<VaultTransaction>>

    @Query("SELECT date FROM transactions")
    suspend fun getTransactionDates(): List<String>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): VaultTransaction?

    @Query("SELECT SUM(amount) FROM transactions WHERE category = :category AND type = 'expense'")
    suspend fun getTotalSpentByCategory(category: String): Double?

    @Insert
    suspend fun insert(transaction: VaultTransaction)

    @Update
    suspend fun update(transaction: VaultTransaction)

    @Delete
    suspend fun delete(transaction: VaultTransaction)

    @Query("DELETE FROM transactions WHERE accountId = :accountId")
    suspend fun deleteByAccountId(accountId: String)

    @Query("SELECT * FROM transactions WHERE debtId = :debtId ORDER BY date DESC")
    fun getByDebtId(debtId: String?): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM transactions WHERE refundOfTransactionId = :transactionId ORDER BY date ASC")
    fun getRefundsForTransaction(transactionId: String): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun getByIdFlow(id: String): Flow<VaultTransaction?>
}
