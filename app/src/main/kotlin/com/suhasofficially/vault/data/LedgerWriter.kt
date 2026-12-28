package com.suhasofficially.vault.data

import androidx.room.withTransaction
import com.suhasofficially.vault.data.model.*
import java.time.LocalDate
import java.time.ZoneId

/** Single write boundary for cash movements, repayments and scheduled entries. */
internal class LedgerWriter(private val db: AppDatabase) {
    private val entries = db.transactionDao()
    private val wallets = db.accountDao()

    // Only plans created with "Record in account" own a cash row. Never infer missing
    // openings for legacy records, restored balances or reimbursement debts.
    private suspend fun opening(row: VaultTransaction, create: Boolean) {
        require(row.isOpening && row.amount.isFinite() && row.amount > 0)
        val old = entries.getById(row.id)
        if (old == null && !create) return
        if (old != null) {
            require(!create && old.isOpening)
            if (old == row) return
            adjust(old, -1)
        }
        adjust(row, 1)
        if (old == null) entries.insert(row) else entries.update(row)
    }

    suspend fun saveDebt(debt: Debt, creating: Boolean, record: Boolean) = db.withTransaction {
        val dao = db.debtDao()
        require(!debt.id.startsWith("split:"))
        val old = dao.getDebtById(debt.id)
        if (debt.accountId.isNotBlank() && old?.accountId != debt.accountId) {
            require(wallets.getById(debt.accountId)?.isArchived == false)
        }
        require((old == null) == creating && debt.type in listOf("lent", "borrowed"))
        val paid = old?.paidAmount ?: 0.0
        require(debt.amount.isFinite() && debt.amount > 0 && debt.amount >= paid)
        require(old == null || (debt.paidAmount == paid && (paid == 0.0 || old.type == debt.type)))
        val left = money(debt.amount - paid)
        val updated = debt.copy(paidAmount = paid, principalAmount = debt.amount, remainingAmount = left,
            isSettled = left == 0.0, settledDate = if (left == 0.0) old?.settledDate.orEmpty() else "")
        if (creating) dao.insertDebt(updated) else dao.updateDebt(updated)
        if ((!creating || record) && debt.linkedTransactionId == null) {
            opening(VaultTransaction("opening:debt:${debt.id}", debt.personName, debt.description,
                debt.amount, if (debt.type == "lent") "expense" else "income", "Debt",
                debt.accountId, debt.date, debtId = debt.id, isPassThrough = true, sourceIcon = "handshake"), creating)
        }
    }

    suspend fun saveLoan(loan: Loan, previous: Loan?, record: Boolean) = db.withTransaction {
        val dao = db.loanDao()
        if (loan.accountId.isNotBlank() && previous?.accountId != loan.accountId) {
            require(wallets.getById(loan.accountId)?.isArchived == false)
        }
        require(dao.getById(loan.id) == previous && (previous == null || previous.receiving == loan.receiving))
        require(loan.totalAmount.isFinite() && loan.totalAmount > 0 && loan.remainingAmount in 0.0..loan.totalAmount)
        val id = "opening:loan:${loan.id}"
        val existing = entries.getById(id)
        if (previous != null && existing != null) {
            // Editing the contract must preserve the principal already repaid.
            require(money(previous.totalAmount - previous.remainingAmount) == money(loan.totalAmount - loan.remainingAmount))
        }
        val updated = loan.copy(isActive = loan.remainingAmount > 0)
        if (previous == null) dao.insert(updated) else dao.update(updated)
        if (existing != null || (previous == null && record)) {
            if (previous == null) require(loan.remainingAmount == loan.totalAmount)
            val day = storedDate(loan.startDate) ?: LocalDate.now()
            val stamp = if (previous != null && previous.startDate == loan.startDate && existing != null)
                existing.date else day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli().toString()
            opening(VaultTransaction(id, loan.name, loan.bankName, loan.totalAmount,
                if (loan.receiving) "expense" else "income", "Loan", loan.accountId, stamp,
                loanId = loan.id, isPassThrough = true, sourceIcon = "bank"), previous == null)
        }
    }

    // Removing a tracker keeps its history. Detach the opening so it can then be corrected in Ledger.
    suspend fun removeTracker(debt: Debt? = null, loan: Loan? = null) = db.withTransaction {
        require(debt?.id?.startsWith("split:") != true)
        require((debt == null) != (loan == null))
        val id = if (debt != null) "opening:debt:${debt.id}" else "opening:loan:${loan!!.id}"
        entries.getById(id)?.takeIf { it.isOpening }?.let { entries.update(it.copy(debtId = null, loanId = null)) }
        if (debt != null) db.debtDao().deleteDebt(debt) else db.loanDao().delete(loan!!)
    }

    suspend fun postSplit(row: VaultTransaction, draft: SplitDraft): VaultTransaction? = db.withTransaction {
        require(row.amount == draft.total && row.canSplit)
        val saved = post(row) ?: return@withTransaction null
        split(saved, draft.shares, draft.due, draft.phones)
        requireNotNull(entries.getById(row.id))
    }

    suspend fun split(tx: VaultTransaction, shares: Map<String, Long>, due: String,
                      phones: Map<String,String> = emptyMap()) = db.withTransaction {
        require(entries.getById(tx.id) == tx && tx.canSplit && !entries.linkedDebt(tx.id))
        require(entries.refunded(tx.id, "") == 0.0 && wallets.getById(tx.accountId)?.isArchived == false)
        val total = verifiedTotal(tx, shares)
        entries.update(tx.copy(sharedAmount = total / 100.0))
        for ((name, part) in shares) addShare(tx,name,part,due,phones[name].orEmpty())
    }

    private fun verifiedTotal(tx: VaultTransaction, shares: Map<String,Long>): Long {
        require(shares.size in 1..50 && shares.all { it.key.isNotBlank() && it.value > 0 })
        require(shares.keys.distinctBy { it.trim().lowercase() }.size == shares.size)
        return shares.values.fold(0L) { a,b -> Math.addExact(a,b) }.also { require(it <= cents(tx.amount)) }
    }

    private suspend fun addShare(tx: VaultTransaction, name: String, part: Long, due: String, phone: String) {
        val amount = part / 100.0
        db.debtDao().insertDebt(Debt("split:" + java.util.UUID.randomUUID(), name, amount,
            "lent", tx.date, due, tx.name, tx.accountId, false, "", principalAmount = amount,
            phoneNumber = phone, remainingAmount = amount, linkedTransactionId = tx.id))
    }

    private suspend fun sharesFor(tx: VaultTransaction): List<Debt> {
        require(tx.copy(sharedAmount = null, deletedAt = null).canSplit)
        val shares = db.debtDao().linkedShares(tx.id)
        require(shares.size in 1..50 && shares.all { it.id.startsWith("split:") && it.type == "lent" })
        require(shares.sumOf { cents(it.amount) } == cents(requireNotNull(tx.sharedAmount)))
        return shares
    }

    suspend fun editSplit(original: VaultTransaction, updated: VaultTransaction, draft: SplitDraft,
                          expected: List<Debt>) = db.withTransaction {
        require(entries.getById(original.id) == original && updated.id == original.id)
        require(updated.type == "expense" && draft.total == updated.amount)
        val shares = sharesFor(original)
        require(shares.toSet() == expected.toSet())
        val total = verifiedTotal(updated,draft.shares)
        val after = original.copy(name = updated.name, description = updated.description,
            category = updated.category, accountId = updated.accountId, date = updated.date,
            receiptImagePath = updated.receiptImagePath, amount = updated.amount, sharedAmount = total / 100.0)
        val remaining = draft.shares.toMutableMap()
        val paidIds = entries.repayments(shares.map { it.id }).mapTo(mutableSetOf()) { it.debtId }
        for (debt in shares) {
            val name = remaining.keys.firstOrNull { it.equals(debt.personName,true) }
            val part = name?.let { remaining.remove(it) }
            if (part == null) {
                require(debt.paidAmount == 0.0 && debt.id !in paidIds)
                db.debtDao().deleteDebt(debt)
            } else {
                val owed = part - cents(debt.paidAmount)
                require(owed >= 0L)
                val value = part / 100.0
                db.debtDao().updateDebt(debt.copy(personName = name,
                    phoneNumber = draft.phones[name] ?: debt.phoneNumber, principalAmount = value, amount = value,
                    remainingAmount = owed / 100.0, isSettled = owed == 0L, date = after.date, dueDate = draft.due,
                    settledDate = if (owed == 0L) debt.settledDate.ifBlank { System.currentTimeMillis().toString() } else "",
                    accountId = after.accountId, description = after.name))
            }
        }
        for ((name, part) in remaining) addShare(after,name,part,draft.due,draft.phones[name].orEmpty())
        adjust(original,-1)
        adjust(after,1)
        entries.update(after)
    }

    // A split and its collections are one recoverable unit. Debt totals remain frozen
    // while hidden, so reverse only the actual cash movements, never a tracked-only settlement.
    private suspend fun moveSplit(tx: VaultTransaction, deletedAt: Long?, reviewed: List<Debt>? = null) {
        val debts = sharesFor(tx)
        if (deletedAt != null) require(debts.toSet() == reviewed?.toSet())
        val collections = entries.repayments(debts.map { it.id })
        // A collection already in the bin belongs to its own deletion, not this group.
        if (deletedAt != null) require(collections.none { it.deletedAt == deletedAt })
        val repayments = collections.filter { it.deletedAt == tx.deletedAt }
        require(repayments.all { it.type == "income" &&
            it.loanId == null && it.pairId == null && it.recurringId == null && it.linkedGoalId == null &&
            it.refundOfTransactionId == null && it.sharedAmount == null && !it.isOpening })
        for (row in listOf(tx) + repayments) {
            require(!entries.linkedDebt(row.id) || row.id == tx.id)
            require(entries.refunded(row.id,"") == 0.0)
            adjust(row.copy(debtId = null), if (deletedAt == null) 1 else -1)
            entries.update(row.copy(deletedAt = deletedAt))
        }
    }

    // Move both transfer legs atomically. No new IDs or receipt copies on Undo.
    suspend fun recycle(tx: VaultTransaction, now: Long, reviewed: List<Debt>? = null) = db.withTransaction {
        val current = requireNotNull(entries.getById(tx.id))
        // The receipt may have finished attaching since the details sheet opened.
        require(current == tx.copy(receiptImagePath = current.receiptImagePath))
        if (current.sharedAmount != null) return@withTransaction moveSplit(current,now,reviewed)
        val rows = tx.pairId?.let { entries.legs(it) } ?: listOf(current)
        require(rows.size == if (tx.pairId == null) 1 else 2)
        for (row in rows) {
            require(row.canRecycle && row.deletedAt == null && !entries.linkedDebt(row.id))
            require(entries.refunded(row.id, "") == 0.0)
            applyBinChange(row, -1)
            entries.update(row.copy(deletedAt = now))
            check(entries.deleted(row.id)?.deletedAt == now)
        }
    }

    suspend fun undo(id: String, now: Long) = db.withTransaction {
        val tx = entries.deleted(id) ?: return@withTransaction
        require(requireNotNull(tx.deletedAt) > now - BIN_LIFETIME)
        if (tx.sharedAmount != null) return@withTransaction moveSplit(tx,null)
        val rows = tx.pairId?.let { entries.legs(it) } ?: listOf(tx)
        require(rows.size == if (tx.pairId == null) 1 else 2)
        for (row in rows) {
            require(row.deletedAt == tx.deletedAt && row.canRecycle)
            val active = row.copy(deletedAt = null)
            applyBinChange(active, 1)
            entries.update(active)
        }
    }

    // Called only within recycle/undo's Room transaction. A conflicting newer payment
    // or an unavailable plan must leave both the bin and all balances unchanged.
    private suspend fun applyBinChange(row: VaultTransaction, sign: Int) {
        require(wallets.getById(row.accountId)?.isArchived == false)
        if (row.historyOnly == true) return
        row.debtId?.let { id ->
            val debt = requireNotNull(db.debtDao().getDebtById(id))
            require(debt.repaymentType == row.type)
            if (sign > 0) require(!debt.isSettled && row.amount <= debt.remainingAmount)
        }
        row.loanId?.let { id ->
            val loan = requireNotNull(db.loanDao().getById(id))
            require(loan.repaymentType == row.type)
            if (sign > 0) require(loan.isActive && (row.principalPaid ?: row.amount) <= loan.remainingAmount)
        }
        if (sign > 0) row.refundOfTransactionId?.let { checkRefund(row, it) }
        row.linkedGoalId?.let { id ->
            val goal = requireNotNull(db.savingsGoalDao().getById(id))
            val saved = money(goal.currentAmount + row.amount * sign)
            require(saved >= 0)
            db.savingsGoalDao().update(goal.copy(currentAmount = saved, isCompleted = saved >= goal.targetAmount))
        }
        adjust(row, sign)
    }

    private suspend fun adjust(row: VaultTransaction, sign: Int) {
        if (row.historyOnly == true) return
        val wallet = requireNotNull(wallets.getById(row.accountId))
        require(!wallet.isArchived)
        wallets.update(wallet.copy(balance = wallet.balance.toBigDecimal()
            .add(row.cashDelta.toBigDecimal().multiply(sign.toBigDecimal())).toDouble()))
        if (row.isOpening) return
        row.debtId?.let { id ->
            val debt = db.debtDao().getDebtById(id) ?: return@let
            require(sign < 0 || row.type == debt.repaymentType)
            val paid = money(debt.paidAmount + sign * row.amount)
            val left = money(debt.remainingAmount - sign * row.amount)
            require(paid >= 0 && left >= 0)
            db.debtDao().updateDebt(debt.copy(paidAmount = paid, remainingAmount = left,
                isSettled = left == 0.0, settledDate = if (left == 0.0) row.date else ""))
        }
        row.loanId?.let { id ->
            val loan = db.loanDao().getById(id) ?: return@let
            require(sign < 0 || row.type == loan.repaymentType)
            val principal = row.principalPaid ?: row.amount // old versions applied the entire payment
            require(principal in 0.0..row.amount)
            val left = money(loan.remainingAmount - sign * principal)
            require(left in 0.0..loan.totalAmount)
            db.loanDao().update(loan.copy(remainingAmount = left, isActive = left > 0))
        }
    }

    suspend fun payBill(bill: Bill, accountId: String) = db.withTransaction {
        val current = db.billDao().byId(bill.id) ?: return@withTransaction null
        val today = java.time.LocalDate.now()
        val due = current.nextDue(today) ?: return@withTransaction null
        if (current.covered(today) || current.copy(lastNotified = bill.lastNotified) != bill) return@withTransaction null
        val now = System.currentTimeMillis()
        val tx = post(VaultTransaction("bill:${bill.id}:$due", current.name, current.description,
            current.amount, "expense", current.category, accountId, now.toString(), receiptImagePath = current.billImagePath, sourceIcon = "receipt"))
        if (tx != null) db.billDao().updateBill(current.markCovered(today, now))
        tx
    }

    suspend fun post(row: VaultTransaction, destination: String? = null): VaultTransaction? = db.withTransaction {
        require(row.amount.isFinite() && row.amount > 0 && row.type in listOf("income","expense","transfer"))
        if (entries.getById(row.id) != null || entries.deleted(row.id) != null) return@withTransaction null
        require(wallets.getById(row.accountId)?.isArchived == false)
        require(!row.isOpening && (row.debtId == null || row.loanId == null))
        row.debtId?.let { require(db.debtDao().getDebtById(it)?.isSettled == false) }
        row.loanId?.let { require(row.principalPaid != null && db.loanDao().getById(it)?.isActive == true) }
        row.refundOfTransactionId?.let { checkRefund(row, it) }
        if (row.type != "transfer") {
            adjust(row, 1)
            entries.insert(row)
            return@withTransaction row
        }
        require(row.accountId != destination && row.loanId == null && row.debtId == null)
        val from = requireNotNull(wallets.getById(row.accountId))
        val to = requireNotNull(wallets.getById(requireNotNull(destination)))
        val debit = row.copy(type = "expense", category = "Transfer", pairId = row.id,
            isPassThrough = true, name = row.name.ifBlank { to.name })
        val credit = debit.copy(id = row.id + ":in", accountId = to.id, type = "income",
            name = row.name.ifBlank { from.name })
        for (leg in listOf(debit, credit)) {
            adjust(leg, 1)
            entries.insert(leg)
        }
        debit
    }

    private suspend fun checkRefund(row: VaultTransaction, id: String) {
        val original = requireNotNull(entries.getById(id))
        require(original.sharedAmount == null)
        require(original.type == "expense" && !original.internalMove && original.loanId == null &&
            original.debtId == null && row.type == "income")
        require(money(entries.refunded(id, row.id) + row.amount) <= original.amount)
    }

    suspend fun change(id: String, replacement: VaultTransaction?) = db.withTransaction {
        val old = entries.getById(id) ?: return@withTransaction
        if (replacement == null) return@withTransaction recycle(old, System.currentTimeMillis())
        require(wallets.getById(old.accountId)?.isArchived == false)
        require(wallets.getById(replacement.accountId)?.isArchived == false)
        require(old.sharedAmount == null && !entries.linkedDebt(id))
        require(!old.isOpening) // Managed by the associated plan.
        val other = old.pairId?.let { requireNotNull(entries.partner(it, id)) }
        // Old transfers have no reliable partner key. Never infer one from name, amount or date.
        if (old.internalMove && other == null && old.historyOnly != true) {
            require(replacement.amount == old.amount &&
                replacement.accountId == old.accountId && replacement.type == old.type)
            entries.update(old.copy(name = replacement.name, description = replacement.description))
            return@withTransaction
        }
        val refunded = entries.refunded(id, "")
        if (refunded > 0) require(replacement.amount >= refunded && replacement.type == "expense")
        require(replacement.amount.isFinite() && replacement.amount > 0)
        if (old.loanId != null) require(replacement.amount == old.amount)
        if (other != null) require(replacement.accountId != other.accountId && replacement.type == old.type)
        val updated = replacement.let {
            old.copy(name = it.name, description = it.description, amount = it.amount, type = it.type,
                category = if (other == null) it.category else old.category, accountId = it.accountId,
                date = it.date, receiptImagePath = it.receiptImagePath)
        }
        updated.refundOfTransactionId?.let { checkRefund(updated, it) }
        for (leg in listOfNotNull(old, other)) {
            adjust(leg, -1)
            val revised = if (leg.id == old.id) updated else leg.copy(amount = updated.amount,
                date = updated.date, description = updated.description, name = updated.name)
            adjust(revised, 1)
            entries.update(revised)
        }
        old.linkedGoalId?.let { goalId ->
            db.savingsGoalDao().getById(goalId)?.let { goal ->
                val amount = (goal.currentAmount - old.amount + updated.amount).coerceAtLeast(0.0)
                db.savingsGoalDao().update(goal.copy(currentAmount = amount, isCompleted = amount >= goal.targetAmount))
            }
        }
    }

    // Calendar cursor, both legs and the occurrence id commit together, even on a retry after process death.
    suspend fun runOne(id: String, today: LocalDate, zone: ZoneId, manual: Boolean = false): Boolean =
        db.withTransaction {
            val dao = db.recurringTransactionDao()
            val rule = dao.getById(id) ?: return@withTransaction false
            if (!rule.isActive || wallets.getById(rule.accountId)?.isArchived == true ||
                rule.destinationId?.let { wallets.getById(it)?.isArchived } == true) return@withTransaction false
            val due = rule.nextDate(today, zone) ?: return@withTransaction false
            if (due > today && !manual) return@withTransaction false
            val day = if (manual && due > today) today else due
            if (day < (storedDate(rule.startDate, zone) ?: return@withTransaction false) ||
                day <= (storedDate(rule.lastOccurrence ?: rule.lastExecuted, zone) ?: LocalDate.MIN)) return@withTransaction false
            val stamp = day.atStartOfDay(zone).toInstant().toEpochMilli().toString()
            val tx = VaultTransaction("rec:${rule.id}:$day", rule.name, rule.note, rule.amount, rule.type,
                rule.category, rule.accountId, stamp, recurringId = id, sourceIcon = rule.iconId)
            val saved = post(tx, rule.destinationId)
            val advanced = rule.copy(lastExecuted = stamp, lastOccurrence = day.toString())
            dao.update(advanced.copy(isActive = advanced.nextDate(today, zone) != null))
            saved != null
        }
}
