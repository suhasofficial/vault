package com.suhasofficially.vault

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.ui.*
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "w360dp-h800dp-320dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TransactionPickerTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val wallet = Account("everyday", "Everyday", "Savings", 4250.0, "bank", "#483D8B")
    private val original = LocalDateTime.of(2026, 12, 21, 0, 10)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun assertCompact() {
        rule.waitForIdle()
        val bounds = rule.onNodeWithTag("transactionPicker").assertIsDisplayed().getUnclippedBoundsInRoot()
        val done = rule.onNodeWithTag("pickerDone").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Expected a compact sheet, got $bounds", bounds.bottom - bounds.top < 600.dp)
        assertTrue("Expected actions at the bottom, got $done", done.bottom >= 650.dp && done.bottom < 800.dp)
    }

    @Test fun dateAndTimeOpenAboveTheDraftAndCloseIndependently() {
        val vm = MainViewModel(app)
        rule.setContent {
            VaultTheme(darkTheme = true) {
                AddTransactionDialog(vm, listOf(wallet), initialDateMillis = original,
                    onDismiss = { fail("Picker dismissed the entry") },
                    onAdd = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> fail("Picker saved the draft") })
            }
        }
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Coffee")
        rule.onNodeWithText(app.getString(R.string.draft_time)).performScrollTo().performClick()
        assertCompact()
        rule.onNodeWithTag("pickerCancel").performClick()
        rule.onNodeWithTag("transactionPicker").assertDoesNotExist()
        rule.onNodeWithText(app.getString(R.string.screen_date)).performScrollTo().performClick()
        assertCompact()
        rule.onNodeWithTag("pickerDone").performClick()
        rule.onNodeWithTag("transactionPicker").assertDoesNotExist()
        rule.onNodeWithText("Coffee").assertExists()
        rule.onNodeWithText("00:10").assertExists()
    }

    @Test fun entryUsesSingleHeadingsForAllThreeTransactionTypes() {
        val vm = MainViewModel(app)
        val accounts = listOf(wallet, wallet.copy(id = "savings", name = "Savings"))
        rule.setContent {
            VaultTheme {
                AddTransactionDialog(vm, accounts, onDismiss = {},
                    onAdd = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> })
            }
        }
        val types = app.resources.getStringArray(R.array.rule_types)
        types.forEachIndexed { index, label ->
            rule.onNodeWithText(label).performClick()
            rule.onNodeWithText(app.getString(R.string.ui_select_account)).assertDoesNotExist()
            rule.onNodeWithText(app.getString(R.string.ui_select_category)).assertDoesNotExist()
            val first = if (index == 2) R.string.rule_from else R.string.recurring_account_label
            val second = if (index == 2) R.string.rule_to else R.string.screen_category
            rule.onNodeWithText(app.getString(first)).assertExists()
            rule.onNodeWithText(app.getString(second)).assertExists()
        }
    }

    @Test @Config(qualifiers = "w640dp-h320dp-xhdpi")
    fun shortWindowKeepsBothActionsReachable() {
        var result: Pair<Int, Int>? = null
        rule.setContent {
            VaultTheme {
                TransactionTimePickerBottomSheet(original, false, androidx.compose.ui.graphics.Color.Blue,
                    onDismiss = {}, onTimeConfirm = { hour, minute -> result = hour to minute })
            }
        }
        rule.onNodeWithTag("pickerCancel").assertIsDisplayed()
        rule.onNodeWithTag("pickerDone").assertIsDisplayed().performTouchInput { click() }
        rule.runOnIdle { assertEquals(0 to 10, result) }
    }

    @Test fun ledgerKeepsCardAndAddWalletWithoutTheSummaryOrManagementLink() {
        runBlocking { app.database.accountDao().insert(wallet) }
        val vm = MainViewModel(app)
        var add = false
        rule.setContent { VaultTheme { AccountsScreen(vm, onNavigateToAddAccount = { add = true }) } }
        rule.waitUntil(8000) { vm.accounts.value.isNotEmpty() }
        rule.onNodeWithText(app.getString(R.string.extra_add_wallet)).performScrollTo().performClick()
        rule.runOnIdle { assertTrue(add) }
        rule.onNodeWithText(app.getString(R.string.wallet_manage)).assertDoesNotExist()
        rule.onNodeWithText(app.getString(R.string.ui_total)).assertDoesNotExist()
        rule.onNodeWithText(wallet.name).performScrollTo().assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun archiveActionStaysAboveScreenEdgeWhileReviewScrolls() {
        runBlocking { app.database.accountDao().insert(wallet) }
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { AccountReview(vm, wallet.id, {}, {}) } }
        rule.waitUntil(8000) { rule.onAllNodesWithTag("walletConfirm").fetchSemanticsNodes().isNotEmpty() }
        val button = rule.onNodeWithTag("walletConfirm").assertIsDisplayed().assertIsNotEnabled()
        val before = button.getUnclippedBoundsInRoot()
        assertTrue("Action must have bottom clearance: $before", before.bottom <= 552.dp)
        rule.onNodeWithTag("keepBalance").performScrollTo().performClick()
        button.assertIsDisplayed().assertIsEnabled()
        assertEquals(before, button.getUnclippedBoundsInRoot())
    }
}
