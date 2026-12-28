package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.VaultSurfaceElevated

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import com.suhasofficially.vault.ui.theme.FloatingAction
import com.suhasofficially.vault.ui.theme.FloatingForm
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import coil.compose.AsyncImage
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.AccountIcon
import com.suhasofficially.vault.ui.theme.CategoryIcon
import com.suhasofficially.vault.ui.theme.ledgerIcon
import com.suhasofficially.vault.data.model.isOpening
import com.suhasofficially.vault.data.model.canSplit
import com.suhasofficially.vault.data.model.canRecycle
import com.suhasofficially.vault.ui.theme.LimeGreen
import com.suhasofficially.vault.ui.theme.RedBalance
import com.suhasofficially.vault.utils.ReceiptImageManager
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TransactionDetailBottomSheet(
    transaction: VaultTransaction,
    category: Category?,
    account: Account?,
    debt: Debt? = null,
    loan: Loan? = null,
    goal: SavingsGoal? = null,
    currencySymbol: String,
    accentColor: Color = LimeGreen,
    onDismiss: () -> Unit,
    onEdit: (VaultTransaction) -> Unit,
    onDelete: (VaultTransaction, List<Debt>?, (Boolean) -> Unit) -> Unit,
    onAttachReceipt: ((VaultTransaction, String) -> Unit)? = null,
    onRemoveReceipt: ((VaultTransaction) -> Unit)? = null,
    onDuplicate: ((VaultTransaction) -> Unit)? = null,
    onRefundClick: (() -> Unit)? = null,
    onReimburseClick: (() -> Unit)? = null,
    viewModel: MainViewModel? = null,
    accounts: List<Account> = emptyList(),
    onNavigateToOriginal: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val backgroundColor = if (isDarkMode) com.suhasofficially.vault.ui.theme.VaultSurface else Color.White
    val cardBgColor = if (isDarkMode) VaultSurfaceElevated else Color(0xFFF6F7F9)
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val linkedArchive = if (transaction.pairId != null && viewModel != null && accounts.any { it.isArchived }) {
        val history by viewModel.transactions.collectAsState()
        history.any { tx -> tx.pairId == transaction.pairId && accounts.any { it.id == tx.accountId && it.isArchived } }
    } else false
    var saveTemplate by remember { mutableStateOf(false) }
    if (saveTemplate && viewModel != null) {
        val draft = remember(transaction.id) {
            com.suhasofficially.vault.data.model.TransactionTemplate(
                name = transaction.name, type = transaction.type, amount = transaction.amount,
                note = if (transaction.receiptImagePath == null) transaction.description else "",
                accountId = transaction.accountId, categoryId = category?.id.orEmpty()
            )
        }
        TemplateEditor(viewModel, draft, editing = false,
            onDismiss = { saveTemplate = false }, onSaved = { saveTemplate = false })
    }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val splitDebts = if (transaction.sharedAmount != null && viewModel != null) {
        val all by viewModel.debts.collectAsState()
        all.filter { it.linkedTransactionId == transaction.id && it.id.startsWith("split:") }
    } else emptyList()
    var showFullScreenReceipt by remember { mutableStateOf(false) }
    var showRefundSheet by remember { mutableStateOf(false) }
    var showReimburseSheet by remember { mutableStateOf(false) }
    var showSettleSheet by remember { mutableStateOf(false) }
    var refundToDelete by remember { mutableStateOf<VaultTransaction?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Refunds Flow
    val refundsFlow = remember(transaction.id, viewModel) {
        viewModel?.getRefundsForTransaction(transaction.id) ?: flowOf(emptyList())
    }
    val refunds by refundsFlow.collectAsState(initial = emptyList())
    val totalRefunded = remember(refunds) { refunds.sumOf { it.amount } }
    val remainingRefundable = (transaction.amount - totalRefunded).coerceAtLeast(0.0)

    // Original Transaction Flow
    val originalTxFlow = remember(transaction.refundOfTransactionId, viewModel) {
        if (transaction.refundOfTransactionId != null) {
            viewModel?.getOriginalTransaction(transaction.refundOfTransactionId) ?: flowOf(null)
        } else flowOf(null)
    }
    val originalTx by originalTxFlow.collectAsState(initial = null)

    // Linked Reimbursement Debt Flow
    val linkedDebtFlow = remember(transaction.id, viewModel) {
        viewModel?.getDebtByTransactionId(transaction.id) ?: flowOf(null)
    }
    val firstDebt by linkedDebtFlow.collectAsState(initial = null)
    val linkedDebt = firstDebt.takeIf { transaction.sharedAmount == null }

    // File launcher for attaching/replacing receipt
    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                val savedPath = ReceiptImageManager.saveFileFromUri(context, it, transaction.id)
                if (savedPath != null) {
                    withContext(Dispatchers.Main) {
                        onAttachReceipt?.invoke(transaction, savedPath)
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = RedBalance) },
            title = { Text(vaultText(VaultRes.string.ui_delete_transaction), textAlign = TextAlign.Center, color = textColor) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    val amountStr = String.format(Locale.getDefault(), "%,.2f", transaction.amount)
                    Text(
                        "${transaction.name} — $currencySymbol$amountStr",
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        when {
                            transaction.sharedAmount != null -> {
                                val paid = splitDebts.sumOf { it.paidAmount }
                                if (paid == 0.0) vaultText(VaultRes.string.split_delete_unpaid)
                                else vaultText(VaultRes.string.split_delete,displayMoney(paid,currencySymbol))
                            }
                            transaction.historyOnly == true -> vaultText(VaultRes.string.bin_history_info)
                            else -> vaultText(VaultRes.string.bin_info, account?.name ?: vaultText(VaultRes.string.screen_account))
                        },
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryTextColor
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showDeleteDialog = false
                        if (!deleting) {
                            deleting = true
                            onDelete(transaction, splitDebts.takeIf { transaction.sharedAmount != null }) { deleting = false }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedBalance)
                ) {
                    Text(vaultText(VaultRes.string.ui_delete), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(vaultText(VaultRes.string.ui_cancel), color = secondaryTextColor)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp)
        )
    }

    if (refundToDelete != null) {
        AlertDialog(
            onDismissRequest = { refundToDelete = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = RedBalance) },
            title = { Text(vaultText(VaultRes.string.ui_delete_refund), textAlign = TextAlign.Center, color = textColor) },
            text = {
                Text(
                    vaultText(VaultRes.string.extra_delete_refund_of_1_s, formatCurrency(refundToDelete!!.amount,currencySymbol).text),
                    textAlign = TextAlign.Center,
                    color = secondaryTextColor
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val ref = refundToDelete!!
                        refundToDelete = null
                        viewModel?.deleteRefundTransaction(ref)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedBalance)
                ) {
                    Text(vaultText(VaultRes.string.ui_delete), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { refundToDelete = null }) {
                    Text(vaultText(VaultRes.string.ui_cancel), color = secondaryTextColor)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp)
        )
    }

    if (showRefundSheet && viewModel != null) {
        RefundBottomSheet(
            originalTx = transaction,
            remainingRefundable = remainingRefundable,
            accounts = accounts.filterNot { it.isArchived },
            currencySymbol = currencySymbol,
            accentColor = accentColor,
            onDismiss = { showRefundSheet = false },
            onConfirm = { refundAmount, targetAccountId, note ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                showRefundSheet = false
                val newRefund = viewModel.addRefundTransaction(
                    originalTx = transaction,
                    refundAmount = refundAmount,
                    targetAccountId = targetAccountId,
                    note = note
                )
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(VaultRes.string.extra_refund_created),
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.deleteRefundTransaction(newRefund)
                    }
                }
            }
        )
    }

    if (showReimburseSheet && viewModel != null) {
        ReimburseBottomSheet(
            transaction = transaction,
            currencySymbol = currencySymbol,
            accentColor = accentColor,
            onDismiss = { showReimburseSheet = false },
            onConfirm = { personName, amountOwed, notes ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                showReimburseSheet = false
                val newDebt = viewModel.createReimbursementDebt(
                    tx = transaction,
                    personName = personName,
                    amountOwed = amountOwed,
                    notes = notes
                )
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(VaultRes.string.extra_reimbursement_tracked),
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.deleteReimbursementDebt(newDebt)
                    }
                }
            }
        )
    }

    if (showSettleSheet && linkedDebt != null && viewModel != null) {
        SettleDebtBottomSheet(
            debt = linkedDebt!!,
            accounts = accounts.filterNot { it.isArchived },
            currencySymbol = currencySymbol,
            accentColor = accentColor,
            onDismiss = { showSettleSheet = false },
            onConfirm = { settleAmount, targetAccountId ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                showSettleSheet = false
                viewModel.settleReimbursementDebt(
                    debt = linkedDebt!!,
                    settleAmount = settleAmount,
                    targetAccountId = targetAccountId
                )
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(VaultRes.string.extra_settlement_recorded))
                }
            }
        )
    }

    val transactionActions: @Composable () -> Unit = {
        if (account?.isArchived == true || linkedArchive) {
            Text(vaultText(VaultRes.string.wallet_restore_first), style = MaterialTheme.typography.bodyMedium)
        } else if (transaction.isOpening || linkedDebt != null) {
            Text(vaultText(VaultRes.string.plan_origin), style = MaterialTheme.typography.bodyMedium)
        } else Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                enabled = !deleting && (transaction.sharedAmount == null || splitDebts.isNotEmpty()),
                onClick = {
                    onDismiss()
                    onEdit(transaction)
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (transaction.sharedAmount != null) accentColor.copy(alpha = .12f) else Color.Transparent,
                    contentColor = if (transaction.sharedAmount != null) MaterialTheme.colorScheme.primary else textColor
                ),
                border = BorderStroke(1.dp, textColor.copy(alpha = 0.2f))
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(vaultText(VaultRes.string.ui_edit), fontWeight = FontWeight.SemiBold)
            }

            if ((transaction.sharedAmount == null && !transaction.canRecycle) || refunds.isNotEmpty()) {
                Text(vaultText(VaultRes.string.bin_linked), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            } else OutlinedButton(
                enabled = !deleting && (transaction.sharedAmount == null || splitDebts.isNotEmpty()),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showDeleteDialog = true
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBalance),
                border = BorderStroke(1.dp, RedBalance.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(vaultText(VaultRes.string.ui_delete), fontWeight = FontWeight.SemiBold)
            }
        }
    }

    // FLOATING CARD DIALOG
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = true,
            dismissOnBackPress = true
        )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {},
                    color = backgroundColor,
                    tonalElevation = 0.dp
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Close X Top Right
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .zIndex(1f)
                                .padding(top = 12.dp, end = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = vaultText(VaultRes.string.ui_close),
                                tint = secondaryTextColor
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp)
                                .padding(top = 20.dp, bottom = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // HEADER ICON
                            val iconId = transaction.ledgerIcon(category?.icon, goal?.emoji)
                            val categoryColor = when {
                                transaction.category == "Transfer" -> "#18FFFF"
                                else -> category?.color
                            }

                            CategoryIcon(
                                iconId = iconId,
                                categoryColor = categoryColor,
                                size = if (transaction.sharedAmount != null) 52.dp else 72.dp,
                                backgroundColors = if (isDarkMode) VaultSurfaceElevated else Color(0xFFECEEF2)
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // AMOUNT
                            val amountPrefix = when (transaction.type) {
                                "expense" -> "-"
                                "income" -> "+"
                                else -> ""
                            }
                            val amountColor = when (transaction.type) {
                                "expense" -> RedBalance
                                "income" -> accentColor
                                else -> Color(0xFF18FFFF)
                            }

                            val displayAmount = if (transaction.amount % 1.0 == 0.0)
                                String.format(Locale.getDefault(), "%,.0f", transaction.amount)
                            else String.format(Locale.getDefault(), "%,.2f", transaction.amount)

                            Text(
                                text = vaultText(VaultRes.string.screen__alt_alt, amountPrefix, currencySymbol, displayAmount),
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = amountColor
                            )

                            // TITLE
                            Text(
                                text = transaction.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = textColor,
                                modifier = Modifier.padding(top = 4.dp),
                                textAlign = TextAlign.Center
                            )

                            // Keep the actions beside the amount on short screens, even
                            // when the receipt or repayment history is long.
                            Spacer(Modifier.height(16.dp))
                            transactionActions()
                            if (account != null && viewModel?.isBalanceVisible?.value != false) {
                                repaymentEffect(context, transaction, currencySymbol, account.name)?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(vertical = 8.dp), color = textColor)
                                }
                            }
                            if (transaction.sharedAmount != null) {
                                SplitSummary(transaction,splitDebts,currencySymbol)
                            }

                            // REFUND STATUS CHIP
                            if (transaction.type == "expense" && totalRefunded > 0) {
                                val isFullyRefunded = totalRefunded >= transaction.amount
                                val chipText = if (isFullyRefunded) "REFUNDED" else "PARTLY REFUNDED"
                                val chipColor = if (isFullyRefunded) LimeGreen else LimeGreen.copy(alpha = 0.85f)
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = chipColor.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, chipColor.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = chipText,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        color = chipColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                }
                            }

                            // REIMBURSEMENT STATUS CHIP
                            if (linkedDebt != null) {
                                val isOwedToMe = linkedDebt!!.type == "lent"
                                val chipText = if (linkedDebt!!.isSettled) {
                                    "SETTLED ✓"
                                } else if (isOwedToMe) {
                                    "OWED TO ME: $currencySymbol${String.format(Locale.getDefault(), "%,.2f", linkedDebt!!.remainingAmount)}"
                                } else {
                                    "I OWE: $currencySymbol${String.format(Locale.getDefault(), "%,.2f", linkedDebt!!.remainingAmount)}"
                                }
                                val chipColor = if (linkedDebt!!.isSettled) LimeGreen else Color(0xFF18FFFF)
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = chipColor.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, chipColor.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = chipText,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        color = chipColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            val ordinary = !transaction.id.startsWith("bill:") && transaction.sharedAmount == null && transaction.debtId == null && transaction.loanId == null &&
                                transaction.linkedGoalId == null && !transaction.isPassThrough
                            if (!transaction.isOpening) Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (viewModel != null && transaction.canSplit && linkedDebt == null && refunds.isEmpty() && account?.isArchived == false)
                                    SplitExpense(viewModel, transaction, currencySymbol, onDismiss)
                                if (ordinary && transaction.type == "expense" && remainingRefundable > 0) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            if (onRefundClick != null) onRefundClick() else showRefundSheet = true
                                        },
                                        label = { Text(vaultText(VaultRes.string.ui_refund), fontWeight = FontWeight.SemiBold) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.RotateLeft,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = accentColor.copy(alpha = 0.12f),
                                            labelColor = accentColor,
                                            iconColor = accentColor
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            borderColor = accentColor.copy(alpha = 0.3f),
                                            enabled = true,
                                            selected = false
                                        ),
                                        shape = RoundedCornerShape(50)
                                    )
                                }

                                if (ordinary && linkedDebt == null) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            if (onReimburseClick != null) onReimburseClick() else showReimburseSheet = true
                                        },
                                        label = { Text(vaultText(VaultRes.string.ui_reimburse), fontWeight = FontWeight.SemiBold) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Handshake,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = Color(0xFF18FFFF).copy(alpha = 0.12f),
                                            labelColor = Color(0xFF18FFFF),
                                            iconColor = Color(0xFF18FFFF)
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            borderColor = Color(0xFF18FFFF).copy(alpha = 0.3f),
                                            enabled = true,
                                            selected = false
                                        ),
                                        shape = RoundedCornerShape(50)
                                    )
                                }

                                if (viewModel != null && ordinary && transaction.refundOfTransactionId == null &&
                                    transaction.type in listOf("expense", "income")) {
                                    FilterChip(
                                        selected = false, onClick = { saveTemplate = true },
                                        label = { Text(vaultText(VaultRes.string.draft_save_template)) },
                                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, Modifier.size(18.dp)) },
                                        shape = RoundedCornerShape(50)
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onDismiss()
                                        onDuplicate?.invoke(transaction)
                                    },
                                    label = { Text(vaultText(VaultRes.string.ui_duplicate), fontWeight = FontWeight.SemiBold) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = secondaryTextColor.copy(alpha = 0.08f),
                                        labelColor = textColor,
                                        iconColor = textColor
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        borderColor = secondaryTextColor.copy(alpha = 0.2f),
                                        enabled = true,
                                        selected = false
                                    ),
                                    shape = RoundedCornerShape(50)
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            // DETAILS CARD
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = cardBgColor)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    TransactionDetailRow(vaultText(VaultRes.string.screen_category_alt), category?.name ?: transaction.category)

                                    // Account Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(vaultText(VaultRes.string.ui_account_alt), color = secondaryTextColor, style = MaterialTheme.typography.bodyMedium)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (account != null) {
                                                AccountIcon(
                                                    iconId = account.icon,
                                                    size = 22.dp,
                                                    backgroundColor = if (isDarkMode) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.05f),
                                                    tint = textColor
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                            }
                                            Text(
                                                account?.name ?: "Unknown",
                                                color = textColor,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }

                                    // Date & Time
                                    val formattedDateTime = remember(transaction.date) {
                                        formatFullDateTime(transaction.date)
                                    }
                                    TransactionDetailRow(vaultText(VaultRes.string.screen_date_time), formattedDateTime)

                                    // Type Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(vaultText(VaultRes.string.ui_type), color = secondaryTextColor, style = MaterialTheme.typography.bodyMedium)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = amountColor.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = transaction.type.uppercase(),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                color = amountColor,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.sp
                                            )
                                        }
                                    }

                                    if (totalRefunded > 0) {
                                        TransactionDetailRow(
                                            vaultText(VaultRes.string.extra_refunded),
                                            "$currencySymbol${String.format(Locale.getDefault(), "%,.2f", totalRefunded)}"
                                        )
                                        TransactionDetailRow(
                                            vaultText(VaultRes.string.extra_net_amount),
                                            "$currencySymbol${String.format(Locale.getDefault(), "%,.2f", transaction.amount - totalRefunded)}"
                                        )
                                    }

                                    if (transaction.refundOfTransactionId != null && originalTx != null) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onNavigateToOriginal?.invoke(originalTx!!.id) },
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(vaultText(VaultRes.string.ui_refund_of), color = secondaryTextColor, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                originalTx!!.name,
                                                color = accentColor,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    if (debt != null) {
                                        TransactionDetailRow(vaultText(VaultRes.string.screen_debt), "👤 ${debt.personName}")
                                    }

                                    if (loan != null) {
                                        TransactionDetailRow(vaultText(VaultRes.string.screen_loan), "🏠 ${loan.name}")
                                    }

                                    if (goal != null) {
                                        TransactionDetailRow(vaultText(VaultRes.string.screen_goal), "🎯 ${goal.name}")
                                    }

                                    if (transaction.description.isNotEmpty()) {
                                        TransactionDetailRow(vaultText(VaultRes.string.screen_notes), transaction.description)
                                    }
                                }
                            }

                            // REIMBURSEMENT / SETTLE CARD
                            if (linkedDebt != null) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        vaultText(VaultRes.string.ui_reimbursement),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF18FFFF),
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                    )
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = cardBgColor)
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
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        linkedDebt!!.personName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = textColor
                                                    )
                                                    val statusLabel = if (linkedDebt!!.isSettled) vaultText(VaultRes.string.extra_fully_settled) else vaultText(VaultRes.string.extra_remaining_1_s, formatCurrency(linkedDebt!!.remainingAmount,currencySymbol).text)
                                                    Text(
                                                        statusLabel,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = secondaryTextColor
                                                    )
                                                }
                                                if (!linkedDebt!!.isSettled && viewModel != null) {
                                                    Button(
                                                        onClick = { showSettleSheet = true },
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF18FFFF), contentColor = Color.Black)
                                                    ) {
                                                        Text(vaultText(VaultRes.string.ui_settle), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // REFUNDS LIST SECTION
                            if (refunds.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        vaultText(VaultRes.string.ui_refunds),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                    )
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = cardBgColor)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            refunds.forEach { refund ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        val refAccount = accounts.find { it.id == refund.accountId }
                                                        Text(
                                                            "+$currencySymbol${String.format(Locale.getDefault(), "%,.2f", refund.amount)}",
                                                            color = LimeGreen,
                                                            fontWeight = FontWeight.Bold,
                                                            style = MaterialTheme.typography.bodyMedium
                                                        )
                                                        Text(
                                                            "${formatFullDateTime(refund.date)} · ${refAccount?.name ?: "Account"}",
                                                            color = secondaryTextColor,
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                        if (refund.description.isNotEmpty()) {
                                                            Text(
                                                                refund.description,
                                                                color = textColor.copy(alpha = 0.7f),
                                                                style = MaterialTheme.typography.bodySmall
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            refundToDelete = refund
                                                        }
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = vaultText(VaultRes.string.ui_delete_refund_alt),
                                                            tint = RedBalance.copy(alpha = 0.8f),
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // RECEIPT SECTION
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    vaultText(VaultRes.string.ui_receipt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                )

                                if (transaction.receiptImagePath.isNullOrEmpty()) {
                                    // Empty state: Dashed card to attach receipt
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(90.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isDarkMode) VaultSurfaceElevated else Color(0xFFF6F7F9))
                                            .clickable { fileLauncher.launch("*/*") },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AddAPhoto,
                                                contentDescription = vaultText(VaultRes.string.ui_attach_receipt),
                                                tint = accentColor,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = vaultText(VaultRes.string.ui_attach_receipt_alt),
                                                color = textColor,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                } else {
                                    // Attached receipt state: 120dp thumbnail + action buttons
                                    val path = transaction.receiptImagePath
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = cardBgColor)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Surface(
                                                onClick = { showFullScreenReceipt = true },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(120.dp)
                                            ) {
                                                ReceiptPreview(path)
                                            }

                                            Spacer(modifier = Modifier.height(12.dp))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { fileLauncher.launch("*/*") },
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(vaultText(VaultRes.string.ui_replace), fontSize = 12.sp)
                                                }

                                                OutlinedButton(
                                                    onClick = {
                                                        shareReceiptFile(context, path)
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(vaultText(VaultRes.string.ui_share), fontSize = 12.sp)
                                                }

                                                OutlinedButton(
                                                    onClick = {
                                                        onRemoveReceipt?.invoke(transaction)
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBalance),
                                                    border = BorderStroke(1.dp, RedBalance.copy(alpha = 0.5f)),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(vaultText(VaultRes.string.ui_remove), fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }

                                    if (showFullScreenReceipt) {
                                        FullScreenReceiptViewer(
                                            imagePath = path,
                                            onDismiss = { showFullScreenReceipt = false }
                                        )
                                    }
                                }
                            }

                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefundBottomSheet(
    originalTx: VaultTransaction,
    remainingRefundable: Double,
    accounts: List<Account>,
    currencySymbol: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (refundAmount: Double, targetAccountId: String, note: String) -> Unit
) {
    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val backgroundColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    var amountText by remember { mutableStateOf(if (remainingRefundable % 1.0 == 0.0) String.format(Locale.US, "%.0f", remainingRefundable) else String.format(Locale.US, "%.2f", remainingRefundable)) }
    var selectedAccountId by remember { mutableStateOf(originalTx.accountId) }
    var noteText by remember { mutableStateOf("") }
    var accountDropdownExpanded by remember { mutableStateOf(false) }

    val amountVal = amountText.toDoubleOrNull() ?: 0.0
    val isValid = accounts.any { it.id == selectedAccountId } && amountVal > 0 && amountVal <= remainingRefundable

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = backgroundColor
    ) {
        FloatingForm(horizontal = 24.dp, alignment = Alignment.CenterHorizontally, action = {
            FloatingAction(
                onClick = {
                    if (isValid) {
                        onConfirm(amountVal, selectedAccountId, noteText)
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .widthIn(min = 208.dp)
                    .heightIn(min = 56.dp),
            ) {
                Text(vaultText(VaultRes.string.ui_confirm_refund), fontWeight = FontWeight.Bold)
            }
        }) {
            Text(
                vaultText(VaultRes.string.ui_issue_refund),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Text(
                "Refund for ${originalTx.name} (Max: $currencySymbol${String.format(Locale.getDefault(), "%,.2f", remainingRefundable)})",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Refund Amount
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text(vaultText(VaultRes.string.display_refund_amount, currencySymbol)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = amountVal > remainingRefundable,
                supportingText = if (amountVal > remainingRefundable) {
                    { Text(vaultText(VaultRes.string.display_cannot_exceed_remaining, currencySymbol, remainingRefundable), color = RedBalance) }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Target Account Selector
            val selectedAccount = accounts.find { it.id == selectedAccountId }
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = selectedAccount?.name ?: vaultText(VaultRes.string.extra_select_account),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(vaultText(VaultRes.string.ui_refund_to_account)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { accountDropdownExpanded = true },
                    enabled = false,
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = textColor,
                        disabledBorderColor = textColor.copy(alpha = 0.3f),
                        disabledLabelColor = secondaryTextColor
                    )
                )
                DropdownMenu(
                    expanded = accountDropdownExpanded,
                    onDismissRequest = { accountDropdownExpanded = false }
                ) {
                    accounts.forEach { acc ->
                        DropdownMenuItem(
                            text = { Text(acc.name) },
                            onClick = {
                                selectedAccountId = acc.id
                                accountDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Note
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text(vaultText(VaultRes.string.ui_note_optional)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReimburseBottomSheet(
    transaction: VaultTransaction,
    currencySymbol: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (personName: String, amountOwed: Double, notes: String) -> Unit
) {
    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val backgroundColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val isExpense = transaction.type == "expense"
    val titleText = if (isExpense) vaultText(VaultRes.string.extra_reimburse_owed_to_me) else vaultText(VaultRes.string.extra_reimburse_i_owe)
    val subtitleText = if (isExpense) vaultText(VaultRes.string.extra_you_paid_on_behalf_of_someone) else vaultText(VaultRes.string.extra_received_money_to_be_passed_on)

    var personName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf(if (transaction.amount % 1.0 == 0.0) String.format(Locale.US, "%.0f", transaction.amount) else String.format(Locale.US, "%.2f", transaction.amount)) }
    var notesText by remember { mutableStateOf("") }

    val amountVal = amountText.toDoubleOrNull() ?: 0.0
    val isValid = personName.isNotBlank() && amountVal > 0

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = backgroundColor
    ) {
        FloatingForm(horizontal = 24.dp, alignment = Alignment.CenterHorizontally, action = {
            FloatingAction(
                onClick = {
                    if (isValid) {
                        onConfirm(personName, amountVal, notesText)
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .widthIn(min = 208.dp)
                    .heightIn(min = 56.dp),
            ) {
                Text(vaultText(VaultRes.string.ui_save_reimbursement), fontWeight = FontWeight.Bold)
            }
        }) {
            Text(
                titleText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Text(
                subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Person Name
            OutlinedTextField(
                value = personName,
                onValueChange = { personName = it },
                label = { Text(vaultText(VaultRes.string.ui_person_entity_name)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Amount Owed
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text(vaultText(VaultRes.string.display_amount_owed, currencySymbol)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Notes
            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = { Text(vaultText(VaultRes.string.ui_note_optional)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettleDebtBottomSheet(
    debt: Debt,
    accounts: List<Account>,
    currencySymbol: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (settleAmount: Double, targetAccountId: String) -> Unit
) {
    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val backgroundColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val isLent = debt.type == "lent"
    val titleText = if (isLent) vaultText(VaultRes.string.extra_settle_received_from_1_s, debt.personName) else vaultText(VaultRes.string.extra_settle_paid_to_1_s, debt.personName)

    var amountText by remember { mutableStateOf(if (debt.remainingAmount % 1.0 == 0.0) String.format(Locale.US, "%.0f", debt.remainingAmount) else String.format(Locale.US, "%.2f", debt.remainingAmount)) }
    var selectedAccountId by remember { mutableStateOf(debt.accountId) }
    var accountDropdownExpanded by remember { mutableStateOf(false) }

    val amountVal = amountText.toDoubleOrNull() ?: 0.0
    val isValid = accounts.any { it.id == selectedAccountId } && amountVal > 0 && amountVal <= debt.remainingAmount

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = backgroundColor
    ) {
        FloatingForm(horizontal = 24.dp, alignment = Alignment.CenterHorizontally, action = {
            FloatingAction(
                onClick = {
                    if (isValid) {
                        onConfirm(amountVal, selectedAccountId)
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .widthIn(min = 208.dp)
                    .heightIn(min = 56.dp),
            ) {
                Text(vaultText(VaultRes.string.ui_confirm_settlement), fontWeight = FontWeight.Bold)
            }
        }) {
            Text(
                titleText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Text(
                vaultText(VaultRes.string.extra_remaining_owed_1_s, formatCurrency(debt.remainingAmount,currencySymbol).text),
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Settle Amount
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text(vaultText(VaultRes.string.display_settlement_amount, currencySymbol)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = amountVal > debt.remainingAmount,
                supportingText = if (amountVal > debt.remainingAmount) {
                    { Text(vaultText(VaultRes.string.display_cannot_exceed, currencySymbol, debt.remainingAmount), color = RedBalance) }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Target Account
            val selectedAccount = accounts.find { it.id == selectedAccountId }
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = selectedAccount?.name ?: vaultText(VaultRes.string.extra_select_account),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(vaultText(VaultRes.string.ui_account_alt)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { accountDropdownExpanded = true },
                    enabled = false,
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = textColor,
                        disabledBorderColor = textColor.copy(alpha = 0.3f),
                        disabledLabelColor = secondaryTextColor
                    )
                )
                DropdownMenu(
                    expanded = accountDropdownExpanded,
                    onDismissRequest = { accountDropdownExpanded = false }
                ) {
                    accounts.forEach { acc ->
                        DropdownMenuItem(
                            text = { Text(acc.name) },
                            onClick = {
                                selectedAccountId = acc.id
                                accountDropdownExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun formatFullDateTime(dateStr: String?): String {
    if (dateStr.isNullOrEmpty()) return ""
    val millis = dateStr.toLongOrNull() ?: return dateStr
    val sdf = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault())
    return sdf.format(Date(millis))
}

private fun shareReceiptFile(context: Context, path: String) {
    try {
        val file = File(path)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (path.lowercase().endsWith(".pdf")) "application/pdf" else "image/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(VaultRes.string.extra_share_receipt)))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

@Composable
fun ReceiptPreview(path: String) {
    val lowerPath = path.lowercase()
    if (lowerPath.endsWith(".pdf")) {
        val bitmap = remember(path) {
            try {
                val file = File(path)
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                val page = renderer.openPage(0)
                val bitmap = createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                renderer.close()
                pfd.close()
                bitmap
            } catch (e: Exception) {
                null
            }
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = vaultText(VaultRes.string.ui_pdf_preview),
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp).padding(16.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(40.dp))
            }
        }
    } else if (lowerPath.endsWith(".doc") || lowerPath.endsWith(".docx")) {
        Box(modifier = Modifier.fillMaxWidth().height(120.dp).padding(16.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(40.dp))
                Spacer(modifier = Modifier.height(4.dp))
                Text(vaultText(VaultRes.string.ui_document_file), color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
        }
    } else {
        AsyncImage(
            model = path,
            contentDescription = vaultText(VaultRes.string.ui_receipt_photo),
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.Crop
        )
    }
}
