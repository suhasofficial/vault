package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.data.model.VaultTransaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts")
    fun getAllDebts(): Flow<List<Debt>>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getDebtById(id: String): Debt?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: Debt)

    @Update(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateDebt(debt: Debt)

    @Delete
    suspend fun deleteDebt(debt: Debt)

    @Query("SELECT SUM(remainingAmount) FROM debts WHERE type = 'lent' AND isSettled = 0")
    fun getTotalLent(): Flow<Double>

    @Query("SELECT SUM(remainingAmount) FROM debts WHERE type = 'borrowed' AND isSettled = 0")
    fun getTotalBorrowed(): Flow<Double>

    @Query("SELECT SUM(paidAmount) FROM debts WHERE id = :id")
    suspend fun getTotalPaid(id: String): Double

    @Query("SELECT * FROM transactions WHERE debtId = :debtId AND id != ('opening:debt:' || :debtId) ORDER BY CAST(date AS INTEGER) DESC")
    fun getPaymentHistory(debtId: String): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM debts WHERE linkedTransactionId = :transactionId LIMIT 1")
    fun getDebtByTransactionId(transactionId: String): Flow<Debt?>
}
