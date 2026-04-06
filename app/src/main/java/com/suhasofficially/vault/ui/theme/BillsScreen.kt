package com.suhasofficially.vault.ui.theme

import android.widget.Toast
import androidx.compose.animation.core.*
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Bill
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val bills by viewModel.bills.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = Color(0xFFC6FF00)

    var showAddSheet by remember { mutableStateOf(false) }
    var billToEdit by remember { mutableStateOf<Bill?>(null) }
    var billToPay by remember { mutableStateOf<Bill?>(null) }

    val calendar = Calendar.getInstance()
    val currentDay = calendar.get(Calendar.DAY_OF_MONTH)
    
    val sortedBills = bills.sortedWith(compareBy<Bill> { it.isPaid }.thenBy { it.dayOfMonth })
    val activeUnpaidBills = bills.filter { it.isActive && !it.isPaid }
    val totalUpcomingAmount = activeUnpaidBills.sumOf { it.amount }

    Scaffold(
        containerColor = if (isDarkMode) Color.Black else Color(0xFFF5F5F5),
        topBar = {
            TopAppBar(
                title = { Text("Bills & Reminders", color = if (isDarkMode) Color.White else Color.Black) },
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
                Icon(Icons.Default.Add, contentDescription = "Add Bill")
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
                        Text("Monthly Total", color = if (isDarkMode) Color.White.copy(alpha = 0.6f) else Color.Gray, style = MaterialTheme.typography.labelSmall)
                        Text(
                            formatCurrency(totalUpcomingAmount, currencySymbol),
                            style = MaterialTheme.typography.headlineMedium,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Upcoming", color = if (isDarkMode) Color.White.copy(alpha = 0.6f) else Color.Gray, style = MaterialTheme.typography.labelSmall)
                        Text(
                            "${activeUnpaidBills.size} Bills",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isDarkMode) Color.White else Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(sortedBills, key = { it.id }) { bill ->
                    BillCard(
                        bill = bill,
                        categories = categories,
                        currencySymbol = currencySymbol,
                        currentDay = currentDay,
                        isDarkMode = isDarkMode,
                        accentColor = accentColor,
                        onEdit = { billToEdit = bill },
                        onDelete = { viewModel.deleteBill(bill) },
                        onToggle = { viewModel.updateBill(bill.copy(isActive = it)) },
                        onPayClick = { 
                            if (!bill.isPaid) billToPay = bill
                            else viewModel.updateBill(bill.copy(isPaid = false))
                        }
                    )
                }
            }
        }
    }

    if (showAddSheet || billToEdit != null) {
        AddBillSheet(
            bill = billToEdit,
            categories = categories,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { 
                showAddSheet = false
                billToEdit = null
            },
            onSave = { name, desc, amount, cat, day, time, recurring, active ->
                if (billToEdit != null) {
                    viewModel.updateBill(billToEdit!!.copy(
                        name = name, description = desc, amount = amount,
                        category = cat, dayOfMonth = day, time = time,
                        isRecurring = recurring, isActive = active
                    ))
                } else {
                    viewModel.addBill(name, desc, amount, cat, day, time, recurring, active)
                }
                showAddSheet = false
                billToEdit = null
            }
        )
    }

    if (billToPay != null) {
        val context = LocalContext.current
        PayBillDialog(
            bill = billToPay!!,
            accounts = accounts,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { billToPay = null },
            onConfirm = { accountId ->
                viewModel.markBillAsPaid(billToPay!!, accountId)
                viewModel.updateBill(billToPay!!.copy(isPaid = true, lastPaidDate = System.currentTimeMillis().toString()))
                val accountName = accounts.find { it.id == accountId }?.name ?: "Account"
                Toast.makeText(context, "${formatCurrency(billToPay!!.amount, currencySymbol)} added to $accountName ✓", Toast.LENGTH_SHORT).show()
                billToPay = null
            }
        )
    }
}

@Composable
fun BillCard(
    bill: Bill,
    categories: List<Category>,
    currencySymbol: String,
    currentDay: Int,
    isDarkMode: Boolean,
    accentColor: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onPayClick: () -> Unit
) {
    val category = categories.find { it.name == bill.category }
    val daysLeft = bill.dayOfMonth - currentDay
    
    val badgeColor: Color
    val badgeTextColor = Color.White
    val badgeText: String
    var isPulsing = false

    if (bill.isPaid) {
        badgeColor = Color(0xFF4CAF50)
        badgeText = "Paid ✓"
    } else if (!bill.isActive) {
        badgeColor = Color.Gray
        badgeText = "Inactive"
    } else {
        when {
            daysLeft < 0 -> {
                badgeColor = Color.Red
                badgeText = "Overdue"
            }
            daysLeft == 0 -> {
                badgeColor = Color.Red
                badgeText = "Due Today"
                isPulsing = true
            }
            daysLeft < 3 -> {
                badgeColor = Color.Red
                badgeText = "Due soon"
            }
            daysLeft <= 7 -> {
                badgeColor = Color(0xFFFF9800) // Orange
                badgeText = "$daysLeft days left"
            }
            else -> {
                badgeColor = Color(0xFF4CAF50) // Green
                badgeText = "$daysLeft days left"
            }
        }
    }

    val alpha = if (bill.isPaid) 0.7f else 1f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha),
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Payment Checkbox
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, if (bill.isPaid) accentColor else Color.Gray, CircleShape)
                        .background(if (bill.isPaid) accentColor else Color.Transparent)
                        .clickable { onPayClick() },
                    contentAlignment = Alignment.Center
                ) {
                    if (bill.isPaid) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    }
                }
                
                Spacer(modifier = Modifier.width(16.dp))
                
                // Category Icon
                CategoryIcon(
                    iconId = category?.icon ?: "miscellaneous",
                    size = 40.dp,
                    backgroundColors = if (isDarkMode) Color(0xFF262626) else Color(0xFFF5F5F5),
                    tint = if (isDarkMode) Color.White else Color.Black
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(bill.name, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black, fontSize = 18.sp)
                    Text("Due ${bill.dayOfMonth}${getDaySuffix(bill.dayOfMonth)} • Every month", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                
                Text(
                    formatCurrency(bill.amount, currencySymbol),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkMode) Color.White else Color.Black,
                    fontSize = 18.sp
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                val pulseAlpha by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 0.5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(800, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "pulse"
                )

                Surface(
                    color = badgeColor,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.graphicsLayer { 
                        this.alpha = if (isPulsing) pulseAlpha else 1f 
                    }
                ) {
                    Text(
                        badgeText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeTextColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = bill.isActive,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(checkedTrackColor = accentColor),
                        modifier = Modifier.graphicsLayer { 
                            scaleX = 0.8f
                            scaleY = 0.8f
                        }
                    )
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.Gray, modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red.copy(alpha = 0.7f), modifier = Modifier.size(20.dp)) }
                }
            }
        }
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

@Composable
fun PayBillDialog(
    bill: Bill,
    accounts: List<Account>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
    var expanded by remember { mutableStateOf(false) }
    val selectedAccount = accounts.find { it.id == selectedAccountId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark as Paid?", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Do you want to add this as a transaction?", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(16.dp))
                Text(bill.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("${formatCurrency(bill.amount, currencySymbol)} — ${bill.category}", color = Color.Gray)
                
                Spacer(modifier = Modifier.height(16.dp))
                Text("From account:", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDarkMode) Color.Black.copy(alpha = 0.3f) else Color(0xFFF5F5F5))
                        .clickable { expanded = true }
                        .border(1.dp, Color.Gray.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(selectedAccount?.let { "${it.icon} ${it.name}" } ?: "Select Account", modifier = Modifier.weight(1f), color = if (isDarkMode) Color.White else Color.Black)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = if (isDarkMode) Color.White else Color.Black)
                    }
                    
                    DropdownMenu(
                        expanded = expanded, 
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.background(if (isDarkMode) Color(0xFF1A1A1A) else Color.White)
                    ) {
                        accounts.forEach { acc ->
                            DropdownMenuItem(
                                text = { Text("${acc.icon} ${acc.name}", color = if (isDarkMode) Color.White else Color.Black) },
                                onClick = {
                                    selectedAccountId = acc.id
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                Text("This will add an expense of ${formatCurrency(bill.amount, currencySymbol)} to your selected account.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedAccountId) },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
            ) { Text("Add Transaction", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = if (isDarkMode) Color.White else Color.Black) }
        },
        containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBillSheet(
    bill: Bill?,
    categories: List<Category>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String, Int, String, Boolean, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(bill?.name ?: "") }
    var amount by remember { mutableStateOf(bill?.amount?.toString() ?: "") }
    var selectedCategory by remember { mutableStateOf(bill?.category ?: categories.firstOrNull { it.type == "expense" }?.name ?: "Bills") }
    var dayOfMonth by remember { mutableIntStateOf(bill?.dayOfMonth ?: 1) }
    var isRecurring by remember { mutableStateOf(bill?.isRecurring ?: true) }
    var isActive by remember { mutableStateOf(bill?.isActive ?: true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.Gray) }
    ) {
        Column(modifier = Modifier.padding(24.dp).fillMaxWidth().navigationBarsPadding()) {
            Text(if (bill == null) "New Bill" else "Edit Bill", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Bill Name") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color.Gray.copy(alpha = 0.5f)
                )
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount ($currencySymbol)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color.Gray.copy(alpha = 0.5f)
                )
            )
            Spacer(modifier = Modifier.height(16.dp))

            Text("Category", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(categories.filter { it.type == "expense" }) { cat ->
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
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor.copy(alpha = 0.2f), 
                            selectedLabelColor = accentColor,
                            labelColor = if (isDarkMode) Color.White else Color.Black
                        )
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            Text("Day of Month: $dayOfMonth", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Slider(
                value = dayOfMonth.toFloat(),
                onValueChange = { dayOfMonth = it.toInt() },
                valueRange = 1f..31f,
                steps = 30,
                colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
            )

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Checkbox(checked = isRecurring, onCheckedChange = { isRecurring = it }, colors = CheckboxDefaults.colors(checkedColor = accentColor))
                Text("Recurring every month", color = if (isDarkMode) Color.White else Color.Black)
            }

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    if (name.isNotEmpty() && amount.isNotEmpty()) {
                        onSave(name, "", amount.toDoubleOrNull() ?: 0.0, selectedCategory, dayOfMonth, "09:00", isRecurring, isActive)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
            ) {
                Text("Save Bill", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
