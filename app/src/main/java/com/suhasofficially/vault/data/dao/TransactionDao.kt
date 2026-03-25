package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query("SELECT * FROM `Transaction`")
    fun getAll(): Flow<List<Transaction>>

    @Insert
    suspend fun insert(transaction: Transaction)

    @Update
    suspend fun update(transaction: Transaction)

    @Delete
    suspend fun delete(transaction: Transaction)

    @Query("DELETE FROM `Transaction` WHERE accountId = :accountId")
    suspend fun deleteByAccountId(accountId: String)
}