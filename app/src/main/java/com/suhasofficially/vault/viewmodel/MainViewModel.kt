package com.suhasofficially.vault.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.*
import com.suhasofficially.vault.VaultApplication // FIXED
import com.suhasofficially.vault.data.AppDatabase
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.ui.theme.LimeGreen
import kotlinx.coroutines.Dispatchers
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

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)

    // 🔥 DATABASE
    // FIXED: Now using singleton database instance from Application class
    private val db = (application as VaultApplication).database // FIXED

    // 💼 ROOM DATA
    val accounts = db.accountDao().getAll()
    val transactions = db.transactionDao().getAll()
    val categories = db.categoryDao().getAll()
    val budgets = db.budgetDao().getAll()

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

    // 🔥 FIRST RUN DEFAULT CATEGORIES
    init {
        viewModelScope.launch(Dispatchers.IO) {
            val list = categories.first()
            if (list.isEmpty()) {
                db.categoryDao().insert(Category("1", "Food", "🍔", "expense"))
                db.categoryDao().insert(Category("2", "Travel", "🚗", "expense"))
                db.categoryDao().insert(Category("3", "Shopping", "🛍️", "expense"))
                db.categoryDao().insert(Category("4", "Bills", "📄", "expense"))
                db.categoryDao().insert(Category("5", "Salary", "💰", "income"))
                db.categoryDao().insert(Category("6", "Freelance", "💻", "income"))
            }
        }
    }

    // ➕ ADD CATEGORY
    fun addCategory(name: String, icon: String, type: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val new = Category(id = System.currentTimeMillis().toString(), name = name, icon = icon, type = type)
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
            // Explicitly delete transactions first for clarity,
            // although ForeignKey.CASCADE should handle it.
            db.transactionDao().deleteByAccountId(account.id)
            db.accountDao().delete(account)
        }
    }

    // 💹 BUDGET METHODS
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

    fun addTransaction(name: String, description: String, amount: Double, type: String, category: String, accountId: String, date: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (type == "transfer") {
                val parts = accountId.split("->")
                if (parts.size == 2) {
                    val fromId = parts[0]
                    val toId = parts[1]

                    val fromAcc = db.accountDao().getById(fromId)
                    val toAcc = db.accountDao().getById(toId)

                    val fromTx = Transaction(id = UUID.randomUUID().toString(), name = "Transfer to ${toAcc.name}", description = description, amount = amount, type = "expense", category = "Transfer", accountId = fromId, date = date)
                    val toTx = Transaction(id = UUID.randomUUID().toString(), name = "Transfer from ${fromAcc.name}", description = description, amount = amount, type = "income", category = "Transfer", accountId = toId, date = date)
                    
                    db.transactionDao().insert(fromTx)
                    db.transactionDao().insert(toTx)
                    
                    db.accountDao().update(fromAcc.copy(balance = fromAcc.balance - amount))
                    db.accountDao().update(toAcc.copy(balance = toAcc.balance + amount))
                }
            } else {
                val tx = Transaction(id = UUID.randomUUID().toString(), name = name, description = description, amount = amount, type = type, category = category, accountId = accountId, date = date)
                db.transactionDao().insert(tx)
                val acc = db.accountDao().getById(accountId)
                val updatedBalance = if (type == "income") acc.balance + amount else acc.balance - amount
                db.accountDao().update(acc.copy(balance = updatedBalance))

                // Check Budget
                if (type == "expense") {
                    val budget = db.budgetDao().getByCategory(category)
                    if (budget != null) {
                        // FIXED: Replaced transactions.first() filter with direct Room query
                        val categorySpent = (db.transactionDao().getTotalSpentByCategory(category) ?: 0.0) + amount // FIXED
                        if (categorySpent > budget.limit) {
                            _budgetExceededEvent.emit(category)
                        }
                    }
                }
            }
        }
    }

    fun updateTransaction(tx: Transaction) {
        viewModelScope.launch(Dispatchers.IO) {
            // FIXED: Replaced transactions.first().find with direct getById Room query
            val oldTx = db.transactionDao().getById(tx.id) ?: return@launch // FIXED
            
            // Revert old transaction effect on balance
            val oldAcc = db.accountDao().getById(oldTx.accountId)
            val revertedBalance = if (oldTx.type == "income") oldAcc.balance - oldTx.amount else oldAcc.balance + oldTx.amount
            db.accountDao().update(oldAcc.copy(balance = revertedBalance))
            
            // Apply new transaction effect on balance
            val newAcc = db.accountDao().getById(tx.accountId)
            val updatedBalance = if (tx.type == "income") newAcc.balance + tx.amount else newAcc.balance - tx.amount
            db.accountDao().update(newAcc.copy(balance = updatedBalance))
            
            db.transactionDao().update(tx)
        }
    }

    fun deleteTransaction(tx: Transaction) {
        viewModelScope.launch(Dispatchers.IO) {
            db.transactionDao().delete(tx)
            val acc = db.accountDao().getById(tx.accountId)
            val updatedBalance = if (tx.type == "income") acc.balance - tx.amount else acc.balance + tx.amount
            db.accountDao().update(acc.copy(balance = updatedBalance))
        }
    }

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

    // 📤 GET BACKUP JSON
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
                            put("id", cat.id); put("name", cat.name); put("icon", cat.icon); put("type", cat.type)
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

    // 📥 RESTORE DATA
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
                        db.transactionDao().insert(Transaction(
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
                            icon = obj.getString("icon"), type = obj.getString("type")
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

    // 📤 EXPORT TO CSV
    fun exportToCsv(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // FIXED: transactions.first() is called once here to get the full list for export
                val txList = transactions.first() // FIXED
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

    // 🗑️ CLEAR ALL DATA
    fun clearAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            db.clearAllTables()
            
            // Clear preferences and reset state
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

            // Reset categories to default after clear
            db.categoryDao().insert(Category("1", "Food", "🍔", "expense"))
            db.categoryDao().insert(Category("2", "Travel", "🚗", "expense"))
            db.categoryDao().insert(Category("3", "Shopping", "🛍️", "expense"))
            db.categoryDao().insert(Category("4", "Bills", "📄", "expense"))
            db.categoryDao().insert(Category("5", "Salary", "💰", "income"))
            db.categoryDao().insert(Category("6", "Freelance", "💻", "income"))
        }
    }
}
