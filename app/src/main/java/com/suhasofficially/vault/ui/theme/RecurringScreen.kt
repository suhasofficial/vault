package com.suhasofficially.vault.ui.theme

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = Color(0xFFC6FF00)

    var showAddSheet by remember { mutableStateOf(false) }
    var rtToEdit by remember { mutableStateOf<RecurringTransaction?>(null) }

    val activeRecurring = recurringTransactions.filter { it.isActive }
    val totalMonthlyAmount = activeRecurring.sumOf { rt ->
        when (rt.frequency) {
            "daily" -> rt.amount * 30
            "weekly" -> rt.amount * 4
            "monthly" -> rt.amount
            "yearly" -> rt.amount / 12
            else -> rt.amount
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text("RECURRING TRANSACTIONS", style = MaterialTheme.typography.labelSmall, color = accentColor, fontWeight = FontWeight.Bold)
                        Text("Automatic entries", style = MaterialTheme.typography.titleMedium, color = if (isDarkMode) Color.White else Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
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
        },
        containerColor = if (isDarkMode) Color.Black else Color(0xFFF8F9FA)
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            // Header Summary Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .border(BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)), RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Est. Monthly Impact", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        Text(
                            formatCurrency(totalMonthlyAmount, currencySymbol),
                            style = MaterialTheme.typography.headlineSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Active Tasks", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        Text(
                            "${activeRecurring.size}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = if (isDarkMode) Color.White else Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (recurringTransactions.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Autorenew, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray.copy(alpha = 0.3f))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("No recurring transactions yet", color = Color.Gray)
                        Text("Automatic bills, rent or subscriptions", style = MaterialTheme.typography.bodySmall, color = Color.Gray.copy(alpha = 0.7f))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp)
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
    }

    if (showAddSheet) {
        AddRecurringBottomSheet(
            viewModel = viewModel,
            onDismiss = { showAddSheet = false }
        )
    }

    if (rtToEdit != null) {
        AddRecurringBottomSheet(
            viewModel = viewModel,
            rt = rtToEdit,
            onDismiss = { rtToEdit = null }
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

    val borderColor = if (rt.type == "income") accentColor.copy(alpha = 0.3f) else Color.Red.copy(alpha = 0.3f)
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
        shape = RoundedCornerShape(20.dp)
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
                    backgroundColors = if (isDarkMode) Color(0xFF262626) else Color(0xFFF5F5F5),
                    tint = if (isDarkMode) Color.White else Color.Black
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
                        color = if (rt.type == "income") accentColor else if (rt.type == "transfer") Color(0xFF18FFFF) else Color.Red
                    )
                    Switch(
                        checked = rt.isActive,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(checkedTrackColor = accentColor),
                        modifier = Modifier.graphicsLayer { 
                            scaleX = 0.8f
                            scaleY = 0.8f
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color.Gray.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row {
                    TextButton(onClick = { showExecuteConfirm = true }, enabled = rt.isActive) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp), tint = accentColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Run Now", fontSize = 12.sp, color = accentColor)
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(20.dp), tint = Color.Gray)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(20.dp), tint = Color.Red.copy(alpha = 0.7f))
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
                TextButton(onClick = onDelete) { Text("Delete", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = if (isDarkMode) Color.White else Color.Black) }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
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
                }) { Text("Run", color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showExecuteConfirm = false }) { Text("Cancel", color = if (isDarkMode) Color.White else Color.Black) }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddRecurringBottomSheet(
    viewModel: MainViewModel,
    rt: RecurringTransaction? = null,
    onDismiss: () -> Unit
) {
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = Color(0xFFC6FF00)

    var name by remember { mutableStateOf(rt?.name ?: "") }
    var amount by remember { mutableStateOf(rt?.amount?.toString() ?: "") }
    var selectedType by remember { mutableStateOf(rt?.type ?: "expense") }
    var frequency by remember { mutableStateOf(rt?.frequency ?: "monthly") }
    var dayOfMonth by remember { mutableIntStateOf(rt?.dayOfMonth ?: 1) }
    var dayOfWeek by remember { mutableIntStateOf(rt?.dayOfWeek ?: 1) }
    var selectedCategory by remember { mutableStateOf(rt?.category ?: categories.firstOrNull { it.type == selectedType }?.name ?: "Miscellaneous") }
    var selectedAccountId by remember { mutableStateOf(rt?.accountId ?: accounts.firstOrNull()?.id ?: "") }
    var note by remember { mutableStateOf(rt?.note ?: "") }

    val backgroundColor = if (isDarkMode) Color.Black else Color.White
    val textColor = if (isDarkMode) Color.White else Color.Black

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 16.dp)
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)),
            color = backgroundColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
            ) {
                // Top Header / Dismiss Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (isDarkMode) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.1f))
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(if (rt == null) "New Recurring Entry" else "Edit Recurring Entry", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = textColor)
                    Spacer(modifier = Modifier.height(24.dp))

                    Text("TRANSACTION TYPE", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    FlowRow(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("expense", "income", "transfer").forEach { lType ->
                            FilterChip(
                                selected = selectedType == lType,
                                onClick = { 
                                    selectedType = lType
                                    if (lType != "transfer") {
                                        selectedCategory = categories.firstOrNull { it.type == lType }?.name ?: "Miscellaneous"
                                    } else {
                                        selectedCategory = "Transfer"
                                    }
                                },
                                label = { Text(lType.replaceFirstChar { it.uppercase() }) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accentColor.copy(alpha = 0.2f),
                                    selectedLabelColor = accentColor,
                                    labelColor = textColor
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        placeholder = { Text("e.g. Monthly Rent, Spotify") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
                            unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Amount ($currencySymbol)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
                            unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                    Text("FREQUENCY", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    FlowRow(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("daily", "weekly", "monthly", "yearly").forEach { freq ->
                            FilterChip(
                                selected = frequency == freq,
                                onClick = { frequency = freq },
                                label = { Text(freq.replaceFirstChar { it.uppercase() }) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accentColor.copy(alpha = 0.2f),
                                    selectedLabelColor = accentColor,
                                    labelColor = textColor
                                )
                            )
                        }
                    }

                    if (frequency == "weekly") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("DAY OF WEEK", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        val days = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                        FlowRow(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            days.forEachIndexed { index, day ->
                                FilterChip(
                                    selected = dayOfWeek == index + 1,
                                    onClick = { dayOfWeek = index + 1 },
                                    label = { Text(day) }
                                )
                            }
                        }
                    } else if (frequency == "monthly" || frequency == "yearly") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("DAY OF MONTH: $dayOfMonth", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        Slider(
                            value = dayOfMonth.toFloat(),
                            onValueChange = { dayOfMonth = it.toInt() },
                            valueRange = 1f..31f,
                            steps = 30,
                            colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
                        )
                    }

                    if (selectedType != "transfer") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("CATEGORY", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        ) {
                            categories.filter { it.type == selectedType }.forEach { cat ->
                                CategoryChip(
                                    category = cat,
                                    isSelected = selectedCategory == cat.name,
                                    onClick = { selectedCategory = cat.name }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("ACCOUNT", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        accounts.forEach { acc ->
                            AccountChip(
                                account = acc,
                                isSelected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
                            unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )

                    Spacer(modifier = Modifier.height(32.dp))
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                if (name.isNotEmpty() && amount.isNotEmpty()) {
                                    val amountVal = amount.toDoubleOrNull() ?: 0.0
                                    val newRt = RecurringTransaction(
                                        id = rt?.id ?: UUID.randomUUID().toString(),
                                        name = name,
                                        amount = amountVal,
                                        type = selectedType,
                                        frequency = frequency,
                                        dayOfMonth = dayOfMonth,
                                        dayOfWeek = dayOfWeek,
                                        category = selectedCategory,
                                        accountId = selectedAccountId,
                                        isActive = rt?.isActive ?: true,
                                        lastExecuted = rt?.lastExecuted ?: "",
                                        startDate = rt?.startDate ?: System.currentTimeMillis().toString(),
                                        note = note
                                    )
                                    viewModel.updateRecurringTransaction(newRt)
                                    onDismiss()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Entry", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFF3F4F6))
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize", tint = textColor)
                        }
                    }
                }
            }
        }
    }
}
