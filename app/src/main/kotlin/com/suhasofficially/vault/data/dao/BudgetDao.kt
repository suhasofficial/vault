package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.Budget
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {

    @Query("SELECT * FROM Budget")
    fun getAll(): Flow<List<Budget>>

    @Query("SELECT * FROM Budget WHERE category IN (SELECT category FROM Budget GROUP BY category HAVING COUNT(*) > 1)")
    suspend fun duplicateCategories(): List<Budget>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: Budget)

    @Delete
    suspend fun delete(budget: Budget)

    @Query("SELECT * FROM Budget WHERE category = :category LIMIT 1")
    suspend fun getByCategory(category: String): Budget?
}