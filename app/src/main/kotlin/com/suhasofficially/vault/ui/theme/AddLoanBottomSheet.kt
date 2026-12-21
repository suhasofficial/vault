package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Loan
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddLoanBottomSheet(
    accounts: List<Account>,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    loanToEdit: Loan? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double, Double, Double, String, String, Int, String, String, String, Boolean, String, String) -> Unit,
    onUpdate: (Loan) -> Unit = {}
) {
    val displayAccentColor = if (accentColor == LimeGreen) DarkLimeGreen else accentColor

    var type by remember { mutableStateOf(loanToEdit?.type ?: "Home") }
    var name by remember { mutableStateOf(loanToEdit?.name ?: "") }
    var bankName by remember { mutableStateOf(loanToEdit?.bankName ?: "") }
    var totalAmount by remember { mutableStateOf(loanToEdit?.totalAmount?.toString() ?: "") }
    var remainingAmount by remember { mutableStateOf(loanToEdit?.remainingAmount?.toString() ?: "") }
    var emiAmount by remember { mutableStateOf(loanToEdit?.emiAmount?.toString() ?: "") }
    var interestRate by remember { mutableStateOf(loanToEdit?.interestRate?.toString() ?: "") }
    var startDate by remember { mutableStateOf(loanToEdit?.startDate ?: "") }
    var endDate by remember { mutableStateOf(loanToEdit?.endDate ?: "") }
    var dayOfMonth by remember { mutableStateOf(loanToEdit?.dayOfMonth?.toString() ?: "5") }
    var selectedAccountId by remember { mutableStateOf(loanToEdit?.accountId ?: (accounts.firstOrNull()?.id ?: "")) }
    var note by remember { mutableStateOf(loanToEdit?.note ?: "") }
    var createReminder by remember { mutableStateOf(loanToEdit?.reminder ?: true) }
    var direction by remember { mutableStateOf(loanToEdit?.direction ?: "borrowed") }
    var method by remember { mutableStateOf(loanToEdit?.interestMethod ?: if (loanToEdit == null) "REDUCING" else "MANUAL") }
    val terms = loanTerms(totalAmount, remainingAmount, interestRate, startDate, endDate, dayOfMonth)

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val loanTypes = listOf("Home", "Car", "Personal", "Education", "Other")

    val backgroundColor = MaterialTheme.colorScheme.background
    val textColor = MaterialTheme.colorScheme.onSurface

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
                            .background(textColor.copy(alpha = 0.1f))
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        if (loanToEdit != null) stringResource(R.string.loan_edit_title) else stringResource(R.string.loan_add_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    Text(stringResource(R.string.loan_type_label), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    FlowRow(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        loanTypes.forEach { lType ->
                            val labelRes = when(lType) {
                                "Home" -> R.string.loan_type_home
                                "Car" -> R.string.loan_type_car
                                "Personal" -> R.string.loan_type_personal
                                "Education" -> R.string.loan_type_education
                                else -> R.string.loan_type_other
                            }
                            FilterChip(
                                selected = type == lType,
                                onClick = { type = lType },
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = displayAccentColor.copy(alpha = 0.2f),
                                    selectedLabelColor = displayAccentColor,
                                    labelColor = textColor.copy(alpha = 0.6f)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = name, 
                        onValueChange = { name = it }, 
                        label = { Text(stringResource(R.string.loan_name_label)) }, 
                        modifier = Modifier.fillMaxWidth(), 
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = displayAccentColor,
                            focusedLabelColor = displayAccentColor,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = bankName, 
                        onValueChange = { bankName = it }, 
                        label = { Text(stringResource(R.string.loan_bank_label)) }, 
                        modifier = Modifier.fillMaxWidth(), 
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = displayAccentColor,
                            focusedLabelColor = displayAccentColor,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = totalAmount, 
                            onValueChange = { totalAmount = it },
                            label = { Text(stringResource(R.string.loan_total_amount_label)) }, 
                            modifier = Modifier.weight(1f), 
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = displayAccentColor,
                                focusedLabelColor = displayAccentColor,
                                unfocusedTextColor = textColor,
                                focusedTextColor = textColor
                            )
                        )
                        OutlinedTextField(
                            value = remainingAmount, 
                            onValueChange = { remainingAmount = it }, 
                            label = { Text(stringResource(R.string.loan_remaining_label)) }, 
                            modifier = Modifier.weight(1f), 
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = displayAccentColor,
                                focusedLabelColor = displayAccentColor,
                                unfocusedTextColor = textColor,
                                focusedTextColor = textColor
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = emiAmount, 
                            onValueChange = { emiAmount = it }, 
                            label = { Text(stringResource(R.string.loan_emi_label)) }, 
                            modifier = Modifier.weight(1f), 
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = displayAccentColor,
                                focusedLabelColor = displayAccentColor,
                                unfocusedTextColor = textColor,
                                focusedTextColor = textColor
                            )
                        )
                        OutlinedTextField(
                            value = interestRate, 
                            onValueChange = { interestRate = it }, 
                            label = { Text(stringResource(R.string.loan_rate_label)) }, 
                            modifier = Modifier.weight(1f), 
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = displayAccentColor,
                                focusedLabelColor = displayAccentColor,
                                unfocusedTextColor = textColor,
                                focusedTextColor = textColor
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = startDate, 
                                onValueChange = { }, 
                                label = { Text(stringResource(R.string.loan_start_date_label)) }, 
                                readOnly = true,
                                modifier = Modifier.fillMaxWidth(), 
                                shape = RoundedCornerShape(12.dp),
                                trailingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = displayAccentColor) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = displayAccentColor,
                                    focusedLabelColor = displayAccentColor,
                                    unfocusedTextColor = textColor,
                                    focusedTextColor = textColor
                                )
                            )
                            Box(modifier = Modifier.matchParentSize().clickable { showStartDatePicker = true })
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = endDate, 
                                onValueChange = { }, 
                                label = { Text(stringResource(R.string.loan_end_date_label)) }, 
                                readOnly = true,
                                modifier = Modifier.fillMaxWidth(), 
                                shape = RoundedCornerShape(12.dp),
                                trailingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = displayAccentColor) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = displayAccentColor,
                                    focusedLabelColor = displayAccentColor,
                                    unfocusedTextColor = textColor,
                                    focusedTextColor = textColor
                                )
                            )
                            Box(modifier = Modifier.matchParentSize().clickable { showEndDatePicker = true })
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = dayOfMonth, 
                        onValueChange = { dayOfMonth = it }, 
                        label = { Text(stringResource(R.string.loan_due_day_label)) }, 
                        modifier = Modifier.fillMaxWidth(), 
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = displayAccentColor,
                            focusedLabelColor = displayAccentColor,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.loan_linked_account_label), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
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
                        label = { Text(stringResource(R.string.loan_note_label)) }, 
                        modifier = Modifier.fillMaxWidth(), 
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = displayAccentColor,
                            focusedLabelColor = displayAccentColor,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    LoanChoices(direction, method, loanToEdit == null, terms,
                        { direction = it }, { method = it }, { emiAmount = it })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = createReminder, onCheckedChange = { createReminder = it }, colors = CheckboxDefaults.colors(checkedColor = displayAccentColor))
                        Text(stringResource(R.string.loan_reminder_label), style = MaterialTheme.typography.bodyMedium, color = textColor)
                    }

                    Spacer(modifier = Modifier.height(120.dp))
                }
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 100.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        enabled = name.isNotBlank() && terms != null && emiAmount.toDoubleOrNull()?.let { it.isFinite() && it > 0 } == true,
                        onClick = {
                            if (name.isNotBlank() && terms != null) {
                                val tAmount = totalAmount.toDoubleOrNull() ?: 0.0
                                val rAmount = remainingAmount.toDoubleOrNull() ?: tAmount
                                val eAmount = emiAmount.toDoubleOrNull() ?: 0.0
                                val iRate = interestRate.toDoubleOrNull() ?: 0.0
                                val dMonth = dayOfMonth.toIntOrNull() ?: 5
                                
                                if (loanToEdit != null) {
                                    onUpdate(loanToEdit.copy(
                                        name = name,
                                        bankName = bankName,
                                        totalAmount = tAmount,
                                        remainingAmount = rAmount,
                                        emiAmount = eAmount,
                                        interestRate = iRate,
                                        startDate = startDate,
                                        endDate = endDate,
                                        dayOfMonth = dMonth,
                                        type = type,
                                        accountId = selectedAccountId,
                                        note = note,
                                        direction = direction, interestMethod = method, reminder = createReminder,
                                        isActive = rAmount > 0
                                    ))
                                } else {
                                    onSave(
                                        name, bankName, tAmount, rAmount, eAmount, iRate,
                                        startDate, endDate, dMonth, type, selectedAccountId, note, createReminder, direction, method
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = displayAccentColor, 
                            contentColor = if (displayAccentColor.luminance() > 0.5f) Color.Black else Color.White
                        )
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (loanToEdit != null) stringResource(R.string.loan_action_update) else stringResource(R.string.loan_action_save), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(textColor.copy(alpha = 0.05f))
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = textColor)
                    }
                }

                if (showStartDatePicker) {
                    DatePickerModal(
                        onDateSelected = { it?.let { startDate = java.time.LocalDate.ofEpochDay(it / 86400000L).toString() } },
                        onDismiss = { showStartDatePicker = false }
                    )
                }
                if (showEndDatePicker) {
                    DatePickerModal(
                        onDateSelected = { it?.let { endDate = java.time.LocalDate.ofEpochDay(it / 86400000L).toString() } },
                        onDismiss = { showEndDatePicker = false }
                    )
                }
            }
        }
    }
}
