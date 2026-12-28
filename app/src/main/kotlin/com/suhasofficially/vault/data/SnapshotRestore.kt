package com.suhasofficially.vault.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipFile

internal val Context.beforeRestore: File
    get() = File(noBackupFilesDir, "Before restore.vault")

// Settings, onboarding and Drive can all start a restore. Only one may stage files at a time.
internal val restoreLock = Mutex()

private val sections = listOf("accounts", "transactions", "categories", "budgets", "bills",
    "recurring_transactions", "savings_goals", "debts", "loans", "templates")

internal fun JSONObject.validateSnapshot(): Int {
    val version = if (has("vault_backup_version")) getInt("vault_backup_version") else 1
    require(version in 1..9)
    val wallets = hashSetOf<String>()
    for (section in sections) {
        // Older Vault formats predate some tables. Never interpret a truncated current file as empty.
        if (version < 9 && !has(section) && section != "accounts" && section != "transactions") continue
        val array = getJSONArray(section)
        val seen = if (section == "accounts") wallets else hashSetOf()
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val id = item.getString("id")
            require(id.isNotBlank() && id != "null" && seen.add(id))
            when (section) {
                "accounts" -> require(item.getDouble("balance").isFinite())
                "transactions" -> {
                    require(item.getString("accountId") in wallets)
                    require(item.getDouble("amount").isFinite())
                    require(item.getString("date").isNotBlank() && item.getString("type").isNotBlank())
                }
            }
        }
    }
    return version
}

internal fun JSONObject.receiptNames(): Set<String> = buildSet {
    for ((section, key) in listOf("transactions" to "receiptImagePath", "bills" to "billImagePath")) {
        val rows = optJSONArray(section) ?: continue
        for (i in 0 until rows.length()) {
            val item = rows.getJSONObject(i)
            if (!item.isNull(key)) add(item.getString(key).substringAfterLast('/'))
        }
    }
}

// Keep deletes and inserts on the same Room writer. clearAllTables() also checkpoints
// and vacuums outside a transaction and cannot be used to implement a snapshot swap.
internal suspend fun AppDatabase.replaceSnapshot(
    context: Context,
    savePrevious: suspend (OutputStream) -> Unit,
    insertSnapshot: suspend () -> Unit
) {
    val recovery = context.beforeRestore
    val pending = File(recovery.parentFile, "before-restore.tmp")
    try {
        withTransaction {
            val sql = openHelper.writableDatabase
            check(sql.inTransaction())
            val populated = sql.query("""SELECT EXISTS(SELECT 1 FROM Account) OR EXISTS(SELECT 1 FROM debts)
                OR EXISTS(SELECT 1 FROM loans) OR EXISTS(SELECT 1 FROM bills) OR EXISTS(SELECT 1 FROM Budget)
                OR EXISTS(SELECT 1 FROM savings_goals) OR EXISTS(SELECT 1 FROM transaction_templates)
                OR EXISTS(SELECT 1 FROM recurring_transactions) OR EXISTS(SELECT 1 FROM categories)""")
                .use { it.moveToFirst() && it.getInt(0) != 0 }
            if (populated) {
                pending.outputStream().use { savePrevious(it) }
                ZipFile(pending).use { zip ->
                    val entry = checkNotNull(zip.getEntry("backup_data.json"))
                    zip.getInputStream(entry).bufferedReader().use { JSONObject(it.readText()).validateSnapshot() }
                }
            }
            // Child rows first. All ten tables are represented by getBackupData().
            for (table in listOf("transactions", "debts", "loans", "bills", "recurring_transactions",
                "savings_goals", "transaction_templates", "Budget", "categories", "Account")) {
                sql.execSQL("DELETE FROM `$table`")
            }
            insertSnapshot()
            if (populated && !pending.renameTo(recovery)) throw java.io.IOException("Recovery storage")
        }
    } finally {
        pending.delete()
    }
}
