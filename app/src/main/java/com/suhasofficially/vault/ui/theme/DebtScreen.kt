package com.suhasofficially.vault.ui.theme

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = Color(0xFFC6FF00)
    val limeGreen = Color(0xFFC6FF00)

    var selectedTab by remember { mutableIntStateOf(0) } // 0: I Lent, 1: I Borrowed
    var showAddSheet by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<Debt?>(null) }

    val activeDebts = debts.filter { !it.isSettled }
    val lentDebts = activeDebts.filter { it.type == "lent" }
    val borrowedDebts = activeDebts.filter { it.type == "borrowed" }
    
    val totalLent = lentDebts.sumOf { calculateCurrentDebtTotal(it) }
    val totalBorrowed = borrowedDebts.sumOf { calculateCurrentDebtTotal(it) }
    val netAmount = totalLent - totalBorrowed

    Scaffold(
        containerColor = if (isDarkMode) Color.Black else Color(0xFFF5F5F5),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "DEBT TRACKER",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        letterSpacing = 2.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = if (isDarkMode) Color.White else Color.Black)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { 
                    editingDebt = null
                    showAddSheet = true 
                },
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
                            Text(formatCurrency(totalLent, currencySymbol), color = limeGreen, fontWeight = FontWeight.Bold, fontSize = 18.sp)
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
                        Text(formatCurrency(netAmount, currencySymbol), color = if (netAmount >= 0) limeGreen else Color.Red, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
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
                        limeGreen = limeGreen,
                        onSettle = { accId -> viewModel.settleDebt(debt, accId) },
                        onDelete = { viewModel.deleteDebt(debt) },
                        onEdit = { 
                            editingDebt = debt
                            showAddSheet = true
                        },
                        accounts = accounts
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        AddDebtSheet(
            editingDebt = editingDebt,
            accounts = accounts,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { 
                showAddSheet = false
                editingDebt = null
            },
            onSave = { name, amt, type, desc, accId, isBank, interest, intType, compFreq, repayFreq ->
                if (editingDebt != null) {
                    viewModel.updateDebt(editingDebt!!.copy(
                        personName = name,
                        amount = amt,
                        type = type,
                        description = desc,
                        accountId = accId,
                        isBank = isBank,
                        interestRate = interest,
                        interestType = intType,
                        compoundingFrequency = compFreq,
                        repaymentFrequency = repayFreq
                    ))
                } else {
                    viewModel.addDebtProfessional(name, amt, type, desc, accId, isBank, interest, intType, compFreq, repayFreq)
                }
                showAddSheet = false
                editingDebt = null
            }
        )
    }
}

fun calculateCurrentDebtTotal(debt: Debt): Double {
    if (debt.interestRate <= 0) return debt.amount
    
    val startDate = debt.date.toLongOrNull() ?: System.currentTimeMillis()
    val days = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - startDate).coerceAtLeast(0)
    val years = days.toDouble() / 365.0
    
    return if (debt.interestType == "simple") {
        debt.amount * (1 + (debt.interestRate / 100.0) * years)
    } else {
        // Compound Interest: A = P(1 + r/n)^(nt)
        val n = when (debt.compoundingFrequency) {
            "monthly" -> 12.0
            "quarterly" -> 4.0
            "annually" -> 1.0
            else -> 12.0
        }
        debt.amount * (1 + (debt.interestRate / 100.0) / n).pow(n * years)
    }
}

@Composable
fun DebtCard(
    debt: Debt,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    limeGreen: Color,
    onSettle: (String) -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    accounts: List<Account>
) {
    val context = LocalContext.current
    var showSettleDialog by remember { mutableStateOf(false) }
    val currentTotal = calculateCurrentDebtTotal(debt)
    val interestAccrued = currentTotal - debt.amount
    
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onEdit() },
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (debt.isBank) Icons.Default.AccountBalance else Icons.Default.Person,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(debt.personName, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = accentColor.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                debt.interestType.uppercase(), 
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                fontSize = 8.sp, 
                                fontWeight = FontWeight.Bold, 
                                color = accentColor
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(debt.description.ifEmpty { "No description" }, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatCurrency(currentTotal, currencySymbol), fontWeight = FontWeight.Bold, color = if (debt.type == "lent") limeGreen else Color.Red)
                    if (interestAccrued > 0) {
                        Text("+${formatCurrency(interestAccrued, currencySymbol)}", style = MaterialTheme.typography.labelSmall, color = accentColor)
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Banking Style Details
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(accentColor.copy(alpha = 0.05f)).padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    DetailItem("PRINCIPAL", formatCurrency(debt.amount, currencySymbol))
                    Spacer(modifier = Modifier.height(8.dp))
                    DetailItem("INTEREST RATE", "${debt.interestRate}% p.a.")
                }
                Column(horizontalAlignment = Alignment.End) {
                    DetailItem("REPAYMENT", debt.repaymentFrequency.uppercase())
                    Spacer(modifier = Modifier.height(8.dp))
                    DetailItem("COMPOUNDING", if(debt.interestType == "compound") debt.compoundingFrequency.uppercase() else "N/A")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (debt.type == "lent") {
                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${debt.personName}: Outstanding amount of ${formatCurrency(currentTotal, currencySymbol)} for ${debt.description.ifEmpty { "our transaction" }}. Please settle when possible.")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Remind via"))
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = accentColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Remind", color = accentColor)
                    }
                } else {
                    OutlinedButton(
                        onClick = { showSettleDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(16.dp), tint = accentColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Repayment", color = accentColor)
                    }
                }

                Button(
                    onClick = { showSettleDialog = true },
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Settle Up", fontWeight = FontWeight.Bold)
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.Red.copy(alpha = 0.1f))
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    if (showSettleDialog) {
        var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
        AlertDialog(
            onDismissRequest = { showSettleDialog = false },
            title = { Text("Settle Debt") },
            text = {
                Column {
                    Text("Select account to ${if(debt.type == "lent") "receive" else "pay"} funds:")
                    Spacer(modifier = Modifier.height(16.dp))
                    accounts.forEach { acc ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedAccId = acc.id }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedAccId == acc.id, onClick = { selectedAccId = acc.id })
                            Text(acc.name, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { 
                    onSettle(selectedAccId)
                    showSettleDialog = false
                }) { Text("CONFIRM SETTLEMENT", color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSettleDialog = false }) { Text("CANCEL") }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
        )
    }
}

@Composable
fun DetailItem(label: String, value: Any) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray, fontSize = 8.sp)
        when (value) {
            is AnnotatedString -> Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            else -> Text(value.toString(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDebtSheet(
    editingDebt: Debt? = null,
    accounts: List<Account>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (String, Double, String, String, String, Boolean, Double, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(editingDebt?.personName ?: "") }
    var amount by remember { mutableStateOf(editingDebt?.amount?.toString() ?: "") }
    var type by remember { mutableStateOf(editingDebt?.type ?: "lent") }
    var description by remember { mutableStateOf(editingDebt?.description ?: "") }
    var isBank by remember { mutableStateOf(editingDebt?.isBank ?: false) }
    var interestRate by remember { mutableStateOf(editingDebt?.interestRate?.toString() ?: "") }
    var interestType by remember { mutableStateOf(editingDebt?.interestType ?: "simple") }
    var compoundingFreq by remember { mutableStateOf(editingDebt?.compoundingFrequency ?: "monthly") }
    var repaymentFreq by remember { mutableStateOf(editingDebt?.repaymentFrequency ?: "none") }
    var selectedAccountId by remember { mutableStateOf(editingDebt?.accountId ?: accounts.firstOrNull()?.id ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss, 
        containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Text(if (editingDebt != null) "Edit Debt Entry" else "New Debt Entry", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
            Spacer(modifier = Modifier.height(24.dp))

            // Debt Type Toggle
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (isDarkMode) Color.Black else Color(0xFFEEEEEE)).padding(4.dp)) {
                listOf("lent" to "I Lent", "borrowed" to "I Borrowed").forEach { (id, label) ->
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (type == id) (if (id == "lent") Color(0xFFC6FF00) else Color.Red).copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { type = id }.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (type == id) (if (id == "lent") Color(0xFFC6FF00) else Color.Red) else Color.Gray, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (type == "borrowed") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isBank, onCheckedChange = { isBank = it }, colors = CheckboxDefaults.colors(checkedColor = accentColor))
                    Text("Is this from a Bank?", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else {
                SideEffect { isBank = false }
            }

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isBank) "Bank Name" else "Person Name") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amount, 
                    onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) amount = it }, 
                    label = { Text("Principal") }, 
                    modifier = Modifier.weight(1.5f), 
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = interestRate, 
                    onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) interestRate = it }, 
                    label = { Text("Rate (% p.a.)") }, 
                    modifier = Modifier.weight(1f), 
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Interest Type Toggle
            Text("INTEREST CALCULATION", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("simple", "compound").forEach { itType ->
                    FilterChip(
                        selected = interestType == itType,
                        onClick = { interestType = itType },
                        label = { Text(itType.uppercase()) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accentColor.copy(alpha = 0.2f), selectedLabelColor = accentColor)
                    )
                }
            }

            if (interestType == "compound") {
                Spacer(modifier = Modifier.height(16.dp))
                Text("COMPOUNDING FREQUENCY", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("monthly", "quarterly", "annually").forEach { freq ->
                        FilterChip(
                            selected = compoundingFreq == freq,
                            onClick = { compoundingFreq = freq },
                            label = { Text(freq.take(1).uppercase() + freq.substring(1), fontSize = 10.sp) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accentColor.copy(alpha = 0.2f), selectedLabelColor = accentColor)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text("REPAYMENT FREQUENCY", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("none", "weekly", "monthly", "quarterly").forEach { freq ->
                    FilterChip(
                        selected = repaymentFreq == freq,
                        onClick = { repaymentFreq = freq },
                        label = { Text(freq.take(1).uppercase() + freq.substring(1), fontSize = 10.sp) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accentColor.copy(alpha = 0.2f), selectedLabelColor = accentColor)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = {
                    if (name.isNotEmpty() && amount.isNotEmpty()) {
                        onSave(name, amount.toDoubleOrNull() ?: 0.0, type, description, selectedAccountId, isBank, interestRate.toDoubleOrNull() ?: 0.0, interestType, compoundingFreq, repaymentFreq)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
            ) { Text(if (editingDebt != null) "Update Entry" else "Save Professional Entry", fontWeight = FontWeight.Bold) }
        }
    }
}
