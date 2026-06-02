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
import androidx.compose.material.icons.filled.Save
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
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.RecurringTransaction
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddRecurringBottomSheet(
    viewModel: MainViewModel,
    rt: RecurringTransaction? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColorState by viewModel.accentColor.collectAsState()
    val currentAccent = if (isDarkMode) accentColorState else {
        if (accentColorState == LimeGreen) Color(0xFF7AB800) else accentColorState
    }

    var name by remember { mutableStateOf(rt?.name ?: "") }
    var amount by remember { mutableStateOf(rt?.amount?.toString() ?: "") }
    var selectedType by remember { mutableStateOf(rt?.type ?: "expense") }
    var frequency by remember { mutableStateOf(rt?.frequency ?: "monthly") }
    var dayOfMonth by remember { mutableIntStateOf(rt?.dayOfMonth ?: 1) }
    var dayOfWeek by remember { mutableIntStateOf(rt?.dayOfWeek ?: 1) }
    var selectedCategory by remember { mutableStateOf(rt?.category ?: categories.firstOrNull { it.type == selectedType }?.name ?: "Miscellaneous") }
    var selectedAccountId by remember { mutableStateOf(rt?.accountId ?: accounts.firstOrNull()?.id ?: "") }
    var note by remember { mutableStateOf(rt?.note ?: "") }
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
                    Text(if (rt == null) stringResource(R.string.recurring_add_title) else stringResource(R.string.recurring_edit_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = textColor)
                    Spacer(modifier = Modifier.height(24.dp))

                    Text(stringResource(R.string.recurring_type_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
                    FlowRow(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("expense", "income", "transfer").forEach { lType ->
                            FilterChip(
                                selected = selectedType == lType,
                                onClick = { 
                                    selectedType = lType
                                    if (lType != "transfer") {
                                        selectedCategory = categories.firstOrNull { it.type == lType }?.name ?: "Miscellaneous"
                                    } else {
                                        selectedCategory = "Transfer"
                                    }
                                },
                                label = { Text(lType.replaceFirstChar { it.uppercase() }) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = currentAccent,
                                    selectedLabelColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                                    containerColor = if (isDarkMode) textColor.copy(alpha = 0.05f) else Color(0xFFF3F4F6),
                                    labelColor = if (isDarkMode) textColor.copy(alpha = 0.6f) else Color.DarkGray
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.recurring_name_label)) },
                        placeholder = { Text(stringResource(R.string.recurring_name_placeholder)) },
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
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text(stringResource(R.string.recurring_amount_label, currencySymbol)) },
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
                    Text(stringResource(R.string.recurring_frequency_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
                    FlowRow(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("daily", "weekly", "monthly", "yearly").forEach { freq ->
                            FilterChip(
                                selected = frequency == freq,
                                onClick = { frequency = freq },
                                label = { Text(freq.replaceFirstChar { it.uppercase() }) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = currentAccent,
                                    selectedLabelColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                                    containerColor = if (isDarkMode) textColor.copy(alpha = 0.05f) else Color(0xFFF3F4F6),
                                    labelColor = if (isDarkMode) textColor.copy(alpha = 0.6f) else Color.DarkGray
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    if (frequency == "weekly") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(stringResource(R.string.recurring_day_of_week_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
                        val days = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                        FlowRow(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            days.forEachIndexed { index, day ->
                                FilterChip(
                                    selected = dayOfWeek == index + 1,
                                    onClick = { dayOfWeek = index + 1 },
                                    label = { Text(day) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = currentAccent,
                                        selectedLabelColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                                        containerColor = if (isDarkMode) textColor.copy(alpha = 0.05f) else Color(0xFFF3F4F6),
                                        labelColor = if (isDarkMode) textColor.copy(alpha = 0.6f) else Color.DarkGray
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    } else if (frequency == "monthly" || frequency == "yearly") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(stringResource(R.string.recurring_day_of_month_label, dayOfMonth), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
                        Slider(
                            value = dayOfMonth.toFloat(),
                            onValueChange = { dayOfMonth = it.toInt() },
                            valueRange = 1f..31f,
                            steps = 30,
                            colors = SliderDefaults.colors(thumbColor = currentAccent, activeTrackColor = currentAccent)
                        )
                    }

                    if (selectedType != "transfer") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(stringResource(R.string.recurring_category_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        ) {
                            categories.filter { it.type == selectedType }.forEach { cat ->
                                CategoryChip(
                                    category = cat,
                                    isSelected = selectedCategory == cat.name,
                                    accentColor = currentAccent,
                                    onClick = { selectedCategory = cat.name }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.recurring_account_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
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

                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(stringResource(R.string.recurring_note_label)) },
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

                    Spacer(modifier = Modifier.height(32.dp))
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (rt != null) {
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
                                    val amountVal = amount.toDoubleOrNull() ?: 0.0
                                    val newRt = RecurringTransaction(
                                        id = rt?.id ?: UUID.randomUUID().toString(),
                                        name = name,
                                        amount = amountVal,
                                        type = selectedType,
                                        frequency = frequency,
                                        dayOfMonth = dayOfMonth,
                                        dayOfWeek = dayOfWeek,
                                        category = selectedCategory,
                                        accountId = selectedAccountId,
                                        isActive = rt?.isActive ?: true,
                                        lastExecuted = rt?.lastExecuted ?: "",
                                        startDate = rt?.startDate ?: System.currentTimeMillis().toString(),
                                        note = note
                                    )
                                    viewModel.updateRecurringTransaction(newRt)
                                    onDismiss()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = currentAccent, contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.recurring_action_save), fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
            title = { Text(stringResource(R.string.recurring_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.recurring_delete_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        rt?.let { viewModel.deleteRecurringTransaction(it) }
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
}
