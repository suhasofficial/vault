package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtDetailScreen(
    debtId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onEdit: (String) -> Unit
) {
    val context = LocalContext.current
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val historyAccounts by viewModel.accounts.collectAsState(initial = emptyList())
    val accounts by viewModel.activeAccounts.collectAsState()
    val debt = debts.find { it.id == debtId } ?: return
    val payments by viewModel.getTransactionsForDebt(debt.id).collectAsState(initial = emptyList())
    
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColorState by viewModel.accentColor.collectAsState()
    val accentColor = if (isDarkMode) accentColorState else {
        if (accentColorState == LimeGreen) Color(0xFF7AB800) else accentColorState
    }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSettleDialog by remember { mutableStateOf(false) }
    var showAddPaymentDialog by remember { mutableStateOf(false) }
    var showWhatsAppReminder by remember { mutableStateOf(false) }

    // Progress Calculation & Animation
    val currentTotal = calculateCurrentDebtTotal(debt)
    val targetProgress = if (currentTotal > 0) (debt.paidAmount / currentTotal).toFloat().coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 260),
        label = vaultText(VaultRes.string.ui_debtprogress)
    )

    Scaffold(
        containerColor = if (isDarkMode) VaultBackground else Color(0xFFF8F9FA),
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = if (isDarkMode) Color.White else Color.Black)
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Default.Delete, contentDescription = vaultText(VaultRes.string.ui_delete), tint = Color.Red)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEdit(debt.id) },
                containerColor = accentColor,
                contentColor = if (accentColor.luminance() > 0.5f) Color.Black else Color.White,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Default.Edit, contentDescription = null) },
                text = { Text(vaultText(VaultRes.string.ui_edit), fontWeight = FontWeight.Bold) },
                modifier = Modifier.padding(bottom = BottomNavigationFabClearance)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .elasticScroll().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (debt.isBank) Icons.Default.AccountBalance else Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = accentColor
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    debt.personName,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkMode) Color.White else Color.Black
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = (if (debt.type == "lent") Color(0xFF4CAF50) else Color.Red).copy(alpha = 0.15f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            if (debt.type == "lent") "Lending" else "Borrowing",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (debt.type == "lent") Color(0xFF4CAF50) else Color.Red,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    if (!debt.isSettled) DetailDaysBadge(debt.dueDate, isDarkMode)
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            Column {
                Text(
                    stringResource(if (debt.type == "lent") R.string.total_lent_label else R.string.total_borrowed_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.Gray
                )
                Text(
                    formatCurrency(currentTotal, currencySymbol),
                    fontSize = 42.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkMode) Color.White else Color.Black
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            DetailCard(
                title = stringResource(R.string.debt_detail_progress_title),
                isDarkMode = isDarkMode
            ) {
                Column {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(CircleShape),
                        color = if (animatedProgress >= 1f) Color(0xFF4CAF50) else accentColor,
                        trackColor = if (isDarkMode) Color.DarkGray else Color(0xFFEEEEEE)
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ProgressStat(label = stringResource(R.string.debt_detail_paid), value = formatCurrency(debt.paidAmount, currencySymbol), color = if (isDarkMode) Color.White else Color.Black)
                        ProgressStat(label = stringResource(R.string.debt_detail_remaining), value = formatCurrency(debt.remainingAmount, currencySymbol), color = Color.Red)
                        ProgressStat(label = stringResource(R.string.debt_detail_total), value = formatCurrency(currentTotal, currencySymbol), color = if (isDarkMode) Color.White else Color.Black)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            DetailCard(
                title = stringResource(R.string.debt_detail_details_title),
                isDarkMode = isDarkMode
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    DetailRow(
                        icon = if (debt.isBank) Icons.Default.AccountBalance else Icons.Default.Person,
                        label = if (debt.type == "lent") stringResource(R.string.debt_detail_lent_to) else stringResource(R.string.debt_detail_borrowed_from),
                        value = debt.personName,
                        isDarkMode = isDarkMode
                    )
                    DetailRow(
                        icon = Icons.Default.CalendarToday,
                        label = stringResource(R.string.debt_detail_start_date),
                        value = VaultDateUtils.formatDate(debt.date),
                        isDarkMode = isDarkMode
                    )
                    if (debt.dueDate.isNotEmpty()) {
                        DetailRow(
                            icon = Icons.Default.Event,
                            label = stringResource(R.string.debt_detail_end_date),
                            value = VaultDateUtils.formatDate(debt.dueDate),
                            isDarkMode = isDarkMode
                        )
                    }
                    if (debt.phoneNumber.isNotEmpty()) {
                        DetailRow(
                            icon = Icons.Default.Phone,
                            label = stringResource(R.string.debt_detail_phone),
                            value = debt.phoneNumber,
                            isDarkMode = isDarkMode
                        )
                    }
                    if (debt.description.isNotEmpty()) {
                        DetailRow(
                            icon = Icons.AutoMirrored.Filled.Notes,
                            label = stringResource(R.string.debt_detail_description),
                            value = debt.description,
                            isDarkMode = isDarkMode
                        )
                    }
                    if (debt.notes.isNotEmpty()) {
                        DetailRow(
                            icon = Icons.AutoMirrored.Filled.StickyNote2,
                            label = stringResource(R.string.debt_detail_notes),
                            value = debt.notes,
                            isDarkMode = isDarkMode
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (!debt.isSettled) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (debt.type == "lent") {
                        OutlinedButton(
                            onClick = { showWhatsAppReminder = true },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, accentColor),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.debt_action_remind), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    
                    Button(
                        onClick = { showSettleDialog = true },
                        modifier = Modifier.weight(if (debt.type == "lent") 1.2f else 1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = if (accentColor.luminance() > 0.5f) Color.Black else Color.White),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.debt_detail_action_settle), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF4CAF50).copy(alpha = 0.1f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF4CAF50).copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = Color(0xFF4CAF50))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.debt_detail_settled_msg), color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.debt_detail_history_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkMode) Color.White else Color.Black
                )
                if (!debt.isSettled) {
                    Button(
                        onClick = { showAddPaymentDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor.copy(alpha = 0.1f), contentColor = accentColor),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.debt_detail_action_add_payment), fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (payments.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.debt_detail_history_empty), color = Color.Gray, fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(R.string.debt_detail_history_empty_hint),
                            color = Color.Gray.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            } else {
                payments.forEach { tx ->
                    val account = historyAccounts.find { it.id == tx.accountId }
                    PaymentHistoryItem(tx, account?.name ?: "Unknown Account", currencySymbol, isDarkMode, accentColor)
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(vaultText(VaultRes.string.ui_delete_debt)) },
            text = { Text(reviewText(VaultRes.string.plan_delete)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteDebt(debt)
                        Toast.makeText(context, context.getString(VaultRes.string.ui_debt_deleted), Toast.LENGTH_SHORT).show()
                        showDeleteDialog = false
                        onBack()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                ) { Text(stringResource(R.string.debt_action_confirm), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.debt_action_cancel), color = if (isDarkMode) Color.White else Color.Black) }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White
        )
    }

    if (showSettleDialog) {
        var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
        AlertDialog(
            onDismissRequest = { showSettleDialog = false },
            title = { Text(stringResource(R.string.debt_settle_title)) },
            text = {
                Column {
                    Text(if(debt.type == "lent") stringResource(R.string.debt_settle_select_acc_lent) else stringResource(R.string.debt_settle_select_acc_borrowed), color = if (isDarkMode) Color.White else Color.Black)
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        accounts.forEach { acc ->
                            val accColor = try { Color(android.graphics.Color.parseColor(acc.color)) } catch (e: Exception) { accentColor }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedAccId = acc.id }
                                    .background(if (selectedAccId == acc.id) accColor.copy(0.1f) else Color.Transparent)
                                    .padding(vertical = 8.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedAccId == acc.id, 
                                    onClick = { selectedAccId = acc.id },
                                    colors = RadioButtonDefaults.colors(selectedColor = accColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AccountIcon(
                                    iconId = acc.icon,
                                    size = 32.dp,
                                    backgroundColor = accColor.copy(0.2f),
                                    tint = accColor
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(acc.name, color = if (isDarkMode) Color.White else Color.Black)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { 
                    viewModel.settleDebt(debt, true, selectedAccId)
                    Toast.makeText(context, context.getString(VaultRes.string.ui_debt_settled), Toast.LENGTH_SHORT).show()
                    showSettleDialog = false
                }) { Text(stringResource(R.string.debt_action_confirm), color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSettleDialog = false }) { Text(stringResource(R.string.debt_action_cancel), color = if (isDarkMode) Color.White else Color.Black) }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White
        )
    }

    if (showAddPaymentDialog) {
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
        
        AlertDialog(
            onDismissRequest = { showAddPaymentDialog = false },
            title = { Text(vaultText(VaultRes.string.ui_add_payment)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) amount = it },
                        label = { Text(vaultText(VaultRes.string.ui_amount)) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
                            unfocusedTextColor = if (isDarkMode) Color.White else Color.Black,
                            focusedTextColor = if (isDarkMode) Color.White else Color.Black
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(vaultText(VaultRes.string.ui_note_optional)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            focusedLabelColor = accentColor,
                            unfocusedTextColor = if (isDarkMode) Color.White else Color.Black,
                            focusedTextColor = if (isDarkMode) Color.White else Color.Black
                        )
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(vaultText(VaultRes.string.ui_select_account), style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        accounts.forEach { acc ->
                            val accColor = try { Color(android.graphics.Color.parseColor(acc.color)) } catch (e: Exception) { accentColor }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedAccId = acc.id }
                                    .background(if (selectedAccId == acc.id) accColor.copy(0.1f) else Color.Transparent)
                                    .padding(vertical = 8.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedAccId == acc.id, 
                                    onClick = { selectedAccId = acc.id },
                                    colors = RadioButtonDefaults.colors(selectedColor = accColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AccountIcon(
                                    iconId = acc.icon,
                                    size = 32.dp,
                                    backgroundColor = accColor.copy(0.2f),
                                    tint = accColor
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(acc.name, color = if (isDarkMode) Color.White else Color.Black)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedAccId.isNotBlank() && amount.toDoubleOrNull()?.let { it > 0 && it <= debt.remainingAmount } == true,
                    onClick = {
                        val amt = amount.toDoubleOrNull() ?: 0.0
                        if (amt > 0 && amt <= debt.remainingAmount && selectedAccId.isNotBlank()) {
                            viewModel.addDebtPayment(debt, amt, selectedAccId, note)
                            showAddPaymentDialog = false
                        }
                    }
                ) { Text(vaultText(VaultRes.string.ui_add), color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddPaymentDialog = false }) { Text(stringResource(R.string.debt_action_cancel), color = if (isDarkMode) Color.White else Color.Black) }
            },
            containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White
        )
    }

    if (showWhatsAppReminder) {
        WhatsAppReminderBottomSheet(
            debt = debt,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { showWhatsAppReminder = false }
        )
    }
}

@Composable
fun PaymentHistoryItem(tx: VaultTransaction, accountName: String, currencySymbol: String, isDarkMode: Boolean, accentColor: Color) {
    val timeSdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    val formattedTime = try { timeSdf.format(Date(tx.date.toLong())) } catch (e: Exception) { "" }
    val formattedDate = VaultDateUtils.formatDate(tx.date)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isDarkMode) VaultSurfaceElevated else Color(0xFFF0F0F0)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (tx.type == "income") Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = if (tx.type == "income") Color(0xFF4CAF50) else Color.Red
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tx.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkMode) Color.White else Color.Black,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${if (tx.type == "income") "+" else "-"}${formatCurrency(tx.amount, currencySymbol)}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (tx.type == "income") Color(0xFF4CAF50) else Color.Red
                    )
                }
                
                Text(
                    "$formattedTime • $formattedDate • $accountName",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Surface(
                    color = accentColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        vaultText(VaultRes.string.ui_debt_payment),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun DetailDaysBadge(dueDate: String, isDarkMode: Boolean) {
    if (dueDate.isEmpty()) return

    val due = com.suhasofficially.vault.data.model.storedDate(dueDate) ?: return
    val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), due).toInt()

    val color = when {
        daysLeft < 0 -> Color.Red
        daysLeft <= 7 -> Color(0xFFFFA000)
        else -> Color.Gray
    }

    val text = when {
        daysLeft < 0 -> stringResource(R.string.debt_detail_overdue_by, -daysLeft)
        daysLeft == 0 -> stringResource(R.string.debt_detail_due_today)
        else -> stringResource(R.string.debt_detail_days_left, daysLeft)
    }

    Surface(
        color = color.copy(alpha = 0.15f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun DetailCard(title: String, isDarkMode: Boolean, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isDarkMode) Color.White else Color.Black
            )
            Spacer(modifier = Modifier.height(24.dp))
            content()
        }
    }
}

@Composable
fun ProgressStat(label: String, value: String, color: Color) {
    ProgressStat(label, AnnotatedString(value), color)
}

@Composable
fun ProgressStat(label: String, value: AnnotatedString, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
fun DetailRow(icon: ImageVector, label: String, value: String, isDarkMode: Boolean) {
    DetailRow(icon, label, AnnotatedString(value), isDarkMode)
}

@Composable
fun DetailRow(icon: ImageVector, label: String, value: AnnotatedString, isDarkMode: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.Gray.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.Gray)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
        }
    }
}
