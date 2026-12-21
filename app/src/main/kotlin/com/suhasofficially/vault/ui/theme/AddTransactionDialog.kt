package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.suhasofficially.vault.receipt.ReceiptDraft
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.canTransfer
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AddTransactionDialog(
    viewModel: MainViewModel,
    accounts: List<Account>,
    initialType: String = "expense",
    transaction: VaultTransaction? = null,
    initialDateMillis: Long? = null,
    receiptDraft: ReceiptDraft? = null,
    saving: Boolean = false,
    onDismiss: () -> Unit,
    onAdd: (String, String, String, Double, String, String, String, String, String?, String?, String?, String?, Double?) -> Unit
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currentAccent = MaterialTheme.colorScheme.primary
    
    val backgroundColor = if (isDarkMode) VaultBackground else LightSurface
    val inputBgColor = if (isDarkMode) VaultSurfaceElevated else Color(0xFFF9FAFB)
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val secondaryTextColor = if (isDarkMode) Color.White.copy(alpha = 0.4f) else LightTextSecondary
    val dividerColor = if (isDarkMode) Color.White.copy(alpha = 0.05f) else LightDivider

    // Generate/Use stable ID for transaction
    val transactionId = rememberSaveable { transaction?.id ?: receiptDraft?.id ?: UUID.randomUUID().toString() }
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val imported = receiptDraft?.fields

    var name by rememberSaveable { mutableStateOf(transaction?.name ?: imported?.name.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(transaction?.description ?: imported?.note.orEmpty()) }
    var amount by rememberSaveable {
        val suggestedAmount = imported?.amount.orEmpty().let { value ->
            if ('.' in value) value.substringBefore('.') + "." + value.substringAfter('.').padEnd(2, '0') else value
        }
        mutableStateOf(transaction?.amount?.toString() ?: suggestedAmount)
    }
    var type by rememberSaveable { mutableStateOf(transaction?.type ?: initialType) }
    
    val dateTimeSdf = SimpleDateFormat("dd / MM / yyyy", Locale.getDefault())
    val timeSdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    var dateMillis by rememberSaveable { mutableStateOf(transaction?.date?.toLongOrNull() ?: initialDateMillis ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }

    val categories by viewModel.categories.collectAsState()
    val filteredCategories = categories.filter { it.type == type && !it.name.trim().equals("Debt", ignoreCase = true) && !it.name.trim().equals("Loan", ignoreCase = true) }
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCategory = filteredCategories.firstOrNull { it.id == selectedCategoryId }
    
    val debts by viewModel.debts.collectAsState()
    val activeDebts = debts.filter { !it.isSettled }
    var selectedDebt by remember { mutableStateOf<Debt?>(null) }
    var debtExpanded by remember { mutableStateOf(false) }
    var debtTab by remember { mutableIntStateOf(0) } // 0 for I Lent, 1 for I Borrowed

    val loans by viewModel.loans.collectAsState()
    val activeLoans = loans.filter { it.isActive && it.repaymentType == type }
    var interest by rememberSaveable { mutableStateOf("") }
    var selectedLoan by remember { mutableStateOf<Loan?>(null) }
    var loanExpanded by remember { mutableStateOf(false) }

    // Receipt logic
    var receiptImagePath by rememberSaveable { mutableStateOf(transaction?.receiptImagePath ?: receiptDraft?.attachment?.absolutePath) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && tempCameraUri != null) {
            val path = ReceiptImageManager.saveImageFromUri(context, tempCameraUri!!, transactionId, receiptDraft?.folder)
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
            Toast.makeText(context, context.getString(VaultRes.string.ui_camera_permission_is_required_to_take_receipt), Toast.LENGTH_LONG).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            val path = ReceiptImageManager.saveFileFromUri(context, it, transactionId, receiptDraft?.folder)
            if (path != null) receiptImagePath = path
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val path = ReceiptImageManager.saveFileFromUri(context, it, transactionId, receiptDraft?.folder)
            if (path != null) receiptImagePath = path
        }
    }

    LaunchedEffect(filteredCategories, transaction, type) {
        if (selectedCategory == null) {
            selectedCategoryId = when {
                imported != null -> filteredCategories.singleOrNull()?.id
                    ?: filteredCategories.firstOrNull { it.name.equals("Other", true) }?.id
                else -> filteredCategories.firstOrNull { it.name == transaction?.category }?.id
                    ?: filteredCategories.firstOrNull()?.id
            }
        }

        if (transaction != null && selectedDebt == null) {
            selectedDebt = debts.find { it.id == transaction.debtId }
        }
    }

    var selectedAccountId by rememberSaveable { mutableStateOf(transaction?.accountId ?: "") }
    var targetAccountId by rememberSaveable { mutableStateOf("") }

    val destinations = accounts.filter { it.id != selectedAccountId }
    LaunchedEffect(accounts, selectedAccountId) {
        if (transaction == null && accounts.none { it.id == selectedAccountId }) {
            selectedAccountId = if (imported != null) imported.matchingAccount(accounts).orEmpty()
                else accounts.firstOrNull()?.id.orEmpty()
        }
        if (destinations.none { it.id == targetAccountId }) {
            targetAccountId = destinations.firstOrNull()?.id.orEmpty()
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
                }) { Text(vaultText(VaultRes.string.ui_ok), color = currentAccent) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(vaultText(VaultRes.string.ui_cancel), color = textColor.copy(alpha = 0.6f)) }
            },
            colors = DatePickerDefaults.colors(
                containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White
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
                }) { Text(vaultText(VaultRes.string.ui_ok), color = currentAccent) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(vaultText(VaultRes.string.ui_cancel), color = textColor.copy(alpha = 0.6f)) }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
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

                            val types = listOf("expense", "income", "transfer")
                            VaultSegments(
                                listOf("Expense", "Income", "Transfer"), types.indexOf(type),
                                tint = when (type) {
                                    "expense" -> MaterialTheme.colorScheme.error
                                    "income" -> MaterialTheme.colorScheme.incomeColor
                                    else -> MaterialTheme.colorScheme.transferColor
                                }
                            ) { type = types[it]; selectedDebt = null; selectedLoan = null }
                            Spacer(modifier = Modifier.height(16.dp))

                            if (receiptDraft != null) {
                                val message = when {
                                    receiptDraft.fields.unconfirmed -> "Payment may be incomplete. Check its status before adding it."
                                    receiptDraft.attachmentFailed -> "Couldn't attach this receipt. Check the details or choose another file."
                                    receiptDraft.fields.amount.isBlank() -> "Check the receipt and enter the amount before saving."
                                    else -> "Review the details before saving."
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Receipt, null, tint = currentAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                    receiptImagePath?.let { path ->
                                        TextButton(onClick = { ReceiptImageManager.openFile(context, path) }) {
                                            Text(vaultText(VaultRes.string.ui_view_receipt))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }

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
                                        Text(vaultText(VaultRes.string.ui_what_is_this_for), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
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
                                                Text("0", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.headlineMedium)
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
                                    Icon(Icons.Default.Calculate, contentDescription = vaultText(VaultRes.string.ui_calculator), tint = currentAccent)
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
                                        Text(vaultText(VaultRes.string.ui_add_a_note_optional), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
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
                            SectionHeader(when {
                                type == "transfer" -> "FROM ACCOUNT"
                                imported != null && selectedAccountId.isBlank() -> "CHOOSE AN ACCOUNT"
                                else -> "ACCOUNT"
                            }, isDarkMode)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                SectionHeader(vaultText(VaultRes.string.ui_to_account), isDarkMode)
                                if (destinations.isEmpty()) {
                                    Text(
                                        vaultText(VaultRes.string.ui_add_a_second_wallet_in_ledger_to),
                                        Modifier.padding(vertical = 8.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        destinations.forEach { acc ->
                                            AccountChip(
                                                account = acc,
                                                isSelected = targetAccountId == acc.id,
                                                onClick = { targetAccountId = acc.id }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Category Selection
                            if (type != "transfer") {
                                SectionHeader(if (imported != null && selectedCategory == null && filteredCategories.isNotEmpty()) "CHOOSE A CATEGORY" else "CATEGORY", isDarkMode)
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    filteredCategories.forEach { category ->
                                        CategoryChip(
                                            category = category,
                                            isSelected = selectedCategory?.id == category.id,
                                            onClick = { selectedCategoryId = category.id }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(24.dp))
                                
                                // DEBT SECTION
                                ExpandableSection(
                                    icon = Icons.Default.Handshake,
                                    title = vaultText(VaultRes.string.ui_debt),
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
                                                    onClick = { selectedDebt = debt; selectedLoan = null },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (selectedDebt?.id == debt.id) currentAccent.copy(alpha = 0.15f) else (if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6)),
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

                                if (type != "transfer") {
                                    ExpandableSection(
                                        icon = Icons.Default.AccountBalance,
                                        title = vaultText(VaultRes.string.ui_loan),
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
                                                            selectedDebt = null
                                                            interest = if (loan.interestRate == 0.0) "0" else ""
                                                            amount = loan.emiAmount.toString()
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (selectedLoan?.id == loan.id) currentAccent.copy(alpha = 0.15f) else (if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6)),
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

                            selectedLoan?.let { linked ->
                                val split = interest.toDoubleOrNull()
                                val total = amount.toDoubleOrNull() ?: 0.0
                                OutlinedTextField(value = interest, onValueChange = { interest = it.replace(',', '.') },
                                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                                    label = { Text(androidx.compose.ui.res.stringResource(com.suhasofficially.vault.R.string.loan_interest_part)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    supportingText = {
                                        Text(if (split == null || split !in 0.0..total || money(total - split) > linked.remainingAmount)
                                            androidx.compose.ui.res.stringResource(com.suhasofficially.vault.R.string.check_split)
                                        else androidx.compose.ui.res.stringResource(com.suhasofficially.vault.R.string.loan_principal_part,
                                            currencySymbol, total - split))
                                    })
                            }
                            // RECEIPT SECTION
                            SectionHeader(vaultText(VaultRes.string.ui_receipt), isDarkMode, color = currentAccent)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ReceiptOptionButton(
                                    icon = Icons.Default.PhotoCamera,
                                    label = vaultText(VaultRes.string.ui_camera),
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
                                    label = vaultText(VaultRes.string.ui_gallery),
                                    accentColor = currentAccent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                                )
                                ReceiptOptionButton(
                                    icon = Icons.Default.Description,
                                    label = vaultText(VaultRes.string.ui_file),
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
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = vaultText(VaultRes.string.ui_pdf_receipt), tint = Color.White)
                                        }
                                    } else {
                                        Image(
                                            painter = rememberAsyncImagePainter(receiptImagePath),
                                            contentDescription = vaultText(VaultRes.string.ui_receipt_preview),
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
                                        Icon(Icons.Default.Close, contentDescription = vaultText(VaultRes.string.ui_remove), tint = Color.White, modifier = Modifier.size(12.dp))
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
                        val amountVal = amount.replace(",", ".").toDoubleOrNull() ?: 0.0
                        val hasCategory = imported == null || type == "transfer" || filteredCategories.isEmpty() ||
                            selectedCategory != null || selectedDebt != null || selectedLoan != null
                        val interestAmount = interest.toDoubleOrNull()
                        val validLoan = selectedLoan?.let { loan -> loan.repaymentType == type &&
                            interestAmount != null && interestAmount in 0.0..amountVal &&
                            money(amountVal - interestAmount) <= loan.remainingAmount } ?: true
                        val validDebt = selectedDebt?.let { it.repaymentType == type && amountVal <= it.remainingAmount } ?: true
                        val isSaveEnabled = validLoan && validDebt && !saving && name.isNotBlank() && amountVal.isFinite() && amountVal > 0 &&
                            hasCategory && accounts.any { it.id == selectedAccountId } &&
                            (type != "transfer" || (canTransfer(selectedAccountId, targetAccountId) &&
                                destinations.any { it.id == targetAccountId }))
                        
                        Button(
                            onClick = {
                                if (isSaveEnabled) {
                                    if (type == "transfer") {
                                        onAdd(transactionId, name.ifEmpty { "Transfer" }, description, amountVal, "transfer", "Transfer", "$selectedAccountId->$targetAccountId", dateMillis.toString(), null, null, null, receiptImagePath, null)
                                    } else {
                                        val finalCategory = if (selectedDebt != null) "Debt" else if (selectedLoan != null) "Loan" else (selectedCategory?.name ?: "Other")
                                        onAdd(transactionId, name, description, amountVal, type, finalCategory, selectedAccountId, dateMillis.toString(), null, selectedLoan?.id, selectedDebt?.id, receiptImagePath, interestAmount?.let { money(amountVal - it) })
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
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = if (isDarkMode) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.05f),
                                disabledContentColor = secondaryTextColor
                            )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (transaction != null) vaultText(VaultRes.string.choice_update_transaction) else vaultText(VaultRes.string.choice_add_transaction), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                        
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFF3F4F6))
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = if (imported != null) "Discard receipt" else "Minimize", tint = textColor)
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
        color = VaultSurfaceElevated,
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
        color = color ?: (if (isDarkMode) MaterialTheme.colorScheme.onSurfaceVariant else LightTextSecondary),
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
    val rotation by animateFloatAsState(if (isExpanded) 180f else 0f, label = vaultText(VaultRes.string.ui_rotation))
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
                    Icon(Icons.Default.Close, contentDescription = vaultText(VaultRes.string.ui_clear), tint = secondaryTextColor.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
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
    
    val backgroundColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.9f),
        confirmButton = {
            TextButton(onClick = { onConfirm(liveResult) }) { Text(vaultText(VaultRes.string.ui_ok), color = accentColor) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(vaultText(VaultRes.string.ui_cancel), color = textColor.copy(alpha = 0.6f)) }
        },
        title = { Text(vaultText(VaultRes.string.ui_calculator), color = textColor) },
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
                            ) { Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = vaultText(VaultRes.string.ui_backspace), modifier = Modifier.size(24.dp)) }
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
    keyboardOptions: KeyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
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
