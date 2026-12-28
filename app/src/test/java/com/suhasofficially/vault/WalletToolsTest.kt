package com.suhasofficially.vault

import com.suhasofficially.vault.data.*
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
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
class WalletToolsTest {
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val bank = Account("bank", "Bank", "Savings", 1000.0, "wallet", "#305430")
    private val food = Category("food", "Food", "coffee", "expense")
    private val row = VaultTransaction("snack", "Swiggy", amount = 100.0, type = "expense",
        accountId = bank.id, category = food.name, date = "1700000000000")

    @Test fun pendingEntriesDoNotChangeTheClearedBalanceAndAdjustmentsAreReversible() = runBlocking {
        val vm = MainViewModel(app)
        db.accountDao().insert(bank)
        val writer = LedgerWriter(db)
        val pending = row.copy(id = "pending", amount = 20.0)
        writer.post(row)
        writer.post(pending)
        db.transactionDao().insert(row.copy(id = "csv", historyOnly = true))
        val current = db.accountDao().getById(bank.id)!!
        val review = reconcile(current, db.transactionDao().getAll().first(),
            setOf(row.clearingKey()), "850.25".toBigDecimal())
        assertEquals(900.0, review.clearedBalance.toDouble(), 0.0)
        assertEquals(-49.75, review.difference!!.toDouble(), 0.0)
        vm.reconcileWallet(review, null, "save")
        assertEquals(current, db.accountDao().getById(bank.id))
        assertEquals(setOf(row.clearingKey()), MainViewModel(app).clearedKeys(bank.id))
        vm.reconcileWallet(review, "Balance adjustment", "request")
        val adjustment = db.transactionDao().getById("adjust:request")!!
        assertNull(adjustment.reportEntry())
        assertEquals(830.25, db.accountDao().getById(bank.id)!!.balance, 0.0)
        assertTrue(runCatching { vm.reconcileWallet(review, "Balance adjustment", "request") }.isFailure)
        writer.recycle(adjustment, System.currentTimeMillis())
        assertEquals(current, db.accountDao().getById(bank.id))
        assertNotEquals(row.clearingKey(), row.copy(amount = 67.0).clearingKey())
        writer.undo(adjustment.id, System.currentTimeMillis())
        assertEquals(830.25, db.accountDao().getById(bank.id)!!.balance, 0.0)
    }

    @Test fun merchantRulesNeedThreeConsistentEntriesAndKeepTheCategoryIdentity() = runBlocking {
        val history = (1..3).map { row.copy(id = it.toString()) }
        assertNull(ruleOffer("Swiggy", "expense", history.take(2), listOf(food)))
        assertNull(ruleOffer("Swiggy", "expense", listOf(row.copy(category = "Other")) + history, listOf(food)))
        val rule = requireNotNull(ruleOffer(" swiggy ", "expense", history, listOf(food)))
        val prefs = app.getSharedPreferences("vault_prefs", 0)
        MerchantRules(prefs).remember(rule)
        val rules = MerchantRules(prefs)
        assertTrue(rules.all.value.single().matches("SWIGGY", "expense"))
        assertFalse(rule.matches("Swiggy Instamart", "expense"))
        assertFalse(rule.matches("Swiggy", "income"))
        db.createUniqueCategory(food)
        val cafe = food.copy(id = "other", name = "Cafe")
        db.createUniqueCategory(cafe)
        val merge = db.reviewCategory(food, food.copy(name = cafe.name))
        db.applyCategory(merge)
        rules.categoryChanged(merge)
        assertEquals(cafe.id, rules.all.value.single().categoryId)
        rules.forget(rules.all.value.single())
        assertTrue(MerchantRules(prefs).all.value.isEmpty())
    }

    @Test fun monthlyChangesUseEquivalentDaysWalletFiltersAndPersonalAmounts() {
        val zone = ZoneId.of("Asia/Kolkata")
        val today = LocalDate.of(2026,12,12)
        fun at(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli().toString()
        val now = row.copy(date = at(today), amount = 600.0)
        val old = row.copy(id = "old", date = at(today.minusMonths(1)), amount = 300.0)
        val rows = listOf(old, old.copy(id = "later", date = at(today.minusMonths(1).plusDays(1))),
            now, now.copy(id = "two"), now.copy(id = "three", sharedAmount = 10.0),
            now.copy(id = "refund", type = "income", refundOfTransactionId = row.id, amount = 40.0),
            now.copy(id = "move", pairId = "p"), now.copy(id = "cash", accountId = "other"))
        val result = LedgerIndex(rows, LedgerDate(zone, today)).review(YearMonth.from(today), bank.id, emptySet())
        val change = result.changes.single()
        assertEquals(1450.0, change.difference.toDouble(), 0.0)
        assertEquals("Swiggy", change.driver!!.first)
        assertEquals(4, change.after.size)
        assertEquals(listOf(old.id), change.before.map { it.id })
        assertEquals(0, (result.comparable - result.previous).compareTo(change.difference))
    }
}
