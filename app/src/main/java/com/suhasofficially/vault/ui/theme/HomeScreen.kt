package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.TransactionDetailBottomSheet
import com.suhasofficially.vault.ui.EditTransactionBottomSheet
import com.suhasofficially.vault.ui.AddAccountScreen
import com.suhasofficially.vault.ui.EditAccountScreen
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.ThemeMode
import java.text.SimpleDateFormat
import java.util.*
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
import androidx.compose.ui.graphics.toArgb

enum class SettingsScreenType { NONE, MANAGE_ACCOUNTS, SETTINGS, PERSONALISATION, BACKUP, CURRENCY, CATEGORIES, PROFILE_EDIT, ADD_ACCOUNT, EDIT_ACCOUNT, BACKUP_HISTORY, NOTIFICATIONS, PRIVACY_POLICY, CHANGELOG }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToStats: () -> Unit = {},
    onNavigateToBudget: () -> Unit = {},
    onNavigateToBills: () -> Unit = {},
    onNavigateToRecurring: () -> Unit = {},
    externalSettingsScreen: SettingsScreenType = SettingsScreenType.NONE,
    onSettingsScreenChange: (SettingsScreenType) -> Unit = {},
    onAccountIdToEditChange: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val budgets by viewModel.budgets.collectAsState(initial = emptyList())
    val upcomingBills by viewModel.upcomingBills.collectAsState(initial = emptyList())
    val upcomingRecurring by viewModel.upcomingRecurring.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val savingsGoals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val userPhoto by viewModel.userPhoto.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()

    var showTxDialog by remember { mutableStateOf(false) }
    var txTypeForDialog by remember { mutableStateOf("expense") }

    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showEditTxSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }

    val totalBalance = accounts.sumOf { it.balance }

    // Theme-based primary color (already darkened for Light mode in VaultTheme)
    val currentAccent = MaterialTheme.colorScheme.primary

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            "VAULT",
                            style = MaterialTheme.typography.labelSmall,
                            color = currentAccent
                        )
                    },
                    navigationIcon = {
                        Image(
                            painter = painterResource(id = R.drawable.vault_),
                            contentDescription = "Logo",
                            modifier = Modifier
                                .size(70.dp)
                                .padding(start = 12.dp)
                        )
                    },
                    actions = {
                        IconButton(onClick = { onSettingsScreenChange(SettingsScreenType.MANAGE_ACCOUNTS) }) {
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
                                        modifier = Modifier.fillMaxSize().background(currentAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(18.dp))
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
                    containerColor = currentAccent,
                    contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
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
                        stringResource(R.string.home_net_worth),
                        style = MaterialTheme.typography.labelSmall,
                        color = currentAccent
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
                                text = formatCurrency(totalBalance, currencySymbol = "", isVisible = isBalanceVisible).toString(),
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
                        stringResource(R.string.home_across_accounts, accounts.size),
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
                            AddAccountCard { onSettingsScreenChange(SettingsScreenType.ADD_ACCOUNT) }
                        }
                        items(accounts) { account ->
                            AccountCardView(
                                account = account,
                                isBalanceVisible = isBalanceVisible,
                                currencySymbol = currencySymbol,
                                isSmall = true,
                                modifier = Modifier.width(160.dp).height(157.dp),
                                accentColor = currentAccent,
                                onClick = {
                                    onAccountIdToEditChange(account.id)
                                    onSettingsScreenChange(SettingsScreenType.EDIT_ACCOUNT)
                                }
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
                            icon = Icons.Default.CallMade,
                            label = stringResource(R.string.home_action_expense),
                            iconColor = if (isDarkMode) RedBalance else LightExpense,
                            modifier = Modifier.weight(1f)
                        ) {
                            txTypeForDialog = "expense"
                            showTxDialog = true
                        }
                        QuickActionItem(
                            icon = Icons.Default.CallReceived,
                            label = stringResource(R.string.home_action_income),
                            iconColor = if (isDarkMode) currentAccent else LightIncome,
                            modifier = Modifier.weight(1f)
                        ) {
                            txTypeForDialog = "income"
                            showTxDialog = true
                        }
                        QuickActionItem(
                            icon = Icons.Default.SwapHoriz,
                            label = stringResource(R.string.home_action_transfer),
                            iconColor = if (isDarkMode) Color(0xFF18FFFF) else LightTransfer,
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
                    SpendingOverviewCard(transactions, currencySymbol, isBalanceVisible, isDarkMode, currentAccent, onClick = onNavigateToStats)
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // New Sections: Bills, Recurring, Budget
                item {
                    UpcomingBillsSection(
                        bills = upcomingBills,
                        currencySymbol = currencySymbol,
                        isDarkMode = isDarkMode,
                        accentColor = currentAccent,
                        onSeeAllClick = onNavigateToBills,
                        onBillClick = { /* Can add direct bill action here if needed */ }
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    UpcomingRecurringSection(
                        recurring = upcomingRecurring,
                        currencySymbol = currencySymbol,
                        isDarkMode = isDarkMode,
                        accentColor = currentAccent,
                        onSeeAllClick = onNavigateToRecurring
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    BudgetStatusCard(
                        budgets = budgets,
                        transactions = transactions,
                        categories = categories,
                        currencySymbol = currencySymbol,
                        isDarkMode = isDarkMode,
                        accentColor = currentAccent,
                        onSeeAllClick = onNavigateToBudget
                    )
                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }
    }

    if (showTxDialog) {
        AddTransactionDialog(
            viewModel = viewModel,
            accounts = accounts,
            initialType = txTypeForDialog,
            onDismiss = { showTxDialog = false },
            onAdd = { id, name, description, amount, type, category, accId, date, linkedGoalId, loanId, debtId, receiptImagePath ->
                viewModel.addTransaction(name, description, amount, type, category, accId, date, linkedGoalId = linkedGoalId, loanId = loanId, debtId = debtId, receiptImagePath = receiptImagePath, id = id)
                Toast.makeText(context, "Transaction added ✓", Toast.LENGTH_SHORT).show()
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
            goal = savingsGoals.find { it.id == selectedTransaction?.linkedGoalId },
            currencySymbol = currencySymbol,
            accentColor = currentAccent,
            onDismiss = { selectedTransaction = null },
            onDelete = {
                viewModel.deleteTransaction(it)
                Toast.makeText(context, "Transaction deleted", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(context, "Transaction updated ✓", Toast.LENGTH_SHORT).show()
                showEditTxSheet = false
                transactionToEdit = null
            }
        )
    }
}

fun groupTransactionsByDate(transactions: List<VaultTransaction>): Map<String, List<VaultTransaction>> {
    val grouped = mutableMapOf<String, MutableList<VaultTransaction>>()

    transactions.forEach { tx ->
        val header = VaultDateUtils.formatDateHeader(tx.date)

        if (!grouped.containsKey(header)) {
            grouped[header] = mutableListOf()
        }
        grouped[header]?.add(tx)
    }
    return grouped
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
    val isDarkMode = textColor.luminance() > 0.5f
    val currentAccent = MaterialTheme.colorScheme.primary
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
            DeveloperInfo(currentAccent)
        }
    }
}

@Composable
fun DeveloperInfo(accentColor: Color) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.vault_),
            contentDescription = null,
            modifier = Modifier.size(120.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Vault",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
        Text(
            "Designed and Developed by",
            style = MaterialTheme.typography.bodyMedium,
            color = textColor.copy(alpha = 0.6f)
        )
        Text(
            "Suhas Kuthnikar",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = textColor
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
    val isDarkMode = textColor.luminance() > 0.5f
    val currentAccent = MaterialTheme.colorScheme.primary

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
                        Text("SAVE", fontWeight = FontWeight.Bold, color = currentAccent)
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.padding(paddingValues).padding(16.dp).fillMaxSize(),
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
                    focusedBorderColor = currentAccent,
                    focusedLabelColor = currentAccent,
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
    onBack: () -> Unit,
    accentColor: Color,
    onPersonalisationClick: () -> Unit,
    onBackupClick: () -> Unit,
    onCurrencyClick: () -> Unit,
    onFeedbackClick: () -> Unit,
    onNotificationsClick: () -> Unit = {},
    onPrivacyPolicyClick: () -> Unit = {},
    onChangelogClick: () -> Unit = {}
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = MaterialTheme.colorScheme.primary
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
            // Group 1: Preferences & Tools
            SettingsSection(title = "PREFERENCES & TOOLS", accentColor = currentAccent) {
                SettingsDetailItemInGroup(Icons.Default.Palette, "Personalisation", "Themes and colors", onClick = onPersonalisationClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Notifications, "Notifications & Reminders", "Daily review and bill alerts", onClick = onNotificationsClick)
                SettingsDivider()

                // App Lock Row in Group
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
                            checkedTrackColor = currentAccent,
                            uncheckedThumbColor = Color.Gray,
                            uncheckedTrackColor = textColor.copy(alpha = 0.1f)
                        )
                    )
                }
                SettingsDivider()

                SettingsDetailItemInGroup(Icons.Default.Backup, "Backup & Restore", "Import or export your data", onClick = onBackupClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Language, "Currency", "Change currency symbol", onClick = onCurrencyClick)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Group 2: Support & Sharing
            SettingsSection(title = "SUPPORT & SHARING", accentColor = currentAccent) {
                SettingsDetailItemInGroup(Icons.Default.Shield, "Privacy & Policy", "App information and version", onClick = onPrivacyPolicyClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Feedback, "Feedback & Beta", "Send us your feedback!", onClick = onFeedbackClick)
                SettingsDivider()
                SettingsDetailItemInGroup(Icons.Default.Share, "Share Vault", "Spread the word", onClick = {})
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Group 3: About App
            SettingsSection(title = "ABOUT VAULT", accentColor = currentAccent) {
                SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.EventNote, "Changelog", onClick = onChangelogClick)
                SettingsDivider()
                SettingsDetailSimpleItem(Icons.Default.Info, "Version", "v2026.04.161")
                SettingsDivider()
                SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.Article, "Build Number", "202604161")
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Developer Details Section
            DeveloperInfo(currentAccent)
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    accentColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val containerColor = if (isDarkMode) textColor.copy(alpha = 0.08f) else textColor.copy(alpha = 0.05f)

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = containerColor
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    )
}

@Composable
fun SettingsDetailItemInGroup(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = textColor.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (description.isNotEmpty()) {
                Text(description, color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
            }
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = textColor.copy(alpha = 0.3f), modifier = Modifier.size(12.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = MaterialTheme.colorScheme.primary

    val isDailyReminderEnabled by viewModel.isDailyReminderEnabled.collectAsState()
    val reminderTime by viewModel.reminderTime.collectAsState()
    val isBillReminderEnabled by viewModel.isBillReminderEnabled.collectAsState()
    val defaultReminderOffset by viewModel.defaultReminderOffset.collectAsState()
    val isNotificationSoundEnabled by viewModel.isNotificationSoundEnabled.collectAsState()
    val isNotificationVibrateEnabled by viewModel.isNotificationVibrateEnabled.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications", color = textColor) },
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
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = textColor.copy(alpha = 0.05f))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Daily transaction reminder
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily transaction reminder", color = textColor, style = MaterialTheme.typography.bodyLarge)
                            Text("Get a reminder every day to review or record your transactions.", color = textColor.copy(alpha = 0.5f), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = isDailyReminderEnabled,
                            onCheckedChange = { viewModel.setDailyReminderEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Reminder time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reminder time", color = textColor, style = MaterialTheme.typography.bodyLarge)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(textColor.copy(alpha = 0.05f))
                                .clickable {
                                    val parts = reminderTime.split(":")
                                    TimePickerDialog(context, { _, h, m ->
                                        viewModel.setReminderTime(String.format("%02d:%02d", h, m))
                                    }, parts[0].toInt(), parts[1].toInt(), true).show()
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(reminderTime, color = textColor)
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp), color = textColor.copy(alpha = 0.1f))

                    // Bill reminders
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bill reminders", color = textColor, style = MaterialTheme.typography.bodyLarge)
                            Text("Get notified before bills are due.", color = textColor.copy(alpha = 0.5f), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = isBillReminderEnabled,
                            onCheckedChange = { viewModel.setBillReminderEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Default reminder offsets", color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val offsets = listOf("Day-of" to 0, "1 day before" to 1, "3 days before" to 3, "7 days before" to 7)
                        offsets.forEach { (label, value) ->
                            val isSelected = defaultReminderOffset == value
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (isSelected) currentAccent else textColor.copy(alpha = 0.05f))
                                    .clickable { viewModel.setDefaultReminderOffset(value) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) (if (currentAccent.luminance() > 0.5f) Color.Black else Color.White) else textColor.copy(alpha = 0.6f),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp), color = textColor.copy(alpha = 0.1f))

                    // Sound
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sound", color = textColor, style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = isNotificationSoundEnabled,
                            onCheckedChange = { viewModel.setNotificationSoundEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Vibrate
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Vibrate", color = textColor, style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = isNotificationVibrateEnabled,
                            onCheckedChange = { viewModel.setNotificationVibrateEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = currentAccent)
                        )
                    }
                }
            }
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
fun SettingsDetailSimpleItem(
    icon: ImageVector,
    title: String,
    value: String = "",
    onClick: (() -> Unit)? = null
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = textColor.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.width(16.dp))
            Text(title, color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        if (value.isNotEmpty()) {
            Text(value, color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalisationScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val themeMode by viewModel.themeMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

//    val colors = listOf(
//        LimeGreen, Color(0xFFFF5252), Color(0xFF448AFF),
//        Color(0xFFFFD740), Color(0xFF263238), Color(0xFFFE752F),
//        Color(0xFF00C853), Color(0xFF2962FF), Color(0xFF00B8D4), // Cyan
//        Color(0xFFFFAB00), Color(0xFF6C63FF),
//        )

    val colors = listOf(
        LimeGreen,         // Lime
        Color(0xFFFE752F), // Orange
        Color(0xFF448AFF), // Blue

        Color(0xFF6C63FF), // Purple
        Color(0xFF00B8D4), // Cyan
        Color(0xFFFFD740), // Yellow

        Color(0xFF00C853), // Emerald
        Color(0xFFFF5252), // Red
        Color(0xFFFFAB00), // Amber

        Color(0xFF9E9E9E), // Gray
        Color(0xFF607D8B), // Steel
        Color(0xFF263238), // Monochrome
    )

    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = MaterialTheme.colorScheme.primary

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
        Column(modifier = Modifier.padding(paddingValues).padding(16.dp)) {
            Text("THEME", style = MaterialTheme.typography.labelSmall, color = currentAccent)
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, textColor.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeOptionItem(
                    icon = Icons.Default.Smartphone,
                    label = "Follow System",
                    isSelected = themeMode == ThemeMode.SYSTEM,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) }
                )
                ThemeOptionItem(
                    icon = Icons.Default.WbSunny,
                    label = "Light",
                    isSelected = themeMode == ThemeMode.LIGHT,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) }
                )
                ThemeOptionItem(
                    icon = Icons.Default.Brightness2,
                    label = "Dark",
                    isSelected = themeMode == ThemeMode.DARK,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setThemeMode(ThemeMode.DARK) }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text("ACCENT COLOR", style = MaterialTheme.typography.labelSmall, color = currentAccent)
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val chunkedColors = colors.chunked(3)
                chunkedColors.forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowColors.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.5f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(color)
                                    .clickable { viewModel.setAccentColor(color) }
                                    .border(
                                        width = 3.dp,
                                        color = if (accentColor == color) (if (accentColor.luminance() > 0.5f && MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White) else Color.Transparent,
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
    }
}

@Composable
fun ThemeOptionItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) textColor.copy(alpha = 0.05f) else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.4f),
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.4f),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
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
    val currentAccent = MaterialTheme.colorScheme.primary

    var categoryToEdit by remember { mutableStateOf<Category?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf("Income") }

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
                    val tabs = listOf("Income", "Expense")
                    tabs.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val activeColor = when (tab) {
                            "Income" -> Color(0xFF4CAF50)
                            "Expense" -> Color(0xFFF44336)
                            else -> currentAccent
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
                containerColor = currentAccent,
                contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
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
                            val iconColor = try {
                                Color(android.graphics.Color.parseColor(category.color))
                            } catch (e: Exception) {
                                accentColor
                            }
                            CategoryIcon(
                                iconId = category.icon,
                                size = 40.dp,
                                backgroundColors = iconColor.copy(alpha = 0.2f),
                                categoryColor = category.color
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
                viewModel.addCategory(it.name, it.icon, it.type, it.color)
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
fun QuickActionItem(
    icon: ImageVector,
    label: String,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val bgColor = if (isDarkMode) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f) else Color(0xFFF0F0F0)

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
    accentColor: Color,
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
    val currentAccent = MaterialTheme.colorScheme.primary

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
                    color = currentAccent,
                    letterSpacing = 1.sp
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        .padding(2.dp)
                ) {
                    listOf("W", "M", "Y").forEach { time ->
                        val isSelected = selectedTimeFrame == time
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isSelected) currentAccent else Color.Transparent)
                                .clickable { selectedTimeFrame = time }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                time,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) (if (currentAccent.luminance() > 0.5f) Color.Black else Color.White) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Line Chart
            TransactionLineChart(transactions, isDarkMode, currencySymbol, selectedTimeFrame, currentAccent)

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
                        formatCurrency(totalExpense, currencySymbol = currencySymbol, isVisible = isBalanceVisible),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkMode) RedBalance else LightExpense
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "Total Income",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        formatCurrency(totalIncome, currencySymbol = currencySymbol, isVisible = isBalanceVisible),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkMode) accentColor else currentAccent
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionLineChart(transactions: List<VaultTransaction>, isDarkMode: Boolean, currencySymbol: String, timeFrame: String, accentColor: Color) {
    val labels = mutableListOf<String>()
    val incomeEntries = mutableListOf<Entry>()
    val expenseEntries = mutableListOf<Entry>()
    val currentAccent = accentColor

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

    val accentHex = String.format("#%06X", (0xFFFFFF and currentAccent.toArgb()))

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
                color = android.graphics.Color.parseColor(accentHex)
                setCircleColor(android.graphics.Color.parseColor(accentHex))
                lineWidth = 2.5f
                circleRadius = 3.5f
                setDrawCircleHole(false)
                valueTextSize = 0f
                setDrawFilled(true)
                mode = LineDataSet.Mode.HORIZONTAL_BEZIER
                fillDrawable = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(android.graphics.Color.parseColor("#4D" + accentHex.removePrefix("#")), android.graphics.Color.TRANSPARENT)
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

            // FIX: Update xAxis formatter in update{}
            // so it refreshes when timeFrame changes
            chart.xAxis.apply {
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float): String {
                        return labels.getOrNull(value.toInt()) ?: ""
                    }
                }
                labelCount = labels.size
                axisMinimum = -0.5f
                axisMaximum = labels.size - 0.5f
                textColor = if (isDarkMode) android.graphics.Color.GRAY else android.graphics.Color.DKGRAY
            }

            chart.data = LineData(incomeDataSet, expenseDataSet)
            chart.notifyDataSetChanged()
            chart.invalidate()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    )
}
