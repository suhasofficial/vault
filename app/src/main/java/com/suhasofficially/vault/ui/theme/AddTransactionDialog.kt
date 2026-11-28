package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.utils.ReceiptImageManager
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionDialog(
    viewModel: MainViewModel,
    accounts: List<Account>,
    initialType: String = "expense",
    transaction: VaultTransaction? = null,
    initialDateMillis: Long? = null,
    onDismiss: () -> Unit,
    onAdd: (String, String, String, Double, String, String, String, String, String?, String?, String?, String?) -> Unit
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val currentAccent = if (!isDarkMode && accentColor == LimeGreen) LightAccent else accentColor
    
    val backgroundColor = if (isDarkMode) Color.Black else LightSurface
    val inputBgColor = if (isDarkMode) Color(0xFF111111) else Color(0xFFF9FAFB)
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val secondaryTextColor = if (isDarkMode) Color.White.copy(alpha = 0.4f) else LightTextSecondary
    val dividerColor = if (isDarkMode) Color.White.copy(alpha = 0.05f) else LightDivider

    // Generate/Use stable ID for transaction
    val transactionId = remember { transaction?.id ?: UUID.randomUUID().toString() }

    var name by remember { mutableStateOf(transaction?.name ?: "") }
    var description by remember { mutableStateOf(transaction?.description ?: "") }
    var amount by remember { mutableStateOf(transaction?.amount?.toString() ?: "") }
    var type by remember { mutableStateOf(transaction?.type ?: initialType) }
    
    val dateTimeSdf = SimpleDateFormat("dd / MM / yyyy", Locale.getDefault())
    val timeSdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    var dateMillis by remember { mutableStateOf(transaction?.date?.toLongOrNull() ?: initialDateMillis ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }

    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val filteredCategories = categories.filter { it.type == type && !it.name.trim().equals("Debt", ignoreCase = true) && !it.name.trim().equals("Loan", ignoreCase = true) }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val activeDebts = debts.filter { !it.isSettled }
    var selectedDebt by remember { mutableStateOf<Debt?>(null) }
    var debtExpanded by remember { mutableStateOf(false) }
    var debtTab by remember { mutableIntStateOf(0) } // 0 for I Lent, 1 for I Borrowed

    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val activeLoans = loans.filter { it.isActive }
    var selectedLoan by remember { mutableStateOf<Loan?>(null) }
    var loanExpanded by remember { mutableStateOf(false) }

    // Receipt logic
    var receiptImagePath by remember { mutableStateOf(transaction?.receiptImagePath) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && tempCameraUri != null) {
            val path = ReceiptImageManager.saveImageFromUri(context, tempCameraUri!!, transactionId)
            if (path != null) receiptImagePath = path
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) {
            val tempFile = File(context.cacheDir, "temp_receipt_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            Toast.makeText(context, "Camera permission is required to take receipt photos. Please enable it in Settings.", Toast.LENGTH_LONG).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            val path = ReceiptImageManager.saveFileFromUri(context, it, transactionId)
            if (path != null) receiptImagePath = path
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val path = ReceiptImageManager.saveFileFromUri(context, it, transactionId)
            if (path != null) receiptImagePath = path
        }
    }

    LaunchedEffect(filteredCategories, transaction) {
        if (transaction != null && selectedCategory == null) {
            selectedCategory = categories.find { it.name == transaction.category }
        }
        if (selectedCategory == null || selectedCategory?.type != type || selectedCategory?.name?.trim()?.equals("Debt", ignoreCase = true) == true) {
            selectedCategory = filteredCategories.firstOrNull()
        }
        
        if (transaction != null && selectedDebt == null) {
            selectedDebt = debts.find { it.id == transaction.debtId }
        }
    }

    var selectedAccountId by remember { mutableStateOf(transaction?.accountId ?: "") }
    var targetAccountId by remember { mutableStateOf("") }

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
                }) { Text("OK", color = currentAccent) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel", color = textColor.copy(alpha = 0.6f)) }
            },
            colors = DatePickerDefaults.colors(
                containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
            )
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
                }) { Text("OK", color = currentAccent) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel", color = textColor.copy(alpha = 0.6f)) }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White,
            text = {
                TimePicker(state = timePickerState)
            }
        )
    }

    if (showCalculator) {
        SimpleCalculatorDialog(
            initialValue = amount,
            isDarkMode = isDarkMode,
            accentColor = currentAccent,
            onDismiss = { showCalculator = false },
            onConfirm = { 
                amount = it
                showCalculator = false
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.96f)
                    .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)),
                color = backgroundColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    // Content with weight(1f) to push buttons to the bottom
                    Box(modifier = Modifier.weight(1f).padding(horizontal = 20.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            // Top Handle Area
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

                            // Type Toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isDarkMode) Color(0xFF1A1A1A) else Color(0xFFF3F4F6))
                                    .padding(4.dp)
                            ) {
                                listOf("expense" to "Expense", "income" to "Income", "transfer" to "Transfer").forEach { (id, label) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (type == id) (if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color.White) else Color.Transparent)
                                            .clickable { type = id }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            label,
                                            color = if (type == id) currentAccent else secondaryTextColor,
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
                                    .background(inputBgColor)
                                    .padding(16.dp)
                            ) {
                                CustomBasicTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    textStyle = MaterialTheme.typography.titleLarge.copy(color = textColor, fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.fillMaxWidth(),
                                    accentColor = currentAccent,
                                    placeholder = {
                                        Text("What is this for?", color = if (isDarkMode) Color.White.copy(alpha = 0.2f) else LightTextTertiary, style = MaterialTheme.typography.titleLarge)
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
                                        .background(inputBgColor)
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("₹", color = currentAccent, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.padding(end = 8.dp))
                                        CustomBasicTextField(
                                            value = amount,
                                            onValueChange = { 
                                                if (it.isEmpty() || it.replace(",", ".").toDoubleOrNull() != null) {
                                                    amount = it.replace(",", ".")
                                                }
                                            },
                                            textStyle = MaterialTheme.typography.headlineMedium.copy(color = textColor, fontWeight = FontWeight.Bold),
                                            modifier = Modifier.weight(1f),
                                            accentColor = currentAccent,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            placeholder = {
                                                Text("0", color = if (isDarkMode) Color.White.copy(alpha = 0.1f) else LightTextTertiary.copy(alpha = 0.5f), style = MaterialTheme.typography.headlineMedium)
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
                                        .background(inputBgColor)
                                ) {
                                    Icon(Icons.Default.Calculate, contentDescription = "Calculator", tint = currentAccent)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Description / Note
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(inputBgColor)
                                    .padding(16.dp)
                            ) {
                                CustomBasicTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                                    modifier = Modifier.fillMaxWidth(),
                                    accentColor = currentAccent,
                                    placeholder = {
                                        Text("Add a note (optional)", color = if (isDarkMode) Color.White.copy(alpha = 0.2f) else LightTextTertiary, style = MaterialTheme.typography.bodyMedium)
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
                                        .background(inputBgColor)
                                        .clickable { showDatePicker = true }
                                        .padding(16.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CalendarToday, contentDescription = null, tint = secondaryTextColor, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(dateTimeSdf.format(Date(dateMillis)), color = textColor, fontSize = 14.sp)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(0.7f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(inputBgColor)
                                        .clickable { showTimePicker = true }
                                        .padding(16.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.AccessTime, contentDescription = null, tint = secondaryTextColor, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(timeSdf.format(Date(dateMillis)), color = textColor, fontSize = 14.sp)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Account Selection
                            SectionHeader("ACCOUNT", isDarkMode)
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

                            if (type == "transfer") {
                                Spacer(modifier = Modifier.height(12.dp))
                                SectionHeader("TO ACCOUNT", isDarkMode)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                ) {
                                    accounts.forEach { acc ->
                                        AccountChip(
                                            account = acc,
                                            isSelected = targetAccountId == acc.id,
                                            onClick = { targetAccountId = acc.id }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Category Selection
                            if (type != "transfer") {
                                SectionHeader("CATEGORY", isDarkMode)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                ) {
                                    filteredCategories.forEach { category ->
                                        CategoryChip(
                                            category = category,
                                            isSelected = selectedCategory?.id == category.id,
                                            onClick = { selectedCategory = category }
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
                                    isDarkMode = isDarkMode,
                                    accentColor = currentAccent,
                                    onToggle = { 
                                        debtExpanded = !debtExpanded
                                        if (debtExpanded) loanExpanded = false
                                    }
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 12.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFF3F4F6))
                                                .padding(4.dp)
                                        ) {
                                            listOf("I Lent", "I Borrowed").forEachIndexed { index, label ->
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (debtTab == index) (if (isDarkMode) Color.White.copy(alpha = 0.1f) else Color.White) else Color.Transparent)
                                                        .clickable { debtTab = index }
                                                        .padding(vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(label, color = if (debtTab == index) currentAccent else secondaryTextColor, fontSize = 13.sp)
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
                                                    color = if (selectedDebt?.id == debt.id) currentAccent.copy(alpha = 0.15f) else (if (isDarkMode) Color(0xFF1A1A1A) else Color(0xFFF3F4F6)),
                                                    border = BorderStroke(1.dp, if (selectedDebt?.id == debt.id) currentAccent else dividerColor)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(if (debt.isBank) "\ud83c\udfe6" else "\ud83d\udc64", modifier = Modifier.padding(end = 6.dp))
                                                        Text(debt.personName, color = textColor, fontSize = 13.sp)
                                                    }
                                                }
                                            }
                                        }

                                        if (selectedDebt != null) {
                                            DebtLoanPreview(
                                                title = selectedDebt!!.personName,
                                                isDarkMode = isDarkMode,
                                                details = listOf(
                                                    "Principal: \u20b9${selectedDebt!!.amount}",
                                                    "Paid: \u20b9${selectedDebt!!.paidAmount} \u2022 Remaining: \u20b9${selectedDebt!!.remainingAmount}"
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
                                                    text = if (selectedDebt!!.type == "lent") "This income will reduce ${selectedDebt!!.personName}'s debt by \u20b9$amountVal"
                                                           else "This expense will reduce your debt to ${selectedDebt!!.personName} by \u20b9$amountVal",
                                                    color = currentAccent,
                                                    fontSize = 12.sp,
                                                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                                                )
                                            } else if (debtTypeMatch == "warning") {
                                                Text(
                                                    text = "\u26a0 Type mismatch: You are recording an ${type} for a '${selectedDebt!!.type}' debt. Are you sure?",
                                                    color = Color.Yellow,
                                                    fontSize = 12.sp,
                                                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (type == "expense") {
                                    ExpandableSection(
                                        icon = Icons.Default.AccountBalance,
                                        title = "Loan",
                                        subtitle = selectedLoan?.name ?: "Select Loan",
                                        isExpanded = loanExpanded,
                                        isDarkMode = isDarkMode,
                                        accentColor = currentAccent,
                                        onToggle = { 
                                            loanExpanded = !loanExpanded
                                            if (loanExpanded) debtExpanded = false
                                        }
                                    ) {
                                        Column {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                            ) {
                                                activeLoans.forEach { loan ->
                                                    Surface(
                                                        onClick = { 
                                                            selectedLoan = loan
                                                            amount = loan.emiAmount.toString()
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (selectedLoan?.id == loan.id) currentAccent.copy(alpha = 0.15f) else (if (isDarkMode) Color(0xFF1A1A1A) else Color(0xFFF3F4F6)),
                                                        border = BorderStroke(1.dp, if (selectedLoan?.id == loan.id) currentAccent else dividerColor)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(when (loan.type.lowercase()) {
                                                                "home" -> "\ud83c\udfe0"
                                                                "car" -> "\ud83d\ude97"
                                                                "personal" -> "\ud83d\udc64"
                                                                "education" -> "\ud83c\udf93"
                                                                else -> "\ud83c\udfe6"
                                                            }, modifier = Modifier.padding(end = 6.dp))
                                                            Text(loan.name, color = textColor, fontSize = 13.sp)
                                                        }
                                                    }
                                                }
                                            }

                                            if (selectedLoan != null) {
                                                DebtLoanPreview(
                                                    title = "${selectedLoan!!.name} \u2014 ${selectedLoan!!.bankName}",
                                                    isDarkMode = isDarkMode,
                                                    details = listOf(
                                                        "EMI: \u20b9${selectedLoan!!.emiAmount} \u2022 Remaining: \u20b9${selectedLoan!!.remainingAmount}"
                                                    ),
                                                    onClear = { selectedLoan = null }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // RECEIPT SECTION
                            SectionHeader("RECEIPT", isDarkMode, color = currentAccent)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ReceiptOptionButton(
                                    icon = Icons.Default.PhotoCamera,
                                    label = "Camera",
                                    accentColor = currentAccent,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                            val tempFile = File(context.cacheDir, "temp_receipt_${System.currentTimeMillis()}.jpg")
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
                                            tempCameraUri = uri
                                            cameraLauncher.launch(uri)
                                        } else {
                                            permissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                )
                                ReceiptOptionButton(
                                    icon = Icons.Default.Image,
                                    label = "Gallery",
                                    accentColor = currentAccent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                                )
                                ReceiptOptionButton(
                                    icon = Icons.Default.Description,
                                    label = "File",
                                    accentColor = currentAccent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { fileLauncher.launch(arrayOf("image/*", "application/pdf")) }
                                )
                            }

                            if (receiptImagePath != null) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, dividerColor, RoundedCornerShape(12.dp))
                                ) {
                                    if (ReceiptImageManager.isPdf(receiptImagePath)) {
                                        Box(
                                            modifier = Modifier.fillMaxSize().background(Color.DarkGray),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF Receipt", tint = Color.White)
                                        }
                                    } else {
                                        Image(
                                            painter = rememberAsyncImagePainter(receiptImagePath),
                                            contentDescription = "Receipt Preview",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    IconButton(
                                        onClick = { receiptImagePath = null },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(20.dp)
                                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                                Text(
                                    text = if (ReceiptImageManager.isPdf(receiptImagePath)) "PDF Receipt attached \u2713" else "Receipt attached \u2713",
                                    color = currentAccent,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }

                    // STICKY BOTTOM ACTIONS row - Outside the scrollable column
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 80.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isSaveEnabled = name.isNotBlank() && amount.isNotBlank() && selectedAccountId.isNotBlank() && (type != "transfer" || targetAccountId.isNotBlank())
                        
                        Button(
                            onClick = {
                                if (isSaveEnabled) {
                                    val amountVal = amount.replace(",", ".").toDoubleOrNull() ?: 0.0
                                    if (type == "transfer") {
                                        onAdd(transactionId, name.ifEmpty { "Transfer" }, description, amountVal, "transfer", "Transfer", "$selectedAccountId->$targetAccountId", dateMillis.toString(), null, null, null, receiptImagePath)
                                    } else {
                                        val finalCategory = if (selectedDebt != null) "Debt" else if (selectedLoan != null) "Loan" else (selectedCategory?.name ?: "Other")
                                        onAdd(transactionId, name, description, amountVal, type, finalCategory, selectedAccountId, dateMillis.toString(), null, selectedLoan?.id, selectedDebt?.id, receiptImagePath)
                                    }
                                }
                            },
                            enabled = isSaveEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = currentAccent,
                                contentColor = if (isDarkMode) Color.Black else Color.White,
                                disabledContainerColor = if (isDarkMode) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.05f),
                                disabledContentColor = secondaryTextColor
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

@Composable
fun ReceiptOptionButton(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1A1A1A),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
        }
    }
}

@Composable
fun SectionHeader(text: String, isDarkMode: Boolean, color: Color? = null) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color ?: (if (isDarkMode) Color.White.copy(alpha = 0.4f) else LightTextSecondary),
        letterSpacing = 1.sp,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
fun ExpandableSection(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isExpanded: Boolean,
    isDarkMode: Boolean,
    accentColor: Color,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val rotation by animateFloatAsState(if (isExpanded) 180f else 0f, label = "rotation")
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val secondaryTextColor = if (isDarkMode) Color.White.copy(alpha = 0.4f) else LightTextSecondary
    
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = if (isDarkMode) Color.White.copy(alpha = 0.05f) else LightDivider, thickness = 1.dp)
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
                Text(title, color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = secondaryTextColor, fontSize = 13.sp)
            }
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = secondaryTextColor.copy(alpha = 0.5f),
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
    isDarkMode: Boolean,
    details: List<String>,
    onClear: () -> Unit
) {
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val secondaryTextColor = if (isDarkMode) Color.White.copy(alpha = 0.6f) else LightTextSecondary
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDarkMode) Color.White.copy(alpha = 0.03f) else Color(0xFFF9FAFB))
            .border(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.05f) else LightDivider, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = textColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onClear, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = secondaryTextColor.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
                }
            }
            details.forEach { detail ->
                Text(detail, color = secondaryTextColor, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
fun SimpleCalculatorDialog(
    initialValue: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var expression by remember { mutableStateOf(if (initialValue.isEmpty() || initialValue == "0") "" else initialValue) }
    val liveResult = remember(expression) {
        try { evaluateExpression(expression).let { if (it % 1 == 0.0) it.toLong().toString() else it.toString() } } catch (e: Exception) { "0" }
    }
    
    val backgroundColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.9f),
        confirmButton = {
            TextButton(onClick = { onConfirm(liveResult) }) { Text("OK", color = accentColor) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = textColor.copy(alpha = 0.6f)) }
        },
        title = { Text("Calculator", color = textColor) },
        containerColor = backgroundColor,
        text = {
            Column {
                Text(expression.ifEmpty { "0" }, style = MaterialTheme.typography.titleLarge, color = textColor.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Right)
                Text(liveResult, style = MaterialTheme.typography.displayMedium, color = textColor, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Right, fontWeight = FontWeight.ExtraBold)
                
                val buttons = listOf(listOf("7", "8", "9", "/"), listOf("4", "5", "6", "*"), listOf("1", "2", "3", "-"), listOf("C", "0", ".", "+"))
                buttons.forEachIndexed { rowIndex, row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { char ->
                            Button(
                                onClick = {
                                    if (char == "C") expression = ""
                                    else if (char in "+-*/" && expression.isNotEmpty() && expression.last() in "+-*/") expression = expression.dropLast(1) + char
                                    else expression += char
                                },
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (char in "+-*/") accentColor.copy(alpha = 0.2f) else if (char == "C") Color.Red.copy(alpha = 0.2f) else (if (isDarkMode) Color.White.copy(alpha = 0.1f) else Color(0xFFF3F4F6)),
                                    contentColor = if (char in "+-*/") accentColor else if (char == "C") Color.Red else textColor
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) { Text(char, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                        }
                        if (rowIndex == buttons.lastIndex) {
                            Button(
                                onClick = { if (expression.isNotEmpty()) expression = expression.dropLast(1) },
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (isDarkMode) Color.White.copy(alpha = 0.1f) else Color(0xFFF3F4F6), contentColor = textColor),
                                contentPadding = PaddingValues(0.dp)
                            ) { Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", modifier = Modifier.size(24.dp)) }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    )
}

fun evaluateExpression(expr: String): Double {
    if (expr.isEmpty()) return 0.0
    try {
        val parts = mutableListOf<String>()
        var current = ""
        expr.forEach { char ->
            if (char in "+-*/") { if (current.isNotEmpty()) parts.add(current); parts.add(char.toString()); current = "" }
            else current += char
        }
        if (current.isNotEmpty()) parts.add(current)
        if (parts.isEmpty()) return 0.0
        var result = parts[0].toDoubleOrNull() ?: 0.0
        var i = 1
        while (i < parts.size) {
            val op = parts[i]; val nextVal = parts.getOrNull(i + 1)?.toDoubleOrNull() ?: 0.0
            if (i + 1 >= parts.size && op in "+-*/") break
            result = when (op) { "+" -> result + nextVal; "-" -> result - nextVal; "*" -> result * nextVal; "/" -> if (nextVal != 0.0) result / nextVal else result; else -> result }
            i += 2
        }
        return result
    } catch (e: Exception) { return 0.0 }
}

@Composable
fun CustomBasicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    placeholder: @Composable (() -> Unit)? = null
) {
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = textStyle,
        keyboardOptions = keyboardOptions,
        cursorBrush = SolidColor(accentColor),
        decorationBox = { innerTextField ->
            if (value.isEmpty() && placeholder != null) {
                placeholder()
            }
            innerTextField()
        }
    )
}
