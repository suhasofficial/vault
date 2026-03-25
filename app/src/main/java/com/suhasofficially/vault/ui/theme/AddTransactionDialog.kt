package com.suhasofficially.vault.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.Transaction
import com.suhasofficially.vault.ui.theme.Black
import com.suhasofficially.vault.ui.theme.DarkGrey
import com.suhasofficially.vault.ui.theme.LimeGreen
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionDialog(
    viewModel: MainViewModel,
    accounts: List<Account>,
    initialType: String = "expense",
    transaction: Transaction? = null,
    onDismiss: () -> Unit,
    onAdd: (String, Double, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(transaction?.name ?: "") }
    var amount by remember { mutableStateOf(transaction?.amount?.toString() ?: "") }
    var type by remember { mutableStateOf(transaction?.type ?: initialType) }
    
    val dateTimeSdf = SimpleDateFormat("dd / MM / yyyy  HH:mm", Locale.getDefault())
    var dateMillis by remember { mutableStateOf(transaction?.date?.toLongOrNull() ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val filteredCategories = categories.filter { it.type == type }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    
    // Initial selection logic for Category
    LaunchedEffect(filteredCategories, transaction) {
        if (transaction != null && selectedCategory == null) {
            selectedCategory = categories.find { it.name == transaction.category }
        }
        if (selectedCategory == null || selectedCategory?.type != type) {
            selectedCategory = filteredCategories.firstOrNull()
        }
    }

    var selectedAccountId by remember { mutableStateOf(transaction?.accountId ?: "") }
    var targetAccountId by remember { mutableStateOf("") }
    var accountExpanded by remember { mutableStateOf(false) }
    var targetAccountExpanded by remember { mutableStateOf(false) }

    // Update selected accounts when accounts list becomes available
    LaunchedEffect(accounts) {
        if (transaction == null) {
            if (selectedAccountId.isEmpty() && accounts.isNotEmpty()) {
                selectedAccountId = accounts.first().id
            }
            if (targetAccountId.isEmpty() && accounts.isNotEmpty()) {
                targetAccountId = if (accounts.size > 1) accounts[1].id else accounts[0].id
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selectedDate = datePickerState.selectedDateMillis ?: dateMillis
                    val calendar = Calendar.getInstance()
                    val timeCalendar = Calendar.getInstance().apply { timeInMillis = dateMillis }
                    calendar.timeInMillis = selectedDate
                    calendar.set(Calendar.HOUR_OF_DAY, timeCalendar.get(Calendar.HOUR_OF_DAY))
                    calendar.set(Calendar.MINUTE, timeCalendar.get(Calendar.MINUTE))
                    dateMillis = calendar.timeInMillis
                    showDatePicker = false
                    showTimePicker = true
                }) { Text("Next") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val calendar = Calendar.getInstance().apply { timeInMillis = dateMillis }
        val timePickerState = rememberTimePickerState(
            initialHour = calendar.get(Calendar.HOUR_OF_DAY),
            initialMinute = calendar.get(Calendar.MINUTE)
        )
        
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val finalCalendar = Calendar.getInstance().apply { timeInMillis = dateMillis }
                    finalCalendar.set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                    finalCalendar.set(Calendar.MINUTE, timePickerState.minute)
                    dateMillis = finalCalendar.timeInMillis
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            },
            text = {
                TimePicker(state = timePickerState)
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.95f)
                .padding(top = 16.dp)
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)),
            color = Color(0xFF0D0D0D)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                        .align(Alignment.CenterHorizontally)
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Text(
                    text = if (transaction != null) "Edit Transaction" else when(type) {
                        "expense" -> "Add Expense"
                        "income" -> "Add Income"
                        else -> "Transfer Money"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                
                Spacer(modifier = Modifier.height(24.dp))

                // Type Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A1A1A))
                        .padding(4.dp)
                ) {
                    listOf("expense" to "Expense", "income" to "Income", "transfer" to "Transfer").forEach { (id, label) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (type == id) Color.White.copy(alpha = 0.1f) else Color.Transparent)
                                .clickable { type = id }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (type == id) LimeGreen else Color.White.copy(alpha = 0.4f),
                                fontWeight = if (type == id) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                
                // Amount Field
                TransactionLabel("AMOUNT ( ₹ )")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A1A1A))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            value = amount,
                            onValueChange = { 
                                if (it.isEmpty() || it.replace(",", ".").toDoubleOrNull() != null) {
                                    amount = it.replace(",", ".")
                                }
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            decorationBox = { innerTextField ->
                                if (amount.isEmpty()) {
                                    Text("0", color = Color.White.copy(alpha = 0.3f), style = MaterialTheme.typography.bodyLarge)
                                }
                                innerTextField()
                            }
                        )
                        Icon(Icons.Default.UnfoldMore, contentDescription = null, tint = Color.White.copy(alpha = 0.6f))
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Description Field
                TransactionLabel("DESCRIPTION")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A1A1A))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { innerTextField ->
                            if (name.isEmpty()) {
                                Text(if (type == "transfer") "Transfer note..." else "Coffee, Rent...", color = Color.White.copy(alpha = 0.3f), style = MaterialTheme.typography.bodyLarge)
                            }
                            innerTextField()
                        }
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                if (type != "transfer") {
                    // Category Chip Row
                    TransactionLabel("CATEGORY")
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(filteredCategories) { category ->
                            CategoryChip(
                                category = category,
                                isSelected = selectedCategory?.id == category.id,
                                onClick = { selectedCategory = category }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                
                // Account Picker
                TransactionLabel(if (type == "transfer") "FROM ACCOUNT" else "ACCOUNT")
                val selectedAccount = accounts.find { it.id == selectedAccountId }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A1A1A))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .clickable { accountExpanded = true }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (selectedAccount != null) "${selectedAccount.icon} ${selectedAccount.name}" else "Select Account",
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    DropdownMenu(
                        expanded = accountExpanded,
                        onDismissRequest = { accountExpanded = false },
                        modifier = Modifier.background(Color(0xFF1A1A1A))
                    ) {
                        accounts.forEach { acc ->
                            DropdownMenuItem(
                                text = { Text("${acc.icon} ${acc.name}", color = Color.White) },
                                onClick = {
                                    selectedAccountId = acc.id
                                    accountExpanded = false
                                }
                            )
                        }
                    }
                }
                
                if (type == "transfer") {
                    Spacer(modifier = Modifier.height(16.dp))
                    TransactionLabel("TO ACCOUNT")
                    val targetAccount = accounts.find { it.id == targetAccountId }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1A1A1A))
                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .clickable { targetAccountExpanded = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (targetAccount != null) "${targetAccount.icon} ${targetAccount.name}" else "Select Account",
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        
                        DropdownMenu(
                            expanded = targetAccountExpanded,
                            onDismissRequest = { targetAccountExpanded = false },
                            modifier = Modifier.background(Color(0xFF1A1A1A))
                        ) {
                            accounts.forEach { acc ->
                                DropdownMenuItem(
                                    text = { Text("${acc.icon} ${acc.name}", color = Color.White) },
                                    onClick = {
                                        targetAccountId = acc.id
                                        targetAccountExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Date Picker
                TransactionLabel("DATE & TIME")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A1A1A))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = dateTimeSdf.format(Date(dateMillis)),
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Color.White.copy(alpha = 0.6f))
                    }
                }
                
                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.height(32.dp))
                
                // Save Button
                val isSaveEnabled = name.isNotBlank() && amount.isNotBlank() && selectedAccountId.isNotBlank() && (type != "transfer" || targetAccountId.isNotBlank())
                
                Button(
                    onClick = {
                        if (isSaveEnabled) {
                            val amountVal = amount.replace(",", ".").toDoubleOrNull() ?: 0.0
                            if (type == "transfer") {
                                onAdd(
                                    name.ifEmpty { "Transfer" },
                                    amountVal,
                                    "transfer",
                                    "Transfer",
                                    "$selectedAccountId->$targetAccountId",
                                    dateMillis.toString()
                                )
                            } else {
                                onAdd(
                                    name,
                                    amountVal,
                                    type,
                                    selectedCategory?.name ?: "Other",
                                    selectedAccountId,
                                    dateMillis.toString()
                                )
                            }
                        }
                    },
                    enabled = isSaveEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LimeGreen,
                        contentColor = Black,
                        disabledContainerColor = Color.White.copy(alpha = 0.1f),
                        disabledContentColor = Color.White.copy(alpha = 0.3f)
                    )
                ) {
                    Text(if (transaction != null) "Update" else "Save", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                
                if (accounts.isEmpty()) {
                    Text(
                        "Please add an account first",
                        color = Color.Red,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally)
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.4f),
        letterSpacing = 1.sp,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
fun CategoryChip(
    category: Category,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) LimeGreen else Color.White.copy(alpha = 0.1f)
    val bgColor = if (isSelected) LimeGreen.copy(alpha = 0.05f) else Color(0xFF1A1A1A)
    
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(category.icon, fontSize = 16.sp)
            Text(
                category.name,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

// Basic text field for custom look
@Composable
fun BasicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    decorationBox: @Composable (@Composable () -> Unit) -> Unit = { innerTextField -> innerTextField() }
) {
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = textStyle,
        keyboardOptions = keyboardOptions,
        cursorBrush = SolidColor(LimeGreen),
        decorationBox = decorationBox
    )
}
