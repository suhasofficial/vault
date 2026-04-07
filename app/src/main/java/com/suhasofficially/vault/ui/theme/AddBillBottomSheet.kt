package com.suhasofficially.vault.ui.theme

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    val accentColor = Color(0xFFC6FF00)

    var name by remember { mutableStateOf(bill?.name ?: "") }
    var amount by remember { mutableStateOf(bill?.amount?.toString() ?: "") }
    var selectedCategory by remember { mutableStateOf(bill?.category ?: categories.firstOrNull { it.type == "expense" }?.name ?: "Bills") }
    var dayOfMonth by remember { mutableIntStateOf(bill?.dayOfMonth ?: 1) }
    var isRecurring by remember { mutableStateOf(bill?.isRecurring ?: true) }
    var isActive by remember { mutableStateOf(bill?.isActive ?: true) }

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
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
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
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
                            unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text("CATEGORY", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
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
                    
                    Text("DUE DAY: $dayOfMonth${VaultDateUtils.getDaySuffix(dayOfMonth)} of month", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Slider(
                        value = dayOfMonth.toFloat(),
                        onValueChange = { dayOfMonth = it.toInt() },
                        valueRange = 1f..31f,
                        steps = 30,
                        colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = isRecurring, 
                            onCheckedChange = { isRecurring = it }, 
                            colors = CheckboxDefaults.colors(checkedColor = accentColor)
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
                        Button(
                            onClick = {
                                if (name.isNotEmpty() && amount.isNotEmpty()) {
                                    val amt = amount.toDoubleOrNull() ?: 0.0
                                    if (bill != null) {
                                        viewModel.updateBill(bill.copy(
                                            name = name, amount = amt,
                                            category = selectedCategory, dayOfMonth = dayOfMonth,
                                            isRecurring = isRecurring, isActive = isActive
                                        ))
                                        Toast.makeText(context, "Bill updated", Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.addBill(name, "", amt, selectedCategory, dayOfMonth, "09:00", isRecurring, isActive)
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
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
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
}
