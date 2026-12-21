package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.data.model.reportEntry
import com.suhasofficially.vault.data.model.spending
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Budget
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.calculateBudgetSummary
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.getBudgetCycleInfo
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletsBottomSheet(
    accounts: List<Account>,
    currencySymbol: String,
    isBalanceVisible: Boolean,
    onDismiss: () -> Unit,
    onManageWallets: () -> Unit,
    onReorderAccounts: (List<Account>) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var reorderMode by remember { mutableStateOf(false) }
    var accountList by remember(accounts) { mutableStateOf(accounts) }

    val totalBalance = accountList.sumOf { it.balance }
    val bankAccounts = accountList.filter { it.type.lowercase().contains("bank") || it.category.lowercase().contains("bank") || it.type.lowercase().contains("card") }
    val cashAccounts = accountList.filter { !bankAccounts.contains(it) }

    val bankTotal = bankAccounts.sumOf { it.balance }
    val cashTotal = cashAccounts.sumOf { it.balance }

    val sheetBg = MaterialTheme.colorScheme.background
    val cardBg = MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
        containerColor = sheetBg,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding().navigationBarsPadding().padding(bottom = 32.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = vaultText(VaultRes.string.ui_wallets),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = vaultText(VaultRes.string.ui_close),
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Scrollable Content area (Weight = 1f)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Consolidated Total Card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = vaultText(VaultRes.string.ui_consolidated_total),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = secondaryText,
                                    letterSpacing = 1.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(50))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = vaultText(VaultRes.string.screen_wallets, accountList.size),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Large amount with dimmed decimal
                            FittedAmount(
                                formatCurrency(totalBalance, currencySymbol, isVisible = isBalanceVisible, decimalColor = textColor),
                                32.sp, textColor
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Segmented bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                            ) {
                                if (totalBalance > 0) {
                                    accountList.forEachIndexed { idx, acc ->
                                        val weight = (acc.balance / totalBalance).toFloat().coerceIn(0.001f, 1f)
                                        val palette = listOf(MaterialTheme.colorScheme.primary, Color(0xFF3897F0), Color(0xFF18FFFF), Color(0xFFFFB000), Color(0xFFAF52DE))
                                        Box(
                                            modifier = Modifier
                                                .weight(weight)
                                                .fillMaxHeight()
                                                .background(palette[idx % palette.size])
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bank Accounts
                if (bankAccounts.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = vaultText(VaultRes.string.ui_bank_accounts),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = secondaryText,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = formatCurrency(bankTotal, currencySymbol, isVisible = isBalanceVisible),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = secondaryText
                                )
                            }

                            bankAccounts.forEach { acc ->
                                val pct = if (totalBalance > 0) ((acc.balance / totalBalance) * 100) else 0.0
                                WalletRowCard(
                                    account = acc,
                                    pct = pct,
                                    currencySymbol = currencySymbol,
                                    isBalanceVisible = isBalanceVisible,
                                    reorderMode = reorderMode,
                                    onMoveUp = {
                                        val idx = accountList.indexOf(acc)
                                        if (idx > 0) {
                                            val mutable = accountList.toMutableList()
                                            Collections.swap(mutable, idx, idx - 1)
                                            accountList = mutable
                                            onReorderAccounts(mutable)
                                        }
                                    },
                                    onMoveDown = {
                                        val idx = accountList.indexOf(acc)
                                        if (idx in 0 until accountList.size - 1) {
                                            val mutable = accountList.toMutableList()
                                            Collections.swap(mutable, idx, idx + 1)
                                            accountList = mutable
                                            onReorderAccounts(mutable)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Cash & Pockets
                if (cashAccounts.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = vaultText(VaultRes.string.ui_cash_pockets),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = secondaryText,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = formatCurrency(cashTotal, currencySymbol, isVisible = isBalanceVisible),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = secondaryText
                                )
                            }

                            cashAccounts.forEach { acc ->
                                val pct = if (totalBalance > 0) ((acc.balance / totalBalance) * 100) else 0.0
                                WalletRowCard(
                                    account = acc,
                                    pct = pct,
                                    currencySymbol = currencySymbol,
                                    isBalanceVisible = isBalanceVisible,
                                    reorderMode = reorderMode,
                                    onMoveUp = {
                                        val idx = accountList.indexOf(acc)
                                        if (idx > 0) {
                                            val mutable = accountList.toMutableList()
                                            Collections.swap(mutable, idx, idx - 1)
                                            accountList = mutable
                                            onReorderAccounts(mutable)
                                        }
                                    },
                                    onMoveDown = {
                                        val idx = accountList.indexOf(acc)
                                        if (idx in 0 until accountList.size - 1) {
                                            val mutable = accountList.toMutableList()
                                            Collections.swap(mutable, idx, idx + 1)
                                            accountList = mutable
                                            onReorderAccounts(mutable)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Fixed Bottom Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { reorderMode = !reorderMode },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                ) {
                    Text(
                        text = if (reorderMode) vaultText(VaultRes.string.screen_done) else vaultText(VaultRes.string.screen_reorder),
                        color = textColor,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }

                Button(
                    onClick = {
                        onDismiss()
                        onManageWallets()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = vaultText(VaultRes.string.ui_manage_wallets),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletRowCard(
    account: Account,
    pct: Double,
    currencySymbol: String,
    isBalanceVisible: Boolean,
    reorderMode: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Box(Modifier.fillMaxWidth()) {
        AccountCard(
            account = account,
            isBalanceVisible = isBalanceVisible,
            currencySymbol = currencySymbol,
            modifier = Modifier.fillMaxWidth(),
            compact = true
        )
        if (reorderMode) {
            Column(
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = vaultText(VaultRes.string.ui_move_up), tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = onMoveDown, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = vaultText(VaultRes.string.ui_move_down), tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        if (isBalanceVisible) Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
            color = Color.Black.copy(alpha = 0.76f),
            shape = RoundedCornerShape(99.dp)
        ) {
            Text(
                text = String.format(Locale.getDefault(), "%.1f%%", pct),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

/**
 * 📊 Budget Overview Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetOverviewBottomSheet(
    viewModel: MainViewModel,
    monthlyBudget: Double,
    transactions: List<VaultTransaction>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onAdjustLimits: () -> Unit,
    onCategoryBudgetsClick: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val sheetBg = MaterialTheme.colorScheme.background
    val cardBg = MaterialTheme.colorScheme.surface
    val infoBoxBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

    val budgetCycleStartDay by viewModel.budgetCycleStartDay.collectAsState()
    val rawMonthlyBudget by viewModel.rawMonthlyBudget.collectAsState()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val isWeeklyBudgetCustom by viewModel.isWeeklyBudgetCustom.collectAsState()
    val customWeeklyBudget by viewModel.customWeeklyBudget.collectAsState()
    val isDailyBudgetCustom by viewModel.isDailyBudgetCustom.collectAsState()
    val customDailyBudget by viewModel.customDailyBudget.collectAsState()

    val cycleInfo = remember(budgetCycleStartDay, java.time.LocalDate.now()) { getBudgetCycleInfo(budgetCycleStartDay) }
    val summary = remember(rawMonthlyBudget, budgets, transactions, cycleInfo) {
        calculateBudgetSummary(rawMonthlyBudget, budgets, transactions, budgetCycleStartDay)
    }
    val daysLeft = summary.daysRemaining

    val spentThisMonth = summary.totalSpent
    val effectiveMonthlyBudget = summary.totalBudget
    val remainingThisMonth = summary.remaining
    val spentPct = if (effectiveMonthlyBudget > 0) ((spentThisMonth / effectiveMonthlyBudget) * 100).roundToInt() else 0
    val safePerDay = remainingThisMonth / daysLeft

    val statusText = when {
        summary.isOver -> "OVER"
        remainingThisMonth < (effectiveMonthlyBudget * 0.2) && effectiveMonthlyBudget > 0 -> "WATCH"
        else -> "ON TRACK"
    }
    val statusBg = when (statusText) {
        "OVER" -> Color(0xFF3D1B1B)
        "WATCH" -> Color(0xFF3D321B)
        else -> Color(0xFF1B3D2B)
    }
    val statusTextColor = when (statusText) {
        "OVER" -> Color(0xFFFF5252)
        "WATCH" -> Color(0xFFFFB000)
        else -> Color(0xFF4EFEAA)
    }

    val todayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val todaySpent = remember(transactions, todayStart) {
        transactions.sumOf { if ((it.date.toLongOrNull() ?: 0L) >= todayStart) it.spending else 0.0 }
    }

    val autoDailyBudget = if (isDailyBudgetCustom && customDailyBudget > 0) customDailyBudget else (if (effectiveMonthlyBudget > 0) effectiveMonthlyBudget / cycleInfo.daysInCycle else 0.0)
    val autoWeeklyBudget = if (isWeeklyBudgetCustom && customWeeklyBudget > 0) customWeeklyBudget else (if (effectiveMonthlyBudget > 0) (effectiveMonthlyBudget * 7.0) / cycleInfo.daysInCycle else 0.0)

    val calendar = Calendar.getInstance()
    val weekStart = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_WEEK, calendar.firstDayOfWeek)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val weekSpent = remember(transactions, weekStart) {
        transactions.sumOf { if ((it.date.toLongOrNull() ?: 0L) >= weekStart) it.spending else 0.0 }
    }

    val monthName = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
        containerColor = sheetBg,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding().navigationBarsPadding().padding(bottom = 32.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = vaultText(VaultRes.string.ui_budget_overview),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        text = monthName,
                        fontSize = 13.sp,
                        color = secondaryText
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = vaultText(VaultRes.string.ui_close),
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Scrollable area
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Main Remaining Card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = vaultText(VaultRes.string.ui_remaining_this_month),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = secondaryText,
                                    letterSpacing = 1.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(statusBg)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = statusText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusTextColor
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val symbols = DecimalFormatSymbols.getInstance()
                            val formatted = String.format(Locale.getDefault(), "%,.2f", remainingThisMonth)
                            val parts = formatted.split(symbols.decimalSeparator)
                            val intPart = parts.getOrNull(0) ?: "0"
                            val decPart = parts.getOrNull(1) ?: "00"

                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = vaultText(VaultRes.string.screen__alt_alt_alt, currencySymbol, intPart),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = textColor
                                )
                                Text(
                                    text = vaultText(VaultRes.string.screen__alt_alt_alt_alt, decPart),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = secondaryText
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            val progressFraction = if (monthlyBudget > 0) (spentThisMonth / monthlyBudget).toFloat().coerceIn(0f, 1f) else 0f
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(progressFraction)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${formatCurrency(spentThisMonth, currencySymbol)} spent ($spentPct%)",
                                    fontSize = 12.sp,
                                    color = secondaryText
                                )
                                Text(
                                    text = vaultText(VaultRes.string.screen_limit, formatCurrency(effectiveMonthlyBudget, currencySymbol)),
                                    fontSize = 12.sp,
                                    color = secondaryText
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(infoBoxBg)
                                    .padding(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.CalendarToday,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = vaultText(VaultRes.string.screen_safe_to_spend_per_day, formatCurrency(safePerDay, currencySymbol)),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = vaultText(VaultRes.string.screen_based_on_remaining_budget_and_days_left, daysLeft),
                                            fontSize = 11.sp,
                                            color = secondaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3 Column Stat Grid
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .padding(vertical = 16.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(vaultText(VaultRes.string.ui_today_alt), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = secondaryText, letterSpacing = 1.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(formatCurrency(autoDailyBudget, currencySymbol), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                            Text(vaultText(VaultRes.string.display_spent, formatCurrency(todaySpent, currencySymbol)), fontSize = 11.sp, color = secondaryText)
                        }

                        Box(modifier = Modifier.width(1.dp).height(32.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)))

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(vaultText(VaultRes.string.ui_this_week), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = secondaryText, letterSpacing = 1.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(formatCurrency((autoWeeklyBudget - weekSpent).coerceAtLeast(0.0), currencySymbol), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                            Text(vaultText(VaultRes.string.display_of_alt, formatCurrency(autoWeeklyBudget, currencySymbol)), fontSize = 11.sp, color = secondaryText)
                        }

                        Box(modifier = Modifier.width(1.dp).height(32.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)))

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(vaultText(VaultRes.string.ui_days_left), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = secondaryText, letterSpacing = 1.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(androidx.compose.ui.res.pluralStringResource(VaultRes.plurals.calendar_days, daysLeft.toInt(), daysLeft.toInt()), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                            Text(vaultText(VaultRes.string.ui_in_month), fontSize = 11.sp, color = secondaryText)
                        }
                    }
                }

                // Category Budgets Option Card
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCategoryBudgetsClick() },
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.PieChart,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column {
                                    Text(
                                        text = vaultText(VaultRes.string.ui_category_budgets),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    )
                                    Text(
                                        text = vaultText(VaultRes.string.ui_set_category_budgets),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = null,
                                tint = secondaryText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Fixed Bottom Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onAdjustLimits,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                ) {
                    Text(vaultText(VaultRes.string.ui_adjust_limits), color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(vaultText(VaultRes.string.ui_done), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

/**
 * ⚙️ Set Budget Limits Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetBudgetLimitsBottomSheet(
    viewModel: MainViewModel,
    monthlyBudget: Double,
    budgets: List<Budget>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onOpenCategoryBudgets: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val sheetBg = MaterialTheme.colorScheme.background
    val cardBg = MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

    val initialCycleDay by viewModel.budgetCycleStartDay.collectAsState()
    val initialWeeklyCustom by viewModel.isWeeklyBudgetCustom.collectAsState()
    val initialCustomWeekly by viewModel.customWeeklyBudget.collectAsState()
    val initialDailyCustom by viewModel.isDailyBudgetCustom.collectAsState()
    val initialCustomDaily by viewModel.customDailyBudget.collectAsState()

    var budgetInput by remember(monthlyBudget) { mutableStateOf(if (monthlyBudget > 0) monthlyBudget.toLong().toString() else "") }
    var weeklyCustom by remember(initialWeeklyCustom) { mutableStateOf(initialWeeklyCustom) }
    var weeklyInput by remember(initialCustomWeekly) { mutableStateOf(if (initialCustomWeekly > 0) initialCustomWeekly.toLong().toString() else "") }
    var dailyCustom by remember(initialDailyCustom) { mutableStateOf(initialDailyCustom) }
    var dailyInput by remember(initialCustomDaily) { mutableStateOf(if (initialCustomDaily > 0) initialCustomDaily.toLong().toString() else "") }
    var cycleStartDay by remember(initialCycleDay) { mutableIntStateOf(initialCycleDay) }

    var showCycleDialog by remember { mutableStateOf(false) }

    val numericLimit = budgetInput.toDoubleOrNull() ?: 0.0
    val cycleInfo = getBudgetCycleInfo(cycleStartDay)

    val autoDaily = if (dailyCustom && dailyInput.toDoubleOrNull() != null) dailyInput.toDouble() else (if (numericLimit > 0) numericLimit / cycleInfo.daysInCycle else 0.0)
    val autoWeekly = if (weeklyCustom && weeklyInput.toDoubleOrNull() != null) weeklyInput.toDouble() else (if (numericLimit > 0) (numericLimit * 7.0) / cycleInfo.daysInCycle else 0.0)

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
        containerColor = sheetBg,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding().navigationBarsPadding().padding(bottom = 32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = vaultText(VaultRes.string.ui_set_budget_limits),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        text = vaultText(VaultRes.string.ui_set_monthly_weekly_daily_limits_and_budget),
                        fontSize = 12.sp,
                        color = secondaryText
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = vaultText(VaultRes.string.ui_close),
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Monthly Budget Input Card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = vaultText(VaultRes.string.ui_monthly_budget),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = secondaryText,
                                letterSpacing = 1.sp
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currencySymbol,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                OutlinedTextField(
                                    value = budgetInput,
                                    onValueChange = { input ->
                                        if (input.isEmpty() || input.all { it.isDigit() }) {
                                            budgetInput = input
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = LocalTextStyle.current.copy(
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    ),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color.Transparent,
                                        unfocusedBorderColor = Color.Transparent,
                                        cursorColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = vaultText(VaultRes.string.screen_daily_weekly, formatCurrency(autoDaily, currencySymbol), formatCurrency(autoWeekly, currencySymbol)),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = secondaryText
                            )
                        }
                    }
                }

                // Settings List Card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // Weekly budget option
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        }
                                        Column {
                                            Text(vaultText(VaultRes.string.ui_weekly_budget), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                                            Text(
                                                if (weeklyCustom) "Custom limit set" else "Auto · ${formatCurrency((numericLimit * 7.0) / cycleInfo.daysInCycle, currencySymbol)} / wk",
                                                fontSize = 12.sp,
                                                color = secondaryText
                                            )
                                        }
                                    }

                                    Switch(
                                        checked = weeklyCustom,
                                        onCheckedChange = { weeklyCustom = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                            checkedTrackColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                                if (weeklyCustom) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = weeklyInput,
                                        onValueChange = { if (it.isEmpty() || it.all { char -> char.isDigit() }) weeklyInput = it },
                                        label = { Text(vaultText(VaultRes.string.display_custom_weekly_limit, currencySymbol), color = secondaryText) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                                            focusedTextColor = textColor,
                                            unfocusedTextColor = textColor
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))

                            // Daily budget option
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        }
                                        Column {
                                            Text(vaultText(VaultRes.string.ui_daily_budget), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                                            Text(
                                                if (dailyCustom) "Custom limit set" else "Auto · ${formatCurrency(numericLimit / cycleInfo.daysInCycle, currencySymbol)} / day",
                                                fontSize = 12.sp,
                                                color = secondaryText
                                            )
                                        }
                                    }

                                    Switch(
                                        checked = dailyCustom,
                                        onCheckedChange = { dailyCustom = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                            checkedTrackColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                                if (dailyCustom) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = dailyInput,
                                        onValueChange = { if (it.isEmpty() || it.all { char -> char.isDigit() }) dailyInput = it },
                                        label = { Text(vaultText(VaultRes.string.display_custom_daily_limit, currencySymbol), color = secondaryText) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                                            focusedTextColor = textColor,
                                            unfocusedTextColor = textColor
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))

                            // Budget cycle option
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showCycleDialog = true },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                    Column {
                                        Text(vaultText(VaultRes.string.ui_budget_cycle), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                                        Text(vaultText(VaultRes.string.display_starts_on_day_of_each_month, cycleStartDay), fontSize = 12.sp, color = secondaryText)
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(vaultText(VaultRes.string.display_day, cycleStartDay), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                    Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = secondaryText, modifier = Modifier.size(12.dp))
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenCategoryBudgets() },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PieChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                    Column {
                                        Text(vaultText(VaultRes.string.ui_category_budgets), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                                        Text(vaultText(VaultRes.string.ui_set_monthly_spending_limits_for_specific_categories), fontSize = 12.sp, color = secondaryText)
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (budgets.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (budgets.isNotEmpty()) vaultText(VaultRes.string.screen_set, budgets.size) else vaultText(VaultRes.string.screen_not_set),
                                            fontSize = 11.sp,
                                            color = if (budgets.isNotEmpty()) MaterialTheme.colorScheme.primary else secondaryText,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = secondaryText, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Save Button
            Button(
                onClick = {
                    viewModel.setMonthlyBudget(numericLimit)
                    viewModel.setWeeklyBudget(weeklyCustom, weeklyInput.toDoubleOrNull() ?: 0.0)
                    viewModel.setDailyBudget(dailyCustom, dailyInput.toDoubleOrNull() ?: 0.0)
                    viewModel.setBudgetCycleStartDay(cycleStartDay)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(vaultText(VaultRes.string.ui_save), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }

    if (showCycleDialog) {
        val daysOptions = listOf(1, 5, 7, 10, 15, 20, 25, 28)
        AlertDialog(
            onDismissRequest = { showCycleDialog = false },
            containerColor = cardBg,
            title = { Text(vaultText(VaultRes.string.ui_select_budget_cycle_start_day), color = textColor, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    daysOptions.forEach { day ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    cycleStartDay = day
                                    showCycleDialog = false
                                },
                            color = if (cycleStartDay == day) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = vaultText(VaultRes.string.screen_day_of_each_month, day),
                                modifier = Modifier.padding(12.dp),
                                color = if (cycleStartDay == day) MaterialTheme.colorScheme.primary else textColor,
                                fontWeight = if (cycleStartDay == day) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCycleDialog = false }) {
                    Text(vaultText(VaultRes.string.ui_cancel), color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

/**
 * 🏷️ Category Budgets Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryBudgetsBottomSheet(
    viewModel: MainViewModel,
    categories: List<Category>,
    budgets: List<Budget>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    initialCategory: Category? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val sheetBg = MaterialTheme.colorScheme.background
    val cardBg = MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

    var selectedCategory by remember { mutableStateOf<Category?>(initialCategory) }

    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val snapshot by viewModel.budgetSnapshot.collectAsStateWithLifecycle()
    val monthlyBudget by viewModel.monthlyBudget.collectAsState()
    val cycleInfo = snapshot.cycle
    val averages by produceState<Map<String, Double>>(emptyMap(), ledger) {
        value = withContext(Dispatchers.Default) {
            val start = Calendar.getInstance().apply { add(Calendar.MONTH, -3) }.timeInMillis
            ledger.transactions.asSequence()
                .mapNotNull { it.reportEntry() }.filter { it.type == "expense" && (it.date.toLongOrNull() ?: 0L) >= start }
                .groupingBy { it.category.lowercase() }.fold(0.0) { sum, tx -> sum + tx.amount }
                .mapValues { it.value / 3.0 }
        }
    }

    val currentAccent = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
        containerColor = sheetBg,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding().navigationBarsPadding().padding(bottom = 32.dp)
        ) {
            val cat = selectedCategory
            if (cat == null) {
                // STEP 1: Category Selection Screen (Image 2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = vaultText(VaultRes.string.ui_category_budgets_alt),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = vaultText(VaultRes.string.ui_set_monthly_spending_limits_for_specific_categories),
                            fontSize = 12.sp,
                            color = secondaryText
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = vaultText(VaultRes.string.ui_close),
                            tint = textColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = vaultText(VaultRes.string.ui_select_category),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = secondaryText,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = vaultText(VaultRes.string.ui_3_mo_avg_mo),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = secondaryText,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val expenseCategories = remember(categories) {
                    categories.filter { it.type.lowercase() == "expense" }.ifEmpty { categories }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                    ) {
                        items(expenseCategories.size) { index ->
                            val itemCat = expenseCategories[index]
                            val catBudget = budgets.find { it.category.equals(itemCat.name, ignoreCase = true) }

                            val avg3Month = averages[itemCat.name.lowercase()] ?: 0.0
                            val displayAmount = if (catBudget != null && catBudget.limit > 0) catBudget.limit else avg3Month

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCategory = itemCat }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CategoryIcon(
                                        iconId = itemCat.icon,
                                        categoryColor = itemCat.color,
                                        size = 36.dp
                                    )
                                    Text(
                                        text = itemCat.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textColor
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = formatCurrency(displayAmount, currencySymbol),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (catBudget != null && catBudget.limit > 0) currentAccent else secondaryText
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForwardIos,
                                        contentDescription = null,
                                        tint = secondaryText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            if (index < expenseCategories.size - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                            }
                        }
                    }
                }
            } else {
                // STEP 2: Set Amount for Selected Category (Image 3)
                val catBudget = remember(cat.name, budgets) {
                    budgets.find { it.category.equals(cat.name, ignoreCase = true) }
                }
                var amountInput by remember(cat.name) {
                    mutableStateOf(catBudget?.limit?.let { if (it > 0) it.toLong().toString() else "" } ?: "")
                }

                val numericAmount = amountInput.toDoubleOrNull() ?: 0.0
                val plannedPercent = if (monthlyBudget > 0) ((numericAmount / monthlyBudget) * 100).roundToInt() else 0

                val categorySpent = remember(snapshot, cat.name) {
                    snapshot.categoryLimitsSpent.entries.sumOf { (name, amount) ->
                        if (name.equals(cat.name, ignoreCase = true)) amount else 0.0
                    }
                }
                val remaining = (numericAmount - categorySpent).coerceAtLeast(0.0)
                val progress = if (numericAmount > 0) (categorySpent / numericAmount).toFloat().coerceIn(0f, 1f) else 0f

                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryIcon(
                            iconId = cat.icon,
                            categoryColor = cat.color,
                            size = 40.dp
                        )
                        Column {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = vaultText(VaultRes.string.ui_monthly_limit),
                                fontSize = 12.sp,
                                color = secondaryText
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = vaultText(VaultRes.string.ui_close),
                            tint = textColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Monthly Budget Progress Card (Dark teal/green box as in Image 3)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2620)),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = vaultText(VaultRes.string.ui_monthly_budget),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 1.sp
                            )

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "$plannedPercent% Planned",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = vaultText(VaultRes.string.screen_spent, formatCurrency(categorySpent, currencySymbol)),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = vaultText(VaultRes.string.screen_remaining, formatCurrency(remaining, currencySymbol)),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Amount Display
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = currencySymbol,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (amountInput.isEmpty()) "0" else amountInput,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }

                    val dailyAllowance = if (cycleInfo.daysInCycle > 0) numericAmount / cycleInfo.daysInCycle else 0.0
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = vaultText(VaultRes.string.screen_daily_safe_allowance_day, formatCurrency(dailyAllowance, currencySymbol)),
                            fontSize = 12.sp,
                            color = secondaryText,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Quick Adjustment Buttons (-10%, Round up)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val current = amountInput.toDoubleOrNull() ?: 0.0
                                if (current > 0) {
                                    val reduced = (current * 0.9).roundToInt()
                                    amountInput = if (reduced > 0) reduced.toString() else "0"
                                }
                            },
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "-10%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }

                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val current = amountInput.toDoubleOrNull() ?: 0.0
                                val rounded = if (current <= 0) 100L else ((kotlin.math.floor(current / 100.0) + 1) * 100).toLong()
                                amountInput = rounded.toString()
                            },
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = vaultText(VaultRes.string.ui_round_up),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Custom Numpad Keypad
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val keypadRows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf(".", "0", "⌫")
                    )

                    keypadRows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowKeys.forEach { key ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                        .clickable {
                                            when (key) {
                                                "⌫" -> {
                                                    if (amountInput.isNotEmpty()) {
                                                        amountInput = amountInput.dropLast(1)
                                                    }
                                                }
                                                "." -> {
                                                    if (!amountInput.contains(".")) {
                                                        amountInput = if (amountInput.isEmpty()) "0." else "$amountInput."
                                                    }
                                                }
                                                else -> {
                                                    if (amountInput == "0") {
                                                        amountInput = key
                                                    } else if (amountInput.length < 9) {
                                                        amountInput += key
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (key == "⌫") {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = vaultText(VaultRes.string.ui_backspace),
                                            tint = textColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Text(
                                            text = key,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action Buttons Row (Back & Save)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (initialCategory != null) {
                                onDismiss()
                            } else {
                                selectedCategory = null
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                    ) {
                        Text(
                            text = vaultText(VaultRes.string.ui_back),
                            color = textColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }

                    Button(
                        onClick = {
                            val limit = amountInput.toDoubleOrNull() ?: 0.0
                            if (limit > 0) {
                                viewModel.addBudget(cat.name, limit)
                            } else {
                                catBudget?.let { viewModel.deleteBudget(it) }
                            }
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = currentAccent)
                    ) {
                        Text(
                            text = vaultText(VaultRes.string.ui_save),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
    }
}

