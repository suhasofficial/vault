package com.suhasofficially.vault.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.*
import androidx.work.*
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.AppDatabase
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.data.model.Currency
import com.suhasofficially.vault.ui.BudgetSnapshot
import com.suhasofficially.vault.ui.LedgerDate
import com.suhasofficially.vault.ui.LedgerIndex
import com.suhasofficially.vault.ui.transactionLocalDate
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.worker.DailyReminderWorker
import com.suhasofficially.vault.worker.ScheduledBackupWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.*
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.pow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class StatsDerivedData(
    val visibleTotal: Double,
    val outflow: Double,
    val inflow: Double,
    val netSaved: Double,
    val dailyAverage: Double,
    val monthSpend: Double,
    val safePerDay: Double,
    val weekdayAverage: Double,
    val weekendAverage: Double,
    val biggestDayAmount: Double,
    val biggestDayLabel: String,
    val noSpendDays: Int,
    val noSpendPercent: Double,
    val phaseAmounts: List<Double>,
    val topCategory: String,
    val topCategoryAmount: Double
)

/** Pure aggregation used by Stats; the caller supplies already period- and wallet-scoped data. */
fun deriveStats(
    periodTransactions: List<VaultTransaction>,
    visibleTransactions: List<VaultTransaction>,
    budgets: List<Budget>,
    monthlyBudget: Double,
    elapsedDays: Int,
    monthTransactions: List<VaultTransaction> = periodTransactions,
    periodStart: java.time.LocalDate,
    periodEnd: java.time.LocalDate,
    remainingDays: Int,
    dateOf: (VaultTransaction) -> java.time.LocalDate? = ::transactionLocalDate
): StatsDerivedData {
    val refundsTotal = periodTransactions.filter { it.refundOfTransactionId != null }.sumOf { it.amount }
    val outflow = (periodTransactions.filter { it.type.equals("expense", true) && !it.isPassThrough }.sumOf { it.amount } - refundsTotal).coerceAtLeast(0.0)
    val inflow = periodTransactions.filter { it.type.equals("income", true) && it.refundOfTransactionId == null && !it.isPassThrough }.sumOf { it.amount }
    val visibleTotal = visibleTransactions.sumOf { it.amount }
    val expensesByDay = periodTransactions.filter { it.type.equals("expense", true) }
        .groupBy(dateOf)
    val visibleByDay = visibleTransactions.groupBy(dateOf)
    val dailyValues = visibleByDay.values.map { txs -> txs.sumOf { it.amount } }
    val weekdays = visibleByDay.filterKeys { it?.dayOfWeek?.value in 1..5 }.values.flatten()
    val weekends = visibleByDay.filterKeys { it?.dayOfWeek?.value in 6..7 }.values.flatten()
    var weekdayCount = 0
    var weekendCount = 0
    var cursor = periodStart
    while (!cursor.isAfter(periodEnd)) {
        if (cursor.dayOfWeek.value <= 5) weekdayCount++ else weekendCount++
        cursor = cursor.plusDays(1)
    }
    val allIncome = monthTransactions.filter { it.type.equals("income", true) }.sumOf { it.amount }
    val allExpense = monthTransactions.filter { it.type.equals("expense", true) }.sumOf { it.amount }
    val categoryTotals = visibleTransactions.groupBy { it.category }.mapValues { (_, txs) -> txs.sumOf { it.amount } }
    val top = categoryTotals.maxByOrNull { it.value }
    val phases = MutableList(3) { 0.0 }
    visibleTransactions.forEach { tx ->
        val day = dateOf(tx)?.dayOfMonth ?: return@forEach
        val index = when { day <= 10 -> 0; day <= 20 -> 1; else -> 2 }
        phases[index] += tx.amount
    }
    val elapsed = elapsedDays.coerceAtLeast(1)
    val noSpend = (elapsed - expensesByDay.size).coerceAtLeast(0)
    val labelDate = visibleByDay.maxByOrNull { it.value.sumOf { tx -> tx.amount } }?.key
    return StatsDerivedData(
        visibleTotal = visibleTotal,
        outflow = outflow,
        inflow = inflow,
        netSaved = inflow - outflow,
        dailyAverage = visibleTotal / elapsed,
        monthSpend = allExpense,
        safePerDay = (monthlyBudget - allExpense).coerceAtLeast(0.0) / remainingDays.coerceAtLeast(1),
        weekdayAverage = if (weekdayCount == 0) 0.0 else weekdays.sumOf { it.amount } / weekdayCount,
        weekendAverage = if (weekendCount == 0) 0.0 else weekends.sumOf { it.amount } / weekendCount,
        biggestDayAmount = dailyValues.maxOrNull() ?: 0.0,
        biggestDayLabel = labelDate?.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM")) ?: "No data",
        noSpendDays = noSpend,
        noSpendPercent = noSpend * 100.0 / elapsed,
        phaseAmounts = phases,
        topCategory = top?.key.orEmpty(),
        topCategoryAmount = top?.value ?: 0.0
    )
}

internal fun canTransfer(fromId: String, toId: String): Boolean =
    fromId.isNotBlank() && toId.isNotBlank() && fromId != toId

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
    private val db = (application as VaultApplication).database

    // Share one Room observer across tabs. Writes, exports and initialization
    // read the DAO directly so they can never consume a cached or initial value.
    private val dataScope = viewModelScope + Dispatchers.Default
    private val whileVisible = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000)
    private fun <T> Flow<List<T>>.uiState() = stateIn(dataScope, whileVisible, emptyList())

    // 💼 ROOM DATA
    val accounts = db.accountDao().getAll().uiState()
    val transactions = db.transactionDao().getAll().uiState()
    val categories = db.categoryDao().getAll().uiState()
    val budgets = db.budgetDao().getAll().uiState()
    
    // NEW PLANNING DATA
    val bills = db.billDao().getAllBills().uiState()
    val recurringTransactions = db.recurringTransactionDao().getAll().uiState()
    val savingsGoals = db.savingsGoalDao().getAll().uiState()
    val debts = db.debtDao().getAllDebts().uiState()
    val loans = db.loanDao().getAll().uiState()

    val upcomingBills = db.billDao().getActiveBillsSorted().uiState()
    val upcomingRecurring = db.recurringTransactionDao().getActiveRecurringSorted().uiState()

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
    private val _selectedCurrency = MutableStateFlow(getSelectedCurrencyFromPrefs())
    val selectedCurrency = _selectedCurrency.asStateFlow()

    private val _currencySymbol = MutableStateFlow(_selectedCurrency.value.symbol)
    val currencySymbol = _currencySymbol.asStateFlow()

    private fun getSelectedCurrencyFromPrefs(): Currency {
        val json = prefs.getString("selected_currency", null)
        if (json != null) {
            try {
                val obj = JSONObject(json)
                return Currency(
                    obj.getString("code"),
                    obj.getString("name"),
                    obj.getString("symbol"),
                    obj.getString("flag")
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        val oldSymbol = prefs.getString("currency_symbol", "₹") ?: "₹"
        return CurrencyData.allCurrencies.find { it.symbol == oldSymbol } 
            ?: Currency("INR", "Indian Rupee", "₹", "🇮🇳")
    }

    fun setCurrency(currency: Currency) {
        _selectedCurrency.value = currency
        _currencySymbol.value = currency.symbol
        
        val json = JSONObject().apply {
            put("code", currency.code)
            put("name", currency.name)
            put("symbol", currency.symbol)
            put("flag", currency.flag)
        }.toString()
        
        prefs.edit()
            .putString("selected_currency", json)
            .putString("currency_symbol", currency.symbol)
            .apply()
    }

    // 🎨 THEME STATE
    private val _themeMode = MutableStateFlow(ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name))
    val themeMode = _themeMode.asStateFlow()

    private val _isDarkMode = MutableStateFlow(prefs.getBoolean("is_dark_mode", true))
    val isDarkMode = _isDarkMode.asStateFlow()

    private val _accentColor = MutableStateFlow(Color(prefs.getInt("accent_color", LimeGreen.toArgb())))
    val accentColor = _accentColor.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun updateEffectiveDarkMode(isDark: Boolean) {
        _isDarkMode.value = isDark
        // We only update the manual preference if not in SYSTEM mode
        if (_themeMode.value != ThemeMode.SYSTEM) {
            prefs.edit().putBoolean("is_dark_mode", isDark).apply()
        }
    }

    fun toggleTheme(isDark: Boolean) {
        setThemeMode(if (isDark) ThemeMode.DARK else ThemeMode.LIGHT)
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

    // 🔍 SEARCH VIEW STATE
    private val _searchViewMode = MutableStateFlow(prefs.getString("search_view_mode", "List") ?: "List")
    val searchViewMode = _searchViewMode.asStateFlow()

    fun setSearchViewMode(mode: String) {
        _searchViewMode.value = mode
        prefs.edit().putString("search_view_mode", mode).apply()
    }

    // 🔒 BIOMETRIC STATE
    private val _isBiometricEnabled = MutableStateFlow(prefs.getBoolean("is_biometric_enabled", false))
    val isBiometricEnabled = _isBiometricEnabled.asStateFlow()

    fun toggleBiometric(enabled: Boolean) {
        _isBiometricEnabled.value = enabled
        prefs.edit().putBoolean("is_biometric_enabled", enabled).apply()
    }

    // 💰 UNIFIED BUDGET STATE & CONFIGURATION
    private val _rawMonthlyBudget = MutableStateFlow(prefs.getFloat("monthly_budget", 0f).toDouble())
    val rawMonthlyBudget = _rawMonthlyBudget.asStateFlow()

    val monthlyBudget: StateFlow<Double> = combine(_rawMonthlyBudget, budgets) { explicitLimit, budgetList ->
        val catSum = budgetList.sumOf { it.limit }
        if (explicitLimit > 0.0) {
            maxOf(explicitLimit, catSum)
        } else if (catSum > 0.0) {
            catSum
        } else {
            0.0
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, prefs.getFloat("monthly_budget", 0f).toDouble())

    private val _budgetCycleStartDay = MutableStateFlow(prefs.getInt("budget_cycle_start_day", 1))
    val budgetCycleStartDay = _budgetCycleStartDay.asStateFlow()

    private val ledgerDate = MutableStateFlow(LedgerDate())

    fun refreshLedgerDate() {
        ledgerDate.value = LedgerDate()
    }

    internal val ledger = combine(transactions, ledgerDate, ::LedgerIndex)
        .stateIn(dataScope, whileVisible, LedgerIndex(emptyList(), ledgerDate.value))

    internal val budgetSnapshot = combine(
        ledger, budgets, rawMonthlyBudget, budgetCycleStartDay, upcomingBills
    ) { history, limits, monthly, startDay, activeBills ->
        BudgetSnapshot(history.transactions, limits, monthly, startDay, activeBills)
    }.stateIn(
        dataScope, whileVisible,
        BudgetSnapshot(emptyList(), emptyList(), rawMonthlyBudget.value, budgetCycleStartDay.value, emptyList())
    )

    private val _isWeeklyBudgetCustom = MutableStateFlow(prefs.getBoolean("is_weekly_budget_custom", false))
    val isWeeklyBudgetCustom = _isWeeklyBudgetCustom.asStateFlow()

    private val _customWeeklyBudget = MutableStateFlow(prefs.getFloat("custom_weekly_budget", 0f).toDouble())
    val customWeeklyBudget = _customWeeklyBudget.asStateFlow()

    private val _isDailyBudgetCustom = MutableStateFlow(prefs.getBoolean("is_daily_budget_custom", false))
    val isDailyBudgetCustom = _isDailyBudgetCustom.asStateFlow()

    private val _customDailyBudget = MutableStateFlow(prefs.getFloat("custom_daily_budget", 0f).toDouble())
    val customDailyBudget = _customDailyBudget.asStateFlow()

    fun setMonthlyBudget(limit: Double) {
        _rawMonthlyBudget.value = limit
        prefs.edit().putFloat("monthly_budget", limit.toFloat()).apply()
    }

    fun setBudgetCycleStartDay(day: Int) {
        val validDay = day.coerceIn(1, 28)
        _budgetCycleStartDay.value = validDay
        prefs.edit().putInt("budget_cycle_start_day", validDay).apply()
    }

    fun setWeeklyBudget(isCustom: Boolean, limit: Double) {
        _isWeeklyBudgetCustom.value = isCustom
        _customWeeklyBudget.value = limit
        prefs.edit().putBoolean("is_weekly_budget_custom", isCustom).putFloat("custom_weekly_budget", limit.toFloat()).apply()
    }

    fun setDailyBudget(isCustom: Boolean, limit: Double) {
        _isDailyBudgetCustom.value = isCustom
        _customDailyBudget.value = limit
        prefs.edit().putBoolean("is_daily_budget_custom", isCustom).putFloat("custom_daily_budget", limit.toFloat()).apply()
    }

    // 🔔 NOTIFICATION SETTINGS
    private val _isDailyReminderEnabled = MutableStateFlow(prefs.getBoolean("is_daily_reminder_enabled", true))
    val isDailyReminderEnabled = _isDailyReminderEnabled.asStateFlow()

    private val _reminderTime = MutableStateFlow(prefs.getString("reminder_time", "20:00") ?: "20:00")
    val reminderTime = _reminderTime.asStateFlow()

    private val _isBillReminderEnabled = MutableStateFlow(prefs.getBoolean("is_bill_reminder_enabled", true))
    val isBillReminderEnabled = _isBillReminderEnabled.asStateFlow()

    private val _defaultReminderOffset = MutableStateFlow(prefs.getInt("default_reminder_offset", 0))
    val defaultReminderOffset = _defaultReminderOffset.asStateFlow()

    private val _isNotificationSoundEnabled = MutableStateFlow(prefs.getBoolean("is_notification_sound_enabled", true))
    val isNotificationSoundEnabled = _isNotificationSoundEnabled.asStateFlow()

    private val _isNotificationVibrateEnabled = MutableStateFlow(prefs.getBoolean("is_notification_vibrate_enabled", true))
    val isNotificationVibrateEnabled = _isNotificationVibrateEnabled.asStateFlow()

    fun setDailyReminderEnabled(enabled: Boolean) {
        _isDailyReminderEnabled.value = enabled
        prefs.edit().putBoolean("is_daily_reminder_enabled", enabled).apply()
        scheduleDailyReminder()
    }

    fun setReminderTime(time: String) {
        _reminderTime.value = time
        prefs.edit().putString("reminder_time", time).apply()
        scheduleDailyReminder()
    }

    fun setBillReminderEnabled(enabled: Boolean) {
        _isBillReminderEnabled.value = enabled
        prefs.edit().putBoolean("is_bill_reminder_enabled", enabled).apply()
    }

    fun setDefaultReminderOffset(offset: Int) {
        _defaultReminderOffset.value = offset
        prefs.edit().putInt("default_reminder_offset", offset).apply()
    }

    fun setNotificationSoundEnabled(enabled: Boolean) {
        _isNotificationSoundEnabled.value = enabled
        prefs.edit().putBoolean("is_notification_sound_enabled", enabled).apply()
    }

    fun setNotificationVibrateEnabled(enabled: Boolean) {
        _isNotificationVibrateEnabled.value = enabled
        prefs.edit().putBoolean("is_notification_vibrate_enabled", enabled).apply()
    }

    private fun scheduleDailyReminder() {
        val isEnabled = _isDailyReminderEnabled.value
        val time = _reminderTime.value
        
        WorkManager.getInstance(getApplication()).cancelUniqueWork("DailyReminderWorker")
        
        if (!isEnabled) return

        val parts = time.split(":")
        val hour = parts[0].toInt()
        val minute = parts[1].toInt()

        val calendar = Calendar.getInstance()
        val now = calendar.timeInMillis
        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        calendar.set(Calendar.SECOND, 0)
        
        if (calendar.timeInMillis <= now) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }
        
        val initialDelay = calendar.timeInMillis - now

        val workRequest = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(getApplication()).enqueueUniquePeriodicWork(
            "DailyReminderWorker",
            ExistingPeriodicWorkPolicy.REPLACE,
            workRequest
        )
    }

    // ⚠️ BUDGET WARNING EVENT
    private val _budgetExceededEvent = MutableSharedFlow<String>()
    val budgetExceededEvent = _budgetExceededEvent.asSharedFlow()

    private val _transactionSavedEvent = MutableSharedFlow<VaultTransaction>(extraBufferCapacity = 1)
    val transactionSavedEvent = _transactionSavedEvent.asSharedFlow()

    // 🎉 SAVINGS GOAL CELEBRATION EVENT
    private val _goalAchievedEvent = MutableSharedFlow<SavingsGoal>()
    val goalAchievedEvent = _goalAchievedEvent.asSharedFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val list = db.categoryDao().getAll().first()
            if (list.isEmpty()) {
                db.categoryDao().insert(Category("1", "Food", "fastfood", "expense", "#FF5722"))
                db.categoryDao().insert(Category("2", "Travel", "car", "expense", "#2196F3"))
                db.categoryDao().insert(Category("3", "Shopping", "bag", "expense", "#9C27B0"))
                db.categoryDao().insert(Category("4", "Bills", "receipt", "expense", "#FF9800"))
                db.categoryDao().insert(Category("5", "Salary", "salary", "income", "#4CAF50"))
                db.categoryDao().insert(Category("6", "Freelance", "laptop", "income", "#00BCD4"))
                db.categoryDao().insert(Category("7", "Debt", "miscellaneous", "expense", "#607D8B"))
            }
            // Clean up any duplicate category budget entries in DB
            val allBudgets = db.budgetDao().getAll().first()
            val grouped = allBudgets.groupBy { it.category }
            for ((_, list) in grouped) {
                if (list.size > 1) {
                    val keep = list.maxByOrNull { it.limit } ?: list.first()
                    list.filter { it.id != keep.id }.forEach { db.budgetDao().delete(it) }
                }
            }
        }
        scheduleDailyReminder() // Initialize scheduling on startup
    }

    fun addCategory(name: String, icon: String, type: String, color: String = "#FE752F") {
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

    fun addAccount(name: String, type: String, balance: Double, icon: String, color: String, category: String, accountNumber: String?, creditLimit: Double? = null, billingDate: Int? = null, dueDate: Int? = null, cardNumber: String? = null, validThru: String? = null, cardNetwork: String? = null) {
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
                dueDate = dueDate,
                cardNumber = cardNumber,
                validThru = validThru,
                cardNetwork = cardNetwork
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
            val existing = db.budgetDao().getByCategory(category)
            if (existing != null) {
                db.budgetDao().insert(existing.copy(limit = limit))
            } else {
                db.budgetDao().insert(Budget(id = UUID.randomUUID().toString(), category = category, limit = limit))
            }
        }
    }

    fun deleteBudget(budget: Budget) {
        viewModelScope.launch(Dispatchers.IO) {
            db.budgetDao().delete(budget)
        }
    }


    fun addTransaction(name: String, description: String, amount: Double, type: String, category: String, accountId: String, date: String, linkedGoalId: String? = null, loanId: String? = null, debtId: String? = null, receiptImagePath: String? = null, id: String? = null) {
        val txId = id ?: UUID.randomUUID().toString()
        viewModelScope.launch(Dispatchers.IO) {
            var savedTransaction: VaultTransaction? = null
            if (type == "transfer") {
                val parts = accountId.split("->")
                if (parts.size == 2) {
                    val fromId = parts[0]
                    val toId = parts[1]
                    if (!canTransfer(fromId, toId)) return@launch
                    val fromAcc = db.accountDao().getById(fromId)
                    val toAcc = db.accountDao().getById(toId)
                    if (fromAcc != null && toAcc != null) {
                        val fromTx = VaultTransaction(id = UUID.randomUUID().toString(), name = "Transfer to ${toAcc.name}", description = description, amount = amount, type = "expense", category = "Transfer", accountId = fromId, date = date, receiptImagePath = receiptImagePath)
                        val toTx = VaultTransaction(id = UUID.randomUUID().toString(), name = "Transfer from ${fromAcc.name}", description = description, amount = amount, type = "income", category = "Transfer", accountId = toId, date = date, receiptImagePath = receiptImagePath)
                        db.transactionDao().insert(fromTx)
                        db.transactionDao().insert(toTx)
                        db.accountDao().update(fromAcc.copy(balance = fromAcc.balance - amount))
                        db.accountDao().update(toAcc.copy(balance = toAcc.balance + amount))
                        savedTransaction = fromTx
                    }
                }
            } else {
                val acc = db.accountDao().getById(accountId) ?: return@launch
                val tx = VaultTransaction(id = txId, name = name, description = description, amount = amount, type = type, category = category, accountId = accountId, date = date, linkedGoalId = linkedGoalId, loanId = loanId, debtId = debtId, receiptImagePath = receiptImagePath)
                db.transactionDao().insert(tx)
                savedTransaction = tx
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
                
                debtId?.let { debtIdVal ->
                    db.debtDao().getDebtById(debtIdVal)?.let { debt ->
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

                loanId?.let { loanIdVal ->
                    db.loanDao().getById(loanIdVal)?.let { loan ->
                        val newRemaining = (loan.remainingAmount - amount).coerceAtLeast(0.0)
                        db.loanDao().update(loan.copy(
                            remainingAmount = newRemaining,
                            isActive = newRemaining > 0
                        ))
                    }
                }
            }
            savedTransaction?.let { _transactionSavedEvent.emit(it) }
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

            tx.debtId?.let { debtId ->
                db.debtDao().getDebtById(debtId)?.let { debt ->
                    val newPaidAmount = (debt.paidAmount - tx.amount).coerceAtLeast(0.0)
                    val newRemainingAmount = debt.remainingAmount + tx.amount
                    db.debtDao().updateDebt(debt.copy(
                        paidAmount = newPaidAmount,
                        remainingAmount = newRemainingAmount,
                        isSettled = false,
                        settledDate = if (newRemainingAmount > 0) "" else debt.settledDate
                    ))
                }
            }

            tx.loanId?.let { loanId ->
                db.loanDao().getById(loanId)?.let { loan ->
                    val newRemaining = loan.remainingAmount + tx.amount
                    db.loanDao().update(loan.copy(
                        remainingAmount = newRemaining,
                        isActive = true
                    ))
                }
            }
        }
    }

    fun getTransactionsForDebt(debtId: String): Flow<List<VaultTransaction>> {
        return db.transactionDao().getByDebtId(debtId)
    }

    fun getRefundsForTransaction(transactionId: String): Flow<List<VaultTransaction>> {
        return db.transactionDao().getRefundsForTransaction(transactionId)
    }

    fun getOriginalTransaction(transactionId: String): Flow<VaultTransaction?> {
        return db.transactionDao().getByIdFlow(transactionId)
    }

    fun getDebtByTransactionId(transactionId: String): Flow<Debt?> {
        return db.debtDao().getDebtByTransactionId(transactionId)
    }

    fun updateTransactionReceipt(tx: VaultTransaction, newReceiptPath: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            val updatedTx = tx.copy(receiptImagePath = newReceiptPath)
            db.transactionDao().update(updatedTx)
        }
    }

    fun addRefundTransaction(
        originalTx: VaultTransaction,
        refundAmount: Double,
        targetAccountId: String,
        dateMillis: Long = System.currentTimeMillis(),
        note: String = ""
    ): VaultTransaction {
        val refundTx = VaultTransaction(
            id = UUID.randomUUID().toString(),
            name = "Refund: ${originalTx.name}",
            description = note.ifEmpty { "Refund for ${originalTx.name}" },
            amount = refundAmount,
            type = "income",
            category = originalTx.category,
            accountId = targetAccountId,
            date = dateMillis.toString(),
            refundOfTransactionId = originalTx.id
        )
        viewModelScope.launch(Dispatchers.IO) {
            val acc = db.accountDao().getById(targetAccountId) ?: return@launch
            db.transactionDao().insert(refundTx)
            db.accountDao().update(acc.copy(balance = acc.balance + refundAmount))
        }
        return refundTx
    }

    fun deleteRefundTransaction(refundTx: VaultTransaction) {
        deleteTransaction(refundTx)
    }

    fun createReimbursementDebt(
        tx: VaultTransaction,
        personName: String,
        amountOwed: Double,
        dueDateMillis: String = "",
        notes: String = ""
    ): Debt {
        val isExpense = tx.type == "expense"
        val debtType = if (isExpense) "lent" else "borrowed"
        val debt = Debt(
            id = UUID.randomUUID().toString(),
            personName = personName,
            amount = amountOwed,
            type = debtType,
            date = System.currentTimeMillis().toString(),
            dueDate = dueDateMillis,
            description = notes.ifEmpty { "Reimbursement for ${tx.name}" },
            accountId = tx.accountId,
            isSettled = false,
            settledDate = "",
            principalAmount = amountOwed,
            paidAmount = 0.0,
            remainingAmount = amountOwed,
            notes = notes,
            linkedTransactionId = tx.id
        )
        viewModelScope.launch(Dispatchers.IO) {
            db.debtDao().insertDebt(debt)
        }
        return debt
    }

    fun settleReimbursementDebt(
        debt: Debt,
        settleAmount: Double,
        targetAccountId: String,
        dateMillis: Long = System.currentTimeMillis()
    ): VaultTransaction {
        val isLent = debt.type == "lent"
        val txType = if (isLent) "income" else "expense"
        val txName = if (isLent) "Reimbursement from ${debt.personName}" else "Reimbursement to ${debt.personName}"
        val passThroughTx = VaultTransaction(
            id = UUID.randomUUID().toString(),
            name = txName,
            description = "Settlement for ${debt.personName}",
            amount = settleAmount,
            type = txType,
            category = "Others",
            accountId = targetAccountId,
            date = dateMillis.toString(),
            debtId = debt.id,
            isPassThrough = true
        )

        viewModelScope.launch(Dispatchers.IO) {
            val acc = db.accountDao().getById(targetAccountId)
            db.transactionDao().insert(passThroughTx)
            if (acc != null) {
                val newBalance = if (txType == "income") acc.balance + settleAmount else acc.balance - settleAmount
                db.accountDao().update(acc.copy(balance = newBalance))
            }

            val newPaidAmount = debt.paidAmount + settleAmount
            val newRemaining = (debt.remainingAmount - settleAmount).coerceAtLeast(0.0)
            val isSettled = newRemaining <= 0.0
            val updatedDebt = debt.copy(
                paidAmount = newPaidAmount,
                remainingAmount = newRemaining,
                isSettled = isSettled,
                settledDate = if (isSettled) dateMillis.toString() else debt.settledDate
            )
            db.debtDao().updateDebt(updatedDebt)
        }
        return passThroughTx
    }

    fun deleteReimbursementDebt(debt: Debt) {
        viewModelScope.launch(Dispatchers.IO) {
            db.debtDao().deleteDebt(debt)
        }
    }

    // 🔔 BILLS
    fun addBill(name: String, description: String, amount: Double, category: String, dayOfMonth: Int, time: String, isRecurring: Boolean, isActive: Boolean, reminderDaysBefore: Int = 0, billImagePath: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val bill = Bill(UUID.randomUUID().toString(), name, description, amount, category, dayOfMonth, time, isRecurring, isActive, "", reminderDaysBefore = reminderDaysBefore, billImagePath = billImagePath)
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
            val nowStr = System.currentTimeMillis().toString()
            addTransaction(
                name = "Bill: ${bill.name}",
                description = bill.description,
                amount = bill.amount,
                type = "expense",
                category = bill.category,
                accountId = accountId,
                date = nowStr,
                receiptImagePath = bill.billImagePath
            )
            val updatedBill = bill.copy(
                isPaid = true,
                lastPaidDate = nowStr,
                isActive = if (!bill.isRecurring) false else bill.isActive
            )
            db.billDao().updateBill(updatedBill)
        }
    }

    fun toggleBillPaidStatus(bill: Bill) {
        viewModelScope.launch(Dispatchers.IO) {
            val nowStr = System.currentTimeMillis().toString()
            val currentTxs = db.transactionDao().getAll().first()
            val isCurrentlyPaid = bill.isPaid || com.suhasofficially.vault.ui.isBillPaidForCurrentMonth(bill, currentTxs, _budgetCycleStartDay.value)
            val updatedBill = if (isCurrentlyPaid) {
                bill.copy(isPaid = false, lastPaidDate = "")
            } else {
                bill.copy(isPaid = true, lastPaidDate = nowStr)
            }
            db.billDao().updateBill(updatedBill)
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

    fun toggleRecurringTransaction(rt: RecurringTransaction) {
        viewModelScope.launch(Dispatchers.IO) {
            db.recurringTransactionDao().update(rt.copy(isActive = !rt.isActive))
        }
    }

    fun executeRecurringTransaction(rt: RecurringTransaction) {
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

    // 🎯 SAVINGS GOAL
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
    fun insertDebt(debt: Debt) {
        viewModelScope.launch(Dispatchers.IO) {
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
            if (addTransaction) {
                val txType = if (debt.type == "lent") "income" else "expense"
                val txName = if (debt.type == "lent") "Debt Settled: ${debt.personName}" else "Debt Paid: ${debt.personName}"
                
                addTransaction(
                    name = txName,
                    description = "Full settlement for debt: ${debt.personName}",
                    amount = debt.remainingAmount,
                    type = txType,
                    category = "Debt",
                    accountId = accountId,
                    date = System.currentTimeMillis().toString(),
                    debtId = debt.id
                )
            } else {
                val updatedDebt = debt.copy(
                    isSettled = true,
                    settledDate = System.currentTimeMillis().toString(),
                    remainingAmount = 0.0,
                    paidAmount = debt.amount
                )
                db.debtDao().updateDebt(updatedDebt)
            }
        }
    }

    // 🤝 DEBT TRACKER TOTAL CALCULATION
    fun calculateCurrentDebtTotal(debt: Debt): Double {
        return debt.remainingAmount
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
        }
    }

    // 📤 BACKUP DATA
    fun backupData(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val stream = requireNotNull(context.contentResolver.openOutputStream(uri))
                stream.use { writeZipBackupToStream(it, context) }
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Backup saved ✓", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Backup failed. Check the destination and available storage.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    suspend fun getBackupData(): String {
        return withContext(Dispatchers.IO) {
            val accList = db.accountDao().getAll().first()
            val txList = db.transactionDao().getAll().first()
            val catList = db.categoryDao().getAll().first()
            val budList = db.budgetDao().getAll().first()
            val billList = db.billDao().getAllBills().first()
            val rtList = db.recurringTransactionDao().getAll().first()
            val goalList = db.savingsGoalDao().getAll().first()
            val debtList = db.debtDao().getAllDebts().first()
            val loanList = db.loanDao().getAll().first()

            val backupJson = JSONObject().apply {
                put("vault_backup_version", 3) // Version 3 adds billImagePath
                
                put("profile", JSONObject().apply {
                    put("name", _userName.value)
                    put("photo", _userPhoto.value)
                })

                put("settings", JSONObject().apply {
                    put("currency_symbol", _currencySymbol.value)
                    put("is_dark_mode", _isDarkMode.value)
                    put("accent_color", _accentColor.value.toArgb())
                    put("is_balance_visible", _isBalanceVisible.value)
                    put("is_biometric_enabled", _isBiometricEnabled.value)
                    put("theme_mode", _themeMode.value.name)
                    put("search_view_mode", _searchViewMode.value)

                    val curr = _selectedCurrency.value
                    put("selected_currency", JSONObject().apply {
                        put("code", curr.code)
                        put("name", curr.name)
                        put("symbol", curr.symbol)
                        put("flag", curr.flag)
                    })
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
                            put("linkedGoalId", tx.linkedGoalId ?: JSONObject.NULL)
                            put("loanId", tx.loanId ?: JSONObject.NULL)
                            put("debtId", tx.debtId ?: JSONObject.NULL)
                            put("receiptImagePath", tx.receiptImagePath ?: JSONObject.NULL)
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

                put("bills", JSONArray().apply {
                    billList.forEach { bill ->
                        put(JSONObject().apply {
                            put("id", bill.id); put("name", bill.name); put("description", bill.description)
                            put("amount", bill.amount); put("category", bill.category); put("dayOfMonth", bill.dayOfMonth)
                            put("time", bill.time); put("isRecurring", bill.isRecurring); put("isActive", bill.isActive)
                            put("lastNotified", bill.lastNotified); put("isPaid", bill.isPaid); put("lastPaidDate", bill.lastPaidDate)
                            put("reminderDaysBefore", bill.reminderDaysBefore)
                            put("billImagePath", bill.billImagePath ?: JSONObject.NULL)
                        })
                    }
                })

                put("recurring_transactions", JSONArray().apply {
                    rtList.forEach { rt ->
                        put(JSONObject().apply {
                            put("id", rt.id); put("name", rt.name); put("amount", rt.amount)
                            put("type", rt.type); put("category", rt.category); put("accountId", rt.accountId)
                            put("frequency", rt.frequency); put("dayOfMonth", rt.dayOfMonth); put("dayOfWeek", rt.dayOfWeek)
                            put("startDate", rt.startDate); put("lastExecuted", rt.lastExecuted)
                            put("isActive", rt.isActive); put("note", rt.note)
                        })
                    }
                })

                put("savings_goals", JSONArray().apply {
                    goalList.forEach { goal ->
                        put(JSONObject().apply {
                            put("id", goal.id); put("name", goal.name); put("emoji", goal.emoji)
                            put("targetAmount", goal.targetAmount); put("currentAmount", goal.currentAmount)
                            put("deadline", goal.deadline); put("linkedAccountId", goal.linkedAccountId)
                            put("note", goal.note); put("isCompleted", goal.isCompleted); put("createdDate", goal.createdDate)
                        })
                    }
                })

                put("debts", JSONArray().apply {
                    debtList.forEach { debt ->
                        put(JSONObject().apply {
                            put("id", debt.id); put("personName", debt.personName); put("amount", debt.amount)
                            put("type", debt.type); put("date", debt.date); put("dueDate", debt.dueDate)
                            put("description", debt.description); put("accountId", debt.accountId)
                            put("isSettled", debt.isSettled); put("settledDate", debt.settledDate)
                            put("isBank", debt.isBank); put("principalAmount", debt.principalAmount)
                            put("paidAmount", debt.paidAmount); put("remainingAmount", debt.remainingAmount)
                            put("notes", debt.notes); put("phoneNumber", debt.phoneNumber ?: "")
                        })
                    }
                })

                put("loans", JSONArray().apply {
                    loanList.forEach { loan ->
                        put(JSONObject().apply {
                            put("id", loan.id); put("name", loan.name); put("bankName", loan.bankName)
                            put("totalAmount", loan.totalAmount); put("remainingAmount", loan.remainingAmount)
                            put("emiAmount", loan.emiAmount); put("interestRate", loan.interestRate)
                            put("startDate", loan.startDate); put("endDate", loan.endDate)
                            put("dayOfMonth", loan.dayOfMonth); put("type", loan.type)
                            put("accountId", loan.accountId); put("isActive", loan.isActive); put("note", loan.note)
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
                val inputStream = requireNotNull(context.contentResolver.openInputStream(uri)) { "Could not open this backup" }
                val zipIn = ZipInputStream(inputStream)
                var entry = zipIn.getNextEntry()
                var jsonString: String? = null
                val receiptsDir = File(context.filesDir, "receipts")
                if (!receiptsDir.exists()) receiptsDir.mkdirs()

                if (entry != null) {
                    // ZIP Backup
                    while (entry != null) {
                        if (entry.name == "backup_data.json") {
                            jsonString = zipIn.bufferedReader().readText()
                        } else if (entry.name.startsWith("receipts/")) {
                            val fileName = entry.name.substringAfterLast("/")
                            if (fileName.isNotEmpty()) {
                                val destFile = File(receiptsDir, fileName)
                                FileOutputStream(destFile).use { out ->
                                    zipIn.copyTo(out)
                                }
                            }
                        }
                        zipIn.closeEntry()
                        entry = zipIn.getNextEntry()
                    }
                } else {
                    // Legacy JSON Backup
                    inputStream.close()
                    jsonString = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }

                if (jsonString == null) error("Missing Vault backup data")
                run {
                    val json = JSONObject(jsonString)
                    val version = json.optInt("vault_backup_version", 1)

                    json.optJSONObject("profile")?.let { p ->
                        withContext(Dispatchers.Main) {
                            updateProfile(p.optString("name", "User"), p.optString("photo", ""))
                        }
                    }

                    json.optJSONObject("settings")?.let { s ->
                        withContext(Dispatchers.Main) {
                            _currencySymbol.value = s.optString("currency_symbol", "₹")
                            _isDarkMode.value = s.optBoolean("is_dark_mode", true)
                            _accentColor.value = Color(s.optInt("accent_color", LimeGreen.toArgb()))
                            _isBalanceVisible.value = s.optBoolean("is_balance_visible", true)
                            _isBiometricEnabled.value = s.optBoolean("is_biometric_enabled", false)
                            _searchViewMode.value = s.optString("search_view_mode", "List")
                            
                            val modeStr = s.optString("theme_mode", ThemeMode.SYSTEM.name)
                            _themeMode.value = ThemeMode.valueOf(modeStr)

                            s.optJSONObject("selected_currency")?.let { c ->
                                val curr = Currency(
                                    c.optString("code", "INR"),
                                    c.optString("name", "Indian Rupee"),
                                    c.optString("symbol", "₹"),
                                    c.optString("flag", "🇮🇳")
                                )
                                _selectedCurrency.value = curr
                                _currencySymbol.value = curr.symbol
                                prefs.edit().putString("selected_currency", c.toString()).apply()
                            }
                            
                            prefs.edit()
                                .putString("currency_symbol", _currencySymbol.value)
                                .putBoolean("is_dark_mode", _isDarkMode.value)
                                .putInt("accent_color", _accentColor.value.toArgb())
                                .putBoolean("is_balance_visible", _isBalanceVisible.value)
                                .putBoolean("is_biometric_enabled", _isBiometricEnabled.value)
                                .putString("theme_mode", _themeMode.value.name)
                                .putString("search_view_mode", _searchViewMode.value)
                                .apply()
                        }
                    }

                    val accArray = json.optJSONArray("accounts") ?: JSONArray()
                    for (i in 0 until accArray.length()) {
                        val obj = accArray.getJSONObject(i)
                        db.accountDao().insert(Account(
                            id = obj.optString("id"), name = obj.optString("name"),
                            type = obj.optString("type"), balance = obj.optDouble("balance", 0.0),
                            icon = obj.optString("icon"), color = obj.optString("color", "#6B7335"),
                            category = obj.optString("category", "Bank Account"),
                            accountNumber = obj.optString("accountNumber").takeIf { it.isNotEmpty() },
                            creditLimit = if (obj.has("creditLimit")) obj.optDouble("creditLimit") else null,
                            billingDate = if (obj.has("billingDate")) obj.optInt("billingDate") else null,
                            dueDate = if (obj.has("dueDate")) obj.optInt("dueDate") else null
                        ))
                    }

                    val txArray = json.optJSONArray("transactions") ?: JSONArray()
                    for (i in 0 until txArray.length()) {
                        val obj = txArray.getJSONObject(i)
                        val oldPath = obj.optString("receiptImagePath", null).takeIf { it != "null" }
                        val restoredPath = if (oldPath != null) {
                            File(receiptsDir, oldPath.substringAfterLast("/")).absolutePath
                        } else null

                        db.transactionDao().insert(VaultTransaction(
                            id = obj.optString("id"), name = obj.optString("name"),
                            description = obj.optString("description", ""),
                            amount = obj.optDouble("amount", 0.0), type = obj.optString("type"),
                            category = obj.optString("category"), accountId = obj.optString("accountId"),
                            date = obj.optString("date"),
                            linkedGoalId = obj.optString("linkedGoalId", null).takeIf { it != "null" },
                            loanId = obj.optString("loanId", null).takeIf { it != "null" },
                            debtId = obj.optString("debtId", null).takeIf { it != "null" },
                            receiptImagePath = restoredPath
                        ))
                    }

                    val catArray = json.optJSONArray("categories") ?: JSONArray()
                    for (i in 0 until catArray.length()) {
                        val obj = catArray.getJSONObject(i)
                        db.categoryDao().insert(Category(
                            id = obj.optString("id"), name = obj.optString("name"),
                            icon = obj.optString("icon"), type = obj.optString("type"),
                            color = obj.optString("color", "#757575")
                        ))
                    }

                    val budArray = json.optJSONArray("budgets") ?: JSONArray()
                    for (i in 0 until budArray.length()) {
                        val obj = budArray.getJSONObject(i)
                        db.budgetDao().insert(Budget(
                            id = obj.optString("id"), category = obj.optString("category"),
                            limit = obj.optDouble("limit", 0.0)
                        ))
                    }

                    if (version >= 2) {
                        json.optJSONArray("bills")?.let { arr ->
                            for (i in 0 until arr.length()) {
                                val o = arr.getJSONObject(i)
                                val oldBillPath = o.optString("billImagePath", null).takeIf { it != "null" }
                                val restoredBillPath = if (oldBillPath != null) {
                                    File(receiptsDir, oldBillPath.substringAfterLast("/")).absolutePath
                                } else null

                                db.billDao().insertBill(Bill(
                                    o.optString("id"), o.optString("name"), o.optString("description"),
                                    o.optDouble("amount"), o.optString("category"), o.optInt("dayOfMonth"),
                                    o.optString("time"), o.optBoolean("isRecurring"), o.optBoolean("isActive"),
                                    o.optString("lastNotified"), o.optBoolean("isPaid"), o.optString("lastPaidDate"),
                                    o.optInt("reminderDaysBefore", 0),
                                    billImagePath = restoredBillPath
                                ))
                            }
                        }

                        json.optJSONArray("recurring_transactions")?.let { arr ->
                            for (i in 0 until arr.length()) {
                                val o = arr.getJSONObject(i)
                                db.recurringTransactionDao().insert(RecurringTransaction(
                                    o.optString("id"), o.optString("name"), o.optDouble("amount"),
                                    o.optString("type"), o.optString("category"), o.optString("accountId"),
                                    o.optString("frequency"), o.optInt("dayOfMonth"), o.optInt("dayOfWeek"),
                                    o.optString("startDate"), o.optString("lastExecuted"),
                                    o.optBoolean("isActive"), o.optString("note")
                                ))
                            }
                        }

                        json.optJSONArray("savings_goals")?.let { arr ->
                            for (i in 0 until arr.length()) {
                                val o = arr.getJSONObject(i)
                                db.savingsGoalDao().insert(SavingsGoal(
                                    o.optString("id"), o.optString("name"), o.optString("emoji"),
                                    o.optDouble("targetAmount"), o.optDouble("currentAmount"),
                                    o.optString("deadline"), o.optString("linkedAccountId"),
                                    o.optString("note"), o.optBoolean("isCompleted"), o.optString("createdDate")
                                ))
                            }
                        }

                        json.optJSONArray("debts")?.let { arr ->
                            for (i in 0 until arr.length()) {
                                val o = arr.getJSONObject(i)
                                db.debtDao().insertDebt(Debt(
                                    o.optString("id"), o.optString("personName"), o.optDouble("amount"),
                                    o.optString("type"), o.optString("date"), o.optString("dueDate"),
                                    o.optString("description"), o.optString("accountId"),
                                    o.optBoolean("isSettled"), o.optString("settledDate"),
                                    o.optBoolean("isBank"), o.optString("phoneNumber"),
                                    o.optDouble("principalAmount"), o.optDouble("paidAmount"),
                                    o.optDouble("remainingAmount"), o.optString("notes")
                                ))
                            }
                        }

                        json.optJSONArray("loans")?.let { arr ->
                            for (i in 0 until arr.length()) {
                                val o = arr.getJSONObject(i)
                                db.loanDao().insert(Loan(
                                    o.optString("id"), o.optString("name"), o.optString("bankName"),
                                    o.optDouble("totalAmount"), o.optDouble("remainingAmount"),
                                    o.optDouble("emiAmount"), o.optDouble("interestRate"),
                                    o.optString("startDate"), o.optString("endDate"),
                                    o.optInt("dayOfMonth"), o.optString("type"),
                                    o.optString("accountId"), o.optBoolean("isActive"), o.optString("note")
                                ))
                            }
                        }
                    }

                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Data restored successfully ✓", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) { 
                e.printStackTrace() 
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Restore failed: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun writeZipBackupToStream(outputStream: OutputStream, context: Context): Long {
        var totalBytes = 0L
        val json = kotlinx.coroutines.runBlocking(Dispatchers.IO) { getBackupData() }
        ZipOutputStream(outputStream).use { zipOut ->
            // 1. Add JSON data
            zipOut.putNextEntry(ZipEntry("backup_data.json"))
            val bytes = json.toByteArray()
            zipOut.write(bytes)
            totalBytes += bytes.size.toLong()
            zipOut.closeEntry()

            // 2. Add Receipts/Documents folder
            val receiptsDir = File(context.filesDir, "receipts")
            if (receiptsDir.exists() && receiptsDir.isDirectory) {
                receiptsDir.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        zipOut.putNextEntry(ZipEntry("receipts/${file.name}"))
                        file.inputStream().use { input ->
                            val copied = input.copyTo(zipOut)
                            totalBytes += copied
                        }
                        zipOut.closeEntry()
                    }
                }
            }
        }
        return totalBytes
    }

    fun exportToCsv(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val txList = db.transactionDao().getAll().first()
                val accList = db.accountDao().getAll().first()
                val csvContent = StringBuilder()
                csvContent.append("# VAULT_APP_TRANSACTIONS_CSV_V1\n")
                csvContent.append("Date,Title,Description,Amount,Type,Category,Account\n")
                txList.forEach { tx ->
                    val accName = accList.find { it.id == tx.accountId }?.name ?: "Unknown"
                    val cleanTitle = tx.name.replace("\"", "\"\"")
                    val cleanDesc = tx.description.replace("\"", "\"\"")
                    val cleanCat = tx.category.replace("\"", "\"\"")
                    val cleanAcc = accName.replace("\"", "\"\"")
                    csvContent.append("\"${tx.date}\",\"$cleanTitle\",\"$cleanDesc\",${tx.amount},\"${tx.type}\",\"$cleanCat\",\"$cleanAcc\"\n")
                }
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(csvContent.toString().toByteArray())
                }
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "CSV exported ✓", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    fun importFromCsv(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream == null) {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Failed to open CSV file", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                val lines = inputStream.bufferedReader().readLines()
                inputStream.close()

                if (lines.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "CSV file is empty", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                // Strict validation: must start with Vault header signature
                val firstLine = lines.first().trim()
                if (!firstLine.startsWith("# VAULT_APP_TRANSACTIONS_CSV_V1") && !firstLine.startsWith("# Vault")) {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(
                            context,
                            "Import Failed: Only CSV files exported from Vault app can be imported.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                    return@launch
                }

                val dataLines = lines.filter { !it.startsWith("#") && it.isNotBlank() }
                if (dataLines.size <= 1) {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "No transaction records found in CSV", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val accList = db.accountDao().getAll().first()
                val defaultAccount = accList.firstOrNull()
                if (defaultAccount == null) {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Please create an account first before importing CSV", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val newTransactions = mutableListOf<VaultTransaction>()
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

                dataLines.drop(1).forEach { line ->
                    val tokens = parseCsvLine(line)
                    if (tokens.size >= 4) {
                        val dateStr = tokens[0]
                        val title = tokens[1]
                        val desc = if (tokens.size >= 3) tokens[2] else ""
                        val amountVal = (if (tokens.size >= 4) tokens[3] else "0").replace("[^0-9.]".toRegex(), "").toDoubleOrNull() ?: 0.0
                        val typeVal = if (tokens.size >= 5) tokens[4].lowercase() else "expense"
                        val catVal = if (tokens.size >= 6) tokens[5] else "General"
                        val accVal = if (tokens.size >= 7) tokens[6] else ""

                        val matchedAccount = accList.find { it.name.equals(accVal, ignoreCase = true) } ?: defaultAccount

                        val dateMillis = try {
                            sdf.parse(dateStr)?.time?.toString() ?: dateStr.toLongOrNull()?.toString() ?: System.currentTimeMillis().toString()
                        } catch (e: Exception) {
                            dateStr.toLongOrNull()?.toString() ?: System.currentTimeMillis().toString()
                        }

                        if (title.isNotBlank() && amountVal > 0) {
                            newTransactions.add(
                                VaultTransaction(
                                    id = UUID.randomUUID().toString(),
                                    name = title,
                                    description = desc,
                                    amount = amountVal,
                                    type = if (typeVal.contains("income")) "income" else if (typeVal.contains("transfer")) "transfer" else "expense",
                                    category = catVal.ifBlank { "General" },
                                    accountId = matchedAccount.id,
                                    date = dateMillis
                                )
                            )
                        }
                    }
                }

                if (newTransactions.isNotEmpty()) {
                    newTransactions.forEach { db.transactionDao().insert(it) }
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(
                            context,
                            "Successfully imported ${newTransactions.size} transactions from Vault CSV ✓",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "No valid transactions found in file", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Error importing CSV: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (i in 0 until line.length) {
            val c = line[i]
            if (c == '"') {
                inQuotes = !inQuotes
            } else if (c == ',' && !inQuotes) {
                result.add(sb.toString().trim())
                sb.clear()
            } else {
                sb.append(c)
            }
        }
        result.add(sb.toString().trim())
        return result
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
                _isDailyReminderEnabled.value = true
                _reminderTime.value = "20:00"
                _isBillReminderEnabled.value = true
                _defaultReminderOffset.value = 0
                _isNotificationSoundEnabled.value = true
                _isNotificationVibrateEnabled.value = true
                _themeMode.value = ThemeMode.SYSTEM
                _searchViewMode.value = "List"
            }
            db.categoryDao().insert(Category("1", "Food", "fastfood", "expense", "#FF5722"))
            db.categoryDao().insert(Category("2", "Travel", "car", "expense", "#2196F3"))
            db.categoryDao().insert(Category("3", "Shopping", "bag", "expense", "#9C27B0"))
            db.categoryDao().insert(Category("4", "Bills", "receipt", "expense", "#FF9800"))
            db.categoryDao().insert(Category("5", "Salary", "salary", "income", "#4CAF50"))
            db.categoryDao().insert(Category("6", "Freelance", "laptop", "income", "#00BCD4"))
        }
    }

    // 🕒 WORKMANAGER SCHEDULING
    fun scheduleBackup(frequency: String, hour: Int, minute: Int) {
        val intervalDays = when (frequency) {
            "Daily" -> 1L
            "Weekly" -> 7L
            "Monthly" -> 30L
            else -> 1L
        }

        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true)
            .build()

        // Calculate initial delay to run at specific time
        val calendar = Calendar.getInstance()
        val now = calendar.timeInMillis
        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        calendar.set(Calendar.SECOND, 0)
        if (calendar.timeInMillis <= now) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }
        val initialDelay = calendar.timeInMillis - now

        val workRequest = PeriodicWorkRequestBuilder<ScheduledBackupWorker>(intervalDays, TimeUnit.DAYS)
            .setConstraints(constraints)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(getApplication()).enqueueUniquePeriodicWork(
            "ScheduledBackupWorker",
            ExistingPeriodicWorkPolicy.REPLACE,
            workRequest
        )
    }

    fun cancelBackup() {
        WorkManager.getInstance(getApplication()).cancelUniqueWork("ScheduledBackupWorker")
    }
}
