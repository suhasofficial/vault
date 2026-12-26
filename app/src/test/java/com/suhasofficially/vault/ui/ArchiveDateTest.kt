package com.suhasofficially.vault.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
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
class ArchiveDateTest {
    @get:Rule val rule = createComposeRule()

    @Test fun filtersUseSameWidthAndDoNotCommitOnCancel() {
        val app = RuntimeEnvironment.getApplication() as VaultApplication
        val vm = MainViewModel(app)
        runBlocking {
            repeat(6) { i ->
                app.database.accountDao().insert(Account("a$i","Wallet $i","Savings",0.0,"bank","#333333"))
            }
        }
        rule.setContent { VaultTheme { TransactionArchiveScreen(vm) } }
        val date = rule.onNodeWithTag("archiveDates").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val filter = rule.onNodeWithTag("archiveFilters").assertIsDisplayed()
        val bounds = filter.fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertEquals(date.width,bounds.width,1f)
        org.junit.Assert.assertEquals(date.height,bounds.height,1f)
        filter.performClick()
        rule.waitUntil(8000) { rule.onAllNodesWithText("Wallet 5").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Wallet 5").performScrollTo().performClick()
        rule.onNodeWithText(app.getString(com.suhasofficially.vault.R.string.ui_cancel)).performScrollTo().performClick()
        filter.performClick()
        rule.onNodeWithText("Wallet 5").assertIsNotSelected()
        rule.onNodeWithTag("archiveApplyFilters").performScrollTo().assertIsDisplayed().performClick()
    }

    @Test fun selectTodayCancelAnotherChangeThenClearDates() {
        val app = RuntimeEnvironment.getApplication() as VaultApplication
        val vm = MainViewModel(app)
        val today = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val tx = VaultTransaction("1","Today meal","",100.0,"expense","Food","a",today.toString())
        runBlocking {
            app.database.accountDao().insert(Account("a","Cash","Savings",5000.0,"bank","#333333"))
            app.database.transactionDao().insert(tx)
            app.database.transactionDao().insert(tx.copy(id="2",name="Earlier meal",date=(today-1).toString()))
        }
        rule.setContent { VaultTheme { TransactionArchiveScreen(vm) } }
        fun waitFor(name: String) = rule.waitUntil(10000) {
            rule.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty()
        }
        fun tap(tag: String) {
            rule.waitUntil(7000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
            rule.waitForIdle()
            rule.onNodeWithTag(tag).assertIsDisplayed().performClick()
        }
        waitFor("Earlier meal")
        tap("archiveDates")
        tap("archiveFrom")
        tap("pickerDone")
        tap("archiveTo")
        tap("pickerDone")
        tap("archiveApply")
        rule.waitUntil(7000) {
            rule.onAllNodesWithText("Earlier meal").fetchSemanticsNodes().isEmpty() &&
                rule.onAllNodesWithText("Today meal").fetchSemanticsNodes().isNotEmpty()
        }
        tap("archiveDates")
        tap("archiveFrom")
        tap("pickerCancel")
        rule.onNodeWithTag("archiveApply").assertIsEnabled()
        rule.onNodeWithText(app.getString(com.suhasofficially.vault.R.string.ui_cancel)).performClick()
        tap("archiveClearDates")
        waitFor("Earlier meal")
    }
}
