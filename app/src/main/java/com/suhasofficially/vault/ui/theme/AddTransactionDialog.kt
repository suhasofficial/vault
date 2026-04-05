package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionDialog(
    viewModel: MainViewModel,
    accounts: List<Account>,
    initialType: String = "expense",
    transaction: VaultTransaction? = null,
    onDismiss: () -> Unit,
    onAdd: (String, String, Double, String, String, String, String, String?, String?) -> Unit
) {
    var name by remember { mutableStateOf(transaction?.name ?: "") }
    var description by remember { mutableStateOf(transaction?.description ?: "") }
    var amount by remember { mutableStateOf(transaction?.amount?.toString() ?: "") }
    var type by remember { mutableStateOf(transaction?.type ?: initialType) }
    
    val dateTimeSdf = SimpleDateFormat("dd / MM / yyyy", Locale.getDefault())
    val timeSdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    var dateMillis by remember { mutableStateOf(transaction?.date?.toLongOrNull() ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }

    val categories by viewModel.categories.collectAsState(initial = emptyList())
    // Remove "Debt" and "Loan" from categories if they exist
    val filteredCategories = categories.filter { it.type == type && it.name != "Debt" && it.name != "Loan" }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val activeDebts = debts.filter { !it.isSettled }
    var selectedDebt by remember { mutableStateOf<Debt?>(null) }
    var debtExpanded by remember { mutableStateOf(false) }
    var debtTab by remember { mutableIntStateOf(0) } // 0 for I Lent, 1 for I Borrowed

    // Initial selection logic for Category
    LaunchedEffect(filteredCategories, transaction) {
        if (transaction != null && selectedCategory == null) {
            selectedCategory = categories.find { it.name == transaction.category }
        }
        if (selectedCategory == null || selectedCategory?.type != type || selectedCategory?.name == "Debt") {
            selectedCategory = filteredCategories.firstOrNull()
        }
        
        if (transaction != null && selectedDebt == null) {
            selectedDebt = debts.find { it.id == transaction.debtId }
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
                }) { Text("OK") }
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

    if (showCalculator) {
        SimpleCalculatorDialog(
            initialValue = amount,
            onDismiss = { showCalculator = false },
            onConfirm = { 
                amount = it
                showCalculator = false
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
                .fillMaxHeight()
                .padding(top = 16.dp)
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)),
            color = Color.Black
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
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
                            .background(Color.White.copy(alpha = 0.2f))
                    )
                }
                
                // Scrollable Content including the button at the bottom
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Type Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1A1A1A))
                            .padding(4.dp)
                    ) {
                        listOf("expense" to "Expense", "income" to "Income", "transfer" to "Transfer").forEach { (id, label) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (type == id) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                                    .clickable { type = id }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    color = if (type == id) (viewModel.accentColor.collectAsState().value) else Color.White.copy(alpha = 0.4f),
                                    fontWeight = if (type == id) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Transaction Name (Title)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF111111))
                            .padding(16.dp)
                    ) {
                        BasicTextField(
                            value = name,
                            onValueChange = { name = it },
                            textStyle = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.fillMaxWidth(),
                            accentColor = viewModel.accentColor.collectAsState().value,
                            decorationBox = { innerTextField ->
                                if (name.isEmpty()) {
                                    Text("What is this for?", color = Color.White.copy(alpha = 0.2f), style = MaterialTheme.typography.titleLarge)
                                }
                                innerTextField()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Amount Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF111111))
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("₹", color = viewModel.accentColor.collectAsState().value, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.padding(end = 8.dp))
                                BasicTextField(
                                    value = amount,
                                    onValueChange = { 
                                        if (it.isEmpty() || it.replace(",", ".").toDoubleOrNull() != null) {
                                            amount = it.replace(",", ".")
                                        }
                                    },
                                    textStyle = MaterialTheme.typography.headlineMedium.copy(color = Color.White, fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f),
                                    accentColor = viewModel.accentColor.collectAsState().value,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    decorationBox = { innerTextField ->
                                        if (amount.isEmpty()) {
                                            Text("0", color = Color.White.copy(alpha = 0.1f), style = MaterialTheme.typography.headlineMedium)
                                        }
                                        innerTextField()
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        IconButton(
                            onClick = { showCalculator = true },
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF111111))
                        ) {
                            Icon(Icons.Default.Calculate, contentDescription = "Calculator", tint = viewModel.accentColor.collectAsState().value)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Description / Note
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF111111))
                            .padding(16.dp)
                    ) {
                        BasicTextField(
                            value = description,
                            onValueChange = { description = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                            modifier = Modifier.fillMaxWidth(),
                            accentColor = viewModel.accentColor.collectAsState().value,
                            decorationBox = { innerTextField ->
                                if (description.isEmpty()) {
                                    Text("Add a note (optional)", color = Color.White.copy(alpha = 0.2f), style = MaterialTheme.typography.bodyMedium)
                                }
                                innerTextField()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Date & Time Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF111111))
                                .clickable { showDatePicker = true }
                                .padding(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(dateTimeSdf.format(Date(dateMillis)), color = Color.White, fontSize = 14.sp)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(0.7f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF111111))
                                .clickable { showTimePicker = true }
                                .padding(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AccessTime, contentDescription = null, tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(timeSdf.format(Date(dateMillis)), color = Color.White, fontSize = 14.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Account Selection
                    SectionHeader("ACCOUNT")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        accounts.forEach { acc ->
                            AccountChip(
                                account = acc,
                                isSelected = selectedAccountId == acc.id,
                                accentColor = viewModel.accentColor.collectAsState().value,
                                onClick = { selectedAccountId = acc.id }
                            )
                        }
                    }

                    if (type == "transfer") {
                        Spacer(modifier = Modifier.height(12.dp))
                        SectionHeader("TO ACCOUNT")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        ) {
                            accounts.forEach { acc ->
                                AccountChip(
                                    account = acc,
                                    isSelected = targetAccountId == acc.id,
                                    accentColor = viewModel.accentColor.collectAsState().value,
                                    onClick = { targetAccountId = acc.id }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Category Selection (only for income/expense)
                    if (type != "transfer") {
                        SectionHeader("CATEGORY")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        ) {
                            filteredCategories.forEach { category ->
                                CategoryChip(
                                    category = category,
                                    isSelected = selectedCategory?.id == category.id,
                                    onClick = { 
                                        selectedCategory = category
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                        
                        // DEBT SECTION
                        ExpandableSection(
                            icon = Icons.Default.Handshake,
                            title = "Debt",
                            subtitle = selectedDebt?.personName ?: "Select Debt",
                            isExpanded = debtExpanded,
                            accentColor = viewModel.accentColor.collectAsState().value,
                            onToggle = { 
                                debtExpanded = !debtExpanded
                            }
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .padding(4.dp)
                                ) {
                                    listOf("I Lent", "I Borrowed").forEachIndexed { index, label ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (debtTab == index) Color.White.copy(alpha = 0.1f) else Color.Transparent)
                                                .clickable { debtTab = index }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(label, color = if (debtTab == index) (viewModel.accentColor.collectAsState().value) else Color.White.copy(alpha = 0.4f), fontSize = 13.sp)
                                        }
                                    }
                                }

                                val displayedDebts = activeDebts.filter { 
                                    if (debtTab == 0) it.type == "lent" else it.type == "borrowed"
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                ) {
                                    displayedDebts.forEach { debt ->
                                        Surface(
                                            onClick = { selectedDebt = debt },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selectedDebt?.id == debt.id) (viewModel.accentColor.collectAsState().value).copy(alpha = 0.15f) else Color(0xFF1A1A1A),
                                            border = BorderStroke(1.dp, if (selectedDebt?.id == debt.id) (viewModel.accentColor.collectAsState().value) else Color.White.copy(alpha = 0.05f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(if (debt.isBank) "🏦" else "👤", modifier = Modifier.padding(end = 6.dp))
                                                Text(debt.personName, color = Color.White, fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }

                                if (selectedDebt != null) {
                                    DebtLoanPreview(
                                        title = selectedDebt!!.personName,
                                        details = listOf(
                                            "Principal: ₹${selectedDebt!!.amount}",
                                            "Paid: ₹${selectedDebt!!.paidAmount} • Remaining: ₹${selectedDebt!!.remainingAmount}"
                                        ),
                                        onClear = { selectedDebt = null }
                                    )

                                    val amountVal = amount.toDoubleOrNull() ?: 0.0
                                    val debtTypeMatch = when {
                                        selectedDebt!!.type == "lent" && type == "income" -> "repayment"
                                        selectedDebt!!.type == "lent" && type == "expense" -> "warning"
                                        selectedDebt!!.type == "borrowed" && type == "expense" -> "repayment"
                                        selectedDebt!!.type == "borrowed" && type == "income" -> "warning"
                                        else -> null
                                    }

                                    if (debtTypeMatch == "repayment" && amountVal > 0) {
                                        Text(
                                            text = if (selectedDebt!!.type == "lent") "This income will reduce ${selectedDebt!!.personName}'s debt by ₹$amountVal"
                                                   else "This expense will reduce your debt to ${selectedDebt!!.personName} by ₹$amountVal",
                                            color = viewModel.accentColor.collectAsState().value,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                                        )
                                    } else if (debtTypeMatch == "warning") {
                                        Text(
                                            text = "⚠ Type mismatch: You are recording an ${type} for a '${selectedDebt!!.type}' debt. Are you sure?",
                                            color = Color.Yellow,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    
                    // Bottom Button Bar - Moved inside Scrollable Content
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val isSaveEnabled = name.isNotBlank() && amount.isNotBlank() && selectedAccountId.isNotBlank() && (type != "transfer" || targetAccountId.isNotBlank())
                        
                        Button(
                            onClick = {
                                if (isSaveEnabled) {
                                    val amountVal = amount.replace(",", ".").toDoubleOrNull() ?: 0.0
                                    if (type == "transfer") {
                                        onAdd(
                                            name.ifEmpty { "Transfer" },
                                            description,
                                            amountVal,
                                            "transfer",
                                            "Transfer",
                                            "$selectedAccountId->$targetAccountId",
                                            dateMillis.toString(),
                                            null,
                                            null
                                        )
                                    } else {
                                        val finalCategory = if (selectedDebt != null) "Debt" else (selectedCategory?.name ?: "Other")
                                        onAdd(
                                            name,
                                            description,
                                            amountVal,
                                            type,
                                            finalCategory,
                                            selectedAccountId,
                                            dateMillis.toString(),
                                            null, // loanId removed for now
                                            selectedDebt?.id
                                        )
                                    }
                                }
                            },
                            enabled = isSaveEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = viewModel.accentColor.collectAsState().value,
                                contentColor = Color.Black,
                                disabledContainerColor = Color.White.copy(alpha = 0.1f),
                                disabledContentColor = Color.White.copy(alpha = 0.3f)
                            )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (transaction != null) "Update transaction" else "Add transaction", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                        
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.4f),
        letterSpacing = 1.sp,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
fun AccountChip(
    account: Account,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) accentColor.copy(alpha = 0.15f) else Color(0xFF111111),
        border = BorderStroke(1.dp, if (isSelected) accentColor else Color.White.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AccountIcon(
                iconId = account.icon,
                size = 20.dp,
                backgroundColor = Color.Transparent,
                tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)
            )
            Text(
                account.name,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
fun ExpandableSection(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isExpanded: Boolean,
    accentColor: Color,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val rotation by animateFloatAsState(if (isExpanded) 180f else 0f)
    
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = Color.White.copy(alpha = 0.05f), thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = Color.White.copy(alpha = 0.4f), fontSize = 13.sp)
            }
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.3f),
                modifier = Modifier.rotate(rotation)
            )
        }
        
        AnimatedVisibility(visible = isExpanded) {
            Box(modifier = Modifier.padding(bottom = 16.dp)) {
                content()
            }
        }
    }
}

@Composable
fun DebtLoanPreview(
    title: String,
    details: List<String>,
    onClear: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onClear, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(16.dp))
                }
            }
            details.forEach { detail ->
                Text(detail, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
fun SimpleCalculatorDialog(
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var expression by remember { mutableStateOf(if (initialValue.isEmpty() || initialValue == "0") "" else initialValue) }
    val liveResult = remember(expression) {
        try {
            evaluateExpression(expression).let { 
                if (it % 1 == 0.0) it.toLong().toString() else it.toString()
            }
        } catch (e: Exception) {
            "0"
        }
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.9f),
        confirmButton = {
            TextButton(onClick = { 
                onConfirm(liveResult)
            }) { Text("OK", color = Color(0xFFC6FF00)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) }
        },
        title = { Text("Calculator", color = Color.White) },
        containerColor = Color(0xFF1A1A1A),
        text = {
            Column {
                // Expression
                Text(
                    text = expression.ifEmpty { "0" },
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Right
                )
                // Live Result
                Text(
                    text = liveResult,
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Right,
                    fontWeight = FontWeight.ExtraBold
                )
                
                val buttons = listOf(
                    listOf("7", "8", "9", "/"),
                    listOf("4", "5", "6", "*"),
                    listOf("1", "2", "3", "-"),
                    listOf("C", "0", ".", "+")
                )
                
                buttons.forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { char ->
                            Button(
                                onClick = {
                                    when (char) {
                                        "C" -> expression = ""
                                        else -> {
                                            // Prevent multiple consecutive operators
                                            if (char in "+-*/" && expression.isNotEmpty() && expression.last() in "+-*/") {
                                                expression = expression.dropLast(1) + char
                                            } else {
                                                expression += char
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (char in "+-*/") Color(0xFFC6FF00).copy(alpha = 0.2f) else if (char == "C") Color.Red.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.1f),
                                    contentColor = if (char in "+-*/") Color(0xFFC6FF00) else if (char == "C") Color.Red else Color.White
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(char, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        
                        // Add backspace button in the last row
                        if (rowIndex == buttons.lastIndex) {
                            Button(
                                onClick = {
                                    if (expression.isNotEmpty()) {
                                        expression = expression.dropLast(1)
                                    }
                                },
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.1f),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    )
}

// Very basic expression evaluator (supports +, -, *, /)
fun evaluateExpression(expr: String): Double {
    if (expr.isEmpty()) return 0.0
    
    try {
        val parts = mutableListOf<String>()
        var current = ""
        expr.forEach { char ->
            if (char in "+-*/") {
                if (current.isNotEmpty()) parts.add(current)
                parts.add(char.toString())
                current = ""
            } else {
                current += char
            }
        }
        if (current.isNotEmpty()) parts.add(current)
        
        if (parts.isEmpty()) return 0.0
        
        var result = parts[0].toDoubleOrNull() ?: 0.0
        var i = 1
        while (i < parts.size) {
            val op = parts[i]
            val nextVal = parts.getOrNull(i + 1)?.toDoubleOrNull() ?: 0.0
            
            // If the operator is at the end (no next value), just return current result
            if (i + 1 >= parts.size && op in "+-*/") break

            result = when (op) {
                "+" -> result + nextVal
                "-" -> result - nextVal
                "*" -> result * nextVal
                "/" -> if (nextVal != 0.0) result / nextVal else result
                else -> result
            }
            i += 2
        }
        return result
    } catch (e: Exception) {
        return 0.0
    }
}

@Composable
fun CategoryChip(
    category: Category,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val categoryColor = try {
        Color(android.graphics.Color.parseColor(category.color))
    } catch (e: Exception) {
        Color(0xFFC6FF00)
    }

    val borderColor = if (isSelected) categoryColor else categoryColor.copy(alpha = 0.3f)
    val bgColor = if (isSelected) categoryColor.copy(alpha = 0.2f) else Color(0xFF111111)
    
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CategoryIcon(
                iconId = category.icon,
                categoryColor = category.color,
                size = 20.dp
            )
            Text(
                category.name,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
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
    accentColor: Color,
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
        cursorBrush = SolidColor(accentColor),
        decorationBox = decorationBox
    )
}
