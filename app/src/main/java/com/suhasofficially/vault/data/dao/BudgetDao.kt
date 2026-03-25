package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.Budget
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {

    @Query("SELECT * FROM Budget")
    fun getAll(): Flow<List<Budget>>

    @Insert
    suspend fun insert(budget: Budget)
}