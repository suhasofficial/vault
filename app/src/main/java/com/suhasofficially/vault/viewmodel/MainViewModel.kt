package com.suhasofficially.vault.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.*
import androidx.room.Room
import com.suhasofficially.vault.data.AppDatabase
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.ui.theme.LimeGreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.util.*

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)

    // 🔥 DATABASE
    private val db = Room.databaseBuilder(
        application,
        AppDatabase::class.java,
        "vault_db"
    )
        .fallbackToDestructiveMigration()
        .build()

    // 💼 ROOM DATA
    val accounts = db.accountDao().getAll()
    val transactions = db.transactionDao().getAll()
    val categories = db.categoryDao().getAll()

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

    // 🔥 FIRST RUN DEFAULT CATEGORIES
    init {
        viewModelScope.launch {
            categories.collect { list ->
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
    }

    // ➕ ADD CATEGORY
    fun addCategory(name: String, icon: String, type: String) {
        viewModelScope.launch {
            val new = Category(id = System.currentTimeMillis().toString(), name = name, icon = icon, type = type)
            db.categoryDao().insert(new)
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch { db.categoryDao().delete(category) }
    }
    fun updateCategory(category: Category) {
        viewModelScope.launch { db.categoryDao().insert(category) }
    }

    fun addAccount(name: String, type: String, balance: Double, icon: String) {
        viewModelScope.launch {
            val account = Account(id = UUID.randomUUID().toString(), name = name, type = type, balance = balance, icon = icon, color = "accent")
            db.accountDao().insert(account)
        }
    }

    fun updateAccount(account: Account) {
        viewModelScope.launch {
            db.accountDao().update(account)
        }
    }

    fun deleteAccount(account: Account) {
        viewModelScope.launch {
            db.accountDao().delete(account)
            // Optional: delete transactions associated with this account
            // db.transactionDao().deleteByAccount(account.id)
        }
    }

    fun addTransaction(name: String, amount: Double, type: String, category: String, accountId: String, date: String) {
        viewModelScope.launch {
            val tx = Transaction(id = UUID.randomUUID().toString(), name = name, amount = amount, type = type, category = category, accountId = accountId, date = date)
            db.transactionDao().insert(tx)
            val acc = db.accountDao().getById(accountId)
            val updatedBalance = if (type == "income") acc.balance + amount else acc.balance - amount
            db.accountDao().update(acc.copy(balance = updatedBalance))
        }
    }

    // 📤 BACKUP DATA
    fun backupData(uri: Uri, context: Context) {
        viewModelScope.launch {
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
        val accList = accounts.first()
        val txList = transactions.first()
        val catList = categories.first()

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
                    })
                }
            })
            put("transactions", JSONArray().apply {
                txList.forEach { tx ->
                    put(JSONObject().apply {
                        put("id", tx.id); put("name", tx.name); put("amount", tx.amount)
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
        }
        return backupJson.toString(4)
    }

    fun exportToStream(outputStream: OutputStream?, data: String) {
        outputStream?.use { it.write(data.toByteArray()) }
    }

    // 📥 RESTORE DATA
    fun restoreData(uri: Uri, context: Context) {
        viewModelScope.launch {
            try {
                val jsonString = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (jsonString != null) {
                    val json = JSONObject(jsonString)
                    
                    json.optJSONObject("profile")?.let { p ->
                        updateProfile(p.optString("name", "User"), p.optString("photo", ""))
                    }

                    val accArray = json.optJSONArray("accounts") ?: JSONArray()
                    for (i in 0 until accArray.length()) {
                        val obj = accArray.getJSONObject(i)
                        db.accountDao().insert(Account(
                            id = obj.getString("id"), name = obj.getString("name"),
                            type = obj.getString("type"), balance = obj.getDouble("balance"),
                            icon = obj.getString("icon"), color = obj.optString("color", "accent")
                        ))
                    }

                    val txArray = json.optJSONArray("transactions") ?: JSONArray()
                    for (i in 0 until txArray.length()) {
                        val obj = txArray.getJSONObject(i)
                        db.transactionDao().insert(Transaction(
                            id = obj.getString("id"), name = obj.getString("name"),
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
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }
}
