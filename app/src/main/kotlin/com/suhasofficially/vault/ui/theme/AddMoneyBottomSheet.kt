package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import com.suhasofficially.vault.ui.theme.*

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.SavingsGoal
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMoneyBottomSheet(
    goal: SavingsGoal,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val accentColor by viewModel.accentColor.collectAsState()

    var amount by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf(goal.linkedAccountId) }
    
    val selectedAccount = accounts.find { it.id == selectedAccountId }
    val remaining = (goal.targetAmount - goal.currentAmount).coerceAtLeast(0.0)
    
    val inputAmount = amount.toDoubleOrNull() ?: 0.0
    val isInsufficient = selectedAccount != null && inputAmount > selectedAccount.balance

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.Gray.copy(alpha = 0.5f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    stringResource(R.string.goal_add_money_title, goal.name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkMode) Color.White else Color.Black
                )
                
                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = amount,
                    onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) amount = it },
                    label = { Text(stringResource(R.string.goal_amount_to_add_label)) },
                    placeholder = { Text("0.00") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    prefix = { Text(currencySymbol) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                        focusedTextColor = if (isDarkMode) Color.White else Color.Black,
                        unfocusedTextColor = if (isDarkMode) Color.White else Color.Black
                    )
                )
                
                Text(
                    stringResource(R.string.goal_amount_remaining_to_goal, formatCurrency(remaining, currencySymbol)),
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(stringResource(R.string.goal_account_to_deduct_label), style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                Spacer(modifier = Modifier.height(8.dp))
                
                AccountPicker(
                    accounts = accounts,
                    selectedAccountId = selectedAccountId,
                    onAccountSelected = { selectedAccountId = it },
                    currencySymbol = currencySymbol,
                    isDarkMode = isDarkMode
                )
                
                if (isInsufficient) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color.Red, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.goal_insufficient_balance, selectedAccount?.name ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Red
                        )
                    }
                }

                Spacer(modifier = Modifier.height(48.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 80.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = {
                        if (inputAmount <= 0) return@Button
                        viewModel.addMoneyToGoal(goal, inputAmount, null, false)
                        Toast.makeText(context, context.getString(VaultRes.string.ui_added_to_goal), Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkMode) VaultSurface else Color(0xFFF0F0F0),
                        contentColor = if (isDarkMode) Color.White else Color.Black
                    )
                ) {
                    Text(stringResource(R.string.goal_action_add_no_tx), fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        if (inputAmount <= 0 || selectedAccountId.isEmpty()) return@Button
                        viewModel.addMoneyToGoal(goal, inputAmount, selectedAccountId, true)
                        Toast.makeText(context, context.getString(VaultRes.string.ui_added_to_goal), Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor, 
                        contentColor = if (accentColor.luminance() > 0.5f) Color.Black else Color.White
                    ),
                    enabled = !isInsufficient
                ) {
                    Text(stringResource(R.string.goal_action_add_with_tx), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
