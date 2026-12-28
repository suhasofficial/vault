package com.suhasofficially.vault

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.suhasofficially.vault.data.LedgerWriter
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.AddTransactionDialog
import com.suhasofficially.vault.ui.PlanningScreen
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "en-rIN-w360dp-h740dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlanPaymentFlowTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication
    private val db get() = app.database
    private val wallet = Account("sbi", "SBI", "Savings", 5000.0, "bank", "#493985")
    private val debt = Debt("sam", "Sam", 500.0, "borrowed", "1700000000000", "", "", "sbi",
        false, "", principalAmount = 500.0, remainingAmount = 500.0)
    private val loan = Loan("car", "Car loan", "City", 2000.0, 2000.0, 750.0, 8.0,
        "2026-01-01", "", 2, "Car", "sbi", true, "", "borrowed", "MANUAL", false)
    private val entry = mutableStateOf(true)

    private fun populate() = runBlocking {
        db.accountDao().insert(wallet)
        db.debtDao().insertDebt(debt)
        db.debtDao().insertDebt(debt.copy(id = "lent", type = "lent", personName = "Ria"))
        db.loanDao().insert(loan)
        db.loanDao().insert(loan.copy(id = "given", direction = "lent"))
    }

    private fun waitUntilReady(condition: () -> Boolean) {
        rule.waitUntil(15000) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            condition()
        }
    }

    private fun edit(amount: String, type: String = "expense", noPlans: Boolean = false): MainViewModel {
        if (noPlans) runBlocking { db.accountDao().insert(wallet) } else populate()
        val vm = MainViewModel(app)
        rule.setContent {
            VaultTheme {
                PlanningScreen(vm)
                if (entry.value) AddTransactionDialog(vm, vm.accounts.collectAsState().value, initialType = type,
                    onDismiss = { entry.value = false },
                    onAdd = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> error("Linked entry lost its plan") })
            }
        }
        waitUntilReady {
            vm.accounts.value.isNotEmpty() && (noPlans || vm.debts.value.size == 2 && vm.loans.value.size == 2)
        }
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Part payment")
        rule.onAllNodes(hasSetTextAction())[1].performTextInput(amount)
        return vm
    }

    private fun choose(title: Int, tag: String, invalid: String) {
        rule.onNodeWithText(app.getString(title)).performScrollTo().performClick()
        rule.onNodeWithTag("entrySave").assertIsNotEnabled()
        rule.onNodeWithTag(invalid).assertDoesNotExist()
        rule.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun save() {
        rule.onNodeWithTag("entrySave").assertIsEnabled().performClick()
        waitUntilReady { !entry.value }
    }

    @Test fun expenseReducesBorrowedDebtAndUpdatesPlan() {
        val vm = edit("125")
        choose(R.string.ui_debt, "payDebt-sam", "payDebt-lent")
        rule.onNodeWithTag("paymentRemaining").assertTextContains("375", substring = true)
        save()
        waitUntilReady { vm.debts.value.any { it.id == debt.id && it.remainingAmount == 375.0 } }
        assertPlanBalance(vm, 375.0)
        runBlocking {
            val payment = db.debtDao().getPaymentHistory(debt.id).first().single()
            assertEquals("Debt", payment.category)
            assertNull(payment.reportEntry())
            assertEquals(4875.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
            assertEquals(125.0, db.debtDao().getDebtById(debt.id)!!.paidAmount, 0.0)
        }
    }

    @Test fun typedLoanAmountSurvivesSelectionAndPlanShowsOnlyPrincipalReduction() {
        val vm = edit("550")
        choose(R.string.ui_loan, "payLoan-car", "payLoan-given")
        rule.onNodeWithTag("entrySave").assertIsNotEnabled()
        rule.onNodeWithTag("paymentInterest").performScrollTo().performTextInput("50")
        rule.onNodeWithTag("paymentWallet").assertTextContains(
            formatCurrency(4450.0, vm.currencySymbol.value).text, substring = true)
        save()
        waitUntilReady { vm.loans.value.any { it.id == loan.id && it.remainingAmount == 1500.0 } }
        runBlocking {
            val row = db.transactionDao().getAll().first().single()
            assertEquals("car", row.loanId)
            assertEquals(550.0, row.amount, 0.0)
            assertEquals(500.0, row.principalPaid!!, 0.0)
            assertEquals(50.0, row.spending, 0.0)
            assertEquals(4450.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
        }
        assertPlanBalance(vm, 1500.0)
    }

    private fun assertPlanBalance(vm: MainViewModel, value: Double) {
        val amount = formatCurrency(value, vm.currencySymbol.value).text
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(amount, substring = true))
        rule.onNodeWithText(amount, substring = true).assertIsDisplayed()
    }

    @Test fun collectionSettlesLentBalanceWithoutEarnedIncome() {
        val vm = edit("501", "income")
        choose(R.string.ui_debt, "payDebt-lent", "payDebt-sam")
        rule.onNodeWithTag("entrySave").assertIsNotEnabled()
        rule.onAllNodes(hasSetTextAction())[1].performTextReplacement("500")
        save()
        waitUntilReady { vm.debts.value.any { it.id == "lent" && it.isSettled } }
        runBlocking {
            assertEquals(5500.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
            assertNull(db.transactionDao().getAll().first().single().reportEntry())
        }
    }

    @Test fun lentLoanCollectionRecordsOnlyInterestAsIncome() {
        val vm = edit("210", "income")
        choose(R.string.ui_loan, "payLoan-given", "payLoan-car")
        rule.onNodeWithTag("paymentInterest").performScrollTo().performTextInput("10")
        save()
        waitUntilReady { vm.loans.value.any { it.id == "given" && it.remainingAmount == 1800.0 } }
        assertPlanBalance(vm, 1800.0)
        runBlocking {
            val row = db.transactionDao().getAll().first().single()
            assertEquals("given", row.loanId)
            assertEquals("income", row.reportEntry()!!.type)
            assertEquals(10.0, row.reportEntry()!!.amount, 0.0)
            assertEquals(5210.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
            assertEquals(2000.0, db.loanDao().getById(loan.id)!!.remainingAmount, 0.0)
        }
    }

    @Test fun canCollectFromInsideExpenseWithoutVisitingPlanOrChangingTheDraftAmount() {
        val vm = edit("120")
        rule.onNodeWithText(app.getString(R.string.ui_debt)).performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.plan_receive_count, 1)).performScrollTo().performClick()
        rule.onNodeWithTag("payDebt-sam").assertDoesNotExist()
        rule.onNodeWithTag("payDebt-lent").performScrollTo().performClick()
        rule.onNodeWithTag("paymentRemaining").assertTextContains("380", substring = true)
        save()
        waitUntilReady { vm.debts.value.any { it.id == "lent" && it.remainingAmount == 380.0 } }
        runBlocking {
            val saved = db.transactionDao().getAll().first().single()
            assertEquals("income", saved.type)
            assertEquals("lent", saved.debtId)
            assertEquals(5120.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
            assertNull(saved.reportEntry())
        }
    }

    @Test fun firstDebtCanStartHereWithoutAnOpeningDebitOrCredit() {
        val vm = edit("125", noPlans = true)
        rule.onNodeWithText(app.getString(R.string.ui_debt)).performScrollTo().performClick()
        rule.onNodeWithTag("newDebtBalance").performScrollTo().performClick()
        rule.onNodeWithTag("balanceName").performScrollTo().performTextInput("Asha")
        rule.onNodeWithText(app.getString(R.string.plan_before)).performScrollTo().performTextInput("500")
        rule.onNodeWithTag("useBalance").performScrollTo().performClick()
        rule.onNodeWithTag("paymentRemaining").assertTextContains("375", substring = true)
        runBlocking {
            assertTrue(db.debtDao().getAllDebts().first().isEmpty())
            assertTrue(db.transactionDao().getAll().first().isEmpty())
        }
        save()
        waitUntilReady { vm.debts.value.singleOrNull()?.remainingAmount == 375.0 }
        runBlocking {
            val debt = db.debtDao().getAllDebts().first().single()
            assertEquals("Asha", debt.personName)
            assertEquals("borrowed", debt.type)
            assertEquals(debt.id, db.transactionDao().getAll().first().single().debtId)
            assertEquals(4875.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
        }
    }

    @Test fun firstLentLoanCanBeCollectedFromTheEditor() {
        val vm = edit("550", noPlans = true)
        rule.onNodeWithText(app.getString(R.string.ui_loan)).performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.plan_receive_count, 0)).performScrollTo().performClick()
        rule.onNodeWithTag("newLoanBalance").performScrollTo().performClick()
        rule.onNodeWithTag("balanceName").performScrollTo().performTextInput("Bike")
        listOf(R.string.plan_before to "2000", R.string.loan_emi_label to "650",
            R.string.loan_due_day_label to "8", R.string.plan_rate to "9").forEach { (id, value) ->
            rule.onNodeWithText(app.getString(id)).performScrollTo().performTextInput(value)
        }
        rule.onNodeWithTag("useBalance").performScrollTo().performClick()
        rule.onNodeWithTag("paymentInterest").performScrollTo().performTextInput("50")
        save()
        waitUntilReady { vm.loans.value.singleOrNull()?.remainingAmount == 1500.0 }
        runBlocking {
            val loan = db.loanDao().getAll().first().single()
            val payment = db.transactionDao().getAll().first().single()
            assertEquals("lent", loan.direction)
            assertEquals(loan.id, payment.loanId)
            assertEquals(50.0, payment.reportEntry()!!.amount, 0.0)
            assertEquals(5550.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
        }
    }

    @Test fun failedFirstPaymentRollsBackTheNewBalanceToo() {
        runBlocking { db.accountDao().insert(wallet) }
        val vm = MainViewModel(app)
        runBlocking {
            val row = VaultTransaction("new-payment", "Sam", "", 501.0, "expense",
                "Debt", wallet.id, "1770000000000", debtId = debt.id)
            assertTrue(runCatching { vm.postPlanPayment(row, debt, createBalance = true) }.isFailure)
            assertNull(db.debtDao().getDebtById(debt.id))
            assertTrue(db.transactionDao().getAll().first().isEmpty())
            assertEquals(5000.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
        }
    }

    @Test fun exactRetriesStaleLinksOverpaymentAndReversalAreAtomic() {
        populate()
        val vm = MainViewModel(app)
        val first = VaultTransaction("repay", "Car", "", 550.0, "expense", "Loan", wallet.id,
            "1770000000000", loanId = loan.id, principalPaid = 500.0)
        runBlocking {
            vm.postPlanPayment(first, loan = loan)
            vm.postPlanPayment(first, loan = loan)
            assertTrue(runCatching { vm.postPlanPayment(first.copy(id = "late"), loan = loan) }.isFailure)
            val current = db.loanDao().getById(loan.id)!!
            assertTrue(runCatching { vm.postPlanPayment(first.copy(id = "over", amount = 1600.0,
                principalPaid = 1600.0), loan = current) }.isFailure)
            assertTrue(runCatching { vm.postPlanPayment(first.copy(id = "wrong", type = "income"), loan = current) }.isFailure)
            assertEquals(1, db.transactionDao().getAll().first().size)
            assertEquals(4450.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
            vm.postPlanPayment(first.copy(id = "last", amount = 1500.0, principalPaid = 1500.0), loan = current)
            assertFalse(db.loanDao().getById(loan.id)!!.isActive)
            LedgerWriter(db).change("last", null)
            assertEquals(current, db.loanDao().getById(loan.id))
            assertEquals(4450.0, db.accountDao().getById(wallet.id)!!.balance, 0.0)
        }
    }
}
