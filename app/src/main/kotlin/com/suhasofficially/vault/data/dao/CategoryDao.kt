package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.Category
import kotlinx.coroutines.flow.Flow

// Refunds belong to the purchase category even though cash moves in. Include the bin
// so Undo cannot bring back a retired name. Transfers have their own accounting label.
private const val ENTRY = """
    category = :name AND pairId IS NULL
    AND NOT (category = 'Transfer' AND (name LIKE 'Transfer to %' OR name LIKE 'Transfer from %'))
    AND ((refundOfTransactionId IS NULL AND type = :kind COLLATE NOCASE)
      OR (refundOfTransactionId IS NOT NULL AND :kind = 'expense'))
"""
private const val RULE = "category = :name AND type = :kind COLLATE NOCASE"

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories")
    fun getAll(): Flow<List<Category>>

    @Query("SELECT EXISTS(SELECT 1 FROM categories)")
    suspend fun hasCategories(): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaults(categories: List<Category>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: Category)

    @Delete
    suspend fun delete(category: Category)

    @Query("SELECT COUNT(*) FROM transactions WHERE " + ENTRY)
    suspend fun entries(name: String, kind: String): Int

    @Query("UPDATE transactions SET category = :target WHERE " + ENTRY)
    suspend fun renameEntries(name: String, kind: String, target: String)

    @Query("SELECT COUNT(*) FROM recurring_transactions WHERE " + RULE)
    suspend fun schedules(name: String, kind: String): Int

    @Query("UPDATE recurring_transactions SET category = :target WHERE " + RULE)
    suspend fun renameSchedules(name: String, kind: String, target: String)

    @Query("SELECT COUNT(*) FROM bills WHERE category = :name")
    suspend fun bills(name: String): Int

    @Query("UPDATE bills SET category = :target WHERE category = :name")
    suspend fun renameBills(name: String, target: String)

    @Query("SELECT COUNT(*) FROM Budget WHERE category = :name")
    suspend fun budgets(name: String): Int

    @Query("UPDATE Budget SET category = :target WHERE category = :name")
    suspend fun renameBudgets(name: String, target: String)

    @Query("SELECT COUNT(*) FROM transaction_templates WHERE categoryId = :id")
    suspend fun templates(id: String): Int

    @Query("UPDATE transaction_templates SET categoryId = :target WHERE categoryId = :id")
    suspend fun moveTemplates(id: String, target: String)
}
