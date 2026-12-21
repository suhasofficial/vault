package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.RecurringTransaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringTransactionDao {
    @Query("SELECT * FROM recurring_transactions")
    fun getAll(): Flow<List<RecurringTransaction>>

    @Query("SELECT * FROM recurring_transactions WHERE isActive = 1")
    fun getAllActive(): Flow<List<RecurringTransaction>>

    @Query("SELECT * FROM recurring_transactions WHERE isActive = 1 ORDER BY dayOfMonth ASC")
    fun getActiveRecurringSorted(): Flow<List<RecurringTransaction>>

    @Query("""SELECT id FROM recurring_transactions WHERE isActive = 1
        AND (accountId = :id OR destinationId = :id) ORDER BY id""")
    suspend fun activeForAccount(id: String): List<String>

    @Query("""UPDATE recurring_transactions SET isActive = 0 WHERE isActive = 1
        AND (accountId = :id OR destinationId = :id)""")
    suspend fun pauseForAccount(id: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rt: RecurringTransaction)

    @Update
    suspend fun update(rt: RecurringTransaction)

    @Delete
    suspend fun delete(rt: RecurringTransaction)

    @Query("SELECT * FROM recurring_transactions WHERE id = :id")
    suspend fun getById(id: String): RecurringTransaction?
}
