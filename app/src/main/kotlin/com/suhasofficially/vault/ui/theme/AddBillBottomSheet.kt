package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Bill
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.utils.ReceiptImageManager
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddBillBottomSheet(
    viewModel: MainViewModel,
    bill: Bill? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColorState by viewModel.accentColor.collectAsState()
    val currentAccent = if (isDarkMode) accentColorState else Color(0xFF7AB800)

    var name by remember { mutableStateOf(bill?.name ?: "") }
    var amount by remember { mutableStateOf(bill?.amount?.toString() ?: "") }
    var selectedCategory by remember { mutableStateOf(bill?.category ?: categories.firstOrNull { it.type == "expense" }?.name ?: "Bills") }
    var dayOfMonth by remember { mutableIntStateOf(bill?.dayOfMonth ?: 1) }
    var isRecurring by remember { mutableStateOf(bill?.isRecurring ?: true) }
    var isActive by remember { mutableStateOf(bill?.isActive ?: true) }
    val defaultOffset by viewModel.defaultReminderOffset.collectAsState()
    var reminderDaysBefore by remember { mutableIntStateOf(bill?.reminderDaysBefore ?: defaultOffset) }
    var billImagePath by remember { mutableStateOf(bill?.billImagePath) }
    
    var showCustomReminderDialog by remember { mutableStateOf(false) }
    var showDeleteWarning by remember { mutableStateOf(false) }

    val backgroundColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = if (isDarkMode) Color.White else Color.Black

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            val path = ReceiptImageManager.saveFileFromUri(context, it, "bill_${UUID.randomUUID()}")
            if (path != null) {
                billImagePath = path
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 16.dp)
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)),
            color = backgroundColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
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
                            .background(if (isDarkMode) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.1f))
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        if (bill == null) stringResource(R.string.bill_add_title) else stringResource(R.string.bill_edit_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.bill_name_label)) },
                        placeholder = { Text(stringResource(R.string.bill_name_placeholder)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = currentAccent,
                            focusedLabelColor = currentAccent,
                            unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text(stringResource(R.string.bill_amount_label, currencySymbol)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = currentAccent,
                            focusedLabelColor = currentAccent,
                            unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(stringResource(R.string.bill_category_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        categories.filter { it.type == "expense" }.forEach { cat ->
                            CategoryChip(
                                category = cat,
                                isSelected = selectedCategory == cat.name,
                                onClick = { selectedCategory = cat.name }
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Text(
                        stringResource(R.string.bill_due_day_label, dayOfMonth, VaultDateUtils.getDaySuffix(dayOfMonth)),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDarkMode) Color.Gray else Color.DarkGray
                    )
                    Slider(
                        value = dayOfMonth.toFloat(),
                        onValueChange = { dayOfMonth = it.toInt() },
                        valueRange = 1f..31f,
                        steps = 30,
                        colors = SliderDefaults.colors(thumbColor = currentAccent, activeTrackColor = currentAccent)
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Document/Photo Attachment Section
                    Text(vaultText(VaultRes.string.ui_attachment), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    if (billImagePath != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFF3F4F6))
                                .clickable { ReceiptImageManager.openFile(context, billImagePath!!) }
                        ) {
                            if (ReceiptImageManager.isPdf(billImagePath)) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.Red, modifier = Modifier.size(48.dp))
                                    Text(vaultText(VaultRes.string.ui_pdf_document_attached), style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.6f))
                                }
                            } else {
                                AsyncImage(
                                    model = billImagePath,
                                    contentDescription = vaultText(VaultRes.string.ui_bill_attachment),
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            }
                            
                            IconButton(
                                onClick = { billImagePath = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                    .size(32.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = vaultText(VaultRes.string.ui_remove), tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { filePickerLauncher.launch("*/*") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, currentAccent.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, tint = currentAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(vaultText(VaultRes.string.ui_attach_bill_document_photo), color = currentAccent)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(stringResource(R.string.bill_reminder_notification_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // "Day of" option (Always present and selected)
                        FilterChip(
                            selected = true,
                            onClick = { },
                            label = { Text(stringResource(R.string.bill_reminder_day_of)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = currentAccent,
                                selectedLabelColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )

                        val options = listOf(1, 3, 5)
                        options.forEach { days ->
                            FilterChip(
                                selected = reminderDaysBefore == days,
                                onClick = { 
                                    reminderDaysBefore = if (reminderDaysBefore == days) 0 else days 
                                },
                                label = { 
                                    Text(
                                        if (days == 1) stringResource(R.string.bill_reminder_days_before, days)
                                        else stringResource(R.string.bill_reminder_days_before_plural, days)
                                    ) 
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = currentAccent,
                                    selectedLabelColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                                    containerColor = if (isDarkMode) textColor.copy(alpha = 0.05f) else Color(0xFFF3F4F6),
                                    labelColor = if (isDarkMode) textColor.copy(alpha = 0.6f) else Color.DarkGray
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }

                        val isCustom = reminderDaysBefore != 0 && reminderDaysBefore !in options
                        FilterChip(
                            selected = isCustom,
                            onClick = { showCustomReminderDialog = true },
                            label = { 
                                Text(
                                    if (isCustom) {
                                        if (reminderDaysBefore == 1) stringResource(R.string.bill_reminder_days_before, reminderDaysBefore)
                                        else stringResource(R.string.bill_reminder_days_before_plural, reminderDaysBefore)
                                    } else stringResource(R.string.bill_reminder_custom)
                                ) 
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = currentAccent,
                                selectedLabelColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                                containerColor = if (isDarkMode) textColor.copy(alpha = 0.05f) else Color(0xFFF3F4F6),
                                labelColor = if (isDarkMode) textColor.copy(alpha = 0.6f) else Color.DarkGray
                                ),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = isRecurring, 
                            onCheckedChange = { isRecurring = it }, 
                            colors = CheckboxDefaults.colors(checkedColor = currentAccent)
                        )
                        Text(stringResource(R.string.bill_recurring_label), color = textColor, style = MaterialTheme.typography.bodyMedium)
                    }

                    Spacer(modifier = Modifier.height(120.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 100.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (bill != null) {
                        IconButton(
                            onClick = { showDeleteWarning = true },
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Red.copy(alpha = 0.1f))
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = vaultText(VaultRes.string.ui_delete), tint = Color.Red)
                        }
                    }

                    Button(
                        onClick = {
                            if (name.isNotEmpty() && amount.isNotEmpty()) {
                                val amt = amount.toDoubleOrNull() ?: 0.0
                                if (bill != null) {
                                    viewModel.updateBill(bill.copy(
                                        name = name, amount = amt,
                                        category = selectedCategory, dayOfMonth = dayOfMonth,
                                        isRecurring = isRecurring, isActive = isActive,
                                        reminderDaysBefore = reminderDaysBefore,
                                        billImagePath = billImagePath
                                    ))
                                    Toast.makeText(context, context.getString(VaultRes.string.ui_bill_updated), Toast.LENGTH_SHORT).show()
                                } else {
                                    viewModel.addBill(name, "", amt, selectedCategory, dayOfMonth, "09:00", isRecurring, isActive, reminderDaysBefore = reminderDaysBefore, billImagePath = billImagePath)
                                    Toast.makeText(context, context.getString(VaultRes.string.ui_reminder_set), Toast.LENGTH_SHORT).show()
                                }
                                onDismiss()
                            } else {
                                Toast.makeText(context, context.getString(VaultRes.string.ui_please_enter_name_and_amount), Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = currentAccent, contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.bill_action_save), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFF3F4F6))
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = vaultText(VaultRes.string.ui_minimize), tint = textColor)
                    }
                }
            }
        }
    }

    if (showDeleteWarning) {
        AlertDialog(
            onDismissRequest = { showDeleteWarning = false },
            title = { Text(stringResource(R.string.bill_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.bill_delete_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        bill?.let { viewModel.deleteBill(it) }
                        showDeleteWarning = false
                        onDismiss()
                    }
                ) {
                    Text(vaultText(VaultRes.string.ui_delete), color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteWarning = false }) {
                    Text(vaultText(VaultRes.string.ui_cancel))
                }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
            titleContentColor = if (isDarkMode) Color.White else Color.Black,
            textContentColor = if (isDarkMode) Color.LightGray else Color.DarkGray
        )
    }

    if (showCustomReminderDialog) {
        Dialog(onDismissRequest = { showCustomReminderDialog = false }) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(stringResource(R.string.bill_custom_reminder_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    var customInput by remember { mutableStateOf(if (reminderDaysBefore != 0 && reminderDaysBefore !in listOf(1, 3, 5)) reminderDaysBefore.toString() else "") }
                    
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { if (it.all { char -> char.isDigit() }) customInput = it },
                        label = { Text(stringResource(R.string.bill_custom_reminder_days_label)) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = currentAccent,
                            focusedLabelColor = currentAccent,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showCustomReminderDialog = false }) {
                            Text(vaultText(VaultRes.string.ui_cancel), color = currentAccent)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = {
                            reminderDaysBefore = customInput.toIntOrNull() ?: 0
                            showCustomReminderDialog = false
                        }) {
                            Text(vaultText(VaultRes.string.ui_ok), color = currentAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
