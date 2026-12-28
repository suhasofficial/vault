package com.suhasofficially.vault.data

import androidx.room.withTransaction
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.data.model.cashDelta
import java.math.BigDecimal
import java.util.UUID

// Mark the financial version of a row. A changed date, amount or direction needs rechecking.
internal fun VaultTransaction.clearingKey(): String = UUID.nameUUIDFromBytes(
    listOf(accountId, id, date, type, amount.toString()).joinToString("") { "${it.length}:$it" }.toByteArray()
).toString()

internal data class Reconciliation(
    val wallet: Account,
    val keys: Set<String>,
    val cleared: Set<String>,
    val actual: BigDecimal?,
    val clearedBalance: BigDecimal
) {
    val difference = actual?.subtract(clearedBalance)
    val adjusted = difference?.add(wallet.balance.toBigDecimal())
}

internal fun reconcile(
    wallet: Account, rows: List<VaultTransaction>, checked: Set<String>, actual: BigDecimal?
): Reconciliation {
    val activity = rows.filter { it.accountId == wallet.id && it.historyOnly != true && it.deletedAt == null }
    return reconcileActivity(wallet, activity.map { it to it.clearingKey() }, checked, actual)
}

internal fun reconcileActivity(
    wallet: Account, rows: List<Pair<VaultTransaction, String>>, checked: Set<String>, actual: BigDecimal?
): Reconciliation {
    require(!wallet.isArchived && (actual == null || actual.scale() in 0..2))
    val keys = hashSetOf<String>()
    var balance = wallet.balance.toBigDecimal()
    for ((row, key) in rows) {
        keys.add(key)
        if (key !in checked) balance -= row.cashDelta.toBigDecimal()
    }
    return Reconciliation(wallet, keys, checked.intersect(keys), actual, balance)
}

internal suspend fun AppDatabase.finishReconciliation(
    review: Reconciliation, adjustmentLabel: String?, requestId: String
): Set<String> = withTransaction {
    val wallet = requireNotNull(accountDao().getById(review.wallet.id))
    val rows = transactionDao().walletActivity(wallet.id)
    check(review == reconcile(wallet, rows, review.cleared, review.actual))
    if (adjustmentLabel == null) return@withTransaction review.cleared
    val delta = requireNotNull(review.difference)
    val amount = delta.abs().toDouble()
    require(delta.signum() != 0 && amount.isFinite() && amount.toBigDecimal().compareTo(delta.abs()) == 0)
    val expected = requireNotNull(review.adjusted)
    check(expected.toDouble().isFinite() && expected.toDouble().toBigDecimal().compareTo(expected) == 0)
    val row = VaultTransaction("adjust:$requestId", adjustmentLabel, amount = amount,
        type = if (delta.signum() > 0) "income" else "expense", category = adjustmentLabel,
        accountId = wallet.id, date = System.currentTimeMillis().toString(), isPassThrough = true,
        sourceIcon = "wallet")
    checkNotNull(LedgerWriter(this@finishReconciliation).post(row))
    review.cleared + row.clearingKey()
}
