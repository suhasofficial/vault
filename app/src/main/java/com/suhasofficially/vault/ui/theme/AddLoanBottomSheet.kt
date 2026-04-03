package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddLoanBottomSheet(
    accounts: List<Account>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double, Double, Double, String, String, Int, String, String, String, Boolean) -> Unit
) {
    var type by remember { mutableStateOf("Home") }
    var name by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var totalAmount by remember { mutableStateOf("") }
    var remainingAmount by remember { mutableStateOf("") }
    var emiAmount by remember { mutableStateOf("") }
    var interestRate by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf("") }
    var endDate by remember { mutableStateOf("") }
    var dayOfMonth by remember { mutableStateOf("5") }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
    var note by remember { mutableStateOf("") }
    var createReminder by remember { mutableStateOf(true) }

    val loanTypes = listOf("Home", "Car", "Personal", "Education", "Other")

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
            Text("Add New Loan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
            Spacer(modifier = Modifier.height(24.dp))

            Text("LOAN TYPE", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            FlowRow(
                modifier = Modifier.padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                loanTypes.forEach { lType ->
                    FilterChip(
                        selected = type == lType,
                        onClick = { type = lType },
                        label = { Text(lType) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor.copy(alpha = 0.2f),
                            selectedLabelColor = accentColor,
                            labelColor = if (isDarkMode) Color.White else Color.Black
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Loan Name (e.g. SBI Home Loan)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank/Lender Name") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = totalAmount, 
                    onValueChange = { totalAmount = it; if(remainingAmount.isEmpty()) remainingAmount = it }, 
                    label = { Text("Total Amount") }, 
                    modifier = Modifier.weight(1f), 
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = remainingAmount, 
                    onValueChange = { remainingAmount = it }, 
                    label = { Text("Remaining") }, 
                    modifier = Modifier.weight(1f), 
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = emiAmount, 
                    onValueChange = { emiAmount = it }, 
                    label = { Text("Monthly EMI") }, 
                    modifier = Modifier.weight(1f), 
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = interestRate, 
                    onValueChange = { interestRate = it }, 
                    label = { Text("Rate (% p.a.)") }, 
                    modifier = Modifier.weight(1f), 
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Start Date") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text("End Date") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = dayOfMonth, 
                onValueChange = { dayOfMonth = it }, 
                label = { Text("EMI Due Day (1-31)") }, 
                modifier = Modifier.fillMaxWidth(), 
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            Spacer(modifier = Modifier.height(16.dp))
            Text("Linked Account", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            var expanded by remember { mutableStateOf(false) }
            val selectedAccount = accounts.find { it.id == selectedAccountId }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDarkMode) Color.Black.copy(alpha = 0.3f) else Color(0xFFF5F5F5))
                    .clickable { expanded = true }
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(selectedAccount?.let { "${it.icon} ${it.name}" } ?: "Select Account", modifier = Modifier.weight(1f), color = if (isDarkMode) Color.White else Color.Black)
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = if (isDarkMode) Color.White else Color.Black)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    accounts.forEach { acc ->
                        DropdownMenuItem(
                            text = { Text("${acc.icon} ${acc.name}") },
                            onClick = { selectedAccountId = acc.id; expanded = false }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (Optional)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

            Spacer(modifier = Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = createReminder, onCheckedChange = { createReminder = it }, colors = CheckboxDefaults.colors(checkedColor = accentColor))
                Text("Create automatic EMI reminder?", style = MaterialTheme.typography.bodyMedium, color = if (isDarkMode) Color.White else Color.Black)
            }

            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = {
                    if (name.isNotEmpty() && totalAmount.isNotEmpty() && emiAmount.isNotEmpty()) {
                        onSave(
                            name, bankName, totalAmount.toDoubleOrNull() ?: 0.0,
                            remainingAmount.toDoubleOrNull() ?: totalAmount.toDoubleOrNull() ?: 0.0,
                            emiAmount.toDoubleOrNull() ?: 0.0, interestRate.toDoubleOrNull() ?: 0.0,
                            startDate, endDate, dayOfMonth.toIntOrNull() ?: 5,
                            type, selectedAccountId, note, createReminder
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
            ) {
                Text("Save Loan", fontWeight = FontWeight.Bold)
            }
        }
    }
}
