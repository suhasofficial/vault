package com.suhasofficially.vault

import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.data.*
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.*
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "en-rIN-w360dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WalletToolsUiTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val wallet = Account("a", "Cash", "Savings", 5000.0, "wallet", "#305430")
    private val food = Category("food", "Food", "coffee", "expense")

    @Test fun longWalletCanScrollPastTheLastLineAndSaveChecksWithoutAnAdjustment() {
        runBlocking {
            db.accountDao().insert(wallet)
            repeat(22) { i ->
                db.transactionDao().insert(VaultTransaction("payment-$i", "Payment $i", amount = 5.0, type = "expense",
                    category = "Food", accountId = wallet.id, date = (1700000000000L+i).toString()))
            }
        }
        val vm = MainViewModel(app)
        var closed = false
        rule.setContent { VaultTheme { WalletCheck(vm, wallet.id) { closed = true } } }
        rule.waitUntil(8000) { rule.onAllNodesWithText(app.getString(R.string.reconcile_all))
            .fetchSemanticsNodes().isNotEmpty() }
        val save = rule.onNodeWithText(app.getString(R.string.reconcile_save))
        val list = rule.onNodeWithTag("walletCheckList")
        list.performScrollToNode(hasText("Payment 0"))
        rule.onNodeWithText("Payment 0").performScrollTo().performClick()
        list.performScrollToNode(hasTestTag("walletCheckEnd"))
        list.performTouchInput { swipeUp() }
        rule.waitForIdle()
        val last = rule.onNodeWithTag("walletCheckEnd").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(save.assertIsDisplayed().getUnclippedBoundsInRoot().top - last.bottom >= 36.dp)
        save.assertIsEnabled().performClick()
        rule.waitUntil(8000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            closed
        }
        assertEquals(1, vm.clearedKeys(wallet.id).size)
        assertEquals(wallet, runBlocking { db.accountDao().getById(wallet.id) })
        assertEquals(22, runBlocking { db.transactionDao().getAll().first().size })
    }

    @Test fun adjustingTheWalletNeedsASecondConfirmation() {
        runBlocking { db.accountDao().insert(wallet) }
        val vm = MainViewModel(app)
        var closed = false
        rule.setContent { VaultTheme { WalletCheck(vm, wallet.id) { closed = true } } }
        rule.waitUntil(8000) { rule.onAllNodesWithTag("actualBalance").fetchSemanticsNodes().isNotEmpty() }
        rule.waitUntil(8000) { rule.onAllNodesWithText(app.getString(R.string.reconcile_empty))
            .fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(app.getString(R.string.reconcile_all)).assertDoesNotExist()
        rule.onNodeWithTag("actualBalance").performTextInput("4990")
        rule.waitUntil(8000) { rule.onAllNodesWithTag("adjustReview").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("adjustReview").performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.ui_cancel)).performClick()
        assertEquals(wallet, runBlocking { db.accountDao().getById(wallet.id) })
        rule.onNodeWithTag("adjustReview").performClick()
        rule.onNodeWithText(app.getString(R.string.ui_save)).performClick()
        rule.waitUntil(8000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            closed
        }
        runBlocking {
            assertEquals(4990.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
            assertNull(db.transactionDao().getAll().first().single().reportEntry())
        }
    }

    @Test fun offerIsOptInAndRemovable() {
        val vm = MainViewModel(app)
        runBlocking {
            db.accountDao().insert(wallet)
            repeat(3) { index ->
                db.transactionDao().insert(VaultTransaction("txn-$index", "Swiggy", amount = 80.0,
                    type = "expense", category = "Food", accountId = wallet.id, date = "1700000000000"))
            }
        }
        rule.setContent { VaultTheme {
            androidx.compose.foundation.layout.Column {
                MerchantChoices(vm, "Swiggy", "expense", listOf(wallet), "₹", listOf(food), true) {}
            }
        } }
        val offer = app.getString(R.string.merchant_rule_offer, "Food", "Swiggy")
        rule.waitUntil(8000) { rule.onAllNodesWithText(offer).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(vm.merchantRules.all.value.isEmpty())
        rule.onNodeWithText(offer).performClick()
        assertEquals(food.id, vm.merchantRules.all.value.single().categoryId)
        rule.onNodeWithText(app.getString(R.string.merchant_rule_active, "Food")).performClick()
        assertTrue(vm.merchantRules.all.value.isEmpty())
    }

    @Test fun monthlyExplanationOpensBothSidesOfTheComparison() {
        val zone = ZoneId.systemDefault()
        val day = LocalDate.of(2026, 12, 14)
        val rows = listOf(day, day.minusMonths(1)).mapIndexed { i, date ->
            VaultTransaction("id$i", "Food $i", amount = if (i == 0) 145.0 else 100.0,
                type = "expense", category = food.name, accountId = wallet.id,
                date = date.atStartOfDay(zone).toInstant().toEpochMilli().toString())
        }
        val month = LedgerIndex(rows, LedgerDate(zone, day)).review(YearMonth.from(day), null, emptySet())
        rule.setContent { VaultTheme {
            androidx.compose.foundation.lazy.LazyColumn { item { InlineMonth(month, "₹") } }
        } }
        val title = app.getString(R.string.monthly_more, displayMoney(45.0, "₹"), food.name)
        rule.onNodeWithText(title).performScrollTo().performClick()
        for (row in rows) {
            val entry = row.name + " · " + requireNotNull(storedDate(row.date)).displayDate()
            rule.onNodeWithText(entry).assertIsDisplayed()
        }
    }
}
