package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddAccountDialog(
    account: Account? = null,
    onDismiss: () -> Unit,
    onAdd: (String, String, Double, String, String, String, String?, Double?, Int?, Int?) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(account?.name ?: "") }
    var type by remember { mutableStateOf(account?.type ?: "Savings") }
    var balance by remember { mutableStateOf(account?.balance?.toString() ?: "") }
    var selectedIcon by remember { mutableStateOf(account?.icon ?: "bank") }
    var selectedColor by remember { mutableStateOf(account?.color ?: "#6B7335") }
    var category by remember { mutableStateOf(account?.category ?: "Bank Account") }
    var accountNumber by remember { mutableStateOf(account?.accountNumber ?: "") }
    
    // Credit card specific fields
    var creditLimit by remember { mutableStateOf(account?.creditLimit?.toString() ?: "") }
    var billingDate by remember { mutableStateOf(account?.billingDate?.toString() ?: "") }
    var dueDate by remember { mutableStateOf(account?.dueDate?.toString() ?: "") }

    val categories = listOf("Bank Account", "Debit Card", "Credit Card", "Wallet")
    var expanded by remember { mutableStateOf(false) }

    var showIconPicker by remember { mutableStateOf(false) }
    val colors = listOf("#6B7335", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5", "#2196F3", "#00BCD4", "#009688", "#4CAF50", "#FFC107", "#FF9800", "#FF5722")
    
    val accentColor = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && balance.isNotBlank()) {
                        val bal = balance.toDoubleOrNull() ?: 0.0
                        val limit = creditLimit.toDoubleOrNull()
                        val bDate = billingDate.toIntOrNull()
                        val dDate = dueDate.toIntOrNull()
                        
                        onAdd(
                            name, type, bal, selectedIcon, selectedColor, category, 
                            if (category.contains("Card")) accountNumber else null,
                            if (category == "Credit Card") limit else null,
                            if (category == "Credit Card") bDate else null,
                            if (category == "Credit Card") dDate else null
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(if (account == null) vaultText(VaultRes.string.choice_add) else vaultText(VaultRes.string.choice_update))
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (account != null && onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = vaultText(VaultRes.string.ui_delete), tint = RedBalance)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(vaultText(VaultRes.string.ui_cancel), color = accentColor)
                }
            }
        },
        title = {
            Text(if (account == null) vaultText(VaultRes.string.choice_new_account) else vaultText(VaultRes.string.choice_edit_account), color = textColor)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(vaultText(VaultRes.string.ui_account_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedTextColor = textColor,
                        focusedTextColor = textColor
                    )
                )

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(vaultText(VaultRes.string.ui_category_alt)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        categories.forEach { selectionOption ->
                            DropdownMenuItem(
                                text = { Text(selectionOption) },
                                onClick = {
                                    category = selectionOption
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                if (category == "Debit Card" || category == "Credit Card") {
                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = it },
                        label = { Text(vaultText(VaultRes.string.ui_account_number)) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )
                }

                if (category == "Credit Card") {
                    OutlinedTextField(
                        value = creditLimit,
                        onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) creditLimit = it },
                        label = { Text(vaultText(VaultRes.string.ui_credit_limit)) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = billingDate,
                            onValueChange = { if (it.isEmpty() || (it.toIntOrNull() in 1..31)) billingDate = it },
                            label = { Text(vaultText(VaultRes.string.ui_billing_day)) },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                focusedLabelColor = accentColor,
                                unfocusedTextColor = textColor,
                                focusedTextColor = textColor
                            )
                        )
                        OutlinedTextField(
                            value = dueDate,
                            onValueChange = { if (it.isEmpty() || (it.toIntOrNull() in 1..31)) dueDate = it },
                            label = { Text(vaultText(VaultRes.string.ui_due_day)) },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                focusedLabelColor = accentColor,
                                unfocusedTextColor = textColor,
                                focusedTextColor = textColor
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = type,
                    onValueChange = { type = it },
                    label = { Text(if (category == "Credit Card") vaultText(VaultRes.string.choice_type_visa_mastercard_etc) else vaultText(VaultRes.string.choice_type_savings_salary_etc)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedTextColor = textColor,
                        focusedTextColor = textColor
                    )
                )

                OutlinedTextField(
                    value = balance,
                    onValueChange = { 
                        if (it.isEmpty() || it.toDoubleOrNull() != null) {
                            balance = it 
                        }
                    },
                    label = { Text(if (category == "Credit Card") vaultText(VaultRes.string.choice_outstanding_balance_alt) else vaultText(VaultRes.string.choice_current_balance_alt)) },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedTextColor = textColor,
                        focusedTextColor = textColor
                    )
                )

                Text(vaultText(VaultRes.string.ui_select_icon_alt), style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.6f))
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(textColor.copy(alpha = 0.05f))
                        .clickable { showIconPicker = true },
                    contentAlignment = Alignment.Center
                ) {
                    AccountIcon(
                        iconId = selectedIcon,
                        size = 40.dp,
                        backgroundColor = Color.Transparent,
                        tint = textColor
                    )
                }

                Text(vaultText(VaultRes.string.ui_select_color), style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.6f))
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    colors.forEach { colorHex ->
                        val color = try {
                            Color(android.graphics.Color.parseColor(colorHex))
                        } catch (e: Exception) {
                            Color.Gray
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selectedColor == colorHex) 2.dp else 0.dp,
                                    color = if (selectedColor == colorHex) textColor else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = colorHex }
                        )
                    }
                }
            }
        }
    )

    if (showIconPicker) {
        IconPickerBottomSheet(
            currentIconId = selectedIcon,
            onIconSelected = { selectedIcon = it },
            onDismiss = { showIconPicker = false }
        )
    }
}
