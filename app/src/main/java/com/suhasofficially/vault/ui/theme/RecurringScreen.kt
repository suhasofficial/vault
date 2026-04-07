package com.suhasofficially.vault.ui.theme

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.RecurringTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val recurringTransactions by viewModel.recurringTransactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState(initial = "₹")
    val isDarkMode = isSystemInDarkTheme()
    val accentColor = if (isDarkMode) LimeGreen else Color(0xFF2E7D32)

    var showAddDialog by remember { mutableStateOf(false) }
    var rtToEdit by remember { mutableStateOf<RecurringTransaction?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recurring Transactions", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = accentColor,
                contentColor = Color.Black,
                shape = CircleShape
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Recurring")
            }
        },
        containerColor = if (isDarkMode) Color.Black else Color(0xFFF8F9FA)
    ) { paddingValues ->
        if (recurringTransactions.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Autorenew, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray.copy(alpha = 0.3f))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("No recurring transactions yet", color = Color.Gray)
                    Text("Automatic bills, rent or subscriptions", style = MaterialTheme.typography.bodySmall, color = Color.Gray.copy(alpha = 0.7f))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(recurringTransactions) { rt ->
                    RecurringItem(
                        rt = rt,
                        categories = categories,
                        accounts = accounts,
                        currencySymbol = currencySymbol,
                        isDarkMode = isDarkMode,
                        accentColor = accentColor,
                        onEdit = { rtToEdit = rt },
                        onDelete = { viewModel.deleteRecurringTransaction(rt) },
                        onToggle = { isActive -> viewModel.updateRecurringTransaction(rt.copy(isActive = isActive)) },
                        onExecuteNow = { viewModel.executeRecurringNow(rt) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddRecurringDialog(
            categories = categories,
            accounts = accounts,
            onDismiss = { showAddDialog = false },
            onAdd = { rt -> 
                viewModel.updateRecurringTransaction(rt) // addRecurringTransaction logic is essentially update in this simplified version
                showAddDialog = false
            }
        )
    }

    if (rtToEdit != null) {
        AddRecurringDialog(
            rt = rtToEdit,
            categories = categories,
            accounts = accounts,
            onDismiss = { rtToEdit = null },
            onAdd = { rt -> 
                viewModel.updateRecurringTransaction(rt)
                rtToEdit = null
            }
        )
    }
}

@Composable
fun RecurringItem(
    rt: RecurringTransaction,
    categories: List<Category>,
    accounts: List<Account>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onExecuteNow: () -> Unit
) {
    val category = categories.find { it.name == rt.category }
    val account = accounts.find { it.id == rt.accountId }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showExecuteConfirm by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val borderColor = if (rt.type == "income") LimeGreen.copy(alpha = 0.3f) else Color.Red.copy(alpha = 0.3f)
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Category Icon
                val iconId = if (rt.category == "Transfer") "transfer" else (category?.icon ?: "miscellaneous")
                val categoryColor = if (rt.category == "Transfer") "#18FFFF" else category?.color

                CategoryIcon(
                    iconId = iconId,
                    categoryColor = categoryColor,
                    size = 40.dp,
                    backgroundColors = accentColor.copy(alpha = 0.1f),
                    tint = accentColor
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(rt.name, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                    Text("Every ${getFrequencyText(rt)} • ${account?.name ?: "Unknown Account"}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Text("Next: ${getNextExecutionDate(rt)}", style = MaterialTheme.typography.labelSmall, color = accentColor)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        formatCurrency(rt.amount, currencySymbol),
                        fontWeight = FontWeight.Bold,
                        color = if (rt.type == "income") LimeGreen else if (rt.type == "transfer") Color(0xFF18FFFF) else RedBalance
                    )
                    Switch(
                        checked = rt.isActive,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(checkedThumbColor = accentColor)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color.Gray.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row {
                    TextButton(onClick = { showExecuteConfirm = true }, enabled = rt.isActive) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Run Now", fontSize = 12.sp)
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(20.dp), tint = Color.Gray)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(20.dp), tint = RedBalance.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Recurring?") },
            text = { Text("Are you sure you want to stop this automated transaction?") },
            confirmButton = {
                TextButton(onClick = onDelete) { Text("Delete", color = RedBalance) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showExecuteConfirm) {
        AlertDialog(
            onDismissRequest = { showExecuteConfirm = false },
            title = { Text("Execute Now?") },
            text = { Text("This will add the transaction for today immediately.") },
            confirmButton = {
                TextButton(onClick = {
                    onExecuteNow()
                    showExecuteConfirm = false
                    Toast.makeText(context, "Executed successfully!", Toast.LENGTH_SHORT).show()
                }) { Text("Run", color = accentColor) }
            },
            dismissButton = {
                TextButton(onClick = { showExecuteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

fun getFrequencyText(rt: RecurringTransaction): String {
    return when (rt.frequency) {
        "daily" -> "Day"
        "weekly" -> {
            val days = listOf("", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            "Week on ${days.getOrElse(rt.dayOfWeek) { "" }}"
        }
        "monthly" -> "Month on ${rt.dayOfMonth}${VaultDateUtils.getDaySuffix(rt.dayOfMonth)}"
        "yearly" -> {
             val months = listOf("", "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
             "${months.getOrElse(rt.dayOfWeek) { "" }} ${rt.dayOfMonth}"
        }
        else -> rt.frequency
    }
}

fun getNextExecutionDate(rt: RecurringTransaction): String {
    val cal = Calendar.getInstance()
    val sdf = SimpleDateFormat("dd MMM, yyyy", Locale.getDefault())
    
    when (rt.frequency) {
        "daily" -> cal.add(Calendar.DAY_OF_YEAR, 1)
        "weekly" -> {
            while (cal.get(Calendar.DAY_OF_WEEK) != rt.dayOfWeek) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            // If it's today and already passed or just for clarity, showing next week if today
            if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.WEEK_OF_YEAR, 1)
        }
        "monthly" -> {
            if (cal.get(Calendar.DAY_OF_MONTH) >= rt.dayOfMonth) {
                cal.add(Calendar.MONTH, 1)
            }
            cal.set(Calendar.DAY_OF_MONTH, rt.dayOfMonth)
        }
        "yearly" -> {
            cal.set(Calendar.MONTH, rt.dayOfWeek - 1)
            cal.set(Calendar.DAY_OF_MONTH, rt.dayOfMonth)
            if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.YEAR, 1)
        }
    }
    return sdf.format(cal.time)
}

@Composable
fun AddRecurringDialog(
    rt: RecurringTransaction? = null,
    categories: List<Category>,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onAdd: (RecurringTransaction) -> Unit
) {
    // Simplified dialog for adding/editing recurring transactions
    // In a real app, this would be a full bottom sheet or dialog with proper validation
    var name by remember { mutableStateOf(rt?.name ?: "") }
    var amount by remember { mutableStateOf(rt?.amount?.toString() ?: "") }
    var selectedType by remember { mutableStateOf(rt?.type ?: "expense") }
    var frequency by remember { mutableStateOf(rt?.frequency ?: "monthly") }
    var dayOfMonth by remember { mutableIntStateOf(rt?.dayOfMonth ?: 1) }
    var dayOfWeek by remember { mutableIntStateOf(rt?.dayOfWeek ?: 1) }
    var selectedCategoryId by remember { mutableStateOf(rt?.category ?: categories.firstOrNull()?.name ?: "Miscellaneous") }
    var selectedAccountId by remember { mutableStateOf(rt?.accountId ?: accounts.firstOrNull()?.id ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rt == null) "Add Recurring" else "Edit Recurring") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                TextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                TextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") })
                
                Row(modifier = Modifier.fillMaxWidth()) {
                    FilterChip(selected = selectedType == "expense", onClick = { selectedType = "expense" }, label = { Text("Expense") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = selectedType == "income", onClick = { selectedType = "income" }, label = { Text("Income") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = selectedType == "transfer", onClick = { selectedType = "transfer" }, label = { Text("Transfer") })
                }

                // Frequency Selectors
                Text("Frequency", style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("daily", "weekly", "monthly", "yearly").forEach { freq ->
                        FilterChip(
                            selected = frequency == freq, 
                            onClick = { frequency = freq }, 
                            label = { Text(freq.replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amountVal = amount.toDoubleOrNull() ?: 0.0
                val newRt = RecurringTransaction(
                    id = rt?.id ?: UUID.randomUUID().toString(),
                    name = name,
                    amount = amountVal,
                    type = selectedType,
                    frequency = frequency,
                    dayOfMonth = dayOfMonth,
                    dayOfWeek = dayOfWeek,
                    category = selectedCategoryId,
                    accountId = selectedAccountId,
                    isActive = rt?.isActive ?: true,
                    lastExecuted = rt?.lastExecuted ?: "",
                    startDate = rt?.startDate ?: System.currentTimeMillis().toString(),
                    note = rt?.note ?: ""
                )
                onAdd(newRt)
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
