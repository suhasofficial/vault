package com.suhasofficially.vault.ui.theme

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.RecurringTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val recurringTransactions by viewModel.recurringTransactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = Color(0xFFC6FF00)

    var showAddSheet by remember { mutableStateOf(false) }
    var rtToEdit by remember { mutableStateOf<RecurringTransaction?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: All, 1: Income, 2: Expense

    val filteredTransactions = when (selectedTab) {
        1 -> recurringTransactions.filter { it.type == "income" }
        2 -> recurringTransactions.filter { it.type == "expense" }
        else -> recurringTransactions
    }

    val totalIncome = recurringTransactions.filter { it.isActive && it.type == "income" }.sumOf { it.amount }
    val totalExpense = recurringTransactions.filter { it.isActive && it.type == "expense" }.sumOf { it.amount }

    Scaffold(
        containerColor = if (isDarkMode) Color.Black else Color(0xFFF5F5F5),
        topBar = {
            TopAppBar(
                title = { Text("Recurring Transactions", color = if (isDarkMode) Color.White else Color.Black) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = if (isDarkMode) Color.White else Color.Black)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = accentColor,
                contentColor = Color.Black,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Recurring")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // Header Summary
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Active Monthly Income", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        Text(formatCurrency(totalIncome, currencySymbol), color = LimeGreen, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Active Monthly Expense", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        Text(formatCurrency(totalExpense, currencySymbol), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }

            // Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = accentColor,
                divider = {}
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("ALL") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("INCOME") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("EXPENSE") })
            }

            if (filteredTransactions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray.copy(alpha = 0.3f))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("No recurring transactions", color = Color.Gray)
                        TextButton(onClick = { showAddSheet = true }) {
                            Text("Add First", color = accentColor)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredTransactions) { rt ->
                        RecurringTransactionCard(
                            rt = rt,
                            categories = categories,
                            accounts = accounts,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            onEdit = { rtToEdit = rt },
                            onDelete = { viewModel.deleteRecurringTransaction(rt) },
                            onToggle = { viewModel.updateRecurringTransaction(rt.copy(isActive = it)) },
                            onExecuteNow = { viewModel.executeRecurringNow(rt) }
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet || rtToEdit != null) {
        AddRecurringSheet(
            rt = rtToEdit,
            categories = categories,
            accounts = accounts,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { 
                showAddSheet = false
                rtToEdit = null
            },
            onSave = { name, amount, type, cat, accId, freq, dayM, dayW, start, note ->
                if (rtToEdit != null) {
                    viewModel.updateRecurringTransaction(rtToEdit!!.copy(
                        name = name, amount = amount, type = type,
                        category = cat, accountId = accId, frequency = freq,
                        dayOfMonth = dayM, dayOfWeek = dayW, startDate = start, note = note
                    ))
                } else {
                    viewModel.addRecurringTransaction(name, amount, type, cat, accId, freq, dayM, dayW, start, note)
                }
                showAddSheet = false
                rtToEdit = null
            }
        )
    }
}

@Composable
fun RecurringTransactionCard(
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
                CategoryIcon(
                    iconId = category?.icon ?: "miscellaneous",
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
                        fontWeight = FontWeight.ExtraBold,
                        color = if (rt.type == "income") LimeGreen else Color.Red
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = rt.isActive,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(checkedTrackColor = accentColor),
                        modifier = Modifier.scale(0.8f)
                    )
                    Text(if (rt.isActive) "Active" else "Paused", style = MaterialTheme.typography.labelSmall, color = if (rt.isActive) accentColor else Color.Gray)
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showExecuteConfirm = true }) { Icon(Icons.Default.PlayArrow, contentDescription = "Execute Now", tint = accentColor, modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.Gray, modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = { showDeleteConfirm = true }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red.copy(alpha = 0.7f), modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Recurring Transaction?") },
            text = { Text("This will stop future automatic transactions. Past transactions will not be affected.") },
            confirmButton = {
                TextButton(onClick = { 
                    onDelete()
                    showDeleteConfirm = false
                }) { Text("DELETE", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("CANCEL") }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
        )
    }

    if (showExecuteConfirm) {
        AlertDialog(
            onDismissRequest = { showExecuteConfirm = false },
            title = { Text("Execute Now?") },
            text = { Text("Add ${formatCurrency(rt.amount, currencySymbol)} ${rt.name} ${rt.type} to ${account?.name ?: "account"} now?") },
            confirmButton = {
                TextButton(onClick = { 
                    onExecuteNow()
                    Toast.makeText(context, "${rt.name} executed ✓", Toast.LENGTH_SHORT).show()
                    showExecuteConfirm = false
                }) { Text("ADD NOW", color = accentColor) }
            },
            dismissButton = {
                TextButton(onClick = { showExecuteConfirm = false }) { Text("CANCEL") }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
        )
    }
}

fun getFrequencyText(rt: RecurringTransaction): String {
    return when (rt.frequency) {
        "daily" -> "day"
        "weekly" -> {
            val days = listOf("", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            days.getOrNull(rt.dayOfWeek) ?: "week"
        }
        "monthly" -> "${rt.dayOfMonth}${getDaySuffix(rt.dayOfMonth)} of month"
        "yearly" -> {
            val months = listOf("", "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            "${months.getOrNull(rt.dayOfWeek)} ${rt.dayOfMonth}"
        }
        else -> rt.frequency
    }
}

fun getNextExecutionDate(rt: RecurringTransaction): String {
    val calendar = Calendar.getInstance()
    val today = calendar.get(Calendar.DAY_OF_MONTH)
    val sdf = SimpleDateFormat("MMM d", Locale.getDefault())

    when (rt.frequency) {
        "daily" -> {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            return "Tomorrow"
        }
        "weekly" -> {
            var daysToAdd = rt.dayOfWeek - calendar.get(Calendar.DAY_OF_WEEK)
            if (daysToAdd <= 0) daysToAdd += 7
            calendar.add(Calendar.DAY_OF_YEAR, daysToAdd)
        }
        "monthly" -> {
            if (rt.dayOfMonth > today) {
                calendar.set(Calendar.DAY_OF_MONTH, rt.dayOfMonth)
            } else {
                calendar.add(Calendar.MONTH, 1)
                calendar.set(Calendar.DAY_OF_MONTH, rt.dayOfMonth)
            }
        }
        "yearly" -> {
            val month = rt.dayOfWeek - 1 // We reused dayOfWeek for month in worker
            calendar.set(Calendar.MONTH, month)
            calendar.set(Calendar.DAY_OF_MONTH, rt.dayOfMonth)
            if (calendar.timeInMillis < System.currentTimeMillis()) {
                calendar.add(Calendar.YEAR, 1)
            }
        }
    }
    
    val nextDate = calendar.time
    val todayDate = Calendar.getInstance().time
    val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }.time
    
    return when {
        SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(nextDate) == SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(todayDate) -> "Today"
        SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(nextDate) == SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(tomorrow) -> "Tomorrow"
        else -> sdf.format(nextDate)
    }
}

private fun getDaySuffix(day: Int): String {
    if (day in 11..13) return "th"
    return when (day % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRecurringSheet(
    rt: RecurringTransaction?,
    categories: List<Category>,
    accounts: List<Account>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (String, Double, String, String, String, String, Int, Int, String, String) -> Unit
) {
    var name by remember { mutableStateOf(rt?.name ?: "") }
    var amount by remember { mutableStateOf(rt?.amount?.toString() ?: "") }
    var type by remember { mutableStateOf(rt?.type ?: "expense") }
    
    val filteredCategories = categories.filter { it.type == type && !it.name.trim().equals("Debt", ignoreCase = true) && !it.name.trim().equals("Loan", ignoreCase = true) }
    var selectedCategory by remember { mutableStateOf(rt?.category ?: filteredCategories.firstOrNull()?.name ?: "") }
    
    val uniqueAccounts = remember(accounts) { accounts.distinctBy { it.name } }
    var selectedAccountId by remember { mutableStateOf(rt?.accountId ?: uniqueAccounts.firstOrNull()?.id ?: "") }
    
    var frequency by remember { mutableStateOf(rt?.frequency ?: "monthly") }
    var dayOfMonth by remember { mutableIntStateOf(rt?.dayOfMonth ?: 1) }
    var dayOfWeek by remember { mutableIntStateOf(rt?.dayOfWeek ?: 2) } // Mon = 2
    var note by remember { mutableStateOf(rt?.note ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.Gray) }
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth().navigationBarsPadding()) {
            Text(if (rt == null) "New Recurring" else "Edit Recurring", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
            
            Spacer(modifier = Modifier.height(16.dp))

            // Type Toggle
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (isDarkMode) Color.Black else Color(0xFFEEEEEE)).padding(4.dp)) {
                listOf("income" to "INCOME", "expense" to "EXPENSE").forEach { (id, label) ->
                    val isSelected = type == id
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) accentColor else Color.Transparent)
                            .clickable { 
                                type = id 
                                selectedCategory = categories.filter { it.type == id && !it.name.trim().equals("Debt", ignoreCase = true) && !it.name.trim().equals("Loan", ignoreCase = true) }.firstOrNull()?.name ?: ""
                            }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (isSelected) Color.Black else Color.Gray, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (e.g. Salary, Netflix)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount ($currencySymbol)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            
            Spacer(modifier = Modifier.height(16.dp))
            Text("Category", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(filteredCategories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat.name,
                        onClick = { selectedCategory = cat.name },
                        label = { Text(cat.name) },
                        leadingIcon = {
                            CategoryIcon(
                                iconId = cat.icon,
                                size = 20.dp,
                                backgroundColors = Color.Transparent,
                                tint = if (selectedCategory == cat.name) accentColor else (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.7f)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accentColor.copy(alpha = 0.2f), selectedLabelColor = accentColor)
                    )
                }
            }

            Text("Account", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            val currentSelectedAccount = remember(selectedAccountId, accounts) { accounts.find { it.id == selectedAccountId } }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(uniqueAccounts) { acc ->
                    FilterChip(
                        selected = currentSelectedAccount?.name == acc.name,
                        onClick = { selectedAccountId = acc.id },
                        label = { Text(acc.name) },
                        leadingIcon = {
                            Text(acc.icon, fontSize = 14.sp)
                        },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accentColor.copy(alpha = 0.2f), selectedLabelColor = accentColor)
                    )
                }
            }

            Text("Frequency", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                listOf("daily", "weekly", "monthly", "yearly").forEach { freq ->
                    FilterChip(
                        selected = frequency == freq,
                        onClick = { frequency = freq },
                        label = { Text(freq.replaceFirstChar { it.uppercase() }) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accentColor, selectedLabelColor = Color.Black)
                    )
                }
            }

            if (frequency == "weekly") {
                val days = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    days.forEachIndexed { index, day ->
                        val isSelected = dayOfWeek == (index + 1)
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(if (isSelected) accentColor else Color.Transparent)
                                .clickable { dayOfWeek = index + 1 }.border(1.dp, if (isSelected) accentColor else Color.Gray, CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Text(day.take(1), color = if (isSelected) Color.Black else Color.Gray, fontSize = 12.sp) }
                    }
                }
            }

            if (frequency == "monthly") {
                Text("Day of Month: $dayOfMonth", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                Slider(value = dayOfMonth.toFloat(), onValueChange = { dayOfMonth = it.toInt() }, valueRange = 1f..31f, steps = 30, colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor))
            }

            if (frequency == "yearly") {
                val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(months.indices.toList()) { mIndex ->
                        FilterChip(selected = dayOfWeek == (mIndex + 1), onClick = { dayOfWeek = mIndex + 1 }, label = { Text(months[mIndex]) })
                    }
                }
                Slider(value = dayOfMonth.toFloat(), onValueChange = { dayOfMonth = it.toInt() }, valueRange = 1f..31f, steps = 30)
            }

            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (Optional)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    if (name.isNotEmpty() && amount.isNotEmpty()) {
                        onSave(name, amount.toDoubleOrNull() ?: 0.0, type, selectedCategory, selectedAccountId, frequency, dayOfMonth, dayOfWeek, System.currentTimeMillis().toString(), note)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
            ) {
                Text("Save Recurring", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
