package com.suhasofficially.vault.ui.theme

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.AddAccountDialog
import com.suhasofficially.vault.ui.AddTransactionDialog
import com.suhasofficially.vault.ui.AddCategoryDialog
import com.suhasofficially.vault.ui.TransactionDetailBottomSheet
import com.suhasofficially.vault.ui.EditTransactionBottomSheet
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*
import com.suhasofficially.vault.ui.*
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.components.XAxis
import android.graphics.drawable.GradientDrawable

enum class SettingsScreenType { NONE, MANAGE_ACCOUNTS, SETTINGS, PERSONALISATION, BACKUP, CURRENCY, CATEGORIES, PROFILE_EDIT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToStats: () -> Unit = {}
) {
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val userPhoto by viewModel.userPhoto.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()

    var showAccountDialog by remember { mutableStateOf(false) }
    var accountToEdit by remember { mutableStateOf<Account?>(null) }
    var accountToDelete by remember { mutableStateOf<Account?>(null) }
    
    var showTxDialog by remember { mutableStateOf(false) }
    var txTypeForDialog by remember { mutableStateOf("expense") }
    var currentSettingsScreen by remember { mutableStateOf(SettingsScreenType.NONE) }
    
    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showEditTxSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }

    val context = LocalContext.current
    val totalBalance = accounts.sumOf { it.balance }

    BackHandler(enabled = currentSettingsScreen != SettingsScreenType.NONE) {
        currentSettingsScreen = when (currentSettingsScreen) {
            SettingsScreenType.SETTINGS -> SettingsScreenType.MANAGE_ACCOUNTS
            SettingsScreenType.PROFILE_EDIT -> SettingsScreenType.MANAGE_ACCOUNTS
            SettingsScreenType.PERSONALISATION -> SettingsScreenType.SETTINGS
            SettingsScreenType.BACKUP -> SettingsScreenType.SETTINGS
            SettingsScreenType.CURRENCY -> SettingsScreenType.SETTINGS
            SettingsScreenType.CATEGORIES -> SettingsScreenType.MANAGE_ACCOUNTS
            SettingsScreenType.MANAGE_ACCOUNTS -> SettingsScreenType.NONE
            else -> SettingsScreenType.NONE
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            "VAULT",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    },
                    actions = {
                        IconButton(onClick = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS }) {
                            Box(
                                modifier = Modifier.size(32.dp).clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (userPhoto.isNotEmpty()) {
                                    AsyncImage(
                                        model = userPhoto,
                                        contentDescription = "Profile",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(accentColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = if (accentColor.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    windowInsets = WindowInsets(top = 0.dp)
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { 
                        txTypeForDialog = "expense"
                        showTxDialog = true 
                    },
                    containerColor = accentColor,
                    contentColor = if (isDarkMode) Color.Black else Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(bottom = 16.dp, end = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Transaction")
                }
            }
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
            ) {
                // Net Worth Section
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "NET WORTH",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                currencySymbol,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            Text(
                                text = formatCurrency(totalBalance, isVisible = isBalanceVisible).toString(),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        
                        IconButton(
                            onClick = { viewModel.toggleBalanceVisibility() },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        ) {
                            Icon(
                                imageVector = if (isBalanceVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle Visibility",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        "Across ${accounts.size} accounts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Accounts Horizontal Scroll
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            AddAccountCard { showAccountDialog = true }
                        }
                        items(accounts) { account ->
                            AccountCard(
                                account = account, 
                                currencySymbol = currencySymbol,
                                isBalanceVisible = isBalanceVisible,
                                isDarkMode = isDarkMode,
                                onClick = { accountToEdit = account }
                            )
                        }
                    }
                }

                // Quick Actions Grid
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionItem(
                            icon = Icons.Default.Payments,
                            label = "Expense",
                            iconColor = RedBalance,
                            modifier = Modifier.weight(1f)
                        ) { 
                            txTypeForDialog = "expense"
                            showTxDialog = true 
                        }
                        QuickActionItem(
                            icon = Icons.Default.AccountBalanceWallet,
                            label = "Income",
                            iconColor = LimeGreen,
                            modifier = Modifier.weight(1f)
                        ) { 
                            txTypeForDialog = "income"
                            showTxDialog = true 
                        }
                        QuickActionItem(
                            icon = Icons.Default.SwapHoriz,
                            label = "Transfer",
                            iconColor = Color(0xFF18FFFF),
                            modifier = Modifier.weight(1f)
                        ) { 
                            txTypeForDialog = "transfer"
                            showTxDialog = true 
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Spending Overview
                item {
                    SpendingOverviewCard(transactions, currencySymbol, isBalanceVisible, isDarkMode, onClick = onNavigateToStats)
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Recent Transactions
                item {
                    Text(
                        "RECENT TRANSACTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                val sortedTransactions = transactions.sortedByDescending { it.date.toLongOrNull() ?: 0L }.take(10)
                val groupedTransactions = groupTransactionsByDate(sortedTransactions)
                
                groupedTransactions.forEach { (dateHeader, transactionsInGroup) ->
                    item {
                        DateHeader(dateHeader, LimeGreen)
                    }
                    items(transactionsInGroup) { transaction ->
                        val category = categories.find { it.name == transaction.category }
                        val account = accounts.find { it.id == transaction.accountId }
                        TransactionListItem(
                            transaction = transaction, 
                            category = category, 
                            account = account, 
                            currencySymbol = currencySymbol, 
                            isDarkMode = isDarkMode, 
                            isVisible = isBalanceVisible,
                            onClick = { selectedTransaction = transaction }
                        )
                    }
                }
                
                item {
                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }

        // Full Screen Overlay for Settings
        if (currentSettingsScreen != SettingsScreenType.NONE) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                when (currentSettingsScreen) {
                    SettingsScreenType.MANAGE_ACCOUNTS -> ManageProfileScreen(
                        userName = userName,
                        userPhoto = userPhoto,
                        accentColor = accentColor,
                        onBack = { currentSettingsScreen = SettingsScreenType.NONE },
                        onSettingsClick = { currentSettingsScreen = SettingsScreenType.SETTINGS },
                        onProfileEditClick = { currentSettingsScreen = SettingsScreenType.PROFILE_EDIT },
                        onCategoriesClick = { currentSettingsScreen = SettingsScreenType.CATEGORIES }
                    )
                    SettingsScreenType.SETTINGS -> SettingsDetailsScreen(
                        viewModel = viewModel,
                        onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS },
                        accentColor = accentColor,
                        onPersonalisationClick = { currentSettingsScreen = SettingsScreenType.PERSONALISATION },
                        onBackupClick = { currentSettingsScreen = SettingsScreenType.BACKUP },
                        onCurrencyClick = { currentSettingsScreen = SettingsScreenType.CURRENCY },
                        onFeedbackClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = "mailto:suhaskuthnikar0p@gmail.com".toUri()
                                putExtra(Intent.EXTRA_SUBJECT, "Vault Feedback")
                            }
                            context.startActivity(intent)
                        }
                    )
                    SettingsScreenType.PROFILE_EDIT -> ProfileEditScreen(
                        userName = userName,
                        userPhoto = userPhoto,
                        accentColor = accentColor,
                        onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS },
                        onSave = { name, photo ->
                            viewModel.updateProfile(name, photo)
                            currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS
                        }
                    )
                    SettingsScreenType.PERSONALISATION -> PersonalisationScreen(
                        viewModel = viewModel,
                        onBack = { currentSettingsScreen = SettingsScreenType.SETTINGS }
                    )
                    SettingsScreenType.BACKUP -> BackupRestoreScreen(
                        viewModel = viewModel,
                        onBack = { currentSettingsScreen = SettingsScreenType.SETTINGS }
                    )
                    SettingsScreenType.CURRENCY -> CurrencyPickerScreen(
                        viewModel = viewModel,
                        onBack = { currentSettingsScreen = SettingsScreenType.SETTINGS }
                    )
                    SettingsScreenType.CATEGORIES -> CategoriesManagementScreen(
                        viewModel = viewModel,
                        onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS }
                    )
                    else -> {}
                }
            }
        }
    }

    if (showAccountDialog) {
        AddAccountDialog(
            onDismiss = { showAccountDialog = false },
            onAdd = { name, type, balance, icon, color, category, accountNumber, creditLimit, billingDate, dueDate ->
                viewModel.addAccount(name, type, balance, icon, color, category, accountNumber, creditLimit, billingDate, dueDate)
                showAccountDialog = false
            }
        )
    }

    if (accountToEdit != null) {
        AddAccountDialog(
            account = accountToEdit,
            onDismiss = { accountToEdit = null },
            onAdd = { name, type, balance, icon, color, category, accountNumber, creditLimit, billingDate, dueDate ->
                viewModel.updateAccount(accountToEdit!!.copy(
                    name = name, type = type, balance = balance, icon = icon,
                    color = color, category = category, accountNumber = accountNumber,
                    creditLimit = creditLimit, billingDate = billingDate, dueDate = dueDate
                ))
                accountToEdit = null
            },
            onDelete = {
                accountToDelete = accountToEdit
                accountToEdit = null
            }
        )
    }

    if (accountToDelete != null) {
        AlertDialog(
            onDismissRequest = { accountToDelete = null },
            title = { Text("Remove Account?", color = RedBalance) },
            text = { Text("Are you sure you want to remove '${accountToDelete?.name}'? This action cannot be undone and will not delete associated transactions (they will show as 'Unknown' account).") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAccount(accountToDelete!!)
                        accountToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedBalance)
                ) {
                    Text("REMOVE", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { accountToDelete = null }) {
                    Text("CANCEL", color = accentColor)
                }
            }
        )
    }

    if (showTxDialog) {
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = accounts,
            initialType = txTypeForDialog,
            onDismiss = { showTxDialog = false },
            onAdd = { name, description, amount, type, category, accId, date, loanId, debtId ->
                viewModel.addTransaction(name, description, amount, type, category, accId, date, loanId = loanId, debtId = debtId)
                showTxDialog = false
            }
        )
    }

    if (selectedTransaction != null) {
        TransactionDetailBottomSheet(
            transaction = selectedTransaction!!,
            category = categories.find { it.name == selectedTransaction?.category },
            account = accounts.find { it.id == selectedTransaction?.accountId },
            debt = debts.find { it.id == selectedTransaction?.debtId },
            loan = loans.find { it.id == selectedTransaction?.loanId },
            currencySymbol = currencySymbol,
            onDismiss = { selectedTransaction = null },
            onDelete = {
                viewModel.deleteTransaction(it)
                selectedTransaction = null
            },
            onEdit = {
                transactionToEdit = it
                showEditTxSheet = true
                selectedTransaction = null
            }
        )
    }

    if (showEditTxSheet && transactionToEdit != null) {
        EditTransactionBottomSheet(
            viewModel = viewModel,
            transaction = transactionToEdit!!,
            onDismiss = {
                showEditTxSheet = false
                transactionToEdit = null
            },
            onSave = { updatedTx ->
                viewModel.updateTransaction(updatedTx)
                showEditTxSheet = false
                transactionToEdit = null
            }
        )
    }
}

fun groupTransactionsByDate(transactions: List<VaultTransaction>): Map<String, List<VaultTransaction>> {
    val grouped = mutableMapOf<String, MutableList<VaultTransaction>>()
    val now = Calendar.getInstance()

    val dateFormat = SimpleDateFormat("dd MMM", Locale.getDefault())
    val dayFormat = SimpleDateFormat("EEEE", Locale.getDefault())

    transactions.forEach { tx ->
        val txTime = tx.date.toLongOrNull() ?: 0L
        val txDate = Calendar.getInstance().apply { timeInMillis = txTime }
        
        val header = when {
            DateUtils.isToday(txTime) -> "TODAY"
            isYesterday(txTime) -> "YESTERDAY"
            isSameWeek(txDate, now) -> dayFormat.format(txDate.time).uppercase()
            else -> dateFormat.format(txDate.time).uppercase()
        }
        
        if (!grouped.containsKey(header)) {
            grouped[header] = mutableListOf()
        }
        grouped[header]?.add(tx)
    }
    return grouped
}

fun isYesterday(time: Long): Boolean {
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val txDate = Calendar.getInstance().apply { timeInMillis = time }
    return yesterday.get(Calendar.YEAR) == txDate.get(Calendar.YEAR) && 
           yesterday.get(Calendar.DAY_OF_YEAR) == txDate.get(Calendar.DAY_OF_YEAR)
}

fun isSameWeek(cal1: Calendar, cal2: Calendar): Boolean {
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
           cal1.get(Calendar.WEEK_OF_YEAR) == cal2.get(Calendar.WEEK_OF_YEAR)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageProfileScreen(
    userName: String,
    userPhoto: String,
    accentColor: Color,
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    onProfileEditClick: () -> Unit,
    onCategoriesClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val placeholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Manage profile", style = MaterialTheme.typography.titleLarge, color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(placeholderColor),
                    contentAlignment = Alignment.Center
                ) {
                    if (userPhoto.isNotEmpty()) {
                        AsyncImage(
                            model = userPhoto,
                            contentDescription = "Profile",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(70.dp),
                            tint = textColor.copy(alpha = 0.4f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Hi, ${userName.ifEmpty { "Suhas" }}!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onProfileEditClick,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, textColor.copy(alpha = 0.3f))
                ) {
                    Text("Manage your profile", color = textColor)
                }
                Spacer(modifier = Modifier.height(32.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ManageItem(Icons.Default.Category, "Categories", onClick = onCategoriesClick)
                    ManageItem(Icons.Default.Settings, "Settings", onClick = onSettingsClick)
                }

                Spacer(modifier = Modifier.height(48.dp))
            }

            // Developer Details Section
            DeveloperInfo(accentColor)
        }
    }
}

@Composable
fun DeveloperInfo(accentColor: Color) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Default.AccountBalanceWallet,
            contentDescription = null,
            modifier = Modifier.size(60.dp),
            tint = accentColor
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Vault",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Designed and Developed by",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        Text(
            "Suhas Kuthnikar",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditScreen(
    userName: String,
    userPhoto: String,
    accentColor: Color,
    onBack: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(userName) }
    var photoUri by remember { mutableStateOf(userPhoto) }
    val context = LocalContext.current
    val textColor = MaterialTheme.colorScheme.onSurface

    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { e.printStackTrace() }
            photoUri = it.toString()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Profile", color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                actions = {
                    TextButton(onClick = { onSave(name, photoUri) }) {
                        Text("SAVE", fontWeight = FontWeight.Bold, color = accentColor)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    .clickable { photoLauncher.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (photoUri.isNotEmpty()) {
                    AsyncImage(
                        model = photoUri,
                        contentDescription = "Profile",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.AddAPhoto,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = textColor.copy(alpha = 0.4f)
                    )
                }
            }
            Text("Tap to change photo", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 8.dp))

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    focusedLabelColor = accentColor,
                    unfocusedTextColor = textColor,
                    focusedTextColor = textColor
                )
            )
        }
    }
}

@Composable
fun ManageItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val bgColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = textColor)
            Spacer(modifier = Modifier.width(16.dp))
            Text(label, color = textColor, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDetailsScreen(
    viewModel: MainViewModel,
    onBack: Unit -> Unit,
    accentColor: Color,
    onPersonalisationClick: () -> Unit,
    onBackupClick: () -> Unit,
    onCurrencyClick: () -> Unit,
    onFeedbackClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.titleLarge, color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
        ) {
            SettingsDetailItem(Icons.Default.Palette, "Personalisation", "Manage themes and accent colors", onClick = onPersonalisationClick)
            
            // App Lock Switch in Settings
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = textColor.copy(alpha = 0.05f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = textColor.copy(alpha = 0.7f))
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("App Lock", color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("Biometric & Device Lock", style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.4f))
                        }
                    }
                    Switch(
                        checked = isBiometricEnabled,
                        onCheckedChange = { viewModel.toggleBiometric(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accentColor,
                            uncheckedThumbColor = Color.Gray,
                            uncheckedTrackColor = textColor.copy(alpha = 0.1f)
                        )
                    )
                }
            }

            SettingsDetailItem(Icons.Default.Backup, "Backup & Restore", "Import or export your data", onClick = onBackupClick)
            SettingsDetailItem(Icons.Default.Language, "Currency", "Change currency symbol", onClick = onCurrencyClick)
            SettingsDetailItem(Icons.Default.Shield, "Privacy & Policy", "App information and version")
            SettingsDetailItem(Icons.Default.Feedback, "Feedback & Beta", "Send us your feedback!", onClick = onFeedbackClick)
            SettingsDetailItem(Icons.Default.Share, "Share Vault", "")

            Spacer(modifier = Modifier.height(16.dp))

            SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.EventNote, "Changelog")
            SettingsDetailSimpleItem(Icons.Default.Info, "Version", "v2026.03.161")
            SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.Article, "Build Number", "202603161")

            Spacer(modifier = Modifier.height(48.dp))

            // Developer Details Section
            DeveloperInfo(accentColor)
        }
    }
}

@Composable
fun SettingsDetailItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (description.isNotEmpty()) {
                    Text(description, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun SettingsDetailSimpleItem(icon: ImageVector, title: String, value: String = "") {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                Spacer(modifier = Modifier.width(16.dp))
                Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
            }
            if (value.isNotEmpty()) {
                Text(value, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalisationScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

    val colors = listOf(
        LimeGreen, Color(0xFFFF5252), Color(0xFF448AFF),
        Color(0xFFFFD740), Color(0xFFE040FB), Color(0xFF18FFFF)
    )

    val textColor = MaterialTheme.colorScheme.onSurface

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Personalisation", color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).padding(16.dp).verticalScroll(rememberScrollState())) {
            Text("THEME", style = MaterialTheme.typography.labelSmall, color = accentColor)
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = textColor.copy(alpha = 0.05f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dark Mode", color = textColor)
                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = { viewModel.toggleTheme(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accentColor,
                            uncheckedThumbColor = Color.Gray,
                            uncheckedTrackColor = textColor.copy(alpha = 0.1f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text("ACCENT COLOR", style = MaterialTheme.typography.labelSmall, color = accentColor)
            Spacer(modifier = Modifier.height(16.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.height(250.dp)
            ) {
                items(colors) { color ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(color)
                            .clickable { viewModel.setAccentColor(color) }
                            .border(
                                width = 3.dp,
                                color = if (accentColor == color) textColor else Color.Transparent,
                                shape = RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (accentColor == color) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = if (color.luminance() > 0.5f) Color.Black else Color.White)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val textColor = MaterialTheme.colorScheme.onSurface

    var showClearDataDialog by remember { mutableStateOf(false) }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let { viewModel.backupData(it, context) } }
    )

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.restoreData(it, context) } }
    )

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri -> uri?.let { viewModel.exportToCsv(it, context) } }
    )

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear all data?") },
            text = { Text("Permanently delete all your data from the app. This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllData()
                        showClearDataDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                ) {
                    Text("CLEAR ALL")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("CANCEL")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Data & Backup", color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        LazyColumn(modifier = Modifier.padding(paddingValues).padding(horizontal = 16.dp)) {
            item {
                Text("Cloud Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = textColor, modifier = Modifier.padding(vertical = 16.dp))

                DataBackupItem(
                    icon = Icons.Default.CloudUpload,
                    title = "Google Drive Backup 🔒",
                    description = "Backup and restore your data to Google Drive",
                    onClick = { backupLauncher.launch("vault_backup_${System.currentTimeMillis()}.vault") }
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text("New Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = textColor, modifier = Modifier.padding(bottom = 16.dp))

                DataBackupItem(
                    icon = Icons.Default.Inventory,
                    title = "Create Local Backup",
                    description = "Save all your data to a backup file",
                    onClick = { backupLauncher.launch("vault_backup_${System.currentTimeMillis()}.vault") }
                )

                DataBackupItem(
                    icon = Icons.Default.Restore,
                    title = "Restore Local Backup",
                    description = "Restore your data from a backup file",
                    onClick = { restoreLauncher.launch(arrayOf("*/*")) }
                )

                DataBackupItem(
                    icon = Icons.Default.TableChart,
                    title = "Export to CSV 🔒",
                    description = "Export your data to a CSV file, Not intended for backup purposes",
                    onClick = { csvLauncher.launch("vault_transactions_${System.currentTimeMillis()}.csv") }
                )

                DataBackupItem(
                    icon = Icons.Default.UploadFile,
                    title = "Import from CSV",
                    description = "Migrate your data from other apps using a standardized CSV template",
                    onClick = { /* TODO: Implement CSV import */ }
                )

                DataBackupItem(
                    icon = Icons.Default.DeleteForever,
                    title = "Clear all data",
                    description = "Permanently delete all your data from the app. This action cannot be undone.",
                    onClick = { showClearDataDialog = true }
                )

                DataBackupItem(
                    icon = Icons.Default.History,
                    title = "History",
                    description = "",
                    onClick = { }
                )
            }
        }
    }
}

@Composable
fun DataBackupItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (description.isNotEmpty()) {
                    Text(description, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyPickerScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val accentColor by viewModel.accentColor.collectAsState()
    val currentSymbol by viewModel.currencySymbol.collectAsState()
    val textColor = MaterialTheme.colorScheme.onSurface

    val currencies = listOf(
        "₹" to "Indian Rupee",
        "$" to "US Dollar",
        "€" to "Euro",
        "£" to "British Pound",
        "¥" to "Japanese Yen",
        "₿" to "Bitcoin",
        "₱" to "Philippine Peso",
        "₩" to "South Korean Won"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Currency", color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        LazyColumn(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            items(currencies) { (symbol, name) ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { viewModel.setCurrency(symbol) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (currentSymbol == symbol) accentColor.copy(alpha = 0.1f) else textColor.copy(alpha = 0.05f)
                    ),
                    border = if (currentSymbol == symbol) BorderStroke(1.dp, accentColor) else null
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(name, color = textColor, style = MaterialTheme.typography.bodyLarge)
                            Text(symbol, color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
                        }
                        if (currentSymbol == symbol) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = accentColor)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesManagementScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val textColor = MaterialTheme.colorScheme.onSurface

    var categoryToEdit by remember { mutableStateOf<Category?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf("All") }

    val filteredCategories = remember(categories, selectedTab) {
        when (selectedTab) {
            "Income" -> categories.filter { it.type == "income" }
            "Expense" -> categories.filter { it.type == "expense" }
            else -> categories
        }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(Color.Transparent)) {
                TopAppBar(
                    title = { Text("Categories", color = textColor) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )

                // Filter Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(textColor.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf("All", "Income", "Expense")
                    tabs.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val activeColor = when (tab) {
                            "Income" -> Color(0xFF4CAF50)
                            "Expense" -> Color(0xFFF44336)
                            else -> accentColor
                        }
                        
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) activeColor.copy(alpha = 0.25f) else Color.Transparent)
                                .clickable { selectedTab = tab }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) activeColor else textColor.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = accentColor,
                contentColor = if (isDarkMode) Color.Black else Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Category")
            }
        }
    ) { paddingValues ->
        LazyColumn(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            items(filteredCategories) { category ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = textColor.copy(alpha = 0.05f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val highlightColor = if (category.type == "income") Color(0xFF4CAF50) else Color(0xFFF44336)
                            CategoryIcon(
                                iconId = category.icon,
                                size = 40.dp,
                                backgroundColors = highlightColor.copy(alpha = 0.2f)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(category.name, color = textColor, style = MaterialTheme.typography.bodyLarge)
                                Text(category.type.replaceFirstChar { it.uppercase() }, color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row {
                            IconButton(onClick = { categoryToEdit = category }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = textColor.copy(alpha = 0.5f))
                            }
                            IconButton(onClick = { viewModel.deleteCategory(category) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RedBalance.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCategoryDialog(
            onDismiss = { showAddDialog = false },
            onSave = {
                viewModel.addCategory(it.name, it.icon, it.type)
                showAddDialog = false
            }
        )
    }

    if (categoryToEdit != null) {
        AddCategoryDialog(
            category = categoryToEdit,
            onDismiss = { categoryToEdit = null },
            onSave = {
                viewModel.updateCategory(it)
                categoryToEdit = null
            }
        )
    }
}

@Composable
fun AddAccountCard(onClick: () -> Unit) {
    val textColor = MaterialTheme.colorScheme.onSurface
    
    Box(
        modifier = Modifier
            .width(80.dp)
            .height(160.dp)
            .padding(vertical = 4.dp)
            .drawBehind {
                val stroke = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                )
                drawRoundRect(
                    color = textColor.copy(alpha = 0.2f),
                    style = stroke,
                    cornerRadius = CornerRadius(24.dp.toPx())
                )
            }
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = textColor.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Add",
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
fun AccountCard(
    account: Account,
    currencySymbol: String,
    isBalanceVisible: Boolean,
    isDarkMode: Boolean,
    onClick: () -> Unit
) {
    val accountColor = try {
        Color(account.color.toColorInt())
    } catch (e: Exception) {
        MaterialTheme.colorScheme.primary
    }

    GlassCard(
        modifier = Modifier
            .width(150.dp)
            .height(160.dp)
            .clickable { onClick() },
        isDarkMode = isDarkMode,
        tintColor = accountColor
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Account Icon
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
                    .align(Alignment.TopStart),
                contentAlignment = Alignment.Center
            ) {
                Text(account.icon, fontSize = 16.sp)
            }

            // Status dot
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (account.balance < 0) RedBalance else Color(0xFFC6FF00))
                    .align(Alignment.TopEnd)
            )

            Column(
                modifier = Modifier.fillMaxSize().padding(top = 40.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        account.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Text(
                        text = formatCurrency(account.balance, currencySymbol, isVisible = isBalanceVisible),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        account.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
fun QuickActionItem(
    icon: ImageVector,
    label: String,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(iconColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun SpendingOverviewCard(
    transactions: List<VaultTransaction>,
    currencySymbol: String,
    isBalanceVisible: Boolean,
    isDarkMode: Boolean,
    onClick: () -> Unit = {}
) {
    var selectedTimeFrame by remember { mutableStateOf("W") }
    
    val filteredTransactions = remember(transactions, selectedTimeFrame) {
        val startTime = when (selectedTimeFrame) {
            "W" -> Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
            "M" -> Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -28) }.timeInMillis
            "Y" -> Calendar.getInstance().apply { add(Calendar.YEAR, -1) }.timeInMillis
            else -> 0L
        }
        transactions.filter { (it.date.toLongOrNull() ?: 0L) >= startTime }
    }

    val totalExpense = filteredTransactions.filter { it.type == "expense" }.sumOf { it.amount }
    val totalIncome = filteredTransactions.filter { it.type == "income" }.sumOf { it.amount }
    
    GlassCard(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        isDarkMode = isDarkMode
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "OVERVIEW",
                    style = MaterialTheme.typography.labelSmall,
                    color = LimeGreen,
                    letterSpacing = 1.sp
                )
                
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        .padding(2.dp)
                ) {
                    listOf("W", "M", "Y").forEach { time ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selectedTimeFrame == time) LimeGreen else Color.Transparent)
                                .clickable { selectedTimeFrame = time }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                time,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedTimeFrame == time) Color.Black else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Line Chart
            TransactionLineChart(transactions, isDarkMode, currencySymbol, selectedTimeFrame)
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "Total Spent",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        formatCurrency(totalExpense, currencySymbol, isVisible = isBalanceVisible),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RedBalance
                    )
                }
                
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "Total Income",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        formatCurrency(totalIncome, currencySymbol, isVisible = isBalanceVisible),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LimeGreen
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionLineChart(transactions: List<VaultTransaction>, isDarkMode: Boolean, currencySymbol: String, timeFrame: String) {
    val labels = mutableListOf<String>()
    val incomeEntries = mutableListOf<Entry>()
    val expenseEntries = mutableListOf<Entry>()
    
    when (timeFrame) {
        "W" -> {
            val df = SimpleDateFormat("EEE", Locale.getDefault())
            for (i in 6 downTo 0) {
                val date = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -i) }
                labels.add(df.format(date.time))
                
                val start = Calendar.getInstance().apply { time = date.time; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                val end = Calendar.getInstance().apply { time = date.time; set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999) }.timeInMillis
                
                val dayTxs = transactions.filter { (it.date.toLongOrNull() ?: 0L) in start..end }
                incomeEntries.add(Entry((6 - i).toFloat(), dayTxs.filter { it.type == "income" }.sumOf { it.amount }.toFloat()))
                expenseEntries.add(Entry((6 - i).toFloat(), dayTxs.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()))
            }
        }
        "M" -> {
            // Group by Week numbers for the month (last 4 weeks)
            for (i in 0..3) {
                labels.add("Week ${i + 1}")
                
                val start = Calendar.getInstance().apply { 
                    add(Calendar.DAY_OF_YEAR, -(3 - i) * 7 - 6)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                
                val end = Calendar.getInstance().apply { 
                    add(Calendar.DAY_OF_YEAR, -(3 - i) * 7)
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                
                val weekTxs = transactions.filter { (it.date.toLongOrNull() ?: 0L) in start..end }
                incomeEntries.add(Entry(i.toFloat(), weekTxs.filter { it.type == "income" }.sumOf { it.amount }.toFloat()))
                expenseEntries.add(Entry(i.toFloat(), weekTxs.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()))
            }
        }
        "Y" -> {
            val df = SimpleDateFormat("MMM", Locale.getDefault())
            for (i in 11 downTo 0) {
                val date = Calendar.getInstance().apply { add(Calendar.MONTH, -i) }
                labels.add(df.format(date.time))
                
                val start = Calendar.getInstance().apply { 
                    time = date.time
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) 
                }.timeInMillis
                
                val end = Calendar.getInstance().apply { 
                    time = date.time
                    set(Calendar.DAY_OF_MONTH, this.getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999) 
                }.timeInMillis
                
                val monthTxs = transactions.filter { (it.date.toLongOrNull() ?: 0L) in start..end }
                incomeEntries.add(Entry((11 - i).toFloat(), monthTxs.filter { it.type == "income" }.sumOf { it.amount }.toFloat()))
                expenseEntries.add(Entry((11 - i).toFloat(), monthTxs.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()))
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            LineChart(ctx).apply {
                description.isEnabled = false
                legend.isEnabled = false
                setTouchEnabled(true)
                setPinchZoom(false)
                setDrawGridBackground(false)
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    setDrawGridLines(false)
                    setDrawAxisLine(false)
                    textColor = if (isDarkMode) android.graphics.Color.GRAY else android.graphics.Color.DKGRAY
                    valueFormatter = object : ValueFormatter() {
                        override fun getFormattedValue(value: Float): String {
                            return labels.getOrNull(value.toInt()) ?: ""
                        }
                    }
                    granularity = 1f
                }
                axisLeft.apply {
                    setDrawGridLines(true)
                    setDrawAxisLine(false)
                    gridColor = if (isDarkMode) android.graphics.Color.parseColor("#1AFFFFFF") else android.graphics.Color.parseColor("#1A000000")
                    textColor = if (isDarkMode) android.graphics.Color.GRAY else android.graphics.Color.DKGRAY
                    setLabelCount(5, true)
                    valueFormatter = object : ValueFormatter() {
                        override fun getFormattedValue(value: Float): String {
                            return if (value >= 1000) "${currencySymbol}${String.format("%.1fk", value/1000)}" else "$currencySymbol${value.toInt()}"
                        }
                    }
                }
                axisRight.isEnabled = false
                setExtraOffsets(0f, 0f, 0f, 10f)
            }
        },
        update = { chart ->
            val incomeDataSet = LineDataSet(incomeEntries, "Income").apply {
                color = android.graphics.Color.parseColor("#99CC00")
                setCircleColor(android.graphics.Color.parseColor("#99CC00"))
                lineWidth = 2.5f
                circleRadius = 3.5f
                setDrawCircleHole(false)
                valueTextSize = 0f
                setDrawFilled(true)
                mode = LineDataSet.Mode.HORIZONTAL_BEZIER
                fillDrawable = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(android.graphics.Color.parseColor("#4D99CC00"), android.graphics.Color.TRANSPARENT)
                )
            }
            
            val expenseDataSet = LineDataSet(expenseEntries, "Expense").apply {
                color = android.graphics.Color.parseColor("#FF5252")
                setCircleColor(android.graphics.Color.parseColor("#FF5252"))
                lineWidth = 2.5f
                circleRadius = 3.5f
                setDrawCircleHole(false)
                valueTextSize = 0f
                setDrawFilled(false)
                mode = LineDataSet.Mode.HORIZONTAL_BEZIER
            }
            
            chart.data = LineData(incomeDataSet, expenseDataSet)
            chart.invalidate()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    )
}
