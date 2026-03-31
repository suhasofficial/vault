package com.suhasofficially.vault.ui.theme

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = Color(0xFFC6FF00)

    var selectedTab by remember { mutableIntStateOf(0) } // 0: I Lent, 1: I Borrowed
    var showAddSheet by remember { mutableStateOf(false) }

    val lentDebts = debts.filter { it.type == "lent" && !it.isSettled }
    val borrowedDebts = debts.filter { it.type == "borrowed" && !it.isSettled }
    
    val totalLent = lentDebts.sumOf { it.amount }
    val totalBorrowed = borrowedDebts.sumOf { it.amount }
    val netAmount = totalLent - totalBorrowed

    Scaffold(
        containerColor = if (isDarkMode) Color.Black else Color(0xFFF5F5F5),
        topBar = {
            TopAppBar(
                title = { Text("Debt Tracker", color = if (isDarkMode) Color.White else Color.Black) },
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
                Icon(Icons.Default.Add, contentDescription = "Add Debt")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // Summary Card
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("They Owe You", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                            Text(formatCurrency(totalLent, currencySymbol), color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("You Owe Them", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                            Text(formatCurrency(totalBorrowed, currencySymbol), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = Color.Gray.copy(alpha = 0.1f))
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Net Balance", color = if (isDarkMode) Color.White else Color.Black, fontWeight = FontWeight.Medium)
                        Text(formatCurrency(netAmount, currencySymbol), color = if (netAmount >= 0) Color(0xFF4CAF50) else Color.Red, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    }
                }
            }

            // Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = accentColor,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = accentColor
                    )
                },
                divider = {}
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("I LENT", fontWeight = FontWeight.Bold) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("I BORROWED", fontWeight = FontWeight.Bold) })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(if (selectedTab == 0) lentDebts else borrowedDebts) { debt ->
                    DebtCard(
                        debt = debt,
                        currencySymbol = currencySymbol,
                        isDarkMode = isDarkMode,
                        accentColor = accentColor,
                        onSettle = { accId -> viewModel.settleDebt(debt, accId) },
                        onDelete = { viewModel.deleteDebt(debt) },
                        accounts = accounts
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        AddDebtSheet(
            accounts = accounts,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { showAddSheet = false },
            onSave = { name, amt, type, date, desc, accId ->
                viewModel.addDebt(name, amt, type, date, "", desc, accId)
                showAddSheet = false
            }
        )
    }
}

@Composable
fun DebtCard(
    debt: Debt,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onSettle: (String) -> Unit,
    onDelete: () -> Unit,
    accounts: List<Account>
) {
    val context = LocalContext.current
    var showSettleDialog by remember { mutableStateOf(false) }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(debt.personName.take(1).uppercase(), fontWeight = FontWeight.Bold, color = accentColor)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(debt.personName, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                    Text(debt.description.ifEmpty { "No description" }, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Text(formatCurrency(debt.amount, currencySymbol), fontWeight = FontWeight.Bold, color = if (debt.type == "lent") Color(0xFF4CAF50) else Color.Red)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (debt.type == "lent") {
                    OutlinedButton(
                        onClick = {
                            val msg = "Hey ${debt.personName}! Just a reminder about the ${formatCurrency(debt.amount, currencySymbol)} I lent you. 😊"
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?text=${Uri.encode(msg)}"))
                            context.startActivity(intent)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = accentColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Remind", color = accentColor, fontSize = 12.sp)
                    }
                }
                
                Button(
                    onClick = { showSettleDialog = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor.copy(alpha = 0.1f), contentColor = accentColor)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (debt.type == "lent") "Settled" else "Mark Paid", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    if (showSettleDialog) {
        var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
        AlertDialog(
            onDismissRequest = { showSettleDialog = false },
            title = { Text("Select Account") },
            text = {
                Column {
                    Text("Which account was used for this settlement?", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(16.dp))
                    accounts.forEach { acc ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedAccId = acc.id }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedAccId == acc.id, onClick = { selectedAccId = acc.id }, colors = RadioButtonDefaults.colors(selectedColor = accentColor))
                            Text("${acc.icon} ${acc.name}", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { 
                    onSettle(selectedAccId)
                    showSettleDialog = false 
                }) { Text("CONFIRM", color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSettleDialog = false }) { Text("CANCEL") }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDebtSheet(
    accounts: List<Account>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (String, Double, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("lent") }
    var description by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White) {
        Column(modifier = Modifier.padding(24.dp).fillMaxWidth().navigationBarsPadding()) {
            Text("New Debt Entry", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
            Spacer(modifier = Modifier.height(24.dp))

            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (isDarkMode) Color.Black else Color(0xFFEEEEEE)).padding(4.dp)) {
                listOf("lent" to "I Lent", "borrowed" to "I Borrowed").forEach { (id, label) ->
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (type == id) (if (id == "lent") Color(0xFF4CAF50) else Color.Red).copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { type = id }.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (type == id) (if (id == "lent") Color(0xFF4CAF50) else Color.Red) else Color.Gray, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Person Name") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount ($currencySymbol)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = {
                    if (name.isNotEmpty() && amount.isNotEmpty()) {
                        onSave(name, amount.toDoubleOrNull() ?: 0.0, type, System.currentTimeMillis().toString(), description, selectedAccountId)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
            ) { Text("Save Entry", fontWeight = FontWeight.Bold) }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
