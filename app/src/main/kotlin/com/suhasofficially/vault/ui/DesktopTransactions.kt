package com.suhasofficially.vault.ui

import androidx.room.withTransaction
import com.suhasofficially.vault.data.AppDatabase
import com.suhasofficially.vault.data.LedgerWriter
import com.suhasofficially.vault.data.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

// Indices are meaningful only inside one encrypted snapshot. Database ids stay on the phone.
internal class DesktopBook(
    val accounts: List<Account>,
    val rows: List<VaultTransaction>,
    val categories: List<Category>,
    val templates: List<TransactionTemplate>,
    val bills: List<Bill>,
    val today: LocalDate,
    val linked: Set<String> = emptySet()
)

internal fun AppDatabase.desktopBooks() = invalidationTracker.createFlow(
    "Account","transactions","categories","transaction_templates","bills","debts"
).map {
    withTransaction {
        val today = LocalDate.now()
        DesktopBook(
            accountDao().getAll().first().filterNot { it.isArchived },
            transactionDao().desktopRows(),
            categoryDao().getAll().first().filter { it.type in listOf("expense","income") &&
                it.name.trim().lowercase() !in setOf("debt","loan","transfer") },
            templateDao().getAll().first(),
            billDao().getAllBills().first().filter { it.isActive && !it.covered(today) && it.nextDue(today) != null }
                .sortedBy { it.nextDue(today) },
            today,
            transactionDao().desktopLinkedIds().toSet()
        )
    }
}

internal val VaultTransaction.desktopEditable: Boolean get() =
    type in setOf("income","expense") && !internalMove && !isPassThrough && deletedAt == null &&
    loanId == null && debtId == null && linkedGoalId == null && recurringId == null && sharedAmount == null &&
    refundOfTransactionId == null && historyOnly != true && !id.startsWith("bill:") && sourceIcon == null

internal class DesktopDraft(
    val row: VaultTransaction,
    val from: Account,
    val to: Account?,
    val category: Category?,
    val original: VaultTransaction?,
    val originalAccount: Account?,
    val template: TransactionTemplate?,
    val bill: Bill?,
    val day: LocalDate
) {
    // Called only from the in-app confirmation button. Compare the exact displayed records again
    // inside the ledger transaction, including the original row, due date and account choices.
    suspend fun commit(db: AppDatabase, active: () -> Boolean): VaultTransaction = db.withTransaction {
        require(active())
        for (a in listOfNotNull(from,to,originalAccount)) {
            require(!a.isArchived && db.accountDao().getById(a.id) == a)
        }
        category?.let { require(it in db.categoryDao().getAll().first()) }
        template?.let { require(it in db.templateDao().getAll().first()) }
        val writer = LedgerWriter(db)
        val saved = when {
            bill != null -> {
                require(day == LocalDate.now() && bill.isActive)
                requireNotNull(writer.payBill(bill,from.id))
            }
            original != null -> {
                val dao = db.transactionDao()
                require(original.desktopEditable && dao.getById(original.id) == original)
                require(!dao.linkedDebt(original.id) && dao.refunded(original.id,"") == 0.0)
                writer.change(original.id,row)
                row
            }
            else -> requireNotNull(writer.post(row,to?.id))
        }
        require(active())
        saved
    }
}

internal fun DesktopBook.parseDraft(json: JSONObject): DesktopDraft {
    fun index(name: String): Int {
        val n = json.get(name)
        require(n is Int && n >= 0)
        return n
    }
    val from = accounts[index("wallet")]
    val action = json.getString("action")
    require(action in setOf("new","edit","bill","template"))
    if (action == "bill") {
        val bill = bills[index("ref")]
        require(today == LocalDate.now() && bill.isActive && !bill.covered(today) && bill.nextDue(today) != null)
        val row = VaultTransaction("",bill.name,"",bill.amount,"expense",bill.category,from.id,System.currentTimeMillis().toString())
        return DesktopDraft(row,from,null,null,null,null,null,bill,today)
    }
    val original = if (action == "edit") rows[index("ref")] else null
    val template = if (action == "template") templates[index("ref")] else null
    val type = json.getString("type")
    require(type in setOf("expense","income","transfer"))
    require(original == null || (original.desktopEditable && original.type == type && original.id !in linked))
    require(template == null || template.type == type)
    val name = (json.get("name") as String).trim()
    require(name.length in 1..100 && name.none { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() })
    val decimal = json.get("amount") as String
    require(Regex("[0-9]{1,12}(\\.[0-9]{1,2})?").matches(decimal))
    val amount = decimal.toBigDecimal()
    require(amount.signum() > 0 && amount.toDouble().toBigDecimal().compareTo(amount) == 0)
    val day = LocalDate.parse(json.getString("day"))
    require(day.year in 1900..9999 && day <= LocalDate.now())
    val zone = ZoneId.systemDefault()
    val oldTime = original?.date?.toLongOrNull()?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }
    val stamp = if (original != null && storedDate(original.date) == day) original.date
        else day.atTime(oldTime ?: LocalTime.now()).atZone(zone).toInstant().toEpochMilli().toString()
    val to = if (type == "transfer") accounts[index("destination")] else null
    require(from.id != to?.id)
    val category = if (to == null) categories[index("category")].also { require(it.type == type) } else null
    val base = original ?: VaultTransaction(UUID.randomUUID().toString(),name,template?.note.orEmpty(),
        amount.toDouble(),type,"",from.id,stamp)
    val row = base.copy(name=name,amount=amount.toDouble(),category=category?.name ?: "Transfer",accountId=from.id,date=stamp)
    val originalWallet = original?.let { old -> accounts.first { it.id == old.accountId } }
    return DesktopDraft(row,from,to,category,original,originalWallet,template,null,day)
}
