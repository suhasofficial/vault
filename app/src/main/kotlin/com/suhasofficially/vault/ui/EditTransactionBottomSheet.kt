package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.AccountChip
import com.suhasofficially.vault.ui.theme.CategoryChip
import com.suhasofficially.vault.ui.theme.LimeGreen
import com.suhasofficially.vault.ui.theme.VaultSurfaceElevated
import com.suhasofficially.vault.utils.ReceiptImageManager
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditTransactionBottomSheet(
    viewModel: MainViewModel,
    transaction: VaultTransaction,
    onDismiss: () -> Unit,
    onSave: (VaultTransaction) -> Unit
) {
    val context = LocalContext.current
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()

    var name by remember { mutableStateOf(transaction.name) }
    var description by remember { mutableStateOf(transaction.description) }
    var amount by remember { mutableStateOf(transaction.amount.toString()) }
    var type by remember { mutableStateOf(transaction.type) }
    var dateMillis by remember { mutableStateOf(transaction.date.toLongOrNull() ?: System.currentTimeMillis()) }
    
    var selectedAccountId by remember { mutableStateOf(transaction.accountId) }
    
    val filteredCategories = categories.filter { it.type == type && !it.name.trim().equals("Debt", ignoreCase = true) && !it.name.trim().equals("Loan", ignoreCase = true) }
    var selectedCategory by remember { mutableStateOf(categories.find { it.name == transaction.category && it.type == type } ?: filteredCategories.firstOrNull()) }
    var selectedDebt by remember { mutableStateOf(debts.find { it.id == transaction.debtId }) }
    var selectedLoan by remember { mutableStateOf(loans.find { it.id == transaction.loanId }) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var debtExpanded by remember { mutableStateOf(false) }
    var loanExpanded by remember { mutableStateOf(false) }

    // Receipt logic
    var receiptImagePath by remember { mutableStateOf(transaction.receiptImagePath) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && tempCameraUri != null) {
            val path = ReceiptImageManager.saveImageFromUri(context, tempCameraUri!!, UUID.randomUUID().toString())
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
            val path = ReceiptImageManager.saveImageFromUri(context, it, UUID.randomUUID().toString())
            if (path != null) receiptImagePath = path
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val path = ReceiptImageManager.saveImageFromUri(context, it, UUID.randomUUID().toString())
            if (path != null) receiptImagePath = path
        }
    }

    val timeSdf = SimpleDateFormat("HH:mm", Locale.getDefault())

    LaunchedEffect(categories, type) {
        if (selectedCategory == null || selectedCategory?.type != type || selectedCategory?.name?.trim()?.equals("Debt", ignoreCase = true) == true) {
            selectedCategory = categories.find { it.name == transaction.category && it.type == type } 
                ?: filteredCategories.firstOrNull()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.Gray.copy(alpha = 0.4f)) },
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    vaultText(VaultRes.string.ui_edit_transaction),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isDarkMode) Color.White else Color.Black,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 16.dp)
                )

                // Type Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6))
                        .padding(4.dp)
                ) {
                    listOf("expense" to vaultText(VaultRes.string.screen_expense), "income" to vaultText(VaultRes.string.screen_income), "transfer" to vaultText(VaultRes.string.screen_transfer)).forEach { (id, label) ->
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
                                color = if (type == id) accentColor else (if (isDarkMode) Color.White.copy(alpha = 0.4f) else Color.Gray),
                                fontWeight = if (type == id) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Name Field
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
                    label = { Text(vaultText(VaultRes.string.ui_what_is_this_for)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.1f),
                        focusedTextColor = if (isDarkMode) Color.White else Color.Black,
                        unfocusedTextColor = if (isDarkMode) Color.White else Color.Black
                    ),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Amount Field
                OutlinedTextField(
                    value = amount,
                    onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) amount = it },
                    label = { Text(vaultText(VaultRes.string.ui_amount)) },
                    prefix = { Text("$currencySymbol ", color = accentColor) },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.1f),
                        focusedTextColor = if (isDarkMode) Color.White else Color.Black,
                        unfocusedTextColor = if (isDarkMode) Color.White else Color.Black
                    ),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Notes Field
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
                    label = { Text(vaultText(VaultRes.string.ui_notes_optional)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.1f),
                        focusedTextColor = if (isDarkMode) Color.White else Color.Black,
                        unfocusedTextColor = if (isDarkMode) Color.White else Color.Black
                    ),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Date & Time Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Date Field Card
                    Surface(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6),
                        border = BorderStroke(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFFE5E7EB))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Date",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDarkMode) Color.White.copy(alpha = 0.6f) else Color.DarkGray,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = SimpleDateFormat("MM/dd/yyyy", Locale.getDefault()).format(Date(dateMillis)),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                color = if (isDarkMode) Color.White else Color.Black
                            )
                        }
                    }

                    // Time Field Card
                    Surface(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6),
                        border = BorderStroke(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFFE5E7EB))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.AccessTime,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Time",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDarkMode) Color.White.copy(alpha = 0.6f) else Color.DarkGray,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = timeSdf.format(Date(dateMillis)),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                color = if (isDarkMode) Color.White else Color.Black
                            )
                        }
                    }
                }

                if (showDatePicker) {
                    TransactionDatePickerBottomSheet(
                        initialDateMillis = dateMillis,
                        isDarkMode = isDarkMode,
                        accentColor = accentColor,
                        onDismiss = { showDatePicker = false },
                        onDateConfirm = { newMillis ->
                            dateMillis = newMillis
                        }
                    )
                }

                if (showTimePicker) {
                    TransactionTimePickerBottomSheet(
                        initialDateMillis = dateMillis,
                        isDarkMode = isDarkMode,
                        accentColor = accentColor,
                        onDismiss = { showTimePicker = false },
                        onTimeConfirm = { hour, minute ->
                            val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                            cal.set(Calendar.HOUR_OF_DAY, hour)
                            cal.set(Calendar.MINUTE, minute)
                            dateMillis = cal.timeInMillis
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Account Selection
                SectionHeader(vaultText(VaultRes.string.ui_account), isDarkMode = isDarkMode)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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

                Spacer(modifier = Modifier.height(24.dp))

                // Category Selection
                if (type != "transfer") {
                    SectionHeader(vaultText(VaultRes.string.ui_category), isDarkMode = isDarkMode)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        filteredCategories.forEach { cat ->
                            CategoryChip(
                                category = cat,
                                isSelected = selectedCategory?.id == cat.id,
                                onClick = { selectedCategory = cat }
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))

                    // Debt Link
                    ExpandableSection(
                        icon = Icons.Default.Handshake,
                        title = vaultText(VaultRes.string.ui_linked_debt),
                        subtitle = selectedDebt?.personName ?: "None",
                        isExpanded = debtExpanded,
                        isDarkMode = isDarkMode,
                        accentColor = accentColor,
                        onToggle = { 
                            debtExpanded = !debtExpanded
                            if (debtExpanded) loanExpanded = false
                        }
                    ) {
                        val activeDebts = debts.filter { !it.isSettled }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Surface(
                                    onClick = { selectedDebt = null },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selectedDebt == null) accentColor.copy(alpha = 0.15f) else (if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6)),
                                    border = BorderStroke(1.dp, if (selectedDebt == null) accentColor else (if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f)))
                                ) {
                                    Text(vaultText(VaultRes.string.ui_none), color = if (isDarkMode) Color.White else Color.Black, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                }
                            }
                            items(activeDebts) { d ->
                                Surface(
                                    onClick = { selectedDebt = d },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selectedDebt?.id == d.id) accentColor.copy(alpha = 0.15f) else (if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6)),
                                    border = BorderStroke(1.dp, if (selectedDebt?.id == d.id) accentColor else (if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f)))
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(d.personName, color = if (isDarkMode) Color.White else Color.Black)
                                    }
                                }
                            }
                        }
                    }

                    if (type == "expense") {
                        Spacer(modifier = Modifier.height(16.dp))
                        ExpandableSection(
                            icon = Icons.Default.AccountBalance,
                            title = vaultText(VaultRes.string.ui_linked_loan),
                            subtitle = selectedLoan?.name ?: "None",
                            isExpanded = loanExpanded,
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            onToggle = { 
                                loanExpanded = !loanExpanded
                                if (loanExpanded) debtExpanded = false
                            }
                        ) {
                            val activeLoans = loans.filter { it.isActive }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    Surface(
                                        onClick = { selectedLoan = null },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selectedLoan == null) accentColor.copy(alpha = 0.15f) else (if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6)),
                                        border = BorderStroke(1.dp, if (selectedLoan == null) accentColor else (if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f)))
                                    ) {
                                        Text(vaultText(VaultRes.string.ui_none), color = if (isDarkMode) Color.White else Color.Black, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                    }
                                }
                                items(activeLoans) { l ->
                                    Surface(
                                        onClick = { 
                                            selectedLoan = l
                                            amount = l.emiAmount.toString()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selectedLoan?.id == l.id) accentColor.copy(alpha = 0.15f) else (if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6)),
                                        border = BorderStroke(1.dp, if (selectedLoan?.id == l.id) accentColor else (if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f)))
                                    ) {
                                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(l.name, color = if (isDarkMode) Color.White else Color.Black)
                                        }
                                    }
                                }
                            }
                            
                            if (selectedLoan != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                DebtLoanPreview(
                                    title = "${selectedLoan!!.name} — ${selectedLoan!!.bankName}",
                                    isDarkMode = isDarkMode,
                                    details = listOf("EMI: ₹${selectedLoan!!.emiAmount} • Remaining: ₹${selectedLoan!!.remainingAmount}"),
                                    onClear = { selectedLoan = null }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // RECEIPT SECTION
                SectionHeader(vaultText(VaultRes.string.ui_receipt), isDarkMode)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReceiptOptionButton(
                        icon = Icons.Default.PhotoCamera,
                        label = vaultText(VaultRes.string.ui_camera),
                        accentColor = accentColor,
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
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f),
                        onClick = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )
                    ReceiptOptionButton(
                        icon = Icons.Default.Description,
                        label = vaultText(VaultRes.string.ui_file),
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f),
                        onClick = { fileLauncher.launch("*/*") }
                    )
                }

                if (receiptImagePath != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(receiptImagePath),
                            contentDescription = vaultText(VaultRes.string.ui_receipt_preview),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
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
                    Text(vaultText(VaultRes.string.ui_receipt_attached), color = Color(0xFF4CAF50), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }

                Spacer(modifier = Modifier.height(32.dp))
            }

            // Save Button (Sticky)
            Button(
                onClick = {
                    if (name.isNotEmpty() && amount.isNotEmpty() && selectedAccountId.isNotEmpty()) {
                        val finalCategory = if (selectedDebt != null) "Debt" else if (selectedLoan != null) "Loan" else (selectedCategory?.name ?: "Miscellaneous")
                        val updatedTx = transaction.copy(
                            name = name,
                            description = description,
                            amount = amount.toDoubleOrNull() ?: 0.0,
                            type = type,
                            date = dateMillis.toString(),
                            accountId = selectedAccountId,
                            category = finalCategory,
                            debtId = selectedDebt?.id,
                            loanId = selectedLoan?.id,
                            receiptImagePath = receiptImagePath
                        )
                        onSave(updatedTx)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 56.dp)
                    .navigationBarsPadding()
                    .imePadding()
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Text(vaultText(VaultRes.string.ui_save_changes), fontWeight = FontWeight.Bold, color = if (accentColor.luminance() > 0.5f) Color.Black else Color.White, fontSize = 16.sp)
            }
        }
    }
}
