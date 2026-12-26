package com.suhasofficially.vault

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.DesktopDialog
import com.suhasofficially.vault.ui.desktopReport
import com.suhasofficially.vault.ui.desktopBooks
import com.suhasofficially.vault.ui.desktopQr
import com.suhasofficially.vault.data.model.Category
import com.google.zxing.qrcode.decoder.Decoder
import kotlinx.coroutines.flow.first
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
class DesktopViewTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val bank = Account("sensitive-id","Test wallet","Savings",2432.50,"bank","#333333",
        accountNumber = "private account number", cardNumber = "private card number")
    private val payment = VaultTransaction("p","Dinner <b>demo</b>","private note",12.50,"expense",
        "Food",bank.id,"1700000000000",receiptImagePath = "private receipt")

    @Test fun allActiveTransactionsOnlyAndNoPrivateMetadata() = runBlocking {
        val vm = MainViewModel(app)
        val db = app.database
        db.accountDao().insert(bank)
        db.accountDao().insert(bank.copy(id="archive",name="Archived wallet",isArchived=true))
        db.transactionDao().insert(payment.copy(id="old",accountId="archive",name="Archived payment"))
        db.transactionDao().insert(payment.copy(id="removed",deletedAt=System.currentTimeMillis(),name="Removed"))
        repeat(42) { db.transactionDao().insert(payment.copy(id=it.toString())) }
        val book = db.desktopBooks().first()
        val raw = desktopReport(book.accounts,book.rows,book.categories,"₹").decodeToString()
        val json = JSONObject(raw)
        assertEquals(1,json.getJSONArray("accounts").length())
        assertEquals(42,json.getJSONArray("rows").length())
        assertEquals("243250",json.getJSONArray("accounts").getJSONObject(0).getString("amount"))
        for (bad in listOf("private","sensitive-id","Archived wallet","Archived payment","Removed")) assertFalse(raw.contains(bad))
    }

    @Test fun reportingUsesPersonalAmountsAndCategoryColors() {
        val rows = listOf(payment.copy(amount=1200.0,sharedAmount=900.0),payment.copy(pairId="p"),
            payment.copy(type="income",refundOfTransactionId="x"),payment.copy(isPassThrough=true),
            payment.copy(loanId="loan",amount=550.0,principalPaid=500.0),payment.copy(type="income"),
            payment.copy(deletedAt=1L))
        val cat = Category("id","Food","food","expense","#fa3000")
        val data = JSONObject(desktopReport(listOf(bank),rows,listOf(cat),"₹").decodeToString()).getJSONArray("rows")
        assertEquals(6,data.length())
        assertEquals(listOf("30000","0","-1250","0","5000","0"),(0..5).map { data.getJSONObject(it).getString("spent") })
        assertEquals("-120000",data.getJSONObject(0).getString("amount"))
        assertEquals("#fa3000",data.getJSONObject(0).getString("color"))
        assertEquals("transfer",data.getJSONObject(1).getString("type"))
        assertEquals("1250",data.getJSONObject(5).getString("earned"))
    }

    @Test fun qrOnlyEncodesTheAddress() {
        val address = "http://192.168.1.100:8080"
        val qr = desktopQr(address)
        val (left,top,w,h) = qr.enclosingRectangle
        val pixels = Array(h) { y -> BooleanArray(w) { x -> qr[x+left,y+top] } }
        assertEquals(address, Decoder().decode(pixels).text)
    }

    @Test fun startAndTipsAreAvailableOnASmallPhoneAndHiddenBalancesBlockSharing() {
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { DesktopDialog(vm) {} } }
        fun control(id: Int) = rule.onNodeWithText(app.getString(id))
        control(R.string.desktop_start).assertIsDisplayed()
        control(R.string.desktop_browsers).performScrollTo().assertIsDisplayed()
        control(R.string.desktop_tips).performScrollTo().assertIsDisplayed()
        control(R.string.desktop_start).assertIsDisplayed()
        rule.onNodeWithText("Create encrypted file").assertDoesNotExist()
        rule.runOnIdle { vm.toggleBalanceVisibility() }
        control(R.string.desktop_hidden).assertExists()
        control(R.string.desktop_start).assertDoesNotExist()
    }
}
