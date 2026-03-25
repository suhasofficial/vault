package com.suhasofficially.vault.ui.theme

import android.content.Intent
import android.net.Uri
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
import coil.compose.AsyncImage
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.AddAccountDialog
import com.suhasofficially.vault.ui.AddTransactionDialog
import com.suhasofficially.vault.ui.AddCategoryDialog
import com.suhasofficially.vault.viewmodel.MainViewModel

enum class SettingsScreenType { NONE, MANAGE_ACCOUNTS, SETTINGS, PERSONALISATION, BACKUP, CURRENCY, CATEGORIES, PROFILE_EDIT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val userPhoto by viewModel.userPhoto.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    var showAccountDialog by remember { mutableStateOf(false) }
    var accountToEdit by remember { mutableStateOf<Account?>(null) }
    var accountToDelete by remember { mutableStateOf<Account?>(null) }
    
    var showTxDialog by remember { mutableStateOf(false) }
    var currentSettingsScreen by remember { mutableStateOf(SettingsScreenType.NONE) }

    val context = LocalContext.current
    val totalBalance = accounts.sumOf { it.balance }

    BackHandler(enabled = currentSettingsScreen != SettingsScreenType.NONE) {
        currentSettingsScreen = when (currentSettingsScreen) {
            SettingsScreenType.SETTINGS -> SettingsScreenType.MANAGE_ACCOUNTS
            SettingsScreenType.PROFILE_EDIT -> SettingsScreenType.MANAGE_ACCOUNTS
            SettingsScreenType.PERSONALISATION -> SettingsScreenType.SETTINGS
            SettingsScreenType.BACKUP -> SettingsScreenType.SETTINGS
            SettingsScreenType.CURRENCY -> SettingsScreenType.SETTINGS
            SettingsScreenType.CATEGORIES -> SettingsScreenType.SETTINGS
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
                                        Icon(Icons.Default.Person, contentDescription = null, tint = if (isDarkMode) Color.Black else Color.White, modifier = Modifier.size(18.dp))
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
                    onClick = { showTxDialog = true },
                    containerColor = accentColor,
                    contentColor = if (accentColor.luminance() > 0.5f) Color.Black else Color.White,
                    shape = CircleShape,
                    modifier = Modifier.padding(bottom = 16.dp, end = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Transaction")
                }
            }
        ) { paddingValues ->
            LazyColumn(
                modifier = modifier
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
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            currencySymbol,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Text(
                            formatCurrency(totalBalance),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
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
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item {
                            AddAccountCard(isDarkMode) { showAccountDialog = true }
                        }
                        items(accounts) { account ->
                            AccountCard(
                                account = account, 
                                isDarkMode = isDarkMode, 
                                currencySymbol = currencySymbol,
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
                        QuickActionItem("💸", "Expense", isDarkMode, Modifier.weight(1f)) { showTxDialog = true }
                        QuickActionItem("💰", "Income", isDarkMode, Modifier.weight(1f)) { showTxDialog = true }
                        QuickActionItem("🔁", "Transfer", isDarkMode, Modifier.weight(1f)) { /* TODO */ }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Spending Overview
                item {
                    SpendingOverviewCard(transactions, currencySymbol, isDarkMode, accentColor)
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

                items(transactions.sortedByDescending { it.date.toLongOrNull() ?: 0L }.take(10)) { transaction ->
                    val category = categories.find { it.name == transaction.category }
                    val account = accounts.find { it.id == transaction.accountId }
                    TransactionListItem(transaction, category, account, currencySymbol, isDarkMode)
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
                        isDarkMode = isDarkMode,
                        onBack = { currentSettingsScreen = SettingsScreenType.NONE },
                        onSettingsClick = { currentSettingsScreen = SettingsScreenType.SETTINGS },
                        onProfileEditClick = { currentSettingsScreen = SettingsScreenType.PROFILE_EDIT },
                        onAddAccountClick = {
                            currentSettingsScreen = SettingsScreenType.NONE
                            showAccountDialog = true
                        }
                    )
                    SettingsScreenType.SETTINGS -> SettingsDetailsScreen(
                        onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS },
                        accentColor = accentColor,
                        onPersonalisationClick = { currentSettingsScreen = SettingsScreenType.PERSONALISATION },
                        onBackupClick = { currentSettingsScreen = SettingsScreenType.BACKUP },
                        onCurrencyClick = { currentSettingsScreen = SettingsScreenType.CURRENCY },
                        onCategoriesClick = { currentSettingsScreen = SettingsScreenType.CATEGORIES },
                        onFeedbackClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:suhaskuthnikar0p@gmail.com")
                                putExtra(Intent.EXTRA_SUBJECT, "Vault Feedback")
                            }
                            context.startActivity(intent)
                        }
                    )
                    SettingsScreenType.PROFILE_EDIT -> ProfileEditScreen(
                        userName = userName,
                        userPhoto = userPhoto,
                        isDarkMode = isDarkMode,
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
                        onBack = { currentSettingsScreen = SettingsScreenType.SETTINGS }
                    )
                    else -> {}
                }
            }
        }
    }

    if (showAccountDialog) {
        AddAccountDialog(
            onDismiss = { showAccountDialog = false },
            onAdd = { name, type, balance, icon ->
                viewModel.addAccount(name, type, balance, icon)
                showAccountDialog = false
            }
        )
    }

    if (accountToEdit != null) {
        AddAccountDialog(
            account = accountToEdit,
            onDismiss = { accountToEdit = null },
            onAdd = { name, type, balance, icon ->
                viewModel.updateAccount(accountToEdit!!.copy(name = name, type = type, balance = balance, icon = icon))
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
            onDismiss = { showTxDialog = false },
            onAdd = { name, amount, type, category, accId, date ->
                viewModel.addTransaction(name, amount, type, category, accId, date)
                showTxDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageProfileScreen(
    userName: String,
    userPhoto: String,
    accentColor: Color,
    isDarkMode: Boolean,
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    onProfileEditClick: () -> Unit,
    onAddAccountClick: () -> Unit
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
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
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
                ManageItem(Icons.Default.Add, "Add another account", isDarkMode, onClick = onAddAccountClick)
                ManageItem(Icons.Default.Settings, "Settings", isDarkMode, onClick = onSettingsClick)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditScreen(
    userName: String,
    userPhoto: String,
    isDarkMode: Boolean,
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
fun ManageItem(icon: ImageVector, label: String, isDarkMode: Boolean, onClick: () -> Unit) {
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
    onBack: () -> Unit,
    accentColor: Color,
    onPersonalisationClick: () -> Unit,
    onBackupClick: () -> Unit,
    onCurrencyClick: () -> Unit,
    onCategoriesClick: () -> Unit,
    onFeedbackClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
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
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            SettingsDetailItem(Icons.Default.Palette, "Personalisation", "Manage themes and accent colors", onClick = onPersonalisationClick)
            SettingsDetailItem(Icons.Default.Backup, "Backup & Restore", "Import or export your data", onClick = onBackupClick)
            SettingsDetailItem(Icons.Default.Language, "Currency", "Change currency symbol", onClick = onCurrencyClick)
            SettingsDetailItem(Icons.Default.Category, "Categories", "Add, edit or remove categories", onClick = onCategoriesClick)
            SettingsDetailItem(Icons.Default.Shield, "Privacy & Policy", "App information and version")
            SettingsDetailItem(Icons.Default.Feedback, "Feedback & Beta", "Send us your feedback!", onClick = onFeedbackClick)
            SettingsDetailItem(Icons.Default.Share, "Share Vault", "")
            
            Spacer(modifier = Modifier.height(16.dp))
            
            SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.EventNote, "Changelog")
            SettingsDetailSimpleItem(Icons.Default.Info, "Version", "v2026.03.161")
            SettingsDetailSimpleItem(Icons.AutoMirrored.Filled.Article, "Build Number", "202603161")

            Spacer(modifier = Modifier.height(48.dp))
            
            // Developer Details Section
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
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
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
                        colors = SwitchDefaults.colors(checkedThumbColor = accentColor)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text("ACCENT COLOR", style = MaterialTheme.typography.labelSmall, color = accentColor)
            Spacer(modifier = Modifier.height(16.dp))
            
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val textColor = MaterialTheme.colorScheme.onSurface

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let { viewModel.backupData(it, context) } }
    )

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.restoreData(it, context) } }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup & Restore", color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth().clickable { backupLauncher.launch("vault_backup_${System.currentTimeMillis()}.vault") },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = textColor.copy(alpha = 0.05f))
            ) {
                Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Backup, contentDescription = null, tint = accentColor)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Export Data", color = textColor, style = MaterialTheme.typography.titleMedium)
                        Text("Create a .vault file to save your data", color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Card(
                modifier = Modifier.fillMaxWidth().clickable { restoreLauncher.launch(arrayOf("*/*")) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = textColor.copy(alpha = 0.05f))
            ) {
                Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Restore, contentDescription = null, tint = accentColor)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Restore Data", color = textColor, style = MaterialTheme.typography.titleMedium)
                        Text("Select a .vault file to restore all your data", color = textColor.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
                    }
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
    val isDarkMode by viewModel.isDarkMode.collectAsState()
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
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize()) {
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Categories", color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, containerColor = accentColor) {
                Icon(Icons.Default.Add, contentDescription = "Add Category", tint = if (accentColor.luminance() > 0.5f) Color.Black else Color.White)
            }
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize()) {
            items(categories) { category ->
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
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(textColor.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(category.icon, fontSize = 20.sp)
                            }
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
