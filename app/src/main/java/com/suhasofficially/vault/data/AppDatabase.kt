package com.suhasofficially.vault.data

import androidx.room.Database
import androidx.room.RoomDatabase
import com.suhasofficially.vault.data.dao.*
import com.suhasofficially.vault.data.model.*

@Database(
    entities = [
        Account::class, 
        Transaction::class, 
        Category::class, 
        Budget::class,
        Bill::class,
        RecurringTransaction::class,
        SavingsGoal::class,
        Debt::class
    ],
    version = 20
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun billDao(): BillDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun debtDao(): DebtDao
}
