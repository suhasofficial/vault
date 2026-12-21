package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.SavingsGoal
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val accentColorState by viewModel.accentColor.collectAsState()
    val currentAccent = if (isDarkMode) accentColorState else Color(0xFF7AB800)

    var name by remember { mutableStateOf(goal?.name ?: "") }
    var targetAmount by remember { mutableStateOf(goal?.targetAmount?.toString() ?: "") }
    var currentAmount by remember { mutableStateOf(goal?.currentAmount?.toString() ?: "0") }
    var selectedIconId by remember { mutableStateOf(goal?.emoji ?: "target") }
    var deadline by remember { mutableStateOf(goal?.deadline ?: "") }
    var selectedAccountId by remember { mutableStateOf(goal?.linkedAccountId ?: "") }
    var note by remember { mutableStateOf(goal?.note ?: "") }
    
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    val goalIcons = listOf(
        "target", "home", "car", "flight", "laptop", "phone_mobile", "ring", "school",
        "beach", "game", "shoes", "music", "fitness", "money", "travel", "others_gift",
        "piggybank", "investment", "stocks", "crypto", "bicycle", "boat", "hotel", 
        "graduation", "electronics", "jewelry", "watch", "camera_alt", "pet", "family"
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

    val backgroundColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = if (isDarkMode) Color.White else Color.Black

    if (showDeleteConfirmation && goal != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text(stringResource(R.string.goal_delete_title)) },
            text = { Text(stringResource(R.string.goal_delete_msg, goal.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSavingsGoal(goal)
                        Toast.makeText(context, context.getString(VaultRes.string.ui_goal_deleted), Toast.LENGTH_SHORT).show()
                        showDeleteConfirmation = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(vaultText(VaultRes.string.ui_delete), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text(vaultText(VaultRes.string.ui_cancel), color = textColor.copy(alpha = 0.6f))
                }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
            titleContentColor = textColor,
            textContentColor = textColor.copy(alpha = 0.8f)
        )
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
                        if (goal == null) stringResource(R.string.goal_create_title) else stringResource(R.string.goal_edit_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))

                    // Icon Picker
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(currentAccent.copy(alpha = 0.1f))
                            .align(Alignment.CenterHorizontally),
                        contentAlignment = Alignment.Center
                    ) {
                        CategoryIcon(
                            iconId = selectedIconId,
                            size = 48.dp,
                            backgroundColors = Color.Transparent,
                            tint = currentAccent
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.height(190.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(goalIcons) { iconId ->
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (selectedIconId == iconId) currentAccent.copy(alpha = 0.2f) else Color.Transparent)
                                    .clickable { selectedIconId = iconId },
                                contentAlignment = Alignment.Center
                            ) {
                                CategoryIcon(
                                    iconId = iconId,
                                    size = 26.dp,
                                    backgroundColors = Color.Transparent,
                                    tint = if (selectedIconId == iconId) currentAccent else (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.5f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.goal_name_label)) },
                        placeholder = { Text(stringResource(R.string.goal_name_placeholder)) },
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

                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedTextField(
                            value = targetAmount,
                            onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) targetAmount = it },
                            label = { Text(stringResource(R.string.goal_target_amount_label, currencySymbol)) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = currentAccent,
                                focusedLabelColor = currentAccent,
                                unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                                unfocusedTextColor = textColor,
                                focusedTextColor = textColor
                            )
                        )
                        OutlinedTextField(
                            value = currentAmount,
                            onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) currentAmount = it },
                            label = { Text(stringResource(R.string.goal_saved_already_label, currencySymbol)) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = currentAccent,
                                focusedLabelColor = currentAccent,
                                unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                                unfocusedTextColor = textColor,
                                focusedTextColor = textColor
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = deadline,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.goal_deadline_label)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { datePicker.show() },
                        enabled = false,
                        trailingIcon = {
                            IconButton(onClick = { datePicker.show() }) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = currentAccent)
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
                            stringResource(R.string.goal_targeting_completion, deadline),
                            style = MaterialTheme.typography.labelSmall,
                            color = currentAccent,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(stringResource(R.string.goal_linked_account_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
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
                    
                    Text(
                        stringResource(R.string.goal_linked_account_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(stringResource(R.string.goal_note_label)) },
                        placeholder = { Text(stringResource(R.string.goal_note_placeholder)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = currentAccent,
                            focusedLabelColor = currentAccent,
                            unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )

                    Spacer(modifier = Modifier.height(120.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 80.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (goal != null) {
                        IconButton(
                            onClick = { showDeleteConfirmation = true },
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f))
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = vaultText(VaultRes.string.ui_delete_goal),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (name.isBlank() || targetAmount.isBlank() || selectedAccountId.isBlank()) {
                                Toast.makeText(context, context.getString(VaultRes.string.ui_please_fill_required_fields), Toast.LENGTH_SHORT).show()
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
                                Toast.makeText(context, context.getString(VaultRes.string.ui_goal_updated), Toast.LENGTH_SHORT).show()
                            }
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = currentAccent, contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (goal == null) stringResource(R.string.goal_action_start) else stringResource(R.string.goal_action_save), fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
}
