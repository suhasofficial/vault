package com.suhasofficially.vault

import com.suhasofficially.vault.data.*
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.BudgetSnapshot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class)
class CategoryChangeTest {
    private val db get() = (RuntimeEnvironment.getApplication() as VaultApplication).database
    private val food = Category("food", "Food", "coffee", "expense")
    private val dining = food.copy(name = "Dining")
    private val bank = Account("a", "Bank", "Savings", 5000.0, "bank", "#000000")
    private val lunch = VaultTransaction("lunch", "Lunch", amount = 200.0, type = "expense",
        category = "Food", accountId = bank.id, date = System.currentTimeMillis().toString())
    private val limit = Budget("b", "Food", 1000.0, rolloverCap = 400.0)

    @Test fun renameLeavesFiveHundredAfterNewPurchaseAndPreservesPlansAndIds() = runBlocking {
        db.accountDao().insert(bank)
        db.createUniqueCategory(food)
        db.budgetDao().insert(limit)
        val rule = RecurringTransaction("r", "Coffee", 100.0, "expense", "Food", bank.id,
            "monthly", 1, 0, "2026-01-01", "", false)
        db.recurringTransactionDao().insert(rule)
        val bill = Bill("b", "Milk", "", 30.0, "Food", 1, "", true, true, "")
        db.billDao().insertBill(bill)
        val template = TransactionTemplate(name = "Meal", type = "expense", categoryId = food.id)
        db.templateDao().save(template)
        val writer = LedgerWriter(db)
        writer.post(lunch)
        val change = db.reviewCategory(food, dining)
        assertEquals(CategoryChange(food, dining, null, 1, 1, 1, 1, 1, null), change)
        db.applyCategory(change)
        assertEquals(lunch.copy(category = "Dining"), db.transactionDao().getById(lunch.id))
        assertEquals(4800.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
        assertEquals(rule.copy(category = "Dining"), db.recurringTransactionDao().getById(rule.id))
        assertEquals(template, db.templateDao().getAll().first().single())
        assertEquals(bill.copy(category = "Dining"), db.billDao().byId(bill.id))
        assertNull(db.budgetDao().getByCategory("Food"))
        val budget = db.budgetDao().getByCategory("Dining")!!
        assertEquals(limit.copy(category = "Dining"), budget)
        writer.post(lunch.copy(id = "dinner", amount = 300.0, category = "Dining"))
        val report = BudgetSnapshot(db.transactionDao().getAll().first(), listOf(budget), 0.0, 1, emptyList())
        assertEquals(500.0, budget.limit - report.spentByCategory.getValue("Dining"), 0.0)
        assertEquals(4500.0, db.accountDao().getById(bank.id)!!.balance, 0.0)
    }

    @Test fun refundsAndUndoFollowExpenseButOrdinaryIncomeAndTransfersDoNot() = runBlocking {
        db.accountDao().insert(bank)
        db.createUniqueCategory(food)
        db.createUniqueCategory(food.copy(id = "income", type = "income"))
        val writer = LedgerWriter(db)
        writer.post(lunch)
        writer.post(lunch.copy(id = "refund", type = "income", amount = 50.0, refundOfTransactionId = lunch.id))
        writer.post(lunch.copy(id = "income", type = "income"))
        val snack = lunch.copy(id = "snack", amount = 10.0)
        writer.post(snack)
        writer.recycle(snack, System.currentTimeMillis())
        db.transactionDao().insert(lunch.copy(id = "move", pairId = "move"))
        val change = db.reviewCategory(food, dining)
        assertEquals(3, change.entries)
        db.applyCategory(change)
        writer.undo(snack.id, System.currentTimeMillis())
        val rows = db.transactionDao().getAll().first()
        assertEquals(160.0, rows.filter { it.category == "Dining" }.sumOf { it.spending }, 0.0)
        assertEquals(setOf("income","move"), rows.filter { it.category == "Food" }.map { it.id }.toSet())
    }

    @Test fun staleDeleteBlockedAndMergeKeepsDestinationWithoutDroppingBudget() = runBlocking {
        db.createUniqueCategory(food)
        val target = dining.copy(id = "two")
        db.createUniqueCategory(target)
        val stale = db.reviewCategory(food, null)
        db.budgetDao().insert(limit)
        assertTrue(runCatching { db.applyCategory(stale) }.isFailure)
        assertEquals(R.string.category_in_use, db.reviewCategory(food, null).blocked)
        assertEquals(R.string.category_in_use_type, db.reviewCategory(food, food.copy(type = "income")).blocked)
        assertTrue(runCatching { db.createUniqueCategory(food.copy(id = "x", name = " food ")) }.isFailure)
        db.templateDao().save(TransactionTemplate(name = "Lunch", type = "expense", categoryId = food.id))
        val conflict = limit.copy(id = "other", category = target.name)
        db.budgetDao().insert(conflict)
        val denied = db.reviewCategory(food, dining)
        assertEquals(R.string.category_budget_conflict, denied.blocked)
        assertTrue(runCatching { db.applyCategory(denied) }.isFailure)
        db.budgetDao().delete(conflict)
        val merge = db.reviewCategory(food, dining)
        assertEquals(target, merge.merge)
        db.applyCategory(merge)
        assertEquals(target, db.categoryDao().getAll().first().single())
        assertEquals(target.id, db.templateDao().getAll().first().single().categoryId)
        assertEquals(limit.copy(category = target.name), db.budgetDao().getByCategory(target.name))
    }

    @Test fun failureMidRenameRollsEverythingBack() = runBlocking {
        db.accountDao().insert(bank)
        db.createUniqueCategory(food)
        db.budgetDao().insert(limit)
        db.transactionDao().insert(lunch)
        val change = db.reviewCategory(food, dining)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER stop BEFORE UPDATE ON Budget BEGIN SELECT RAISE(ABORT, 'test'); END")
        assertTrue(runCatching { db.applyCategory(change) }.isFailure)
        assertEquals(lunch, db.transactionDao().getById(lunch.id))
        assertEquals(food, db.categoryDao().getAll().first().single())
        assertEquals(limit, db.budgetDao().getByCategory("Food"))
    }
}
