package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import com.suhasofficially.vault.ui.theme.ledgerIcon
import androidx.compose.ui.res.stringResource as vaultText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionArchiveScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val savingsGoals by viewModel.savingsGoals.collectAsStateWithLifecycle()
    val accentColor by viewModel.accentColor.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedMonthFilter by remember { mutableStateOf("All time") }
    var typeFilter by remember { mutableStateOf("All") }
    var categoryFilter by remember { mutableStateOf("Show all") }
    var accountFilter by remember { mutableStateOf("All accounts") }

    var showFilterSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showMonthDropdown by remember { mutableStateOf(false) }

    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showEditSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }
    var transactionToDuplicate by remember { mutableStateOf<VaultTransaction?>(null) }
    var pdfPreviewFile by remember { mutableStateOf<File?>(null) }

    val currentAccent = if (isDarkMode) accentColor else Color(0xFF7AB800)

    val locale = Locale.getDefault()
    val index by key(ledger, locale) {
        produceState<ArchiveIndex?>(null) {
            value = withContext(Dispatchers.Default) { ArchiveIndex(ledger, locale) }
        }
    }
    val availableMonths = index?.months ?: listOf("All time")
    val matchingAccounts = remember(accounts, accountFilter) {
        if (accountFilter == "All accounts") null
        else accounts.filter { it.name.equals(accountFilter, true) }.mapTo(mutableSetOf()) { it.id }
    }
    val filter = ArchiveFilter(searchQuery, selectedMonthFilter, typeFilter, categoryFilter, matchingAccounts)
    val results by key(index) {
        val source = index
        produceState<ArchiveResults?>(null, filter) {
            value = withContext(Dispatchers.Default) { source?.search(filter) }
        }
    }
    val ready = results?.filter == filter
    val filteredTransactions = results?.transactions.orEmpty()
    val groupedTransactions = results?.groups.orEmpty()
    val exportScope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }

    fun export(create: () -> File?, error: String, onReady: (File) -> Unit) {
        showExportSheet = false
        exporting = true
        exportScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { create() }
                if (file != null) onReady(file)
                else Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
            } finally {
                exporting = false
            }
        }
    }

    val backgroundColor = if (isDarkMode) VaultBackground else LightBg
    val surfaceColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val textSecondary = if (isDarkMode) Color(0xFF8E8E93) else LightTextSecondary
    val borderColor = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFFE5E7EB)

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = vaultText(VaultRes.string.ui_back),
                        tint = textColor
                    )
                }

                Text(
                    text = vaultText(VaultRes.string.ui_transactions),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = textColor,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )

                IconButton(onClick = {
                    // Quick filter to transactions with receipt attachments
                    searchQuery = ""
                }) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = vaultText(VaultRes.string.ui_receipts),
                        tint = textColor
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            // Search Bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(16.dp),
                color = surfaceColor,
                border = BorderStroke(1.dp, borderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                vaultText(VaultRes.string.ui_search_transactions),
                                color = textSecondary,
                                fontSize = 14.sp
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor,
                            cursorColor = currentAccent
                        ),
                        singleLine = true
                    )
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, contentDescription = vaultText(VaultRes.string.ui_clear), tint = textSecondary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action / Filter Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Month Selector Pill
                Box {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = surfaceColor,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .height(38.dp)
                            .clickable { showMonthDropdown = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = currentAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = (if (selectedMonthFilter == "All time") vaultText(VaultRes.string.extra_all_time) else selectedMonthFilter),
                                color = textColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showMonthDropdown,
                        onDismissRequest = { showMonthDropdown = false },
                        modifier = Modifier.background(surfaceColor)
                    ) {
                        availableMonths.forEach { month ->
                            DropdownMenuItem(
                                text = { Text(month, color = textColor) },
                                onClick = {
                                    selectedMonthFilter = month
                                    showMonthDropdown = false
                                }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Filter Button
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = surfaceColor,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .height(38.dp)
                            .clickable { showFilterSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = null,
                                tint = textColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = vaultText(VaultRes.string.ui_filter),
                                color = textColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Export Button
                    Surface(
                        shape = CircleShape,
                        color = surfaceColor,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .size(38.dp)
                            .clickable(enabled = ready && !exporting) { showExportSheet = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Upload,
                                contentDescription = vaultText(VaultRes.string.ui_export),
                                tint = textColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Transactions Grouped by Date List
            if (exporting) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!ready && filteredTransactions.isEmpty()) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (filteredTransactions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = textSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            vaultText(VaultRes.string.ui_no_transactions_found),
                            color = textSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().elasticScroll(),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(groupedTransactions, key = { it.first }) { (dateHeader, txList) ->
                        val dayNet = remember(txList) {
                            val income = txList.sumOf { if (it.type == "income") it.amount else 0.0 }
                            val expense = txList.sumOf { if (it.type == "expense") it.amount else 0.0 }
                            income - expense
                        }
                        val dayTotalDisplay = formatCurrency(
                            dayNet,
                            currencySymbol,
                            prefix = if (dayNet > 0) "+" else ""
                        )
                        Column {
                            // Date Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when (dateHeader) { "Today" -> vaultText(VaultRes.string.screen_today); "Yesterday" -> vaultText(VaultRes.string.screen_yesterday); else -> dateHeader },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    ),
                                    color = textColor
                                )
                                Text(
                                    text = dayTotalDisplay,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    ),
                                    color = if (dayNet >= 0) (if (isDarkMode) LimeGreen else LightIncome) else textSecondary
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Card Group
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = surfaceColor,
                                border = BorderStroke(1.dp, borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    txList.forEachIndexed { index, tx ->
                                        val category = categories.find { it.name == tx.category }
                                        val account = accounts.find { it.id == tx.accountId }

                                        val txColor = when (tx.type.lowercase()) {
                                            "income" -> if (isDarkMode) VaultIncome else LightIncome
                                            "transfer" -> if (isDarkMode) VaultTransferCyan else LightTransfer
                                            else -> if (isDarkMode) VaultExpense else LightExpense
                                        }
                                        val signedAmount = when (tx.type.lowercase()) {
                                            "expense" -> -tx.amount
                                            "income" -> tx.amount
                                            else -> tx.amount
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedTransaction = tx }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Icon with color matching transaction type
                                            CategoryIcon(
                                                iconId = tx.ledgerIcon(category?.icon),
                                                size = 38.dp,
                                                backgroundColors = txColor.copy(alpha = 0.15f),
                                                tint = txColor
                                            )

                                            Spacer(modifier = Modifier.width(14.dp))

                                            // Info
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = tx.name.ifEmpty { tx.category },
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 15.sp
                                                    ),
                                                    color = textColor
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "${account?.name ?: "SBI"} • ${tx.category}",
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontSize = 12.sp
                                                    ),
                                                    color = textSecondary
                                                )
                                            }

                                            // Amount colored based on transaction type (Green for income, Red for expense, Cyan for transfer)
                                            MoneyText(
                                                currencySymbol = currencySymbol,
                                                amount = signedAmount,
                                                fontSize = 15.sp,
                                                color = txColor,
                                                showSign = tx.type.equals("expense", true) || tx.type.equals("income", true),
                                                isVisible = isBalanceVisible
                                            )
                                        }

                                        if (index < txList.size - 1) {
                                            HorizontalDivider(
                                                color = borderColor,
                                                thickness = 0.6.dp,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }
    }

    // EXPORT BOTTOM SHEET (Matching Reference Screenshot 4)
    if (showExportSheet && ready) {
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            containerColor = surfaceColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = vaultText(VaultRes.string.ui_export_current_view),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = textColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = (if (selectedMonthFilter == "All time") vaultText(VaultRes.string.extra_all_time) else selectedMonthFilter) + " • " + androidx.compose.ui.res.pluralStringResource(VaultRes.plurals.ledger_rows, filteredTransactions.size, filteredTransactions.size),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = textSecondary
                        )
                    }

                    IconButton(
                        onClick = { showExportSheet = false },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = vaultText(VaultRes.string.ui_close),
                            tint = textColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Option 1: PDF Document
                ExportOptionRow(
                    icon = Icons.Default.PictureAsPdf,
                    iconBgColor = Color(0xFFDC2626).copy(alpha = 0.15f),
                    iconTint = Color(0xFFEF4444),
                    title = vaultText(VaultRes.string.ui_pdf_document_pdf),
                    subtitle = vaultText(VaultRes.string.ui_formatted_statement_report),
                    isPro = true,
                    onClick = {
                        export(
                            create = { PdfExporter.exportTransactions(context, filteredTransactions, currencySymbol) },
                            error = context.getString(VaultRes.string.extra_failed_to_generate_pdf)
                        ) {
                            pdfPreviewFile = it
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Option 2: Excel Spreadsheet
                ExportOptionRow(
                    icon = Icons.Default.TableChart,
                    iconBgColor = Color(0xFF16A34A).copy(alpha = 0.15f),
                    iconTint = Color(0xFF22C55E),
                    title = vaultText(VaultRes.string.ui_excel_spreadsheet_xls),
                    subtitle = vaultText(VaultRes.string.ui_spreadsheet_table_format),
                    isPro = true,
                    onClick = {
                        export(
                            create = { TransactionExporter.exportExcel(context, filteredTransactions, currencySymbol) },
                            error = context.getString(VaultRes.string.extra_failed_to_export_excel)
                        ) {
                            TransactionExporter.shareFile(context, it, "application/vnd.ms-excel", context.getString(VaultRes.string.extra_share_spreadsheet))
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Option 3: CSV File
                ExportOptionRow(
                    icon = Icons.Default.InsertDriveFile,
                    iconBgColor = Color(0xFF0284C7).copy(alpha = 0.15f),
                    iconTint = Color(0xFF38BDF8),
                    title = vaultText(VaultRes.string.ui_csv_file_csv),
                    subtitle = vaultText(VaultRes.string.ui_raw_comma_separated_data),
                    isPro = false,
                    onClick = {
                        export(
                            create = { TransactionExporter.exportCsv(context, filteredTransactions, currencySymbol) },
                            error = context.getString(VaultRes.string.extra_failed_to_export_csv)
                        ) {
                            TransactionExporter.shareFile(context, it, "text/csv", context.getString(VaultRes.string.extra_share_csv))
                        }
                    }
                )
            }
        }
    }

    // Filter Sheet
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = surfaceColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding().navigationBarsPadding().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 48.dp)
            ) {
                Text(
                    vaultText(VaultRes.string.ui_filter_transactions),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = textColor
                )
                Spacer(modifier = Modifier.height(16.dp))

                Text(vaultText(VaultRes.string.ui_type), color = textSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Expense", "Income").forEach { t ->
                        FilterChip(
                            selected = typeFilter == t,
                            onClick = { typeFilter = t },
                            label = { Text(when (t) { "All" -> vaultText(VaultRes.string.screen_all); "Income" -> vaultText(VaultRes.string.screen_income); else -> vaultText(VaultRes.string.screen_expense) }) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(vaultText(VaultRes.string.ui_account_alt), color = textSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val accList = listOf("All accounts") + accounts.map { it.name }
                    accList.take(4).forEach { acc ->
                        FilterChip(
                            selected = accountFilter == acc,
                            onClick = { accountFilter = acc },
                            label = { Text(acc) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                FloatingAction(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(min = 208.dp)
                ) {
                    Text(vaultText(VaultRes.string.ui_apply_filters), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // PDF Preview Dialog
    pdfPreviewFile?.let { file ->
        PdfPreviewDialog(
            pdfFile = file,
            onDismiss = { pdfPreviewFile = null },
            onConfirm = {
                PdfExporter.saveToDownloads(context, file)
                pdfPreviewFile = null
            }
        )
    }

    // Transaction Details & Edit Bottom Sheets
    if (selectedTransaction != null) {
        TransactionDetailBottomSheet(
            transaction = selectedTransaction!!,
            category = categories.find { it.name == selectedTransaction?.category },
            account = accounts.find { it.id == selectedTransaction?.accountId },
            debt = debts.find { it.id == selectedTransaction?.debtId },
            loan = loans.find { it.id == selectedTransaction?.loanId },
            goal = savingsGoals.find { it.id == selectedTransaction?.linkedGoalId },
            currencySymbol = currencySymbol,
            accentColor = currentAccent,
            onDismiss = { selectedTransaction = null },
            onDelete = {
                viewModel.deleteTransaction(it)
                selectedTransaction = null
            },
            onEdit = {
                transactionToEdit = it
                showEditSheet = true
                selectedTransaction = null
            },
            onAttachReceipt = { tx, newPath ->
                viewModel.updateTransactionReceipt(tx, newPath)
            },
            onRemoveReceipt = { tx ->
                viewModel.updateTransactionReceipt(tx, null)
            },
            onDuplicate = { tx ->
                transactionToDuplicate = tx.copy(
                    id = UUID.randomUUID().toString(),
                    date = System.currentTimeMillis().toString()
                )
                selectedTransaction = null
            },
            viewModel = viewModel,
            accounts = accounts
        )
    }

    if (transactionToDuplicate != null) {
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = accounts,
            transaction = transactionToDuplicate,
            initialDateMillis = System.currentTimeMillis(),
            onDismiss = { transactionToDuplicate = null },
            onAdd = { id, name, description, amount, type, category, accId, date, linkedGoalId, loanId, debtId, receiptImagePath, principal ->
                viewModel.addTransaction(
                    name = name,
                    description = description,
                    amount = amount,
                    type = type,
                    category = category,
                    accountId = accId,
                    date = date,
                    linkedGoalId = linkedGoalId,
                    loanId = loanId,
                    debtId = debtId,
                    receiptImagePath = receiptImagePath,
                    id = id, principal = principal
                )
                transactionToDuplicate = null
            }
        )
    }

    if (showEditSheet && transactionToEdit != null) {
        EditTransactionBottomSheet(
            viewModel = viewModel,
            transaction = transactionToEdit!!,
            onDismiss = {
                showEditSheet = false
                transactionToEdit = null
            },
            onSave = { updated ->
                viewModel.updateTransaction(updated)
                showEditSheet = false
                transactionToEdit = null
            }
        )
    }
}

@Composable
private fun ExportOptionRow(
    icon: ImageVector,
    iconBgColor: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    isPro: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = Color(0xFF94A3B8)
                )
            }

            if (isPro) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEF3C7).copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = vaultText(VaultRes.string.ui_pro),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF64748B),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
