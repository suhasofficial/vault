package com.suhasofficially.vault.viewmodel

import com.suhasofficially.vault.R as VaultRes
import androidx.room.withTransaction
import com.suhasofficially.vault.worker.backupResult
import com.suhasofficially.vault.data.LedgerWriter
import com.suhasofficially.vault.data.AccountImpact
import com.suhasofficially.vault.data.AccountRetirement
import com.suhasofficially.vault.data.VerifiedRecovery
import kotlinx.coroutines.flow.map
import com.suhasofficially.vault.R
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.*
import androidx.work.*
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.utils.OnboardingManager
import com.suhasofficially.vault.utils.ProfilePhotos
import com.suhasofficially.vault.data.AppDatabase
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.data.model.Currency
import com.suhasofficially.vault.ui.BudgetSnapshot
import com.suhasofficially.vault.ui.cashBook
import kotlinx.coroutines.flow.flowOn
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.distinctUntilChanged
import com.suhasofficially.vault.ui.BudgetPeriod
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

internal enum class SetupRestore { READY, WORKING, FAILED, COMPLETE }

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
    val dailyValues = visibleByDay.mapValues { (_, txs) -> txs.sumOf { it.amount } }
    val weekdays = visibleByDay.filterKeys { it?.dayOfWeek?.value in 1..5 }.values.flatten()
    val weekends = visibleByDay.filterKeys { it?.dayOfWeek?.value in 6..7 }.values.flatten()
    var weekdayCount = 0
    var weekendCount = 0
    var cursor = periodStart
    while (!cursor.isAfter(periodEnd)) {
        if (cursor.dayOfWeek.value <= 5) weekdayCount++ else weekendCount++
        cursor = cursor.plusDays(1)
    }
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
    val largestDay = dailyValues.maxByOrNull { it.value }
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
        biggestDayAmount = largestDay?.value ?: 0.0,
        biggestDayLabel = largestDay?.key?.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM")) ?: "No data",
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

    // Share real Room emissions before adding the empty placeholders used by Compose.
    // A successful query with zero rows is a valid result on a fresh installation.
    private fun <T> Flow<List<T>>.homeRows() =
        distinctUntilChanged().shareIn(dataScope, whileVisible, replay = 1)

    // Distinguish a genuinely empty wallet list from its initial placeholder.
    private val accountsLoaded = CompletableDeferred<Unit>()
    private fun <T> Flow<List<T>>.uiState(loaded: CompletableDeferred<Unit>) =
        onEach { loaded.complete(Unit) }.uiState()

    // 💼 ROOM DATA
    // Reports, history, and net worth keep all accounts. Entry pickers use activeAccounts.
    val accounts = db.accountDao().getAll().uiState(accountsLoaded)
    val activeAccounts by lazy { accounts.map { list -> list.filterNot { it.isArchived } }.uiState() }
    // Observe only when the user opens or enables the payday estimate.
    internal val cashBook by lazy {
        db.invalidationTracker.createFlow("Account","transactions","bills","loans","debts","recurring_transactions")
            .map { db.cashBook() }.flowOn(Dispatchers.IO)
    }
    private val retirement = AccountRetirement(db)
    private val transactionRows = db.transactionDao().getAll().homeRows()
    val transactions = transactionRows.uiState()
    val templates by lazy { db.templateDao().getAll().uiState() }
    suspend fun saveTemplate(template: TransactionTemplate) = db.withTransaction {
        val valid = template.validated()
        for (id in listOf(valid.accountId, valid.destinationId).filter { it.isNotBlank() }) {
            require(db.accountDao().getById(id)?.isArchived == false)
        }
        db.templateDao().save(valid)
    }
    suspend fun deleteTemplate(template: TransactionTemplate) = db.templateDao().delete(template)

    val categories = db.categoryDao().getAll().uiState()
    private val budgetRows = db.budgetDao().getAll().homeRows()
    val budgets = budgetRows.uiState()
    
    // NEW PLANNING DATA
    private val billRows = db.billDao().getAllBills().homeRows()
    val bills = billRows.uiState()
    val recurringTransactions by lazy { db.recurringTransactionDao().getAll().uiState() }
    val savingsGoals by lazy { db.savingsGoalDao().getAll().uiState() }
    val debts by lazy { db.debtDao().getAllDebts().uiState() }
    val loans by lazy { db.loanDao().getAll().uiState() }

    val upcomingBills by lazy { db.billDao().getActiveBillsSorted().uiState() }
    val upcomingRecurring = db.recurringTransactionDao().getActiveRecurringSorted().uiState()

    // 👤 USER PROFILE
    private val _userName = MutableStateFlow(prefs.getString("user_name", "User") ?: "User")
    val userName = _userName.asStateFlow()

    private val _userPhoto = MutableStateFlow(prefs.getString("user_photo", "") ?: "")
    val userPhoto = _userPhoto.asStateFlow()

    private val _setupRestore = MutableStateFlow(SetupRestore.READY)
    internal val setupRestore = _setupRestore.asStateFlow()
    private var savingProfile = false

    fun updateProfile(name: String, photoUri: String, onSaved: () -> Unit = {}) {
        if (savingProfile) return
        savingProfile = true
        viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                val photo = if (photoUri.isBlank() || photoUri == _userPhoto.value) photoUri
                else withContext(Dispatchers.IO) { ProfilePhotos.copySelection(context, Uri.parse(photoUri)) }
                commitProfile(name, photo)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, R.string.avatar_unavailable, android.widget.Toast.LENGTH_LONG).show()
                return@launch
            } finally {
                savingProfile = false
            }
            onSaved()
        }
    }

    private fun commitProfile(name: String, photo: String) {
        val old = _userPhoto.value
        prefs.edit().putString("user_name", name).putString("user_photo", photo).apply()
        _userName.value = name
        _userPhoto.value = photo
        if (old.isNotEmpty() && old != photo) viewModelScope.launch(Dispatchers.IO) {
            ProfilePhotos.discard(getApplication(), old)
        }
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
        if (_isBalanceVisible.value) getApplication<VaultApplication>().desktop.stop()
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
    }.stateIn(dataScope, SharingStarted.Eagerly, _rawMonthlyBudget.value)

    private val _budgetCycleStartDay = MutableStateFlow(prefs.getInt("budget_cycle_start_day", 1))
    val budgetCycleStartDay = _budgetCycleStartDay.asStateFlow()

    private val ledgerDate = MutableStateFlow(LedgerDate())

    fun refreshLedgerDate() {
        ledgerDate.value = LedgerDate()
    }

    private val initialLedger = LedgerIndex(emptyList(), ledgerDate.value)
    internal fun isLedgerLoaded(history: LedgerIndex) = history !== initialLedger
    internal val ledger = combine(transactionRows, ledgerDate, ::LedgerIndex)
        .stateIn(dataScope, whileVisible, initialLedger)

    private val initialBudget = BudgetSnapshot(
        emptyList(), emptyList(), rawMonthlyBudget.value, budgetCycleStartDay.value, emptyList()
    )
    // Changing a limit or a bill must not reparse the whole transaction history.
    private val period = combine(ledger.filter(::isLedgerLoaded), budgetCycleStartDay) { history, day ->
        BudgetPeriod(history, day)
    }
    internal val budgetSnapshot = combine(period, budgetRows, rawMonthlyBudget, billRows) {
        cycle, limits, monthly, allBills -> BudgetSnapshot(cycle, limits, monthly, allBills)
    }.stateIn(dataScope, whileVisible, initialBudget)

    // Subscribe to the existing shared Room flows before the first Compose
    // layout. Normal screen collectors take over within the sharing grace period.
    internal suspend fun primeHome() = coroutineScope {
        val warm = listOf(accounts.launchIn(this), categories.launchIn(this), upcomingRecurring.launchIn(this))
        try {
            awaitHomeData()
        } finally {
            warm.forEach { it.cancel() }
        }
    }

    internal suspend fun awaitHomeData() {
        budgetSnapshot.first { it !== initialBudget }
        accountsLoaded.await()
        // Category art and upcoming rows can appear independently after the first balance.
    }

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

    private fun scheduleDailyReminder(replace: Boolean = true) =
        com.suhasofficially.vault.worker.scheduleDaily(getApplication(), replace)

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
            val categories = db.categoryDao()
            if (!categories.hasCategories()) db.withTransaction {
                // A restore or another ViewModel may have populated the table while we waited.
                if (!categories.hasCategories()) categories.insertDefaults(listOf(
                    Category("1", "Food", "fastfood", "expense", "#FF5722"),
                    Category("2", "Travel", "car", "expense", "#2196F3"),
                    Category("3", "Shopping", "bag", "expense", "#9C27B0"),
                    Category("4", "Bills", "receipt", "expense", "#FF9800"),
                    Category("5", "Salary", "salary", "income", "#4CAF50"),
                    Category("6", "Freelance", "laptop", "income", "#00BCD4"),
                    Category("7", "Debt", "miscellaneous", "expense", "#607D8B")
                ))
            }
            val grouped = db.budgetDao().duplicateCategories().groupBy { it.category }
            for ((_, list) in grouped) {
                if (list.size > 1) {
                    val keep = list.maxByOrNull { it.limit } ?: list.first()
                    list.filter { it.id != keep.id }.forEach { db.budgetDao().delete(it) }
                }
            }
        }
        writeLedger { purgeBin(System.currentTimeMillis() - BIN_LIFETIME) }
        viewModelScope.launch(Dispatchers.IO) { scheduleDailyReminder(false) }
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

    suspend fun addAccount(name: String, type: String, balance: Double, icon: String, color: String, category: String, accountNumber: String?, creditLimit: Double? = null, billingDate: Int? = null, dueDate: Int? = null, cardNumber: String? = null, validThru: String? = null, cardNetwork: String? = null): String {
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
        return account.id
    }

    suspend fun createCategory(category: Category): String {
        db.categoryDao().insert(category)
        return category.id
    }

    fun updateAccount(account: Account, originalBalance: Double = account.balance) = writeLedger {
        saveAccountEdit(account, originalBalance)
    }

    internal suspend fun saveAccountEdit(account: Account, originalBalance: Double) = db.withTransaction {
        val current = requireNotNull(db.accountDao().getById(account.id))
        require(!current.isArchived && !account.isArchived)
        require(current.balance == originalBalance || account.balance == originalBalance)
        db.accountDao().update(account.copy(balance = if (account.balance == originalBalance) current.balance else account.balance))
    }

    internal suspend fun accountImpact(id: String) = db.withTransaction {
        // Unpaid bills are global. They have no accountId until a payment is posted.
        retirement.inspect(id)
    }

    internal suspend fun archiveAccount(review: AccountImpact, keepBalance: Boolean, pauseSchedules: Boolean) =
        retirement.archive(review, keepBalance, pauseSchedules)

    internal suspend fun restoreAccount(review: AccountImpact) = retirement.restore(review)

    internal suspend fun saveRecovery(review: AccountImpact, uri: Uri) = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        // Snapshot the reviewed account inside Room. Never hold a write lock during provider I/O.
        val profile = ProfilePhotos.snapshot(app)
        val snapshot = db.withTransaction {
            retirement.checkDeletion(review)
            getBackupData(profile)
        }
        VerifiedRecovery.create(review, app.contentResolver, uri) { output ->
            writeZipBackupToStream(output, app, snapshot)
        }
    }

    internal suspend fun deleteAccount(backup: VerifiedRecovery) = withContext(Dispatchers.IO) {
        retirement.delete(backup, getApplication<Application>().contentResolver)
    }

    fun addBudget(category: String, limit: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = db.budgetDao().getByCategory(category)
            if (existing != null) {
                db.budgetDao().insert(existing.copy(limit = limit, rolloverSince = if (existing.limit == limit || existing.rollover == null) existing.rolloverSince else com.suhasofficially.vault.ui.getBudgetCycleInfo(_budgetCycleStartDay.value).startMillis))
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


    private val writer by lazy { LedgerWriter(db) }

    private fun writeLedger(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try { block() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(getApplication<Application>(), R.string.post_failed, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun addTransaction(name: String, description: String, amount: Double, type: String, category: String,
        accountId: String, date: String, linkedGoalId: String? = null, loanId: String? = null, debtId: String? = null,
        receiptImagePath: String? = null, id: String? = null, principal: Double? = null, split: SplitDraft? = null) = writeLedger {
        val from = if (type == "transfer") accountId.substringBefore("->") else accountId
        val to = if (type == "transfer") accountId.substringAfter("->", "") else null
        val row = VaultTransaction(id ?: UUID.randomUUID().toString(), name, description,
            amount, type, category, from, date, linkedGoalId, loanId, debtId, receiptImagePath,
            principalPaid = if (loanId != null) principal else null)
        val saved = (if (split == null) writer.post(row, to) else writer.postSplit(row, split)) ?: return@writeLedger
        // Remember only a successful, manual entry. Templates, edits and matched receipts
        // already bring their own account when the next editor is opened.
        if (_suggest.value && saved.type in setOf("expense", "income") &&
            saved.loanId == null && saved.debtId == null && saved.linkedGoalId == null &&
            saved.receiptImagePath == null) {
            prefs.edit().putString("last.wallet." + saved.type, saved.accountId).apply()
        }
        onNewLedgerRow(saved)
    }

    internal suspend fun onNewLedgerRow(saved: VaultTransaction) {
        val category = saved.category
        val date = saved.date
        _transactionSavedEvent.emit(saved)
        if (saved.spending > 0) {
            val budget = db.budgetDao().getByCategory(category) ?: return
            val cycle = com.suhasofficially.vault.ui.getBudgetCycleInfo(_budgetCycleStartDay.value)
            if ((date.toLongOrNull() ?: 0) in cycle.startMillis..cycle.endMillis) {
                val rows = db.transactionDao().between(budget.rolloverSince ?: cycle.startMillis, cycle.endMillis + 1)
                val effective = com.suhasofficially.vault.ui.effectiveLimits(listOf(budget), rows, cycle.startMillis).single()
                val spent = rows.filter { (it.date.toLongOrNull() ?: 0) >= cycle.startMillis }
                    .filter { it.category == category }.sumOf { it.spending }
                if (spent > effective.limit) _budgetExceededEvent.emit(category)
            }
        }
    }

    internal val showDesktop = androidx.compose.runtime.mutableStateOf(false)

    internal suspend fun saveTransactionEdit(original: VaultTransaction, updated: VaultTransaction) = db.withTransaction {
        // A background restore or another editor may have changed or removed this row.
        require(updated.id == original.id && db.transactionDao().getById(original.id) == original)
        writer.change(original.id, updated)
    }

    internal suspend fun editSplit(tx: VaultTransaction, updated: VaultTransaction,
                                   draft: SplitDraft, expected: List<Debt>) =
        writer.editSplit(tx,updated,draft,expected)

    // A fresh Room subscription distinguishes loading from a genuinely empty bin.
    internal val recentlyDeleted by lazy { db.transactionDao().trash() }
    internal val undoEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)

    fun deleteTransaction(tx: VaultTransaction, reviewed: List<Debt>? = null, done: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val recoverable = tx.canRecycle || tx.sharedAmount != null
                if (recoverable) {
                    writer.recycle(tx,System.currentTimeMillis(),reviewed)
                    undoEvents.emit(tx.id)
                } else {
                    // A regular purchase must never fall through to hard deletion.
                    require(!tx.id.startsWith("bill:") && tx.recurringId == null &&
                        (tx.refundOfTransactionId != null || tx.debtId != null || tx.loanId != null ||
                            tx.linkedGoalId != null || tx.historyOnly == true))
                    writer.change(tx.id,null)
                }
                done(true)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) {
                done(false)
                android.widget.Toast.makeText(getApplication<Application>(), R.string.bin_delete_failed,
                    android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    fun restoreEntry(id: String) = writeLedger { writer.undo(id, System.currentTimeMillis()) }
    internal suspend fun restoreFromBin(id: String) = writer.undo(id,System.currentTimeMillis())
    private suspend fun purgeBin(cutoff: Long) {
        val paths = db.withTransaction {
            val dao = db.transactionDao()
            dao.expiredAttachments(cutoff).also { dao.purge(cutoff) }
        }
        val dir = File(getApplication<Application>().filesDir, "receipts").canonicalFile
        for (path in paths) runCatching {
            val file = File(path).canonicalFile
            if (file.parentFile == dir && file.isFile) file.delete()
        }
    }
    fun emptyBin() = writeLedger { purgeBin(System.currentTimeMillis()) }
    fun setRollover(base: Budget, mode: String?, cap: Double?) = writeLedger {
        val start = com.suhasofficially.vault.ui.getBudgetCycleInfo(_budgetCycleStartDay.value).startMillis
        db.withTransaction {
            require(db.budgetDao().getByCategory(base.category) == base)
            db.budgetDao().insert(base.copy(rollover = mode, rolloverCap = cap, rolloverSince = if (mode == null) null else start))
        }
    }
    internal suspend fun split(tx: VaultTransaction, draft: SplitDraft) =
        writer.split(tx, draft.shares, draft.due, draft.phones)
    internal suspend fun suggestions(text: String, type: String) = db.transactionDao().merchants(text.trim(), type)
    internal suspend fun duplicate(wallet: String, amount: Double, type: String, name: String, time: Long) =
        db.transactionDao().duplicate(wallet, amount, type, name.trim(), time)
    private val _suggest = MutableStateFlow(prefs.getBoolean("merchant_suggestions", true))
    val suggest = _suggest.asStateFlow()
    internal fun preferredWallet(type: String, active: List<Account>): String {
        val recent = if (_suggest.value) prefs.getString("last.wallet.$type", null) else null
        return (active.firstOrNull { it.id == recent && !it.isArchived }
            ?: active.firstOrNull { !it.isArchived })?.id.orEmpty()
    }

    fun suggestionsEnabled(value: Boolean) {
        val editor = prefs.edit().putBoolean("merchant_suggestions", value)
        if (!value) editor.remove("last.wallet.income").remove("last.wallet.expense")
        editor.apply()
        _suggest.value = value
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
            db.transactionDao().setReceipt(tx.id, newReceiptPath)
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
        writeLedger { writer.post(refundTx) }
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
            db.withTransaction {
                val current = db.transactionDao().getById(tx.id)
                if (current != null && current.sharedAmount == null && !db.transactionDao().linkedDebt(tx.id))
                    db.debtDao().insertDebt(debt)
            }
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

        writeLedger { writer.post(passThroughTx) }
        return passThroughTx
    }

    fun deleteReimbursementDebt(debt: Debt) {
        if (debt.id.startsWith("split:")) return
        viewModelScope.launch(Dispatchers.IO) {
            db.debtDao().deleteDebt(debt)
        }
    }

    // 🔔 BILLS
    fun saveBill(next: Bill, original: Bill?) = writeLedger {
        db.withTransaction {
            require(next.amount > 0 && next.amount.isFinite())
            val current = db.billDao().byId(next.id)
            require(current?.copy(lastNotified = "") == original?.copy(lastNotified = ""))
            if (current == null) db.billDao().insertBill(next)
            else {
                val preserveNotification = next.firstDue == current.firstDue && next.cycle == current.cycle &&
                    next.isRecurring == current.isRecurring && next.every == current.every && next.unit == current.unit &&
                    next.reminderDaysBefore == current.reminderDaysBefore
                db.billDao().updateBill(if (preserveNotification) next.copy(lastNotified = current.lastNotified) else next)
            }
        }
        com.suhasofficially.vault.worker.PlanningWorker.checkNow(getApplication())
    }

    fun deleteBill(bill: Bill) {
        viewModelScope.launch(Dispatchers.IO) { db.billDao().deleteBill(bill) }
    }

    fun markBillAsPaid(bill: Bill, accountId: String) = writeLedger {
        val saved = writer.payBill(bill, accountId)
        saved?.let { _transactionSavedEvent.emit(it) }
    }

    fun toggleBillPaidStatus(bill: Bill) = writeLedger {
        db.withTransaction {
            val current = db.billDao().byId(bill.id) ?: return@withTransaction
            if (current.copy(lastNotified = bill.lastNotified) != bill) return@withTransaction
            val today = java.time.LocalDate.now()
            val updated = if (current.covered(today)) current.reopen()
                else current.markCovered(today, System.currentTimeMillis())
            db.billDao().updateBill(updated)
        }
    }

    // 🔄 RECURRING TRANSACTIONS
    fun saveRule(rule: RecurringTransaction, creating: Boolean) = writeLedger {
        db.withTransaction {
            val dao = db.recurringTransactionDao()
            val old = dao.getById(rule.id)
            if (rule.isActive || creating || old?.accountId != rule.accountId || old.destinationId != rule.destinationId) {
                require(db.accountDao().getById(rule.accountId)?.isArchived == false)
                if (rule.type == "transfer") {
                    require(db.accountDao().getById(requireNotNull(rule.destinationId))?.isArchived == false)
                }
            }
            if (creating) {
                require(old == null)
                dao.insert(rule)
            } else {
                requireNotNull(old)
                val changed = old.frequency != rule.frequency || old.dayOfWeek != rule.dayOfWeek || old.startDate != rule.startDate ||
                    old.intervalUnit != rule.intervalUnit || old.intervalCount != rule.intervalCount
                dao.update(rule.copy(lastExecuted = old.lastExecuted, lastOccurrence = old.lastOccurrence,
                    resumeFrom = if (changed || !old.isActive && rule.isActive) java.time.LocalDate.now().toString() else old.resumeFrom))
            }
        }
        com.suhasofficially.vault.worker.RecurringTransactionWorker.checkNow(getApplication())
    }

    fun updateRecurringTransaction(rt: RecurringTransaction) = saveRule(rt, false)
    fun deleteRecurringTransaction(rt: RecurringTransaction) = writeLedger { db.recurringTransactionDao().delete(rt) }
    fun toggleRecurringTransaction(rt: RecurringTransaction) = saveRule(rt.copy(isActive = !rt.isActive), false)

    fun executeRecurringTransaction(rt: RecurringTransaction) = writeLedger {
        val zone = java.time.ZoneId.systemDefault()
        val saved = writer.runOne(rt.id, java.time.LocalDate.now(zone), zone, true)
        withContext(Dispatchers.Main) {
            android.widget.Toast.makeText(getApplication<Application>(), if (saved) R.string.executed_ok else R.string.not_due,
                android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    // 🎯 SAVINGS GOAL
    fun addSavingsGoal(name: String, emoji: String, targetAmount: Double, currentAmount: Double, deadline: String, linkedAccountId: String, note: String) {
        writeLedger {
            db.withTransaction {
                if (linkedAccountId.isNotBlank()) require(db.accountDao().getById(linkedAccountId)?.isArchived == false)
                val goal = SavingsGoal(UUID.randomUUID().toString(), name, emoji, targetAmount, currentAmount, deadline, linkedAccountId, note, currentAmount >= targetAmount, System.currentTimeMillis().toString())
                db.savingsGoalDao().insert(goal)
            }
        }
    }

    fun updateSavingsGoal(goal: SavingsGoal, previous: SavingsGoal) = writeLedger {
        db.withTransaction {
            val latest = requireNotNull(db.savingsGoalDao().getById(goal.id))
            if (goal.linkedAccountId.isNotBlank() && goal.linkedAccountId != latest.linkedAccountId) {
                require(db.accountDao().getById(goal.linkedAccountId)?.isArchived == false)
            }
            val saved = money(goal.currentAmount + (latest.currentAmount - previous.currentAmount))
            require(saved >= 0 && goal.targetAmount > 0)
            db.savingsGoalDao().update(goal.copy(currentAmount = saved, isCompleted = saved >= goal.targetAmount))
        }
    }

    fun deleteSavingsGoal(goal: SavingsGoal) {
        viewModelScope.launch(Dispatchers.IO) { db.savingsGoalDao().delete(goal) }
    }

    fun addMoneyToGoal(goal: SavingsGoal, amount: Double, deductFromAccountId: String?, addTransaction: Boolean) = writeLedger {
        val updated = db.withTransaction {
            val current = requireNotNull(db.savingsGoalDao().getById(goal.id))
            require(!current.isCompleted && amount.isFinite() && amount > 0)
            val total = money(current.currentAmount + amount)
            require(total > current.currentAmount)
            if (addTransaction) {
                val account = requireNotNull(db.accountDao().getById(requireNotNull(deductFromAccountId)))
                require(account.balance >= amount)
                requireNotNull(writer.post(VaultTransaction(UUID.randomUUID().toString(), current.name, "",
                    amount, "expense", "Savings", account.id, System.currentTimeMillis().toString(),
                    linkedGoalId = current.id, sourceIcon = current.emoji)))
            }
            val next = current.copy(currentAmount = total, isCompleted = total >= current.targetAmount)
            db.savingsGoalDao().update(next)
            next
        }
        if (updated.isCompleted) _goalAchievedEvent.emit(updated)
    }

    fun insertDebt(debt: Debt, record: Boolean = debt.accountId.isNotBlank()) = writeLedger {
        writer.saveDebt(debt, creating = true, record = record)
    }

    fun updateDebt(debt: Debt) = writeLedger {
        writer.saveDebt(debt, creating = false, record = false)
    }

    fun deleteDebt(debt: Debt) = writeLedger { writer.removeTracker(debt = debt) }

    fun addDebtPayment(debt: Debt, amount: Double, accountId: String, note: String) = writeLedger {
        val saved = db.withTransaction {
            require(db.debtDao().getDebtById(debt.id) == debt)
            writer.post(VaultTransaction(UUID.randomUUID().toString(), debt.personName, note, amount,
                debt.repaymentType, "Debt", accountId, System.currentTimeMillis().toString(), debtId = debt.id))
        }
        saved?.let { _transactionSavedEvent.emit(it) }
    }

    fun settleDebt(debt: Debt, addTransaction: Boolean, accountId: String) = writeLedger {
        val saved = db.withTransaction {
            require(db.debtDao().getDebtById(debt.id) == debt && !debt.isSettled)
            val date = System.currentTimeMillis().toString()
            if (addTransaction) {
                writer.post(VaultTransaction(UUID.randomUUID().toString(), debt.personName, "",
                    debt.remainingAmount, debt.repaymentType, "Debt", accountId, date, debtId = debt.id))
            } else {
                db.debtDao().updateDebt(debt.copy(isSettled = true, settledDate = date,
                    remainingAmount = 0.0, paidAmount = debt.amount))
                null
            }
        }
        saved?.let { _transactionSavedEvent.emit(it) }
    }

    // 🤝 DEBT TRACKER TOTAL CALCULATION
    fun calculateCurrentDebtTotal(debt: Debt): Double {
        return debt.remainingAmount
    }

    // 🏦 LOANS
    fun addLoan(name: String, bank: String, total: Double, remaining: Double, emi: Double, rate: Double,
                start: String, end: String, day: Int, type: String, accId: String, note: String, reminder: Boolean,
                direction: String = "borrowed", method: String = "MANUAL",
                record: Boolean = total == remaining && accId.isNotBlank()) = writeLedger {
        val loan = Loan(UUID.randomUUID().toString(), name, bank, total, remaining, emi, rate, start, end, day,
            type, accId, remaining > 0, note, direction, method, reminder)
        writer.saveLoan(loan, null, record)
    }

    fun updateLoan(loan: Loan, previous: Loan) = writeLedger { writer.saveLoan(loan, previous, false) }

    fun deleteLoan(loan: Loan) = writeLedger { writer.removeTracker(loan = loan) }

    fun recordLoanPayment(loan: Loan, amount: Double, accountId: String, interest: Double) = writeLedger {
        val saved = db.withTransaction {
            require(db.loanDao().getById(loan.id) == loan && interest in 0.0..amount)
            writer.post(VaultTransaction(UUID.randomUUID().toString(), loan.name, loan.bankName, amount,
                loan.repaymentType, "Loan", accountId, System.currentTimeMillis().toString(),
                loanId = loan.id, principalPaid = money(amount - interest)))
        }
        saved?.let { _transactionSavedEvent.emit(it) }
    }

    // 📤 BACKUP DATA
    fun backupData(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val stream = requireNotNull(context.contentResolver.openOutputStream(uri))
                stream.use { writeZipBackupToStream(it, context) }
                withContext(Dispatchers.Main) {
                    context.backupResult(false, true)
                    android.widget.Toast.makeText(context, context.getString(VaultRes.string.ui_backup_saved), android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    context.backupResult(false, false)
                    android.widget.Toast.makeText(context, context.getString(VaultRes.string.ui_backup_failed_check_the_destination_and_available), android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    suspend fun getBackupData(): String {
        val profile = withContext(Dispatchers.IO) { ProfilePhotos.snapshot(getApplication()) }
        return getBackupData(profile)
    }

    private suspend fun getBackupData(profile: JSONObject): String {
        return db.withTransaction {
            val accList = db.accountDao().getAll().first()
            val cutoff = System.currentTimeMillis() - BIN_LIFETIME
            val txList = db.transactionDao().backupRows(cutoff)
            val catList = db.categoryDao().getAll().first()
            val budList = db.budgetDao().getAll().first()
            val billList = db.billDao().getAllBills().first()
            val rtList = db.recurringTransactionDao().getAll().first()
            val goalList = db.savingsGoalDao().getAll().first()
            val debtList = db.debtDao().backupRows(cutoff)
            val loanList = db.loanDao().getAll().first()

            val backupJson = JSONObject().apply {
                put("vault_backup_version", 9)
                put("templates", JSONArray().apply {
                    db.templateDao().getAll().first().forEach { put(it.toJson()) }
                })
                
                put("profile", profile)

                put("settings", JSONObject().apply {
                    put("currency_symbol", _currencySymbol.value)
                    put("is_dark_mode", _isDarkMode.value)
                    put("accent_color", _accentColor.value.toArgb())
                    put("is_balance_visible", _isBalanceVisible.value)
                    put("is_biometric_enabled", _isBiometricEnabled.value)
                    put("theme_mode", _themeMode.value.name)
                    put("search_view_mode", _searchViewMode.value)
                    if (prefs.contains("payday.day")) {
                        put("payday", JSONObject().apply {
                            for (key in listOf("day", "savings", "buffer"))
                                put(key, prefs.getString("payday.$key", ""))
                            for (key in listOf("accounts", "skipped"))
                                put(key, JSONArray(prefs.getStringSet("payday.$key", null).orEmpty().toList()))
                        })
                    }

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
                            put("isArchived", acc.isArchived)
                            put("balance", acc.balance); put("icon", acc.icon); put("color", acc.color)
                            put("category", acc.category); put("accountNumber", acc.accountNumber ?: "")
                            put("creditLimit", acc.creditLimit ?: 0.0)
                            put("billingDate", acc.billingDate ?: 0)
                            put("dueDate", acc.dueDate ?: 0)
                            put("statementDate", acc.statementDate ?: JSONObject.NULL)
                            put("statementDue", acc.statementDue ?: JSONObject.NULL)
                            put("statementTotal", acc.statementTotal ?: JSONObject.NULL)
                            put("minimumDue", acc.minimumDue ?: JSONObject.NULL)
                            put("cardNumber", acc.cardNumber ?: JSONObject.NULL)
                            put("validThru", acc.validThru ?: JSONObject.NULL)
                            put("cardNetwork", acc.cardNetwork ?: JSONObject.NULL)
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
                            put("pairId", tx.pairId ?: JSONObject.NULL)
                            put("principalPaid", tx.principalPaid ?: JSONObject.NULL)
                            put("recurringId", tx.recurringId ?: JSONObject.NULL)
                            put("sourceIcon", tx.sourceIcon ?: JSONObject.NULL)
                            put("deletedAt", tx.deletedAt ?: JSONObject.NULL)
                            put("sharedAmount", tx.sharedAmount ?: JSONObject.NULL)
                            put("historyOnly", tx.historyOnly ?: JSONObject.NULL)
                            put("refundOfTransactionId", tx.refundOfTransactionId ?: JSONObject.NULL)
                            put("isPassThrough", tx.isPassThrough ?: JSONObject.NULL)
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
                            put("rollover", bud.rollover ?: JSONObject.NULL)
                            put("rolloverSince", bud.rolloverSince ?: JSONObject.NULL)
                            put("rolloverCap", bud.rolloverCap ?: JSONObject.NULL)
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
                            put("firstDue", bill.firstDue ?: JSONObject.NULL)
                            put("cycle", bill.cycle ?: JSONObject.NULL)
                            put("every", bill.every ?: JSONObject.NULL)
                            put("unit", bill.unit ?: JSONObject.NULL)
                            put("untilDate", bill.untilDate ?: JSONObject.NULL)
                            put("coveredThrough", bill.coveredThrough ?: JSONObject.NULL)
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
                            put("destinationId", rt.destinationId ?: JSONObject.NULL)
                            put("endDate", rt.endDate ?: JSONObject.NULL)
                            put("intervalCount", rt.intervalCount ?: JSONObject.NULL)
                            put("intervalUnit", rt.intervalUnit ?: JSONObject.NULL)
                            put("iconId", rt.iconId ?: JSONObject.NULL)
                            put("lastOccurrence", rt.lastOccurrence ?: JSONObject.NULL)
                            put("resumeFrom", rt.resumeFrom ?: JSONObject.NULL)
                            put("subscriptionKind", rt.subscriptionKind ?: JSONObject.NULL)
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
                            put("linkedTransactionId", debt.linkedTransactionId ?: JSONObject.NULL)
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
                            put("direction", loan.direction ?: JSONObject.NULL)
                            put("interestMethod", loan.interestMethod ?: JSONObject.NULL)
                            put("reminder", loan.reminder ?: JSONObject.NULL)
                        })
                    }
                })
            }
            backupJson.toString()
        }
    }

    fun exportToStream(outputStream: OutputStream?, data: String) {
        outputStream?.use { it.write(data.toByteArray()) }
    }

    // Older exports may omit a field, encode JSON null or store a literal "null".
    private fun JSONObject.optionalLink(key: String): String? =
        optString(key, "").takeUnless { it.isBlank() || it == "null" }

    fun restoreData(uri: Uri, context: Context, temporaryDriveFile: Boolean = false, duringSetup: Boolean = false) {
        getApplication<VaultApplication>().desktop.stop()
        if (duringSetup) {
            if (_setupRestore.value == SetupRestore.WORKING || _setupRestore.value == SetupRestore.COMPLETE) return
            _setupRestore.value = SetupRestore.WORKING
        }
        viewModelScope.launch(Dispatchers.IO) {
            val imported = mutableMapOf<String, File>()
            var avatar: File? = null
            var committed = false
            try {
                val receiptsDir = File(context.filesDir, "receipts")
                // A content provider can return a pipe or a one-use stream. Sniff the
                // signature in a buffer and consume that same stream for both formats.
                val json = requireNotNull(context.contentResolver.openInputStream(uri)).buffered().use { input ->
                    input.mark(4)
                    val archive = input.read() == 0x50 && input.read() == 0x4b
                    input.reset()
                    if (archive) {
                        var data: JSONObject? = null
                        ZipInputStream(input).use { zip ->
                            while (true) {
                                val entry = zip.nextEntry ?: break
                                if (entry.name == "backup_data.json") {
                                    require(data == null)
                                    data = JSONObject(zip.readBytes().decodeToString().removePrefix("\uFEFF"))
                                } else if (!entry.isDirectory && entry.name.startsWith("receipts/")) {
                                    val fileName = entry.name.substringAfterLast("/")
                                    require(fileName !in listOf("", ".", "..") && fileName !in imported)
                                    if (!receiptsDir.exists()) receiptsDir.mkdirs()
                                    val dest = File(receiptsDir, UUID.randomUUID().toString() + "." +
                                        fileName.substringAfterLast('.', "bin").takeLast(12))
                                    imported[fileName] = dest
                                    dest.outputStream().use { zip.copyTo(it) }
                                }
                                zip.closeEntry()
                            }
                        }
                        requireNotNull(data) { "Missing Vault backup data" }
                    } else {
                        JSONObject(input.bufferedReader().readText().removePrefix("\uFEFF"))
                    }
                }
                run {
                    val version = json.optInt("vault_backup_version", 1)

                    require(version in 1..9 && json.optJSONArray("accounts") != null && json.optJSONArray("transactions") != null)
                    val profile = json.optJSONObject("profile")
                    avatar = ProfilePhotos.stage(context, profile)
                    db.withTransaction {
                    val accArray = json.optJSONArray("accounts") ?: JSONArray()
                    for (i in 0 until accArray.length()) {
                        val obj = accArray.getJSONObject(i)
                        db.accountDao().insert(Account(
                            id = obj.optString("id"), name = obj.optString("name"),
                            isArchived = obj.optBoolean("isArchived", false),
                            type = obj.optString("type"), balance = obj.optDouble("balance", 0.0),
                            icon = obj.optString("icon"), color = obj.optString("color", "#6B7335"),
                            category = obj.optString("category", "Bank Account"),
                            accountNumber = obj.optString("accountNumber").takeIf { it.isNotEmpty() },
                            creditLimit = obj.optDouble("creditLimit").takeIf { it > 0 && it.isFinite() },
                            billingDate = obj.optInt("billingDate").takeIf { it in 1..31 },
                            dueDate = obj.optInt("dueDate").takeIf { it in 1..31 },
                            statementDate = if (obj.isNull("statementDate")) null else obj.getString("statementDate"),
                            statementDue = if (obj.isNull("statementDue")) null else obj.getString("statementDue"),
                            statementTotal = if (obj.isNull("statementTotal")) null else obj.getDouble("statementTotal"),
                            minimumDue = if (obj.isNull("minimumDue")) null else obj.getDouble("minimumDue"),
                            cardNumber = if (obj.isNull("cardNumber")) null else obj.getString("cardNumber"),
                            validThru = if (obj.isNull("validThru")) null else obj.getString("validThru"),
                            cardNetwork = if (obj.isNull("cardNetwork")) null else obj.getString("cardNetwork")
                        ))
                    }

                    val txArray = json.optJSONArray("transactions") ?: JSONArray()
                    for (i in 0 until txArray.length()) {
                        val obj = txArray.getJSONObject(i)
                        val oldPath = obj.optionalLink("receiptImagePath")
                        val restoredPath = if (oldPath != null) {
                            imported[oldPath.substringAfterLast("/")]?.absolutePath
                        } else null

                        db.transactionDao().restore(VaultTransaction(
                            id = obj.optString("id"), name = obj.optString("name"),
                            description = obj.optString("description", ""),
                            amount = obj.optDouble("amount", 0.0), type = obj.optString("type"),
                            category = obj.optString("category"), accountId = obj.optString("accountId"),
                            date = obj.optString("date"),
                            linkedGoalId = obj.optionalLink("linkedGoalId"),
                            loanId = obj.optionalLink("loanId"),
                            debtId = obj.optionalLink("debtId"),
                            receiptImagePath = restoredPath,
                            pairId = if (obj.isNull("pairId")) null else obj.getString("pairId"),
                            principalPaid = if (obj.isNull("principalPaid")) null else obj.getDouble("principalPaid"),
                            recurringId = if (obj.isNull("recurringId")) null else obj.getString("recurringId"),
                            sourceIcon = if (obj.isNull("sourceIcon")) null else obj.getString("sourceIcon"),
                            historyOnly = if (obj.isNull("historyOnly")) null else obj.getBoolean("historyOnly"),
                            refundOfTransactionId = if (obj.isNull("refundOfTransactionId")) null else obj.getString("refundOfTransactionId"),
                            deletedAt = if (obj.isNull("deletedAt")) null else obj.getLong("deletedAt").also { require(it > 0) },
                            sharedAmount = if (obj.isNull("sharedAmount")) null else obj.getDouble("sharedAmount").also {
                                require(it in 0.0..obj.getDouble("amount"))
                            },
                            isPassThrough = obj.optBoolean("isPassThrough", false)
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

                    if (version >= 7) {
                        val templates = json.getJSONArray("templates")
                        for (i in 0 until templates.length()) {
                            db.templateDao().save(TransactionTemplate.fromJson(templates.getJSONObject(i)))
                        }
                    }

                    val budArray = json.optJSONArray("budgets") ?: JSONArray()
                    for (i in 0 until budArray.length()) {
                        val obj = budArray.getJSONObject(i)
                        db.budgetDao().insert(Budget(
                            id = obj.optString("id"), category = obj.optString("category"),
                            limit = obj.optDouble("limit", 0.0),
                            rollover = obj.optionalLink("rollover"),
                            rolloverSince = if (obj.isNull("rolloverSince")) null else obj.getLong("rolloverSince"),
                            rolloverCap = if (obj.isNull("rolloverCap")) null else obj.getDouble("rolloverCap").also { require(it >= 0) }
                        ))
                    }

                    if (version >= 2) {
                        json.optJSONArray("bills")?.let { arr ->
                            for (i in 0 until arr.length()) {
                                val o = arr.getJSONObject(i)
                                val oldBillPath = o.optionalLink("billImagePath")
                                val restoredBillPath = if (oldBillPath != null) {
                                    imported[oldBillPath.substringAfterLast("/")]?.absolutePath
                                } else null

                                db.billDao().insertBill(Bill(
                                    o.optString("id"), o.optString("name"), o.optString("description"),
                                    o.optDouble("amount"), o.optString("category"), o.optInt("dayOfMonth"),
                                    o.optString("time"), o.optBoolean("isRecurring"), o.optBoolean("isActive"),
                                    o.optString("lastNotified"), o.optBoolean("isPaid"), o.optString("lastPaidDate"),
                                    o.optInt("reminderDaysBefore", 0),
                                    billImagePath = restoredBillPath,
                                    firstDue = if (o.isNull("firstDue")) null else o.getString("firstDue"),
                                    cycle = if (o.isNull("cycle")) null else o.getString("cycle"),
                                    every = if (o.isNull("every")) null else o.getInt("every"),
                                    unit = if (o.isNull("unit")) null else o.getString("unit"),
                                    untilDate = if (o.isNull("untilDate")) null else o.getString("untilDate"),
                                    coveredThrough = if (o.isNull("coveredThrough")) null else o.getString("coveredThrough")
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
                                    o.optBoolean("isActive"), o.optString("note"),
                                    destinationId = if (o.isNull("destinationId")) null else o.getString("destinationId"),
                                    endDate = if (o.isNull("endDate")) null else o.getString("endDate"),
                                    intervalCount = if (o.isNull("intervalCount")) null else o.getInt("intervalCount"),
                                    intervalUnit = if (o.isNull("intervalUnit")) null else o.getString("intervalUnit"),
                                    iconId = if (o.isNull("iconId")) null else o.getString("iconId"),
                                    lastOccurrence = if (o.isNull("lastOccurrence")) null else o.getString("lastOccurrence"),
                                    resumeFrom = if (o.isNull("resumeFrom")) null else o.getString("resumeFrom"),
                                    subscriptionKind = o.optString("subscriptionKind").takeIf { it == "paid" || it == "trial" }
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
                                    o.optDouble("remainingAmount"), o.optString("notes"),
                                    linkedTransactionId = if (o.isNull("linkedTransactionId")) null else o.getString("linkedTransactionId")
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
                                    o.optString("accountId"), o.optBoolean("isActive"), o.optString("note"),
                                    direction = if (o.isNull("direction")) null else o.getString("direction"),
                                    interestMethod = if (o.isNull("interestMethod")) null else o.getString("interestMethod"),
                                    reminder = if (o.isNull("reminder")) null else o.getBoolean("reminder")
                                ))
                            }
                        }
                    }

                    }
                    committed = true
                    if (profile != null) {
                        val restoredName = profile.optionalLink("name") ?: _userName.value
                        val restoredPhoto = avatar?.let { Uri.fromFile(it).toString() }
                        // An old backup may contain only a gallery URI. Never open that URI.
                        val missing = profile.optionalLink("photo") != null || profile.optBoolean("photoUnavailable")
                        withContext(Dispatchers.Main) {
                            val fallback = if (missing && restoredName == _userName.value) _userPhoto.value else ""
                            commitProfile(restoredName, restoredPhoto ?: fallback)
                            if (missing && restoredPhoto == null && fallback.isEmpty()) {
                                android.widget.Toast.makeText(context, R.string.avatar_unavailable, android.widget.Toast.LENGTH_LONG).show()
                            }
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
                            _themeMode.value = ThemeMode.entries.find { it.name == modeStr } ?: ThemeMode.SYSTEM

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
                                .also { editor ->
                                    // Never apply another ledger's reservations, filters or wallet IDs.
                                    val keys = listOf("payday.", "last.wallet.", "archive.", "stats.")
                                    prefs.all.keys.filter { key -> keys.any { key.startsWith(it) } }
                                        .forEach { editor.remove(it) }
                                    val plan = s.optJSONObject("payday")
                                    if (plan != null && plan.optInt("day", 0) in 1..31) {
                                        for (key in listOf("day", "savings", "buffer"))
                                            editor.putString("payday.$key", plan.optString(key, ""))
                                        for (key in listOf("accounts", "skipped")) {
                                            val items = plan.optJSONArray(key) ?: continue
                                            val values = (0 until items.length()).map { items.optString(it, "") }.toSet()
                                            editor.putStringSet("payday.$key", values)
                                        }
                                    }
                                }.apply()
                        }
                    }

                    withContext(Dispatchers.Main) {
                        if (duringSetup) {
                            OnboardingManager.markOnboardingCompleted(context)
                            _setupRestore.value = SetupRestore.COMPLETE
                        }
                        context.backupResult(true, true)
                        android.widget.Toast.makeText(context, context.getString(VaultRes.string.ui_data_restored_successfully), android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                val detail = when (e) {
                    is java.io.IOException, is SecurityException -> R.string.backup_check
                    else -> R.string.ui_select_a_previously_exported_vault_file_to
                }
                withContext(Dispatchers.Main) {
                    if (duringSetup) _setupRestore.value = SetupRestore.FAILED
                    context.backupResult(true, false, context.getString(detail))
                    android.widget.Toast.makeText(context,
                        context.getString(R.string.restore_failure) + "\n" + context.getString(detail),
                        android.widget.Toast.LENGTH_LONG).show()
                }
            } finally {
                if (!committed) {
                    imported.values.forEach { it.delete() }
                    avatar?.delete()
                }
                if (temporaryDriveFile) com.suhasofficially.vault.utils.discardDriveDownload(context, uri)
            }
        }
    }

    suspend fun writeZipBackupToStream(outputStream: OutputStream, context: Context, snapshot: String? = null): Long {
        var totalBytes = 0L
        val json = snapshot ?: getBackupData()
        ZipOutputStream(outputStream.buffered()).use { zipOut ->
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
                val accountsById = db.accountDao().getAll().first().associateBy { it.id }
                val csvContent = StringBuilder()
                csvContent.append("# VAULT_APP_TRANSACTIONS_CSV_V1\n")
                csvContent.append("Date,Title,Description,Amount,Type,Category,Account\n")
                txList.forEach { tx ->
                    val accName = accountsById[tx.accountId]?.name ?: "Unknown"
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
                    android.widget.Toast.makeText(context, context.getString(VaultRes.string.ui_csv_exported), android.widget.Toast.LENGTH_SHORT).show()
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
                        android.widget.Toast.makeText(context, context.getString(VaultRes.string.ui_failed_to_open_csv_file), android.widget.Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                val lines = inputStream.bufferedReader().readLines()
                inputStream.close()

                if (lines.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, context.getString(VaultRes.string.ui_csv_file_is_empty), android.widget.Toast.LENGTH_SHORT).show()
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
                        android.widget.Toast.makeText(context, context.getString(VaultRes.string.ui_no_transaction_records_found_in_csv), android.widget.Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val accList = db.accountDao().getAll().first()
                val defaultAccount = accList.firstOrNull { !it.isArchived }
                if (defaultAccount == null) {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, context.getString(VaultRes.string.ui_please_create_an_account_first_before_importing), android.widget.Toast.LENGTH_SHORT).show()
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
                                    date = dateMillis, historyOnly = true
                                )
                            )
                        }
                    }
                }

                if (newTransactions.isNotEmpty()) {
                    db.withTransaction {
                        newTransactions.map { it.accountId }.distinct().forEach {
                            if (db.accountDao().getById(it)?.isArchived != false) {
                                throw com.suhasofficially.vault.data.AccountChanged()
                            }
                        }
                        newTransactions.forEach { db.transactionDao().insert(it) }
                    }
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(
                            context,
                            "Successfully imported ${newTransactions.size} transactions from Vault CSV ✓",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, context.getString(VaultRes.string.ui_no_valid_transactions_found_in_file), android.widget.Toast.LENGTH_SHORT).show()
                    }
                }

            } catch (_: com.suhasofficially.vault.data.AccountChanged) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, R.string.wallet_csv_archived, android.widget.Toast.LENGTH_LONG).show()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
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
        getApplication<VaultApplication>().desktop.stop()
        viewModelScope.launch(Dispatchers.IO) {
            db.clearAllTables()
            ProfilePhotos.discard(getApplication(), _userPhoto.value)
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

        val destination = com.suhasofficially.vault.utils.BackupPreferences(getApplication())
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (destination.useDrive || destination.driveTree)
                NetworkType.CONNECTED else NetworkType.NOT_REQUIRED)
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
