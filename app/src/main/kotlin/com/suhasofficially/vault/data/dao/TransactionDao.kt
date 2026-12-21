package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.VaultTransaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("UPDATE transactions SET receiptImagePath = :path WHERE id = :id")
    suspend fun setReceipt(id: String, path: String?)

    @Upsert
    suspend fun restore(row: VaultTransaction)

    @Query("SELECT * FROM transactions WHERE pairId = :pair AND id != :id LIMIT 1")
    suspend fun partner(pair: String, id: String): VaultTransaction?

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE refundOfTransactionId = :id AND id != :exceptId")
    suspend fun refunded(id: String, exceptId: String): Double

    @Query("SELECT * FROM transactions WHERE CAST(date AS INTEGER) >= :start AND CAST(date AS INTEGER) < :end")
    suspend fun between(start: Long, end: Long): List<VaultTransaction>

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE accountId = :id AND pairId IS NOT NULL)")
    suspend fun hasPairedTransfers(id: String): Boolean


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

    @Query("SELECT * FROM transactions WHERE debtId = :debtId AND id != ('opening:debt:' || :debtId) ORDER BY date DESC")
    fun getByDebtId(debtId: String?): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM transactions WHERE refundOfTransactionId = :transactionId ORDER BY date ASC")
    fun getRefundsForTransaction(transactionId: String): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun getByIdFlow(id: String): Flow<VaultTransaction?>
}
