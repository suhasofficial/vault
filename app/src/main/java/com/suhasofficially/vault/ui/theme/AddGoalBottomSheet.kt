package com.suhasofficially.vault.ui.theme

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.SavingsGoal
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGoalBottomSheet(
    viewModel: MainViewModel,
    goal: SavingsGoal? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val accentColor = Color(0xFFC6FF00)

    var name by remember { mutableStateOf(goal?.name ?: "") }
    var targetAmount by remember { mutableStateOf(goal?.targetAmount?.toString() ?: "") }
    var currentAmount by remember { mutableStateOf(goal?.currentAmount?.toString() ?: "0") }
    var selectedIconId by remember { mutableStateOf(goal?.emoji ?: "target") }
    var deadline by remember { mutableStateOf(goal?.deadline ?: "") }
    var selectedAccountId by remember { mutableStateOf(goal?.linkedAccountId ?: "") }
    var note by remember { mutableStateOf(goal?.note ?: "") }

    val goalIcons = listOf(
        "target", "home", "car", "flight", "laptop", "phone_mobile", "ring", "school",
        "beach", "game", "shoes", "music", "fitness", "money", "travel", "others_gift"
    )

    val calendar = Calendar.getInstance()
    val datePicker = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance()
            cal.set(year, month, dayOfMonth)
            deadline = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(cal.time)
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.Gray.copy(alpha = 0.5f)) }
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            Text(
                if (goal == null) "Create Savings Goal" else "Edit Savings Goal",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDarkMode) Color.White else Color.Black
            )
            
            Spacer(modifier = Modifier.height(24.dp))

            // Icon Picker
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.1f))
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center
            ) {
                CategoryIcon(
                    iconId = selectedIconId,
                    size = 48.dp,
                    backgroundColors = Color.Transparent,
                    tint = accentColor
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            LazyVerticalGrid(
                columns = GridCells.Fixed(8),
                modifier = Modifier.height(80.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(goalIcons) { iconId ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (selectedIconId == iconId) accentColor.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { selectedIconId = iconId },
                        contentAlignment = Alignment.Center
                    ) {
                        CategoryIcon(
                            iconId = iconId,
                            size = 20.dp,
                            backgroundColors = Color.Transparent,
                            tint = if (selectedIconId == iconId) accentColor else (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.5f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Goal Name") },
                placeholder = { Text("e.g. New Laptop, Dream Holiday") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f)
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = targetAmount,
                    onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) targetAmount = it },
                    label = { Text("Target Amount ($currencySymbol)") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f)
                    )
                )
                OutlinedTextField(
                    value = currentAmount,
                    onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) currentAmount = it },
                    label = { Text("Saved Already ($currencySymbol)") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f)
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = deadline,
                onValueChange = {},
                readOnly = true,
                label = { Text("Deadline Date") },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { datePicker.show() },
                enabled = false,
                trailingIcon = {
                    IconButton(onClick = { datePicker.show() }) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = accentColor)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    disabledBorderColor = Color.Gray.copy(alpha = 0.3f),
                    disabledLabelColor = Color.Gray,
                    disabledTextColor = if (isDarkMode) Color.White else Color.Black
                )
            )
            
            if (deadline.isNotEmpty()) {
                Text(
                    "Targeting completion by $deadline",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text("Link to Account", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))
            
            AccountPicker(
                accounts = accounts,
                selectedAccountId = selectedAccountId,
                onAccountSelected = { selectedAccountId = it },
                currencySymbol = currencySymbol,
                isDarkMode = isDarkMode
            )
            
            Text(
                "Savings will be tracked against this account",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (Optional)") },
                placeholder = { Text("Why is this goal important?") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                minLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f)
                )
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    if (name.isBlank() || targetAmount.isBlank() || selectedAccountId.isBlank()) {
                        Toast.makeText(context, "Please fill required fields", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (goal == null) {
                        viewModel.addSavingsGoal(
                            name = name,
                            emoji = selectedIconId,
                            targetAmount = targetAmount.toDoubleOrNull() ?: 0.0,
                            currentAmount = currentAmount.toDoubleOrNull() ?: 0.0,
                            deadline = deadline,
                            linkedAccountId = selectedAccountId,
                            note = note
                        )
                        Toast.makeText(context, "Goal created! You got this! \uD83D\uDCAA", Toast.LENGTH_LONG).show()
                    } else {
                        viewModel.updateSavingsGoal(
                            goal.copy(
                                name = name,
                                emoji = selectedIconId,
                                targetAmount = targetAmount.toDoubleOrNull() ?: 0.0,
                                currentAmount = currentAmount.toDoubleOrNull() ?: 0.0,
                                deadline = deadline,
                                linkedAccountId = selectedAccountId,
                                note = note
                            )
                        )
                        Toast.makeText(context, "Goal updated!", Toast.LENGTH_SHORT).show()
                    }
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
            ) {
                Text(if (goal == null) "Start Saving" else "Save Changes", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun AccountPicker(
    accounts: List<Account>,
    selectedAccountId: String,
    onAccountSelected: (String) -> Unit,
    currencySymbol: String,
    isDarkMode: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedAccount = accounts.find { it.id == selectedAccountId }

    Box {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.3f)),
            color = Color.Transparent
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (selectedAccount != null) {
                    Column {
                        Text(
                            selectedAccount.name,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkMode) Color.White else Color.Black
                        )
                        Text(
                            "Balance: ${formatCurrency(selectedAccount.balance, currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                } else {
                    Text("Select an Account", color = Color.Gray)
                }
                
                Text(if (expanded) "▴" else "▾", color = Color.Gray)
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .background(if (isDarkMode) Color(0xFF222222) else Color.White)
        ) {
            accounts.forEach { account ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(account.name, fontWeight = FontWeight.Medium)
                            Text(
                                "Balance: ${formatCurrency(account.balance, currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                    },
                    onClick = {
                        onAccountSelected(account.id)
                        expanded = false
                    }
                )
            }
        }
    }
}
