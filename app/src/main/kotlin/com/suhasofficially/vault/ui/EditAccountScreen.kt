package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.ui.theme.AccountIcon
import com.suhasofficially.vault.ui.theme.AccountCard
import com.suhasofficially.vault.ui.theme.contrastingText
import com.suhasofficially.vault.ui.theme.VaultSurfaceElevated
import com.suhasofficially.vault.ui.theme.RedBalance
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditAccountScreen(
    accountId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val account = remember(accounts, accountId) { accounts.find { it.id == accountId } }
    val context = LocalContext.current
    val accentColor = MaterialTheme.colorScheme.primary
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    // Data handling: Wait for accounts to load before deciding if account is missing
    if (account == null) {
        if (accounts.isNotEmpty()) {
            LaunchedEffect(Unit) { onBack() }
        }
        return
    }

    var name by remember { mutableStateOf(account.name) }
    var type by remember { mutableStateOf(account.type) }
    var balance by remember(account.balance) { mutableStateOf(java.math.BigDecimal.valueOf(cardSign(account.category, account.balance)).toPlainString()) }
    var selectedIcon by remember { mutableStateOf(account.icon) }
    var selectedColor by remember { mutableStateOf(account.color) }
    var category by remember { mutableStateOf(account.category) }
    var accountNumber by remember { mutableStateOf(account.accountNumber ?: "") }
    var cardNetwork by remember { mutableStateOf(account.cardNetwork ?: "NONE") }
    var cardNumber by remember { mutableStateOf(account.cardNumber ?: "") }
    var validThru by remember { mutableStateOf(account.validThru ?: "") }
    var creditLimit by remember { mutableStateOf(account.creditLimit?.toString() ?: "") }
    var billingDate by remember { mutableStateOf(account.billingDate?.toString() ?: "") }
    var dueDate by remember { mutableStateOf(account.dueDate?.toString() ?: "") }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val hasChanges = remember(name, type, balance, selectedIcon, selectedColor, category, accountNumber, creditLimit, billingDate, dueDate) {
        name != account.name || type != account.type || balance != java.math.BigDecimal.valueOf(cardSign(account.category, account.balance)).toPlainString() ||
        selectedIcon != account.icon || selectedColor != account.color || category != account.category ||
        accountNumber != (account.accountNumber ?: "") || creditLimit != (account.creditLimit?.toString() ?: "") ||
        billingDate != (account.billingDate?.toString() ?: "") || dueDate != (account.dueDate?.toString() ?: "")
    }

    val accentHex = String.format(Locale.US, "#%06X", (0xFFFFFF and accentColor.toArgb()))
    val baseColors = listOf("#6B7335", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5", "#2196F3", "#00BCD4", "#009688", "#4CAF50", "#FFC107", "#FF9800", "#FF5722")
    val colors = if (baseColors.any { it.equals(accentHex, ignoreCase = true) }) baseColors else listOf(accentHex) + baseColors

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(vaultText(VaultRes.string.ui_edit_account), fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = { if (hasChanges) showDiscardDialog = true else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back))
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = vaultText(VaultRes.string.ui_delete), tint = RedBalance)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                AccountCard(
                    account = Account(
                        id = "preview", name = name.ifBlank { vaultText(VaultRes.string.extra_account_name) }, type = type,
                        balance = cardSign(category, balance.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0),
                        icon = selectedIcon, color = selectedColor, category = category,
                        accountNumber = accountNumber, cardNumber = cardNumber,
                        validThru = validThru, cardNetwork = cardNetwork
                    ),
                    isBalanceVisible = true,
                    currencySymbol = currencySymbol,
                    modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth()
                )

                // Account Name
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(vaultText(VaultRes.string.ui_account_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                // Wallet type also sets the account category.
                Text(
                    vaultText(VaultRes.string.ui_category),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                val walletTypes = listOf(
                    listOf("Cash", vaultText(VaultRes.string.extra_cash), "money", vaultText(VaultRes.string.extra_money_on_hand)),
                    listOf("Bank Account", vaultText(VaultRes.string.extra_bank_account), "bank", vaultText(VaultRes.string.extra_bank_account_more)),
                    listOf("Wallet", vaultText(VaultRes.string.extra_e_wallet), "wallet", vaultText(VaultRes.string.extra_digital_balance)),
                    listOf("Credit Card", vaultText(VaultRes.string.extra_credit_card), "creditcard", vaultText(VaultRes.string.extra_pay_later_limit))
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    walletTypes.chunked(2).forEach { rowTypes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowTypes.forEach { (walletType, title, iconId, subtitle) ->
                                val selected = when (walletType) {
                                    "Bank Account" -> category in listOf("Bank Account", "Debit Card", "Savings", "Current")
                                    else -> category == walletType
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 82.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(
                                            if (selected) accentColor.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) accentColor.copy(alpha = 0.65f)
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                        .clickable {
                                            category = walletType
                                            selectedIcon = iconId
                                        }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AccountIcon(
                                        iconId = iconId,
                                        size = 28.dp,
                                        backgroundColor = Color.Transparent,
                                        tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            title,
                                            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            subtitle,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (category !in listOf("Wallet", "Cash")) {
                    AccountCardDetailsFields(cardNetwork, { cardNetwork = it }, cardNumber, { cardNumber = it }, validThru, { validThru = it })
                }

                // Credit Card Specific Fields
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
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = billingDate,
                            onValueChange = { if (it.isEmpty() || (it.toIntOrNull() in 1..31)) billingDate = it },
                            label = { Text(vaultText(VaultRes.string.ui_billing_day)) },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                focusedLabelColor = accentColor,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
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
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }

                // Type
                OutlinedTextField(
                    value = type,
                    onValueChange = { type = it },
                    label = { Text(if (category == "Credit Card") vaultText(VaultRes.string.choice_type_visa_mastercard_etc) else vaultText(VaultRes.string.choice_type_savings_salary_etc)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                if (category == "Credit Card" && account.category == category) {
                    CardPanel(account, viewModel, accounts, currencySymbol, !hasChanges)
                }
                AccountBalanceField(balance, category == "Credit Card") { balance = it }

                // Select Color
                Text(vaultText(VaultRes.string.ui_select_color), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    colors.forEach { colorHex ->
                        val color = try { Color(android.graphics.Color.parseColor(colorHex)) } catch (e: Exception) { Color.Gray }
                        val isSelected = selectedColor.uppercase() == colorHex.uppercase()
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(color, color.copy(alpha = 0.6f))))
                                .border(
                                    width = if (isSelected) 3.dp else 0.dp,
                                    color = if (isSelected) (if (isDarkMode) Color.White else Color.Black) else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = colorHex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = color.contrastingText(), modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Bottom Buttons (Sticky)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 24.dp)
                    .navigationBarsPadding()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TextButton(onClick = { if (hasChanges) showDiscardDialog = true else onBack() }) {
                    Text(vaultText(VaultRes.string.ui_cancel), color = accentColor, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    enabled = name.isNotBlank() && validBalance(balance) && (category != "Credit Card" || creditLimit.isBlank() ||
                        creditLimit.toDoubleOrNull()?.let { it.isFinite() && it > 0 } == true),
                    onClick = {
                        viewModel.updateAccount(account.copy(
                            name = name, type = type, balance = cardSign(category, balance.toDoubleOrNull() ?: 0.0),
                            icon = selectedIcon, color = selectedColor, category = category,
                            accountNumber = accountNumber.ifEmpty { null },
                            creditLimit = creditLimit.toDoubleOrNull(),
                            billingDate = billingDate.toIntOrNull(),
                            dueDate = dueDate.toIntOrNull(),
                            cardNumber = cardNumber.takeIf { category !in listOf("Wallet", "Cash") && it.isNotBlank() },
                            validThru = validThru.takeIf { category !in listOf("Wallet", "Cash") && it.isNotBlank() },
                            cardNetwork = cardNetwork.takeIf { category !in listOf("Wallet", "Cash") && it != "NONE" }
                        ), account.balance)
                        Toast.makeText(context, context.getString(VaultRes.string.ui_account_updated), Toast.LENGTH_SHORT).show()
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        vaultText(VaultRes.string.ui_update),
                        fontWeight = FontWeight.Bold, 
                        fontSize = 16.sp
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(vaultText(VaultRes.string.display_delete_account, account.name)) },
            text = { Text(vaultText(VaultRes.string.ui_all_transactions_linked_to_this_account_will)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAccount(account)
                        Toast.makeText(context, "${account.name} account deleted", Toast.LENGTH_SHORT).show()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedBalance)
                ) { Text(vaultText(VaultRes.string.ui_delete), color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(vaultText(VaultRes.string.ui_cancel), color = accentColor) }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(vaultText(VaultRes.string.ui_discard_changes)) },
            confirmButton = {
                TextButton(onClick = onBack) { Text(vaultText(VaultRes.string.ui_discard), color = RedBalance) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text(vaultText(VaultRes.string.ui_keep_editing), color = accentColor) }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    }
}
