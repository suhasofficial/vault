package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.VaultTransaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    // Only suppress collections deleted together with their parent split. An independent
    // repayment (including a single friend's collection) has its own restore action.
    @Query("""SELECT t.* FROM transactions t WHERE t.deletedAt IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM debts d JOIN transactions parent ON parent.id = d.linkedTransactionId
        WHERE d.id = t.debtId AND d.id LIKE 'split:%' AND parent.sharedAmount IS NOT NULL
        AND parent.deletedAt = t.deletedAt)
        ORDER BY t.deletedAt DESC, t.id""")
    fun trash(): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL OR deletedAt > :cutoff")
    suspend fun backupRows(cutoff: Long): List<VaultTransaction>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NOT NULL AND id = :id")
    suspend fun deleted(id: String): VaultTransaction?

    @Query("SELECT * FROM transactions WHERE pairId = :pair")
    suspend fun legs(pair: String): List<VaultTransaction>

    @Query("""SELECT DISTINCT receiptImagePath FROM transactions
        WHERE deletedAt <= :cutoff AND receiptImagePath IS NOT NULL
        AND receiptImagePath NOT IN (SELECT receiptImagePath FROM transactions WHERE
            (deletedAt IS NULL OR deletedAt > :cutoff) AND receiptImagePath IS NOT NULL)
        AND receiptImagePath NOT IN (SELECT billImagePath FROM bills WHERE billImagePath IS NOT NULL)""")
    suspend fun expiredAttachments(cutoff: Long): List<String>

    @Query("SELECT * FROM transactions WHERE debtId IN (:ids) ORDER BY id")
    suspend fun repayments(ids: List<String>): List<VaultTransaction>

    @Query("""DELETE FROM debts WHERE id LIKE 'split:%' AND linkedTransactionId IN
        (SELECT id FROM transactions WHERE sharedAmount IS NOT NULL AND deletedAt <= :cutoff)""")
    suspend fun purgeShares(cutoff: Long)

    @Query("DELETE FROM transactions WHERE deletedAt <= :cutoff")
    suspend fun purgeRows(cutoff: Long)

    @Transaction
    suspend fun purge(cutoff: Long) {
        purgeShares(cutoff)
        purgeRows(cutoff)
    }

    @Query("""SELECT t.* FROM transactions t JOIN Account a ON a.id = t.accountId
        WHERE t.deletedAt IS NULL AND a.isArchived = 0 ORDER BY CAST(t.date AS INTEGER) DESC, t.id""")
    suspend fun desktopRows(): List<VaultTransaction>

    @Query("""SELECT linkedTransactionId FROM debts WHERE linkedTransactionId IS NOT NULL
        UNION SELECT refundOfTransactionId FROM transactions
        WHERE deletedAt IS NULL AND refundOfTransactionId IS NOT NULL""")
    suspend fun desktopLinkedIds(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM debts WHERE linkedTransactionId = :id)")
    suspend fun linkedDebt(id: String): Boolean

    @Query("""SELECT * FROM transactions WHERE deletedAt IS NULL AND type = :type
        AND isPassThrough = 0 AND pairId IS NULL AND debtId IS NULL AND loanId IS NULL
        AND recurringId IS NULL AND refundOfTransactionId IS NULL AND linkedGoalId IS NULL
        AND rowid IN (SELECT rowid FROM transactions ORDER BY rowid DESC LIMIT 2000)
        AND instr(lower(name), lower(:text)) = 1 ORDER BY CAST(date AS INTEGER) DESC LIMIT 100""")
    suspend fun merchants(text: String, type: String): List<VaultTransaction>

    @Query("""SELECT * FROM transactions WHERE deletedAt IS NULL AND accountId = :wallet
        AND amount = :amount AND type = :type AND pairId IS NULL AND isPassThrough = 0
        AND debtId IS NULL AND loanId IS NULL AND recurringId IS NULL AND refundOfTransactionId IS NULL
        AND lower(trim(name)) = lower(:name) AND abs(CAST(date AS INTEGER) - :time) <= 600000
        ORDER BY CAST(date AS INTEGER) DESC LIMIT 1""")
    suspend fun duplicate(wallet: String, amount: Double, type: String, name: String, time: Long): VaultTransaction?

    @Query("UPDATE transactions SET receiptImagePath = :path WHERE id = :id")
    suspend fun setReceipt(id: String, path: String?)

    @Upsert
    suspend fun restore(row: VaultTransaction)

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND pairId = :pair AND id != :id LIMIT 1")
    suspend fun partner(pair: String, id: String): VaultTransaction?

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE deletedAt IS NULL AND refundOfTransactionId = :id AND id != :exceptId")
    suspend fun refunded(id: String, exceptId: String): Double

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND CAST(date AS INTEGER) >= :start AND CAST(date AS INTEGER) < :end")
    suspend fun between(start: Long, end: Long): List<VaultTransaction>

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE deletedAt IS NULL AND accountId = :id AND pairId IS NOT NULL)")
    suspend fun hasPairedTransfers(id: String): Boolean


    @Query("SELECT * FROM transactions WHERE accountId = :id AND deletedAt IS NULL")
    suspend fun walletActivity(id: String): List<VaultTransaction>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL")
    fun getAll(): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM transactions WHERE historyOnly = 1 AND id NOT LIKE 'csv:%'")
    suspend fun legacyImports(): List<VaultTransaction>

    @Query("SELECT id FROM transactions")
    suspend fun allRecordIds(): List<String>

    @Query("SELECT date FROM transactions WHERE deletedAt IS NULL")
    suspend fun getTransactionDates(): List<String>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND id = :id")
    suspend fun getById(id: String): VaultTransaction?

    @Query("SELECT SUM(amount) FROM transactions WHERE deletedAt IS NULL AND category = :category AND type = 'expense'")
    suspend fun getTotalSpentByCategory(category: String): Double?

    @Insert
    suspend fun insert(transaction: VaultTransaction)

    @Update
    suspend fun update(transaction: VaultTransaction)

    @Delete
    suspend fun delete(transaction: VaultTransaction)

    @Query("DELETE FROM transactions WHERE accountId = :accountId")
    suspend fun deleteByAccountId(accountId: String)

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND debtId = :debtId AND id != ('opening:debt:' || :debtId) ORDER BY date DESC")
    fun getByDebtId(debtId: String?): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND refundOfTransactionId = :transactionId ORDER BY date ASC")
    fun getRefundsForTransaction(transactionId: String): Flow<List<VaultTransaction>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND id = :id")
    fun getByIdFlow(id: String): Flow<VaultTransaction?>
}
