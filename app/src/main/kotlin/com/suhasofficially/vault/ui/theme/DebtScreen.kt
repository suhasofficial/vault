package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtScreen(
    viewModel: MainViewModel, 
    onBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit = {},
    onNavigateToAddDebt: () -> Unit = {}
) {
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val accounts by viewModel.activeAccounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = MaterialTheme.colorScheme.primary

    var selectedTab by remember { mutableIntStateOf(0) } // 0: I Lent, 1: I Borrowed
    var showConfetti by remember { mutableStateOf(false) }

    val activeDebts = debts.filter { !it.isSettled }
    val lentDebts = activeDebts.filter { it.type == "lent" }
    val borrowedDebts = activeDebts.filter { it.type == "borrowed" }
    
    val totalLent = lentDebts.sumOf { it.remainingAmount }
    val totalBorrowed = borrowedDebts.sumOf { it.remainingAmount }
    val netAmount = totalLent - totalBorrowed

    val backgroundColor = MaterialTheme.colorScheme.background
    val textColor = if (isDarkMode) Color.White else LightTextPrimary

    LaunchedEffect(showConfetti) {
        if (showConfetti) {
            delay(3000)
            showConfetti = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = backgroundColor,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            stringResource(R.string.debt_appbar_title),
                            style = ScreenTitle,
                            color = textColor
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = vaultText(VaultRes.string.ui_back),
                                tint = textColor
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onNavigateToAddDebt, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Add, contentDescription = vaultText(VaultRes.string.ui_add_debt), tint = accentColor)
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = backgroundColor
                    ),
                    windowInsets = WindowInsets(top = 0.dp)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                PlanningPageHeader(
                    label = stringResource(R.string.debt_header_label),
                    title = if (netAmount >= 0) stringResource(R.string.debt_header_title_they_owe) else stringResource(R.string.debt_header_title_you_owe),
                    isDarkMode = isDarkMode,
                    accentColor = accentColor
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Header Summary Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = PlanningCardStyle.cardElevation(isDarkMode),
                            shape = PlanningCardStyle.cardShape
                        ),
                    colors = CardDefaults.cardColors(containerColor = PlanningCardStyle.cardBackground(isDarkMode)),
                    shape = PlanningCardStyle.cardShape,
                    border = BorderStroke(PlanningCardStyle.cardBorderWidth, PlanningCardStyle.cardBorderColor(isDarkMode))
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(stringResource(R.string.debt_summary_they_owe_you), color = PlanningCardStyle.cardSubtitleColor(isDarkMode), style = MaterialTheme.typography.labelMedium)
                                Text(formatCurrency(totalLent, currencySymbol).toString(), color = accentColor, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(stringResource(R.string.debt_summary_you_owe_them), color = PlanningCardStyle.cardSubtitleColor(isDarkMode), style = MaterialTheme.typography.labelMedium)
                                Text(formatCurrency(totalBorrowed, currencySymbol).toString(), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(stringResource(R.string.debt_summary_net_balance), color = PlanningCardStyle.cardTitleColor(isDarkMode), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    when {
                                        netAmount > 0 -> stringResource(R.string.debt_summary_status_green)
                                        netAmount < 0 -> stringResource(R.string.debt_summary_status_red)
                                        else -> stringResource(R.string.debt_summary_status_balanced)
                                    },
                                    fontSize = 11.sp,
                                    color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                                )
                            }
                            Text(formatCurrency(netAmount, currencySymbol).toString(), color = if (netAmount >= 0) accentColor else Color.Red, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tabs
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    contentColor = accentColor,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = accentColor,
                            height = 3.dp
                        )
                    },
                    divider = {}
                ) {
                    Tab(
                        selected = selectedTab == 0, 
                        onClick = { selectedTab = 0 }, 
                        text = { Text(stringResource(R.string.debt_tab_lent), fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                    )
                    Tab(
                        selected = selectedTab == 1, 
                        onClick = { selectedTab = 1 }, 
                        text = { Text(stringResource(R.string.debt_tab_borrowed), fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).elasticScroll(),
                    contentPadding = PaddingValues(top = 16.dp, bottom = com.suhasofficially.vault.ui.LocalListBottomPadding.current),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(if (selectedTab == 0) lentDebts else borrowedDebts, key = { it.id }) { debt ->
                        DebtCard(
                            debt = debt,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            onSettle = { accId -> 
                                viewModel.settleDebt(debt, true, accId)
                                showConfetti = true
                            },
                            onNavigateToDetail = { onNavigateToDetail(debt.id) },
                            accounts = accounts
                        )
                    }
                }
            }
        }
        
        if (showConfetti) {
            ConfettiAnimation()
        }
    }
}

fun calculateCurrentDebtTotal(debt: Debt): Double {
    return debt.amount
}

@Composable
fun DebtCard(
    debt: Debt,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onSettle: (String) -> Unit,
    onNavigateToDetail: () -> Unit,
    accounts: List<Account>
) {
    val context = LocalContext.current
    var showSettleDialog by remember { mutableStateOf(false) }
    var showWhatsAppReminder by remember { mutableStateOf(false) }
    val currentTotal = calculateCurrentDebtTotal(debt)
    val progress = if (currentTotal > 0) (debt.paidAmount / currentTotal).toFloat().coerceIn(0f, 1f) else 0f
    
    val progressBarColor = when {
        progress >= 1f -> Color(0xFF4CAF50)
        progress >= 0.7f -> accentColor
        progress >= 0.3f -> Color(0xFFFFEB3B)
        else -> Color.Red
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = PlanningCardStyle.cardElevation(isDarkMode),
                shape = PlanningCardStyle.cardShape
            )
            .clickable { onNavigateToDetail() },
        colors = CardDefaults.cardColors(containerColor = PlanningCardStyle.cardBackground(isDarkMode)),
        shape = PlanningCardStyle.cardShape,
        border = BorderStroke(PlanningCardStyle.cardBorderWidth, PlanningCardStyle.cardBorderColor(isDarkMode))
    ) {
        Column(modifier = Modifier.padding(PlanningCardStyle.cardPadding)) {
            // Body Area
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(PlanningCardStyle.iconCircleSize)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (debt.isBank) Icons.Default.AccountBalance else Icons.Default.Person,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(PlanningCardStyle.cardInternalSpacing))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        debt.personName,
                        fontSize = PlanningCardStyle.cardTitleSize,
                        fontWeight = PlanningCardStyle.cardTitleWeight,
                        color = PlanningCardStyle.cardTitleColor(isDarkMode)
                    )
                    if (debt.id.startsWith("split:") && debt.phoneNumber.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Contacts, vaultText(VaultRes.string.split_linked),
                                modifier = Modifier.size(14.dp),tint = accentColor)
                            Spacer(Modifier.width(4.dp))
                            Text("•••• " + debt.phoneNumber.filter(Char::isDigit).takeLast(4),
                                fontSize = PlanningCardStyle.cardSubtitleSize,
                                color = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                        }
                    }
                    Text(
                        text = if (debt.dueDate.isNotEmpty()) vaultText(VaultRes.string.extra_due_1_s, formatDate(debt.dueDate)) else vaultText(VaultRes.string.extra_no_due_date),
                        fontSize = PlanningCardStyle.cardSubtitleSize,
                        color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                    )
                }
                
                if (!debt.isSettled) DaysBadge(debt.dueDate, isDarkMode)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(R.string.debt_card_paid), fontSize = 11.sp, color = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                    Text(formatCurrency(debt.paidAmount, currencySymbol).toString(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PlanningCardStyle.cardTitleColor(isDarkMode))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.debt_detail_remaining), fontSize = 11.sp, color = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                    Text(formatCurrency(debt.remainingAmount, currencySymbol).toString(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PlanningCardStyle.cardTitleColor(isDarkMode))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .weight(1f)
                        .height(PlanningCardStyle.progressBarHeight)
                        .clip(PlanningCardStyle.progressBarRadius),
                    color = progressBarColor,
                    trackColor = PlanningCardStyle.progressBarTrack(isDarkMode),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    "${(progress * 100).roundToInt()}%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = progressBarColor
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            
            // Actions
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (debt.type == "lent") {
                    Button(
                        onClick = { 
                            val phone = debt.phoneNumber.substringBefore(',').substringBefore(';').filter(Char::isDigit)
                            if (phone.isNotEmpty()) {
                                val startDate = formatDate(debt.date)
                                val reminderMessage = "Hey ${debt.personName}! 👋 Just a friendly reminder about the $currencySymbol${debt.remainingAmount} I lent you on $startDate. No rush! 😊\n— Sent via Vault"
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phone?text=${Uri.encode(reminderMessage)}"))
                                context.startActivity(intent)
                            } else {
                                showWhatsAppReminder = true 
                            }
                        },
                        modifier = Modifier.weight(1f).height(PlanningCardStyle.secondaryButtonHeight),
                        shape = PlanningCardStyle.secondaryButtonShape,
                        colors = PlanningCardStyle.secondaryButtonColors(isDarkMode),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.debt_action_remind), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = { showSettleDialog = true },
                    modifier = Modifier.fillMaxWidth().weight(if (debt.type == "lent") 1f else 2f).height(PlanningCardStyle.primaryButtonHeight),
                    shape = PlanningCardStyle.primaryButtonShape,
                    colors = PlanningCardStyle.primaryButtonColors(accentColor),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.debt_action_settle), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }

    if (showSettleDialog) {
        var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
        AlertDialog(
            onDismissRequest = { showSettleDialog = false },
            title = { Text(stringResource(R.string.debt_settle_title), color = PlanningCardStyle.cardTitleColor(isDarkMode)) },
            text = {
                Column {
                    Text(if(debt.type == "lent") stringResource(R.string.debt_settle_select_acc_lent) else stringResource(R.string.debt_settle_select_acc_borrowed), color = PlanningCardStyle.cardTitleColor(isDarkMode))
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    AccountPicker(
                        accounts = accounts,
                        selectedAccountId = selectedAccId,
                        onAccountSelected = { selectedAccId = it }
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        color = accentColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.debt_settle_info),
                                style = MaterialTheme.typography.bodySmall,
                                color = PlanningCardStyle.cardTitleColor(isDarkMode).copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { 
                    onSettle(selectedAccId)
                    showSettleDialog = false
                }) { Text(stringResource(R.string.debt_action_confirm), color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSettleDialog = false }) { Text(stringResource(R.string.debt_action_cancel), color = PlanningCardStyle.cardTitleColor(isDarkMode)) }
            },
            containerColor = PlanningCardStyle.cardBackground(isDarkMode)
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
fun DaysBadge(dueDateStr: String, isDarkMode: Boolean) {
    if (dueDateStr.isEmpty()) return
    
    val dueDate = com.suhasofficially.vault.data.model.storedDate(dueDateStr) ?: return
    val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), dueDate)
    
    val (color, text) = when {
        daysLeft < 0 -> Color.Red to "Overdue"
        daysLeft < 7 -> Color(0xFFFFA500) to "${daysLeft}d left"
        daysLeft <= 14 -> Color(0xFFFFEB3B) to "${daysLeft}d left"
        else -> Color.Gray to "${daysLeft}d left"
    }

    Surface(
        color = color.copy(alpha = 0.15f),
        shape = PlanningCardStyle.badgeShape,
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text, 
            modifier = Modifier.padding(horizontal = PlanningCardStyle.badgePaddingH, vertical = PlanningCardStyle.badgePaddingV),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

fun formatDate(millisStr: String): String {
    return try {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        sdf.format(Date(millisStr.toLong()))
    } catch (e: Exception) {
        ""
    }
}
