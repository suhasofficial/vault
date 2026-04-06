package com.suhasofficially.vault.ui.theme

import android.content.Intent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtScreen(
    viewModel: MainViewModel, 
    onBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit = {}
) {
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = Color(0xFFC6FF00)

    var selectedTab by remember { mutableIntStateOf(0) } // 0: I Lent, 1: I Borrowed
    var showAddSheet by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<Debt?>(null) }
    var showConfetti by remember { mutableStateOf(false) }

    val activeDebts = debts.filter { !it.isSettled }
    val lentDebts = activeDebts.filter { it.type == "lent" }
    val borrowedDebts = activeDebts.filter { it.type == "borrowed" }
    
    val totalLent = lentDebts.sumOf { calculateCurrentDebtTotal(it) }
    val totalBorrowed = borrowedDebts.sumOf { calculateCurrentDebtTotal(it) }
    val netAmount = totalLent - totalBorrowed

    LaunchedEffect(showConfetti) {
        if (showConfetti) {
            delay(3000)
            showConfetti = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = if (isDarkMode) Color.Black else Color(0xFFF8F9FA),
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            "DEBT TRACKER",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.Bold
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
                // Header Summary Card
                Card(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF121212) else Color.White),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("They Owe You", color = Color.Gray, style = MaterialTheme.typography.labelMedium)
                                Text(formatCurrency(totalLent, currencySymbol), color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("You Owe Them", color = Color.Gray, style = MaterialTheme.typography.labelMedium)
                                Text(formatCurrency(totalBorrowed, currencySymbol), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Net Balance", color = if (isDarkMode) Color.White else Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    when {
                                        netAmount > 0 -> "You are in the green"
                                        netAmount < 0 -> "You owe more than you are owed"
                                        else -> "Everything is balanced"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray
                                )
                            }
                            Text(formatCurrency(netAmount, currencySymbol), color = if (netAmount >= 0) Color(0xFF4CAF50) else Color.Red, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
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
                            color = accentColor,
                            height = 3.dp
                        )
                    },
                    divider = {}
                ) {
                    Tab(
                        selected = selectedTab == 0, 
                        onClick = { selectedTab = 0 }, 
                        text = { Text("I LENT", fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                    )
                    Tab(
                        selected = selectedTab == 1, 
                        onClick = { selectedTab = 1 }, 
                        text = { Text("I BORROWED", fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(if (selectedTab == 0) lentDebts else borrowedDebts) { debt ->
                        DebtCard(
                            debt = debt,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            onSettle = { accId -> 
                                viewModel.settleDebt(debt, true, accId)
                                showConfetti = true
                            },
                            onNavigateToDetail = { onNavigateToDetail(debt.id) },
                            accounts = accounts
                        )
                    }
                }
            }
        }
        
        if (showConfetti) {
            ConfettiAnimation()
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
    onSettle: (String) -> Unit,
    onNavigateToDetail: () -> Unit,
    accounts: List<Account>
) {
    val context = LocalContext.current
    var showSettleDialog by remember { mutableStateOf(false) }
    var showWhatsAppReminder by remember { mutableStateOf(false) }
    val currentTotal = calculateCurrentDebtTotal(debt)
    val progress = if (currentTotal > 0) (debt.paidAmount / currentTotal).toFloat().coerceIn(0f, 1f) else 0f
    
    val progressBarColor = when {
        progress >= 1f -> Color(0xFF4CAF50)
        progress >= 0.7f -> accentColor
        progress >= 0.3f -> Color(0xFFFFEB3B)
        else -> Color.Red
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onNavigateToDetail() },
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF121212) else Color.White),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Body Tappable Area
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (debt.isBank) Icons.Default.AccountBalance else Icons.Default.Person,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        debt.personName, 
                        fontWeight = FontWeight.Bold, 
                        fontSize = 18.sp,
                        color = if (isDarkMode) Color.White else Color.Black,
                        modifier = Modifier.weight(1f)
                    )
                    
                    DaysBadge(debt.dueDate, isDarkMode)
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Paid", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        Text(formatCurrency(debt.paidAmount, currencySymbol), fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        Text(formatCurrency(currentTotal, currencySymbol), fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(CircleShape),
                        color = progressBarColor,
                        trackColor = if (isDarkMode) Color.DarkGray else Color(0xFFEEEEEE),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = progressBarColor
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (debt.dueDate.isNotEmpty()) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Gray)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Due: ${formatDate(debt.dueDate)}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        Spacer(modifier = Modifier.width(16.dp))
                    }
                    if (debt.interestRate > 0) {
                        Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Gray)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${debt.interestRate}% Int.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            
            // Actions
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (debt.type == "lent") {
                    Button(
                        onClick = { showWhatsAppReminder = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if(isDarkMode) Color.DarkGray else Color(0xFFEEEEEE), contentColor = if(isDarkMode) Color.White else Color.Black),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remind", fontSize = 12.sp)
                    }
                }

                Button(
                    onClick = { showSettleDialog = true },
                    modifier = Modifier.fillMaxWidth().weight(if (debt.type == "lent") 1f else 2f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Settle Up", fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
                    
                    AccountPicker(
                        accounts = accounts,
                        selectedAccountId = selectedAccId,
                        onAccountSelected = { selectedAccId = it }
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        color = accentColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "A transaction will be added to your account history.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDarkMode) Color.White.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.7f)
                            )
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

    if (showWhatsAppReminder) {
        WhatsAppReminderBottomSheet(
            debt = debt,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { showWhatsAppReminder = false }
        )
    }
}

@Composable
fun DaysBadge(dueDateStr: String, isDarkMode: Boolean) {
    if (dueDateStr.isEmpty()) return
    
    val dueDate = dueDateStr.toLongOrNull() ?: return
    val currentTime = System.currentTimeMillis()
    val diff = dueDate - currentTime
    val daysLeft = TimeUnit.MILLISECONDS.toDays(diff)
    
    val (color, text) = when {
        diff < 0 -> Color.Red to "Overdue"
        daysLeft < 7 -> Color(0xFFFFA500) to "${daysLeft}d left"
        daysLeft <= 14 -> Color(0xFFFFEB3B) to "${daysLeft}d left"
        else -> Color.Gray to "${daysLeft}d left"
    }

    Surface(
        color = color.copy(alpha = 0.15f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text, 
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

fun formatDate(millisStr: String): String {
    return try {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        sdf.format(Date(millisStr.toLong()))
    } catch (e: Exception) {
        ""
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

            if (repaymentFreq != "none") {
                 // Not showing anything special for freq for now.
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
