package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Bill
import com.suhasofficially.vault.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val bills by viewModel.bills.collectAsState(initial = emptyList())
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColorState by viewModel.accentColor.collectAsState()
    val currentAccent = if (isDarkMode) accentColorState else Color(0xFF7AB800)
    
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    
    var showAddBill by remember { mutableStateOf(false) }
    var billToEdit by remember { mutableStateOf<Bill?>(null) }
    var showDeleteConfirm by remember { mutableStateOf<Bill?>(null) }
    var showPayConfirm by remember { mutableStateOf<Bill?>(null) }

    val backgroundColor = if (isDarkMode) Color.Black else Color.White
    val textColor = if (isDarkMode) Color.White else Color.Black

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bills & Reminders", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = textColor
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = backgroundColor,
                    titleContentColor = textColor
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    billToEdit = null
                    showAddBill = true
                },
                containerColor = currentAccent,
                contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Bill")
            }
        },
        containerColor = backgroundColor
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (bills.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = Color.Gray.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("No bills added yet", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(bills) { bill ->
                        BillItem(
                            bill = bill,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = currentAccent,
                            onEdit = {
                                billToEdit = bill
                                showAddBill = true
                            },
                            onDelete = { showDeleteConfirm = bill },
                            onPay = { showPayConfirm = bill }
                        )
                    }
                }
            }

            if (showAddBill) {
                AddBillBottomSheet(
                    viewModel = viewModel,
                    bill = billToEdit,
                    onDismiss = {
                        showAddBill = false
                        billToEdit = null
                    }
                )
            }

            showDeleteConfirm?.let { bill ->
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = null },
                    title = { Text("Delete Bill") },
                    text = { Text("Are you sure you want to delete '${bill.name}'?") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.deleteBill(bill)
                                showDeleteConfirm = null
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                        ) { Text("Delete") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirm = null }) { Text("Cancel") }
                    },
                    containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
                )
            }

            showPayConfirm?.let { bill ->
                PayBillDialog(
                    bill = bill,
                    viewModel = viewModel,
                    isDarkMode = isDarkMode,
                    onDismiss = { showPayConfirm = null },
                    onConfirm = { accountId ->
                        viewModel.markBillAsPaid(bill, accountId)
                        showPayConfirm = null
                    }
                )
            }
        }
    }
}

@Composable
fun BillItem(
    bill: Bill,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPay: () -> Unit
) {
    val cardColor = if (isDarkMode) Color(0xFF1A1A1A) else Color(0xFFF3F4F6)
    val textColor = if (isDarkMode) Color.White else Color.Black

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(bill.name, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = textColor)
                    Text(bill.category, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Text(
                    "$currencySymbol${bill.amount}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = accentColor
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Color.Gray
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Due: ${bill.dayOfMonth}th of month", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp), tint = Color.Gray)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp), tint = Color.Red.copy(alpha = 0.7f))
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Button(
                onClick = onPay,
                modifier = Modifier.fillMaxWidth().height(40.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor, 
                    contentColor = if (accentColor.luminance() > 0.5f) Color.Black else Color.White
                )
            ) {
                Text("Mark as Paid", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PayBillDialog(
    bill: Bill,
    viewModel: MainViewModel,
    isDarkMode: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    var selectedAccountId by remember { mutableStateOf("") }
    val isDarkModeState by viewModel.isDarkMode.collectAsState()
    val accentColorState by viewModel.accentColor.collectAsState()
    val currentAccent = if (isDarkModeState) accentColorState else Color(0xFF7AB800)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm Payment") },
        text = {
            Column {
                Text("Select account to pay '${bill.name}' ($${bill.amount})")
                Spacer(modifier = Modifier.height(16.dp))
                accounts.forEach { account ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedAccountId = account.id }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedAccountId == account.id,
                            onClick = { selectedAccountId = account.id },
                            colors = RadioButtonDefaults.colors(selectedColor = currentAccent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${account.name} ($${account.balance})", color = if (isDarkMode) Color.White else Color.Black)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (selectedAccountId.isNotEmpty()) onConfirm(selectedAccountId) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = currentAccent, 
                    contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White
                )
            ) { Text("Add Transaction", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = if (isDarkMode) Color.White else Color.Black) }
        },
        containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
    )
}
