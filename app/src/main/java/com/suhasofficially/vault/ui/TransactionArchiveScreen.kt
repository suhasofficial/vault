package com.suhasofficially.vault.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import java.text.SimpleDateFormat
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
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val savingsGoals by viewModel.savingsGoals.collectAsState(initial = emptyList())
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

    // Month options extracted from transactions
    val availableMonths = remember(transactions) {
        val sdf = SimpleDateFormat("MMM yyyy", Locale.getDefault())
        val months = transactions.mapNotNull { tx ->
            tx.date.toLongOrNull()?.let { sdf.format(Date(it)) }
        }.distinct().toMutableList()
        if (!months.contains("All time")) months.add(0, "All time")
        months
    }

    // Filter transactions
    val filteredTransactions = remember(transactions, searchQuery, selectedMonthFilter, typeFilter, categoryFilter, accountFilter) {
        val sdfMonth = SimpleDateFormat("MMM yyyy", Locale.getDefault())
        transactions.filter { tx ->
            val matchesQuery = searchQuery.isEmpty() ||
                    tx.name.contains(searchQuery, ignoreCase = true) ||
                    tx.description.contains(searchQuery, ignoreCase = true) ||
                    tx.category.contains(searchQuery, ignoreCase = true)

            val matchesMonth = selectedMonthFilter == "All time" ||
                    (tx.date.toLongOrNull()?.let { sdfMonth.format(Date(it)) } == selectedMonthFilter)

            val matchesType = typeFilter == "All" ||
                    (typeFilter.lowercase() == tx.type.lowercase())

            val matchesCategory = categoryFilter == "Show all" ||
                    tx.category.equals(categoryFilter, ignoreCase = true)

            val matchesAccount = accountFilter == "All accounts" ||
                    accounts.find { it.id == tx.accountId }?.name.equals(accountFilter, ignoreCase = true)

            matchesQuery && matchesMonth && matchesType && matchesCategory && matchesAccount
        }.sortedByDescending { it.date.toLongOrNull() ?: 0L }
    }

    val groupedTransactions = remember(filteredTransactions) {
        filteredTransactions.groupBy { tx ->
            val date = tx.date.toLongOrNull()?.let { millis ->
                runCatching {
                    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                }.getOrNull()
            }
            when (date) {
                java.time.LocalDate.now() -> "Today"
                java.time.LocalDate.now().minusDays(1) -> "Yesterday"
                null -> "Unknown Date"
                else -> date.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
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
                        contentDescription = "Back",
                        tint = textColor
                    )
                }

                Text(
                    text = "Transactions",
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
                        contentDescription = "Receipts",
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
                                "Search transactions",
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
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = textSecondary)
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
                                text = selectedMonthFilter,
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
                                text = "Filter",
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
                            .clickable { showExportSheet = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Upload,
                                contentDescription = "Export",
                                tint = textColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Transactions Grouped by Date List
            if (filteredTransactions.isEmpty()) {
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
                            "No transactions found",
                            color = textSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    groupedTransactions.forEach { (dateHeader, txList) ->
                        val dayIncome = txList.filter { it.type == "income" }.sumOf { it.amount }
                        val dayExpense = txList.filter { it.type == "expense" }.sumOf { it.amount }
                        val dayNet = dayIncome - dayExpense
                        val dayTotalDisplay = formatCurrency(
                            dayNet,
                            currencySymbol,
                            prefix = if (dayNet > 0) "+" else ""
                        )

                        item {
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
                                        text = dateHeader,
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
                                                    iconId = category?.icon ?: "receipt",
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
                    }
                    item {
                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }
    }

    // EXPORT BOTTOM SHEET (Matching Reference Screenshot 4)
    if (showExportSheet) {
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
                            text = "Export Current View",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = textColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$selectedMonthFilter • ${filteredTransactions.size} transactions",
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
                            contentDescription = "Close",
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
                    title = "PDF Document (.pdf)",
                    subtitle = "Formatted statement report",
                    isPro = true,
                    onClick = {
                        showExportSheet = false
                        val pdfFile = PdfExporter.exportTransactions(
                            context = context,
                            transactions = filteredTransactions,
                            currencySymbol = currencySymbol
                        )
                        if (pdfFile != null) {
                            pdfPreviewFile = pdfFile
                        } else {
                            Toast.makeText(context, "Failed to generate PDF", Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Option 2: Excel Spreadsheet
                ExportOptionRow(
                    icon = Icons.Default.TableChart,
                    iconBgColor = Color(0xFF16A34A).copy(alpha = 0.15f),
                    iconTint = Color(0xFF22C55E),
                    title = "Excel Spreadsheet (.xls)",
                    subtitle = "Spreadsheet table format",
                    isPro = true,
                    onClick = {
                        showExportSheet = false
                        val xlsFile = TransactionExporter.exportExcel(
                            context = context,
                            transactions = filteredTransactions,
                            currencySymbol = currencySymbol
                        )
                        if (xlsFile != null) {
                            TransactionExporter.shareFile(
                                context = context,
                                file = xlsFile,
                                mimeType = "application/vnd.ms-excel",
                                chooserTitle = "Share Spreadsheet"
                            )
                        } else {
                            Toast.makeText(context, "Failed to export Excel", Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Option 3: CSV File
                ExportOptionRow(
                    icon = Icons.Default.InsertDriveFile,
                    iconBgColor = Color(0xFF0284C7).copy(alpha = 0.15f),
                    iconTint = Color(0xFF38BDF8),
                    title = "CSV File (.csv)",
                    subtitle = "Raw comma-separated data",
                    isPro = false,
                    onClick = {
                        showExportSheet = false
                        val csvFile = TransactionExporter.exportCsv(
                            context = context,
                            transactions = filteredTransactions,
                            currencySymbol = currencySymbol
                        )
                        if (csvFile != null) {
                            TransactionExporter.shareFile(
                                context = context,
                                file = csvFile,
                                mimeType = "text/csv",
                                chooserTitle = "Share CSV"
                            )
                        } else {
                            Toast.makeText(context, "Failed to export CSV", Toast.LENGTH_SHORT).show()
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
                    .padding(20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    "Filter Transactions",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = textColor
                )
                Spacer(modifier = Modifier.height(16.dp))

                Text("Type", color = textSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Expense", "Income").forEach { t ->
                        FilterChip(
                            selected = typeFilter == t,
                            onClick = { typeFilter = t },
                            label = { Text(t) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Account", color = textSecondary, fontSize = 13.sp)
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
                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = currentAccent)
                ) {
                    Text("Apply Filters", fontWeight = FontWeight.Bold, color = Color.Black)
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
            onAdd = { id, name, description, amount, type, category, accId, date, linkedGoalId, loanId, debtId, receiptImagePath ->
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
                    id = id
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
                            text = "👑 PRO",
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
