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
        Loan::class,
        TransactionTemplate::class
    ],
    version = 44,
    exportSchema = true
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
    abstract fun templateDao(): TemplateDao

    companion object {
        val MIGRATION_43_44 = object : Migration(43, 44) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN subscriptionKind TEXT")
            }
        }

        val MIGRATION_42_43 = object : Migration(42, 43) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN deletedAt INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN sharedAmount REAL")
                db.execSQL("ALTER TABLE Budget ADD COLUMN rollover TEXT")
                db.execSQL("ALTER TABLE Budget ADD COLUMN rolloverSince INTEGER")
                db.execSQL("ALTER TABLE Budget ADD COLUMN rolloverCap REAL")
            }
        }

        // Room runs migrations in a transaction. Replace only the cascading child constraint.
        val MIGRATION_41_42 = object : Migration(41, 42) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Account ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""CREATE TABLE transactions_new (
                    id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, description TEXT NOT NULL,
                    amount REAL NOT NULL, type TEXT NOT NULL, category TEXT NOT NULL, accountId TEXT NOT NULL,
                    date TEXT NOT NULL, linkedGoalId TEXT, loanId TEXT, debtId TEXT, receiptImagePath TEXT,
                    refundOfTransactionId TEXT, isPassThrough INTEGER NOT NULL, pairId TEXT,
                    principalPaid REAL, recurringId TEXT, historyOnly INTEGER, sourceIcon TEXT,
                    FOREIGN KEY(accountId) REFERENCES Account(id) ON UPDATE NO ACTION ON DELETE NO ACTION
                )""")
                val columns = """id, name, description, amount, type, category, accountId, date,
                    linkedGoalId, loanId, debtId, receiptImagePath, refundOfTransactionId, isPassThrough,
                    pairId, principalPaid, recurringId, historyOnly, sourceIcon"""
                db.execSQL("INSERT INTO transactions_new ($columns) SELECT $columns FROM transactions")
                db.query("SELECT (SELECT count(*) FROM transactions) = (SELECT count(*) FROM transactions_new)").use {
                    check(it.moveToFirst() && it.getInt(0) == 1)
                }
                db.query("PRAGMA foreign_key_check(transactions_new)").use { check(!it.moveToFirst()) }
                db.execSQL("DROP TABLE transactions")
                db.execSQL("ALTER TABLE transactions_new RENAME TO transactions")
                db.execSQL("CREATE INDEX index_transactions_accountId ON transactions(accountId)")
            }
        }

        val MIGRATION_40_41 = object : Migration(40, 41) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE transaction_templates (
                    id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, type TEXT NOT NULL,
                    amount REAL, accountId TEXT NOT NULL, categoryId TEXT NOT NULL,
                    destinationId TEXT NOT NULL, note TEXT NOT NULL, pinned INTEGER NOT NULL
                )""")
            }
        }

        val MIGRATION_39_40 = object : Migration(39, 40) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN sourceIcon TEXT")
            }
        }

        val MIGRATION_38_39 = object : Migration(38, 39) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bills ADD COLUMN firstDue TEXT")
                db.execSQL("ALTER TABLE bills ADD COLUMN cycle TEXT")
                db.execSQL("ALTER TABLE bills ADD COLUMN every INTEGER")
                db.execSQL("ALTER TABLE bills ADD COLUMN unit TEXT")
                db.execSQL("ALTER TABLE bills ADD COLUMN untilDate TEXT")
                db.execSQL("ALTER TABLE bills ADD COLUMN coveredThrough TEXT")
            }
        }

        val MIGRATION_37_38 = object : Migration(37, 38) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Account ADD COLUMN statementDate TEXT")
                db.execSQL("ALTER TABLE Account ADD COLUMN statementDue TEXT")
                db.execSQL("ALTER TABLE Account ADD COLUMN statementTotal REAL")
                db.execSQL("ALTER TABLE Account ADD COLUMN minimumDue REAL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN pairId TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN principalPaid REAL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN recurringId TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN historyOnly INTEGER")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN destinationId TEXT")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN endDate TEXT")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN intervalCount INTEGER")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN intervalUnit TEXT")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN iconId TEXT")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN lastOccurrence TEXT")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN resumeFrom TEXT")
                db.execSQL("ALTER TABLE loans ADD COLUMN direction TEXT")
                db.execSQL("ALTER TABLE loans ADD COLUMN interestMethod TEXT")
                db.execSQL("ALTER TABLE loans ADD COLUMN reminder INTEGER")
            }
        }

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

        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN color TEXT NOT NULL DEFAULT '#C6FF00'")
                db.execSQL("UPDATE categories SET color = '#FF5722' WHERE name = 'Food'")
                db.execSQL("UPDATE categories SET color = '#2196F3' WHERE name = 'Travel'")
                db.execSQL("UPDATE categories SET color = '#9C27B0' WHERE name = 'Shopping'")
                db.execSQL("UPDATE categories SET color = '#FF9800' WHERE name = 'Bills'")
                db.execSQL("UPDATE categories SET color = '#4CAF50' WHERE name = 'Salary'")
                db.execSQL("UPDATE categories SET color = '#00BCD4' WHERE name = 'Freelance'")
                db.execSQL("UPDATE categories SET color = '#F44336' WHERE name = 'Health'")
                db.execSQL("UPDATE categories SET color = '#673AB7' WHERE name = 'Entertainment'")
                db.execSQL("UPDATE categories SET color = '#FFC107' WHERE name = 'Education'")
                db.execSQL("UPDATE categories SET color = '#4CAF50' WHERE name = 'Transport'")
                db.execSQL("UPDATE categories SET color = '#607D8B' WHERE name = 'Others'")
            }
        }

        val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE Account SET icon = 'bank' WHERE icon = '🏦'")
                db.execSQL("UPDATE Account SET icon = 'bank' WHERE icon = '🏛️'")
                db.execSQL("UPDATE Account SET icon = 'creditcard' WHERE icon = '💳'")
                db.execSQL("UPDATE Account SET icon = 'money' WHERE icon = '💵'")
                db.execSQL("UPDATE Account SET icon = 'wallet' WHERE icon = '👛'")
                
                val knownIds = listOf("bank", "creditcard", "money", "wallet")
                val knownIdsStr = knownIds.joinToString(",") { "'$it'" }
                db.execSQL("UPDATE Account SET icon = 'bank' WHERE icon NOT IN ($knownIdsStr)")
            }
        }

        val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE debts ADD COLUMN phoneNumber TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bills ADD COLUMN reminderDaysBefore INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN receiptImagePath TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bills ADD COLUMN billImagePath TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_35_36 = object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN refundOfTransactionId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN isPassThrough INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE debts ADD COLUMN linkedTransactionId TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_36_37 = object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Account ADD COLUMN cardNumber TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE Account ADD COLUMN validThru TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE Account ADD COLUMN cardNetwork TEXT DEFAULT NULL")
            }
        }
    }
}
