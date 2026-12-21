package com.suhasofficially.vault.data.dao

import androidx.room.*
import com.suhasofficially.vault.data.model.Bill
import kotlinx.coroutines.flow.Flow

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE id = :id")
    suspend fun byId(id: String): Bill?

    @Query("UPDATE bills SET lastNotified = :date WHERE id = :id")
    suspend fun notified(id: String, date: String)

    @Query("SELECT * FROM bills")
    fun getAllBills(): Flow<List<Bill>>

    @Query("SELECT * FROM bills WHERE isActive = 1 ORDER BY dayOfMonth ASC")
    fun getActiveBillsSorted(): Flow<List<Bill>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: Bill)

    @Update
    suspend fun updateBill(bill: Bill)

    @Delete
    suspend fun deleteBill(bill: Bill)
}
