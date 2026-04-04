package com.suhasofficially.vault.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.suhasofficially.vault.data.dao.*
import com.suhasofficially.vault.data.model.*

@Database(
    entities = [
        Account::class, 
        VaultTransaction::class,
        Category::class, 
        Budget::class,
        Bill::class,
        RecurringTransaction::class,
        SavingsGoal::class,
        Debt::class,
        Loan::class
    ],
    version = 29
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
    abstract fun loanDao(): LoanDao

    companion object {
        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE debts ADD COLUMN principalAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE debts ADD COLUMN paidAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE debts ADD COLUMN remainingAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE debts ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Check if columns exist before adding them to avoid "duplicate column" errors
                val cursor = db.query("PRAGMA table_info(`transactions`)")
                val existingColumns = mutableListOf<String>()
                while (cursor.moveToNext()) {
                    existingColumns.add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
                }
                cursor.close()

                if ("debtId" !in existingColumns) {
                    db.execSQL("ALTER TABLE `transactions` ADD COLUMN debtId TEXT DEFAULT NULL")
                }
                if ("loanId" !in existingColumns) {
                    db.execSQL("ALTER TABLE `transactions` ADD COLUMN loanId TEXT DEFAULT NULL")
                }
            }
        }
    }
}
