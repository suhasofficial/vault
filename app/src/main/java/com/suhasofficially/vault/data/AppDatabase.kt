package com.suhasofficially.vault.data

import androidx.room.Database
import androidx.room.RoomDatabase
import com.suhasofficially.vault.data.dao.AccountDao
import com.suhasofficially.vault.data.dao.TransactionDao
import com.suhasofficially.vault.data.dao.CategoryDao
import com.suhasofficially.vault.data.dao.BudgetDao
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.Budget

@Database(
    entities = [Account::class, Transaction::class, Category::class, Budget::class],
    version = 11
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
}