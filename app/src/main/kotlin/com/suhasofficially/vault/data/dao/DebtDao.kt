package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.data.model.VaultTransaction
import kotlinx.coroutines.flow.Flow

// A deleted split retains its shares until expiry, including manually settled amounts.
private const val ACTIVE = """ NOT EXISTS (SELECT 1 FROM transactions t
    WHERE t.id = debts.linkedTransactionId AND debts.id LIKE 'split:%'
    AND t.sharedAmount IS NOT NULL AND t.deletedAt IS NOT NULL)"""

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts WHERE " + ACTIVE)
    fun getAllDebts(): Flow<List<Debt>>

    @Query("""SELECT * FROM debts WHERE NOT EXISTS (SELECT 1 FROM transactions t
        WHERE t.id = debts.linkedTransactionId AND debts.id LIKE 'split:%'
        AND t.sharedAmount IS NOT NULL AND t.deletedAt <= :cutoff)""")
    suspend fun backupRows(cutoff: Long): List<Debt>

    @Query("SELECT * FROM debts WHERE linkedTransactionId = :id ORDER BY rowid")
    suspend fun linkedShares(id: String): List<Debt>

    @Query("SELECT * FROM debts WHERE id = :id AND " + ACTIVE)
    suspend fun getDebtById(id: String): Debt?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: Debt)

    @Update(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateDebt(debt: Debt)

    @Delete
    suspend fun deleteDebt(debt: Debt)

    @Query("SELECT SUM(remainingAmount) FROM debts WHERE type = 'lent' AND isSettled = 0 AND " + ACTIVE)
    fun getTotalLent(): Flow<Double>

    @Query("SELECT SUM(remainingAmount) FROM debts WHERE type = 'borrowed' AND isSettled = 0 AND " + ACTIVE)
    fun getTotalBorrowed(): Flow<Double>

    @Query("SELECT SUM(paidAmount) FROM debts WHERE id = :id")
    suspend fun getTotalPaid(id: String): Double

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND debtId = :debtId AND id != ('opening:debt:' || :debtId) ORDER BY CAST(date AS INTEGER) DESC")
    fun getPaymentHistory(debtId: String): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM debts WHERE linkedTransactionId = :transactionId AND " + ACTIVE + " LIMIT 1")
    fun getDebtByTransactionId(transactionId: String): Flow<Debt?>
}
