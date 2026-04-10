package com.suhasofficially.vault.ui.theme

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.data.model.Bill
import com.suhasofficially.vault.ui.VaultDateUtils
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
    var reminderDaysBefore by remember { mutableIntStateOf(bill?.reminderDaysBefore ?: 0) }
    var showCustomReminderDialog by remember { mutableStateOf(false) }
    var showDeleteWarning by remember { mutableStateOf(false) }

    val backgroundColor = if (isDarkMode) Color.Black else Color.White
    val textColor = if (isDarkMode) Color.White else Color.Black

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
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
                    .padding(horizontal = 24.dp)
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
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        if (bill == null) "New Bill Reminder" else "Edit Bill Reminder",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Bill Name") },
                        placeholder = { Text("e.g. Electricity, Internet, Rent") },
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
                        label = { Text("Amount ($currencySymbol)") },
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

                    Text("CATEGORY", style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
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
                    
                    Text("DUE DAY: $dayOfMonth${VaultDateUtils.getDaySuffix(dayOfMonth)} of month", style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
                    Slider(
                        value = dayOfMonth.toFloat(),
                        onValueChange = { dayOfMonth = it.toInt() },
                        valueRange = 1f..31f,
                        steps = 30,
                        colors = SliderDefaults.colors(thumbColor = currentAccent, activeTrackColor = currentAccent)
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text("REMINDER NOTIFICATION", style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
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
                            label = { Text("Day of") },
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
                                label = { Text("$days day${if (days > 1) "s" else ""} before") },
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
                            label = { Text(if (isCustom) "$reminderDaysBefore days before" else "Custom") },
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
                        Text("Recurring every month", color = textColor, style = MaterialTheme.typography.bodyMedium)
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 32.dp),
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
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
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
                                            reminderDaysBefore = reminderDaysBefore
                                        ))
                                        Toast.makeText(context, "Bill updated", Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.addBill(name, "", amt, selectedCategory, dayOfMonth, "09:00", isRecurring, isActive, reminderDaysBefore = reminderDaysBefore)
                                        Toast.makeText(context, "Reminder set! ✅", Toast.LENGTH_SHORT).show()
                                    }
                                    onDismiss()
                                } else {
                                    Toast.makeText(context, "Please enter name and amount", Toast.LENGTH_SHORT).show()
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
                            Text("Save Reminder", fontWeight = FontWeight.Bold, fontSize = 16.sp)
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

    if (showDeleteWarning) {
        AlertDialog(
            onDismissRequest = { showDeleteWarning = false },
            title = { Text("Delete Reminder", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete this bill reminder?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        bill?.let { viewModel.deleteBill(it) }
                        showDeleteWarning = false
                        onDismiss()
                    }
                ) {
                    Text("Delete", color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteWarning = false }) {
                    Text("Cancel")
                }
            },
            containerColor = if (isDarkMode) Color(0xFF1E1E1E) else Color.White,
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
                    Text("Custom reminder", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    var customInput by remember { mutableStateOf(if (reminderDaysBefore != 0 && reminderDaysBefore !in listOf(1, 3, 5)) reminderDaysBefore.toString() else "") }
                    
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { if (it.all { char -> char.isDigit() }) customInput = it },
                        label = { Text("Days before") },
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
                            Text("Cancel", color = currentAccent)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = {
                            reminderDaysBefore = customInput.toIntOrNull() ?: 0
                            showCustomReminderDialog = false
                        }) {
                            Text("OK", color = currentAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
