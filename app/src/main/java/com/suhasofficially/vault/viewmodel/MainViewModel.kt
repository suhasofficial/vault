package com.suhasofficially.vault.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.*
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.AppDatabase
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.util.*
import kotlin.math.pow

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
    private val db = (application as VaultApplication).database

    // 💼 ROOM DATA
    val accounts = db.accountDao().getAll()
    val transactions = db.transactionDao().getAll()
    val categories = db.categoryDao().getAll()
    val budgets = db.budgetDao().getAll()
    
    // NEW PLANNING DATA
    val bills = db.billDao().getAllBills()
    val recurringTransactions = db.recurringTransactionDao().getAll()
    val savingsGoals = db.savingsGoalDao().getAll()
    val debts = db.debtDao().getAllDebts()
    val loans = db.loanDao().getAll()

    // 👤 USER PROFILE
    private val _userName = MutableStateFlow(prefs.getString("user_name", "User") ?: "User")
    val userName = _userName.asStateFlow()

    private val _userPhoto = MutableStateFlow(prefs.getString("user_photo", "") ?: "")
    val userPhoto = _userPhoto.asStateFlow()

    fun updateProfile(name: String, photoUri: String) {
        _userName.value = name
        _userPhoto.value = photoUri
        prefs.edit().putString("user_name", name).putString("user_photo", photoUri).apply()
    }

    // 💰 CURRENCY STATE
    private val _currencySymbol = MutableStateFlow(prefs.getString("currency_symbol", "₹") ?: "₹")
    val currencySymbol = _currencySymbol.asStateFlow()

    fun setCurrency(symbol: String) {
        _currencySymbol.value = symbol
        prefs.edit().putString("currency_symbol", symbol).apply()
    }

    // 🎨 THEME STATE
    private val _isDarkMode = MutableStateFlow(prefs.getBoolean("is_dark_mode", true))
    val isDarkMode = _isDarkMode.asStateFlow()

    private val _accentColor = MutableStateFlow(Color(prefs.getInt("accent_color", LimeGreen.toArgb())))
    val accentColor = _accentColor.asStateFlow()

    fun toggleTheme(isDark: Boolean) {
        _isDarkMode.value = isDark
        prefs.edit().putBoolean("is_dark_mode", isDark).apply()
    }

    fun setAccentColor(color: Color) {
        _accentColor.value = color
        prefs.edit().putInt("accent_color", color.toArgb()).apply()
    }

    // 👁️ PRIVACY STATE
    private val _isBalanceVisible = MutableStateFlow(prefs.getBoolean("is_balance_visible", true))
    val isBalanceVisible = _isBalanceVisible.asStateFlow()

    fun toggleBalanceVisibility() {
        _isBalanceVisible.value = !_isBalanceVisible.value
        prefs.edit().putBoolean("is_balance_visible", _isBalanceVisible.value).apply()
    }

    // 🔒 BIOMETRIC STATE
    private val _isBiometricEnabled = MutableStateFlow(prefs.getBoolean("is_biometric_enabled", false))
    val isBiometricEnabled = _isBiometricEnabled.asStateFlow()

    fun toggleBiometric(enabled: Boolean) {
        _isBiometricEnabled.value = enabled
        prefs.edit().putBoolean("is_biometric_enabled", enabled).apply()
    }

    // ⚠️ BUDGET WARNING EVENT
    private val _budgetExceededEvent = MutableSharedFlow<String>()
    val budgetExceededEvent = _budgetExceededEvent.asSharedFlow()

    // 🎉 SAVINGS GOAL CELEBRATION EVENT
    private val _goalAchievedEvent = MutableSharedFlow<SavingsGoal>()
    val goalAchievedEvent = _goalAchievedEvent.asSharedFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val list = categories.first()
            if (list.isEmpty()) {
                db.categoryDao().insert(Category("1", "Food", "🍔", "expense", String.format("#%06X", (0xFFFFFF and EmeraldGreen.toArgb()))))
                db.categoryDao().insert(Category("2", "Travel", "🚗", "expense", String.format("#%06X", (0xFFFFFF and SkyBlue.toArgb()))))
                db.categoryDao().insert(Category("3", "Shopping", "🛍️", "expense", String.format("#%06X", (0xFFFFFF and GoldenYellow.toArgb()))))
                db.categoryDao().insert(Category("4", "Bills", "📄", "expense", String.format("#%06X", (0xFFFFFF and ElectricViolet.toArgb()))))
                db.categoryDao().insert(Category("5", "Salary", "💰", "income", String.format("#%06X", (0xFFFFFF and LimeGreen.toArgb()))))
                db.categoryDao().insert(Category("6", "Freelance", "💻", "income", String.format("#%06X", (0xFFFFFF and Teal.toArgb()))))
                db.categoryDao().insert(Category("7", "Debt", "🤝", "expense", String.format("#%06X", (0xFFFFFF and RedBalance.toArgb()))))
            }
        }
    }

    fun addCategory(name: String, icon: String, type: String, color: String = "#757575") {
        viewModelScope.launch(Dispatchers.IO) {
            val new = Category(id = System.currentTimeMillis().toString(), name = name, icon = icon, type = type, color = color)
            db.categoryDao().insert(new)
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch(Dispatchers.IO) { db.categoryDao().delete(category) }
    }
    fun updateCategory(category: Category) {
        viewModelScope.launch(Dispatchers.IO) { db.categoryDao().insert(category) }
    }

    fun addAccount(name: String, type: String, balance: Double, icon: String, color: String, category: String, accountNumber: String?, creditLimit: Double? = null, billingDate: Int? = null, dueDate: Int? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val account = Account(
                id = UUID.randomUUID().toString(),
                name = name,
                type = type,
                balance = balance,
                icon = icon,
                color = color,
                category = category,
                accountNumber = accountNumber,
                creditLimit = creditLimit,
                billingDate = billingDate,
                dueDate = dueDate
            )
            db.accountDao().insert(account)
        }
    }

    fun updateAccount(account: Account) {
        viewModelScope.launch(Dispatchers.IO) {
            db.accountDao().update(account)
        }
    }

    fun deleteAccount(account: Account) {
        viewModelScope.launch(Dispatchers.IO) {
            db.transactionDao().deleteByAccountId(account.id)
            db.accountDao().delete(account)
        }
    }

    fun addBudget(category: String, limit: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            db.budgetDao().insert(Budget(id = UUID.randomUUID().toString(), category = category, limit = limit))
        }
    }

    fun deleteBudget(budget: Budget) {
        viewModelScope.launch(Dispatchers.IO) {
            db.budgetDao().delete(budget)
        }
    }

    fun addTransaction(name: String, description: String, amount: Double, type: String, category: String, accountId: String, date: String, linkedGoalId: String? = null, loanId: String? = null, debtId: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val acc = db.accountDao().getById(accountId) ?: return@launch

            if (type == "transfer") {
                val parts = accountId.split("->")
                if (parts.size == 2) {
                    val fromId = parts[0]
                    val toId = parts[1]
                    val fromAcc = db.accountDao().getById(fromId)
                    val toAcc = db.accountDao().getById(toId)
                    if (fromAcc != null && toAcc != null) {
                        val fromTx = VaultTransaction(id = UUID.randomUUID().toString(), name = "Transfer to ${toAcc.name}", description = description, amount = amount, type = "expense", category = "Transfer", accountId = fromId, date = date)
                        val toTx = VaultTransaction(id = UUID.randomUUID().toString(), name = "Transfer from ${fromAcc.name}", description = description, amount = amount, type = "income", category = "Transfer", accountId = toId, date = date)
                        db.transactionDao().insert(fromTx)
                        db.transactionDao().insert(toTx)
                        db.accountDao().update(fromAcc.copy(balance = fromAcc.balance - amount))
                        db.accountDao().update(toAcc.copy(balance = toAcc.balance + amount))
                    }
                }
            } else {
                val tx = VaultTransaction(id = UUID.randomUUID().toString(), name = name, description = description, amount = amount, type = type, category = category, accountId = accountId, date = date, linkedGoalId = linkedGoalId, loanId = loanId, debtId = debtId)
                db.transactionDao().insert(tx)
                val updatedBalance = if (type == "income") acc.balance + amount else acc.balance - amount
                db.accountDao().update(acc.copy(balance = updatedBalance))

                if (type == "expense") {
                    val budget = db.budgetDao().getByCategory(category)
                    if (budget != null) {
                        val categorySpent = (db.transactionDao().getTotalSpentByCategory(category) ?: 0.0) + amount
                        if (categorySpent > budget.limit) {
                            _budgetExceededEvent.emit(category)
                        }
                    }
                }
                
                // Update debt record
                debtId?.let { id ->
                    db.debtDao().getDebtById(id)?.let { debt ->
                        val newPaidAmount = debt.paidAmount + amount
                        val newRemainingAmount = (debt.remainingAmount - amount).coerceAtLeast(0.0)
                        val isFullyPaid = newRemainingAmount <= 0
                        db.debtDao().updateDebt(debt.copy(
                            paidAmount = newPaidAmount,
                            remainingAmount = newRemainingAmount,
                            isSettled = if (isFullyPaid) true else debt.isSettled,
                            settledDate = if (isFullyPaid) System.currentTimeMillis().toString() else debt.settledDate
                        ))
                    }
                }

                // Update loan record
                loanId?.let { id ->
                    db.loanDao().getById(id)?.let { loan ->
                        val newRemaining = (loan.remainingAmount - amount).coerceAtLeast(0.0)
                        db.loanDao().update(loan.copy(
                            remainingAmount = newRemaining,
                            isActive = newRemaining > 0
                        ))
                    }
                }
            }
        }
    }

    fun updateTransaction(tx: VaultTransaction) {
        viewModelScope.launch(Dispatchers.IO) {
            val oldTx = db.transactionDao().getById(tx.id) ?: return@launch
            val oldAcc = db.accountDao().getById(oldTx.accountId) ?: return@launch
            val revertedBalance = if (oldTx.type == "income") oldAcc.balance - oldTx.amount else oldAcc.balance + oldTx.amount
            db.accountDao().update(oldAcc.copy(balance = revertedBalance))
            val newAcc = db.accountDao().getById(tx.accountId) ?: return@launch
            val updatedBalance = if (tx.type == "income") newAcc.balance + tx.amount else newAcc.balance - tx.amount
            db.accountDao().update(newAcc.copy(balance = updatedBalance))
            db.transactionDao().update(tx)
        }
    }

    fun deleteTransaction(tx: VaultTransaction) {
        viewModelScope.launch(Dispatchers.IO) {
            db.transactionDao().delete(tx)
            val acc = db.accountDao().getById(tx.accountId) ?: return@launch
            val updatedBalance = if (tx.type == "income") acc.balance - tx.amount else acc.balance + tx.amount
            db.accountDao().update(acc.copy(balance = updatedBalance))
            
            tx.linkedGoalId?.let { goalId ->
                db.savingsGoalDao().getById(goalId)?.let { goal ->
                    val newGoalAmount = (goal.currentAmount - tx.amount).coerceAtLeast(0.0)
                    db.savingsGoalDao().update(goal.copy(currentAmount = newGoalAmount, isCompleted = newGoalAmount >= goal.targetAmount))
                }
            }
        }
    }

    fun getTransactionsForDebt(debtId: String): Flow<List<VaultTransaction>> {
        return db.transactionDao().getByDebtId(debtId)
    }

    // --- NEW PLANNING METHODS ---

    // 🔔 BILLS
    fun addBill(name: String, description: String, amount: Double, category: String, dayOfMonth: Int, time: String, isRecurring: Boolean, isActive: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val bill = Bill(UUID.randomUUID().toString(), name, description, amount, category, dayOfMonth, time, isRecurring, isActive, "")
            db.billDao().insertBill(bill)
        }
    }

    fun updateBill(bill: Bill) {
        viewModelScope.launch(Dispatchers.IO) { db.billDao().updateBill(bill) }
    }

    fun deleteBill(bill: Bill) {
        viewModelScope.launch(Dispatchers.IO) { db.billDao().deleteBill(bill) }
    }

    fun markBillAsPaid(bill: Bill, accountId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            addTransaction(
                name = "Bill: ${bill.name}",
                description = bill.description,
                amount = bill.amount,
                type = "expense",
                category = bill.category,
                accountId = accountId,
                date = System.currentTimeMillis().toString()
            )
            if (!bill.isRecurring) {
                db.billDao().updateBill(bill.copy(isActive = false))
            }
        }
    }

    // 🔄 RECURRING TRANSACTIONS
    fun addRecurringTransaction(name: String, amount: Double, type: String, category: String, accountId: String, frequency: String, dayOfMonth: Int, dayOfWeek: Int, startDate: String, note: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            val rt = RecurringTransaction(UUID.randomUUID().toString(), name, amount, type, category, accountId, frequency, dayOfMonth, dayOfWeek, startDate, "", true, note)
            db.recurringTransactionDao().insert(rt)
        }
    }

    fun updateRecurringTransaction(rt: RecurringTransaction) {
        viewModelScope.launch(Dispatchers.IO) { db.recurringTransactionDao().update(rt) }
    }

    fun deleteRecurringTransaction(rt: RecurringTransaction) {
        viewModelScope.launch(Dispatchers.IO) { db.recurringTransactionDao().delete(rt) }
    }

    fun executeRecurringNow(rt: RecurringTransaction) {
        viewModelScope.launch(Dispatchers.IO) {
            addTransaction(
                name = rt.name,
                description = rt.note.ifEmpty { "Manual execution of recurring transaction" },
                amount = rt.amount,
                type = rt.type,
                category = rt.category,
                accountId = rt.accountId,
                date = System.currentTimeMillis().toString()
            )
            db.recurringTransactionDao().update(rt.copy(lastExecuted = System.currentTimeMillis().toString()))
        }
    }

    // 🎯 SAVINGS GOAL CELEBRATION EVENT
    fun addSavingsGoal(name: String, emoji: String, targetAmount: Double, currentAmount: Double, deadline: String, linkedAccountId: String, note: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val goal = SavingsGoal(UUID.randomUUID().toString(), name, emoji, targetAmount, currentAmount, deadline, linkedAccountId, note, false, System.currentTimeMillis().toString())
            db.savingsGoalDao().insert(goal)
        }
    }

    fun updateSavingsGoal(goal: SavingsGoal) {
        viewModelScope.launch(Dispatchers.IO) { db.savingsGoalDao().update(goal) }
    }

    fun deleteSavingsGoal(goal: SavingsGoal) {
        viewModelScope.launch(Dispatchers.IO) { db.savingsGoalDao().delete(goal) }
    }

    fun addMoneyToGoal(goal: SavingsGoal, amount: Double, deductFromAccountId: String?, addTransaction: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val newAmount = goal.currentAmount + amount
            val isCompleted = newAmount >= goal.targetAmount
            val updatedGoal = goal.copy(currentAmount = newAmount, isCompleted = isCompleted)
            
            db.savingsGoalDao().update(updatedGoal)
            
            if (addTransaction && deductFromAccountId != null) {
                addTransaction(
                    name = "Savings — ${goal.name}",
                    description = "Goal contribution",
                    amount = amount,
                    type = "expense",
                    category = "Savings",
                    accountId = deductFromAccountId,
                    date = System.currentTimeMillis().toString(),
                    linkedGoalId = goal.id
                )
            }

            if (isCompleted && !goal.isCompleted) {
                _goalAchievedEvent.emit(updatedGoal)
            }
        }
    }

    // 🤝 DEBT TRACKER
    fun addDebt(personName: String, amount: Double, type: String, date: String, dueDate: String, description: String, accountId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val debt = Debt(UUID.randomUUID().toString(), personName, amount, type, date, dueDate, description, accountId, false, "", false, 0.0, "simple", "monthly", "none", amount, 0.0, amount, "")
            db.debtDao().insertDebt(debt)
        }
    }
    
    fun addDebtExtended(personName: String, amount: Double, type: String, date: String, dueDate: String, description: String, accountId: String, isBank: Boolean, interestRate: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val debt = Debt(UUID.randomUUID().toString(), personName, amount, type, date, dueDate, description, accountId, false, "", isBank, interestRate, principalAmount = amount, remainingAmount = amount)
            db.debtDao().insertDebt(debt)
        }
    }

    fun addDebtProfessional(name: String, amt: Double, type: String, desc: String, accId: String, isBank: Boolean, interest: Double, intType: String, compFreq: String, repayFreq: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val debt = Debt(
                id = UUID.randomUUID().toString(),
                personName = name,
                amount = amt,
                type = type,
                date = System.currentTimeMillis().toString(),
                dueDate = "",
                description = desc,
                accountId = accId,
                isSettled = false,
                settledDate = "",
                isBank = isBank,
                interestRate = interest,
                interestType = intType,
                compoundingFrequency = compFreq,
                repaymentFrequency = repayFreq,
                principalAmount = amt,
                remainingAmount = amt
            )
            db.debtDao().insertDebt(debt)
        }
    }

    fun updateDebt(debt: Debt) {
        viewModelScope.launch(Dispatchers.IO) { db.debtDao().updateDebt(debt) }
    }

    fun deleteDebt(debt: Debt) {
        viewModelScope.launch(Dispatchers.IO) { db.debtDao().deleteDebt(debt) }
    }

    fun addDebtPayment(debt: Debt, amount: Double, accountId: String, note: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val newPaidAmount = debt.paidAmount + amount
            val newRemainingAmount = (debt.remainingAmount - amount).coerceAtLeast(0.0)
            val isFullyPaid = newRemainingAmount <= 0
            
            val updatedDebt = debt.copy(
                paidAmount = newPaidAmount,
                remainingAmount = newRemainingAmount,
                isSettled = if (isFullyPaid) true else debt.isSettled,
                settledDate = if (isFullyPaid) System.currentTimeMillis().toString() else debt.settledDate,
                notes = if (note.isNotEmpty()) "${debt.notes}\n$note".trim() else debt.notes
            )
            
            db.debtDao().updateDebt(updatedDebt)
            
            val txType = if (debt.type == "lent") "income" else "expense"
            val txName = if (debt.type == "lent") "Debt Payment: ${debt.personName}" else "Debt Payment to: ${debt.personName}"
            
            addTransaction(
                name = txName,
                description = "Payment for debt ID: ${debt.id}. $note",
                amount = amount,
                type = txType,
                category = "Debt",
                accountId = accountId,
                date = System.currentTimeMillis().toString(),
                debtId = debt.id
            )
        }
    }

    fun settleDebt(debt: Debt, addTransaction: Boolean, accountId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updatedDebt = debt.copy(
                isSettled = true,
                settledDate = System.currentTimeMillis().toString(),
                remainingAmount = 0.0,
                paidAmount = debt.amount // Mark full principal as paid
            )
            db.debtDao().updateDebt(updatedDebt)

            if (addTransaction) {
                val txType = if (debt.type == "lent") "income" else "expense"
                val txName = if (debt.type == "lent") "Debt Settled: ${debt.personName}" else "Debt Paid: ${debt.personName}"
                
                addTransaction(
                    name = txName,
                    description = "Full settlement for debt: ${debt.personName}",
                    amount = debt.remainingAmount, // Settle the current remaining balance
                    type = txType,
                    category = "Debt",
                    accountId = accountId,
                    date = System.currentTimeMillis().toString(),
                    debtId = debt.id
                )
            }
        }
    }
    
    private fun calculateProfessionalDebtTotal(debt: Debt): Double {
        if (debt.interestRate <= 0) return debt.amount
        
        val startDate = debt.date.toLongOrNull() ?: System.currentTimeMillis()
        val days = java.util.concurrent.TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - startDate).coerceAtLeast(0)
        val years = days.toDouble() / 365.0
        
        return if (debt.interestType == "simple") {
            debt.amount * (1 + (debt.interestRate / 100.0) * years)
        } else {
            val n = when (debt.compoundingFrequency) {
                "monthly" -> 12.0
                "quarterly" -> 4.0
                "annually" -> 1.0
                else -> 12.0
            }
            debt.amount * (1 + (debt.interestRate / 100.0) / n).pow(n * years)
        }
    }

    // 🏦 LOANS
    fun addLoan(name: String, bank: String, total: Double, remaining: Double, emi: Double, rate: Double, start: String, end: String, day: Int, type: String, accId: String, note: String, reminder: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val loan = Loan(UUID.randomUUID().toString(), name, bank, total, remaining, emi, rate, start, end, day, type, accId, true, note)
            db.loanDao().insert(loan)
        }
    }

    fun updateLoan(loan: Loan) {
        viewModelScope.launch(Dispatchers.IO) { db.loanDao().update(loan) }
    }

    fun deleteLoan(loan: Loan) {
        viewModelScope.launch(Dispatchers.IO) { db.loanDao().delete(loan) }
    }

    fun recordLoanPayment(loan: Loan, amount: Double, accountId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            addTransaction(
                name = "Loan EMI: ${loan.name}",
                description = "Repayment for ${loan.bankName}",
                amount = amount,
                type = "expense",
                category = "Debt",
                accountId = accountId,
                date = System.currentTimeMillis().toString(),
                loanId = loan.id
            )
            val newRemaining = (loan.remainingAmount - amount).coerceAtLeast(0.0)
            db.loanDao().update(loan.copy(remainingAmount = newRemaining, isActive = newRemaining > 0))
        }
    }

    // --- END PLANNING METHODS ---

    // 📤 BACKUP DATA
    fun backupData(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val data = getBackupData()
                context.contentResolver.openOutputStream(uri)?.use { 
                    exportToStream(it, data)
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    suspend fun getBackupData(): String {
        return withContext(Dispatchers.IO) {
            val accList = accounts.first()
            val txList = transactions.first()
            val catList = categories.first()
            val budList = budgets.first()

            val backupJson = JSONObject().apply {
                put("profile", JSONObject().apply {
                    put("name", _userName.value)
                    put("photo", _userPhoto.value)
                })
                put("accounts", JSONArray().apply {
                    accList.forEach { acc ->
                        put(JSONObject().apply {
                            put("id", acc.id); put("name", acc.name); put("type", acc.type)
                            put("balance", acc.balance); put("icon", acc.icon); put("color", acc.color)
                            put("category", acc.category); put("accountNumber", acc.accountNumber ?: "")
                            put("creditLimit", acc.creditLimit ?: 0.0)
                            put("billingDate", acc.billingDate ?: 0)
                            put("dueDate", acc.dueDate ?: 0)
                        })
                    }
                })
                put("transactions", JSONArray().apply {
                    txList.forEach { tx ->
                        put(JSONObject().apply {
                            put("id", tx.id); put("name", tx.name); put("description", tx.description); put("amount", tx.amount)
                            put("type", tx.type); put("category", tx.category)
                            put("accountId", tx.accountId); put("date", tx.date)
                        })
                    }
                })
                put("categories", JSONArray().apply {
                    catList.forEach { cat ->
                        put(JSONObject().apply {
                            put("id", cat.id); put("name", cat.name); put("icon", cat.icon); put("type", cat.type); put("color", cat.color)
                        })
                    }
                })
                put("budgets", JSONArray().apply {
                    budList.forEach { bud ->
                        put(JSONObject().apply {
                            put("id", bud.id); put("category", bud.category); put("limit", bud.limit)
                        })
                    }
                })
            }
            backupJson.toString(4)
        }
    }

    fun exportToStream(outputStream: OutputStream?, data: String) {
        outputStream?.use { it.write(data.toByteArray()) }
    }

    fun restoreData(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val jsonString = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (jsonString != null) {
                    val json = JSONObject(jsonString)
                    json.optJSONObject("profile")?.let { p ->
                        withContext(Dispatchers.Main) {
                            updateProfile(p.optString("name", "User"), p.optString("photo", ""))
                        }
                    }
                    val accArray = json.optJSONArray("accounts") ?: JSONArray()
                    for (i in 0 until accArray.length()) {
                        val obj = accArray.getJSONObject(i)
                        db.accountDao().insert(Account(
                            id = obj.getString("id"), name = obj.getString("name"),
                            type = obj.getString("type"), balance = obj.getDouble("balance"),
                            icon = obj.getString("icon"), color = obj.optString("color", "#6B7335"),
                            category = obj.optString("category", "Bank Account"),
                            accountNumber = obj.optString("accountNumber").takeIf { it.isNotEmpty() },
                            creditLimit = if (obj.has("creditLimit")) obj.getDouble("creditLimit") else null,
                            billingDate = if (obj.has("billingDate")) obj.getInt("billingDate") else null,
                            dueDate = if (obj.has("dueDate")) obj.getInt("dueDate") else null
                        ))
                    }
                    val txArray = json.optJSONArray("transactions") ?: JSONArray()
                    for (i in 0 until txArray.length()) {
                        val obj = txArray.getJSONObject(i)
                        db.transactionDao().insert(VaultTransaction(
                            id = obj.getString("id"), name = obj.getString("name"),
                            description = obj.optString("description", ""),
                            amount = obj.getDouble("amount"), type = obj.getString("type"),
                            category = obj.getString("category"), accountId = obj.getString("accountId"),
                            date = obj.getString("date")
                        ))
                    }
                    val catArray = json.optJSONArray("categories") ?: JSONArray()
                    for (i in 0 until catArray.length()) {
                        val obj = catArray.getJSONObject(i)
                        db.categoryDao().insert(Category(
                            id = obj.getString("id"), name = obj.getString("name"),
                            icon = obj.getString("icon"), type = obj.getString("type"),
                            color = obj.optString("color", "#757575")
                        ))
                    }
                    val budArray = json.optJSONArray("budgets") ?: JSONArray()
                    for (i in 0 until budArray.length()) {
                        val obj = budArray.getJSONObject(i)
                        db.budgetDao().insert(Budget(
                            id = obj.getString("id"), category = obj.getString("category"),
                            limit = obj.getDouble("limit")
                        ))
                    }
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    fun exportToCsv(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val txList = transactions.first()
                val accList = accounts.first()
                val csvContent = StringBuilder()
                csvContent.append("Date,Title,Description,Amount,Type,Category,Account\n")
                txList.forEach { tx ->
                    val accName = accList.find { it.id == tx.accountId }?.name ?: "Unknown"
                    csvContent.append("${tx.date},${tx.name},${tx.description},${tx.amount},${tx.type},${tx.category},$accName\n")
                }
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(csvContent.toString().toByteArray())
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    fun clearAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            db.clearAllTables()
            prefs.edit().clear().apply()
            withContext(Dispatchers.Main) {
                _userName.value = "User"
                _userPhoto.value = ""
                _currencySymbol.value = "₹"
                _isDarkMode.value = true
                _accentColor.value = LimeGreen
                _isBalanceVisible.value = true
                _isBiometricEnabled.value = false
            }
            db.categoryDao().insert(Category("1", "Food", "🍔", "expense", String.format("#%06X", (0xFFFFFF and EmeraldGreen.toArgb()))))
            db.categoryDao().insert(Category("2", "Travel", "🚗", "expense", String.format("#%06X", (0xFFFFFF and SkyBlue.toArgb()))))
            db.categoryDao().insert(Category("3", "Shopping", "🛍️", "expense", String.format("#%06X", (0xFFFFFF and GoldenYellow.toArgb()))))
            db.categoryDao().insert(Category("4", "Bills", "📄", "expense", String.format("#%06X", (0xFFFFFF and ElectricViolet.toArgb()))))
            db.categoryDao().insert(Category("5", "Salary", "💰", "income", String.format("#%06X", (0xFFFFFF and LimeGreen.toArgb()))))
            db.categoryDao().insert(Category("6", "Freelance", "💻", "income", String.format("#%06X", (0xFFFFFF and Teal.toArgb()))))
        }
    }
}
