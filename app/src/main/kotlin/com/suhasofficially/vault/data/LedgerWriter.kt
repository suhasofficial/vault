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
        require((debt == null) != (loan == null))
        val id = if (debt != null) "opening:debt:${debt.id}" else "opening:loan:${loan!!.id}"
        entries.getById(id)?.takeIf { it.isOpening }?.let { entries.update(it.copy(debtId = null, loanId = null)) }
        if (debt != null) db.debtDao().deleteDebt(debt) else db.loanDao().delete(loan!!)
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

    suspend fun post(row: VaultTransaction, destination: String? = null): VaultTransaction? = db.withTransaction {
        require(row.amount.isFinite() && row.amount > 0 && row.type in listOf("income","expense","transfer"))
        if (entries.getById(row.id) != null) return@withTransaction null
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
        require(original.type == "expense" && !original.internalMove && original.loanId == null &&
            original.debtId == null && row.type == "income")
        require(money(entries.refunded(id, row.id) + row.amount) <= original.amount)
    }

    suspend fun change(id: String, replacement: VaultTransaction?) = db.withTransaction {
        val old = entries.getById(id) ?: return@withTransaction
        require(wallets.getById(old.accountId)?.isArchived == false)
        if (replacement != null) require(wallets.getById(replacement.accountId)?.isArchived == false)
        require(!old.isOpening) // Managed by the associated plan.
        val other = old.pairId?.let { requireNotNull(entries.partner(it, id)) }
        // Old transfers have no reliable partner key. Never infer one from name, amount or date.
        if (old.internalMove && other == null && old.historyOnly != true) {
            require(replacement != null && replacement.amount == old.amount &&
                replacement.accountId == old.accountId && replacement.type == old.type)
            entries.update(old.copy(name = replacement.name, description = replacement.description))
            return@withTransaction
        }
        val refunded = entries.refunded(id, "")
        if (refunded > 0) require(replacement != null && replacement.amount >= refunded && replacement.type == "expense")
        if (replacement != null) {
            require(replacement.amount.isFinite() && replacement.amount > 0)
            if (old.loanId != null) require(replacement.amount == old.amount)
            if (other != null) require(replacement.accountId != other.accountId && replacement.type == old.type)
        }
        val updated = replacement?.let {
            old.copy(name = it.name, description = it.description, amount = it.amount, type = it.type,
                category = if (other == null) it.category else old.category, accountId = it.accountId,
                date = it.date, receiptImagePath = it.receiptImagePath)
        }
        updated?.refundOfTransactionId?.let { checkRefund(updated, it) }
        for (leg in listOfNotNull(old, other)) {
            adjust(leg, -1)
            if (updated == null) entries.delete(leg) else {
                val revised = if (leg.id == old.id) updated else leg.copy(amount = updated.amount,
                    date = updated.date, description = updated.description, name = updated.name)
                adjust(revised, 1)
                entries.update(revised)
            }
        }
        old.linkedGoalId?.let { goalId ->
            db.savingsGoalDao().getById(goalId)?.let { goal ->
                val amount = (goal.currentAmount - old.amount + (updated?.amount ?: 0.0)).coerceAtLeast(0.0)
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
