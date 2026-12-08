package com.suhasofficially.vault.ui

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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.ui.theme.AccountIcon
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
    val accentColor by viewModel.accentColor.collectAsState()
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
    var balance by remember { mutableStateOf(account.balance.toString()) }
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
        name != account.name || type != account.type || balance != account.balance.toString() ||
        selectedIcon != account.icon || selectedColor != account.color || category != account.category ||
        accountNumber != (account.accountNumber ?: "") || creditLimit != (account.creditLimit?.toString() ?: "") ||
        billingDate != (account.billingDate?.toString() ?: "") || dueDate != (account.dueDate?.toString() ?: "")
    }

    val accentHex = String.format(Locale.US, "#%06X", (0xFFFFFF and accentColor.toArgb()))
    val baseColors = listOf("#6B7335", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5", "#2196F3", "#00BCD4", "#009688", "#4CAF50", "#FFC107", "#FF9800", "#FF5722")
    val colors = if (baseColors.any { it.equals(accentHex, ignoreCase = true) }) baseColors else listOf(accentHex) + baseColors

    val parsedColor = remember(selectedColor) {
        try { Color(android.graphics.Color.parseColor(selectedColor)) } catch (e: Exception) { accentColor }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Edit Account", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = { if (hasChanges) showDiscardDialog = true else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RedBalance)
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
                // Card Preview
                val cardGradient = Brush.verticalGradient(
                    colors = listOf(parsedColor, parsedColor.copy(alpha = 0.7f))
                )
                
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        shape = RoundedCornerShape(24.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize().background(cardGradient)) {
                            Column(modifier = Modifier.padding(24.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(category.uppercase(), color = Color.White.copy(0.7f), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AccountIcon(iconId = selectedIcon, size = 24.dp, backgroundColor = Color.Transparent, tint = Color.White)
                                    }
                                }
                                
                                Column {
                                    Text(name.ifEmpty { "Account Name" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        if (balance.isEmpty()) "${currencySymbol}0.00" else "${currencySymbol}${balance}",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 24.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Account Name
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name") },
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
                    "CATEGORY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                val walletTypes = listOf(
                    listOf("Cash", "Cash", "money", "Money on hand"),
                    listOf("Bank Account", "Bank Account", "bank", "Bank account"),
                    listOf("Wallet", "E-Wallet", "wallet", "Digital balance"),
                    listOf("Credit Card", "Credit Card", "creditcard", "Pay later & limit")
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
                                        .height(82.dp)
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

                // Account Number
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { if (it.length <= 4) accountNumber = it },
                    label = { Text("Last 4 digit of card/account number") },
                    placeholder = { Text("Ex: 1234") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                if (category !in listOf("Wallet", "Cash")) {
                    AccountCardDetailsFields(cardNetwork, { cardNetwork = it }, cardNumber, { cardNumber = it }, validThru, { validThru = it })
                }

                // Credit Card Specific Fields
                if (category == "Credit Card") {
                    OutlinedTextField(
                        value = creditLimit,
                        onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) creditLimit = it },
                        label = { Text("Credit Limit") },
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
                            label = { Text("Billing Day") },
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
                            label = { Text("Due Day") },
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
                    label = { Text(if (category == "Credit Card") "Type (Visa, Mastercard, etc)" else "Type (Savings, Salary, etc)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                // Current Balance
                OutlinedTextField(
                    value = balance,
                    onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) balance = it },
                    label = { Text(if (category == "Credit Card") "Outstanding Balance" else "Current Balance") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )



                // Select Color
                Text("Select Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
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
                                Icon(Icons.Default.Check, contentDescription = null, tint = if (color.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(20.dp))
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
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TextButton(onClick = { if (hasChanges) showDiscardDialog = true else onBack() }) {
                    Text("Cancel", color = accentColor, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            viewModel.updateAccount(account.copy(
                                name = name, type = type, balance = balance.toDoubleOrNull() ?: 0.0,
                                icon = selectedIcon, color = selectedColor, category = category,
                                accountNumber = accountNumber.ifEmpty { null },
                                creditLimit = creditLimit.toDoubleOrNull(),
                                billingDate = billingDate.toIntOrNull(),
                                dueDate = dueDate.toIntOrNull(),
                                cardNumber = cardNumber.takeIf { category !in listOf("Wallet", "Cash") && it.isNotBlank() },
                                validThru = validThru.takeIf { category !in listOf("Wallet", "Cash") && it.isNotBlank() },
                                cardNetwork = cardNetwork.takeIf { category !in listOf("Wallet", "Cash") && it != "NONE" }
                            ))
                            Toast.makeText(context, "Account updated ✓", Toast.LENGTH_SHORT).show()
                            onBack()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        "Update", 
                        color = if (accentColor.luminance() > 0.5f) Color.Black else Color.White, 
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
            title = { Text("Delete ${account.name} account?") },
            text = { Text("All transactions linked to this account will also be deleted. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAccount(account)
                        Toast.makeText(context, "${account.name} account deleted", Toast.LENGTH_SHORT).show()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedBalance)
                ) { Text("Delete", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = accentColor) }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard changes?") },
            confirmButton = {
                TextButton(onClick = onBack) { Text("Discard", color = RedBalance) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing", color = accentColor) }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    }
}
