package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.TransactionTemplate
import kotlinx.coroutines.flow.Flow

@Dao
interface TemplateDao {
    @Query("SELECT * FROM transaction_templates ORDER BY pinned DESC, name COLLATE NOCASE, id")
    fun getAll(): Flow<List<TransactionTemplate>>

    @Upsert
    suspend fun save(template: TransactionTemplate)

    @Delete
    suspend fun delete(template: TransactionTemplate)
}
