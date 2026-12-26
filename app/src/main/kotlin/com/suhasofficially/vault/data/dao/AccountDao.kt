package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.Account
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Query("SELECT * FROM Account")
    fun getAll(): Flow<List<Account>>

    @Upsert
    suspend fun insert(account: Account)

    @Update
    suspend fun update(account: Account)

    @Query("""SELECT
        (SELECT COUNT(*) FROM transactions WHERE accountId = :id AND deletedAt IS NULL) AS entries,
        (SELECT COUNT(*) FROM transactions WHERE accountId = :id AND deletedAt IS NOT NULL) AS trashed,
        (SELECT COUNT(*) FROM transactions WHERE accountId = :id AND deletedAt IS NULL AND
            (pairId IS NOT NULL OR type = 'transfer' OR category = 'Transfer')) AS transfers,
        (SELECT COUNT(*) FROM loans WHERE accountId = :id) AS loans,
        (SELECT COUNT(*) FROM debts WHERE accountId = :id) AS debts,
        (SELECT COUNT(*) FROM savings_goals WHERE linkedAccountId = :id) AS goals,
        (SELECT COUNT(*) FROM recurring_transactions WHERE accountId = :id OR destinationId = :id) AS schedules,
        (SELECT COUNT(*) FROM transaction_templates WHERE accountId = :id OR destinationId = :id) AS templates
    """)
    suspend fun links(id: String): AccountLinks

    @Query("UPDATE Account SET isArchived = :archived WHERE id = :id AND isArchived != :archived")
    suspend fun setArchived(id: String, archived: Boolean): Int

    @Delete
    suspend fun delete(account: Account): Int

    @Query("SELECT * FROM Account WHERE id = :id")
    suspend fun getById(id: String): Account?
}

data class AccountLinks(
    val entries: Int, val transfers: Int, val loans: Int, val debts: Int,
    val goals: Int, val schedules: Int, val templates: Int, val trashed: Int
)
