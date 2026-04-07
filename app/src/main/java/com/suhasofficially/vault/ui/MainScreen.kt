package com.suhasofficially.vault.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun MainScreen(viewModel: MainViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val userPhoto by viewModel.userPhoto.collectAsState()

    val navBarColor = if (isDarkMode) Black else Color.White
    
    val selectedNavColor = if (isDarkMode) accentColor else (if (accentColor == LimeGreen) LightAccent else accentColor)
    val unselectedNavColor = if (isDarkMode) TextSecondary else LightTextTertiary

    var exceededCategory by remember { mutableStateOf<String?>(null) }
    
    // Navigation state for full-screen settings overlays
    var currentSettingsScreen by remember { mutableStateOf(SettingsScreenType.NONE) }
    var accountIdToEdit by remember { mutableStateOf<String?>(null) }
    
    // Navigation state for inner screens
    var showBudgetInternal by remember { mutableStateOf(false) }
    var planningFeature by remember { mutableStateOf(PlanningFeature.MAIN) }
    
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.budgetExceededEvent.collectLatest { category ->
            exceededCategory = category
        }
    }

    // Global BackHandler for settings navigation and internal navigation
    BackHandler(enabled = currentSettingsScreen != SettingsScreenType.NONE || showBudgetInternal) {
        if (showBudgetInternal) {
            showBudgetInternal = false
        } else {
            currentSettingsScreen = when (currentSettingsScreen) {
                SettingsScreenType.SETTINGS -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.PROFILE_EDIT -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.PERSONALISATION -> SettingsScreenType.SETTINGS
                SettingsScreenType.BACKUP -> SettingsScreenType.SETTINGS
                SettingsScreenType.BACKUP_HISTORY -> SettingsScreenType.BACKUP
                SettingsScreenType.CURRENCY -> SettingsScreenType.SETTINGS
                SettingsScreenType.CATEGORIES -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.MANAGE_ACCOUNTS -> SettingsScreenType.NONE
                SettingsScreenType.ADD_ACCOUNT -> SettingsScreenType.NONE
                SettingsScreenType.EDIT_ACCOUNT -> SettingsScreenType.NONE
                else -> SettingsScreenType.NONE
            }
        }
    }

    // Determine if bottom bar should be visible (hidden when in settings screens)
    val showBottomBar = currentSettingsScreen == SettingsScreenType.NONE

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                Column {
                    if (!isDarkMode) {
                        HorizontalDivider(color = LightBorder, thickness = 1.dp)
                    }
                    NavigationBar(
                        containerColor = navBarColor,
                        tonalElevation = if (isDarkMode) 8.dp else 0.dp
                    ) {
                        val tabs = listOf(
                            "HOME" to Icons.Default.Home,
                            "ACCOUNTS" to Icons.Default.AccountBalance,
                            "TXN" to Icons.Default.ReceiptLong,
                            "PLANNING" to Icons.Default.CalendarMonth
                        )
                        
                        tabs.forEachIndexed { index, (label, icon) ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { 
                                    selectedTab = index 
                                    if (index != 3) {
                                        showBudgetInternal = false
                                        planningFeature = PlanningFeature.MAIN
                                    } else {
                                        planningFeature = PlanningFeature.MAIN
                                    }
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                icon = { Icon(icon, contentDescription = label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = selectedNavColor,
                                    selectedTextColor = selectedNavColor,
                                    unselectedIconColor = unselectedNavColor,
                                    unselectedTextColor = unselectedNavColor,
                                    indicatorColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(if (showBottomBar) padding else PaddingValues(0.dp))) {
            // Main Content
            when (selectedTab) {
                0 -> HomeScreen(
                    viewModel = viewModel,
                    onNavigateToStats = { selectedTab = 1 },
                    onNavigateToBudget = {
                        selectedTab = 3
                        showBudgetInternal = true
                    },
                    onNavigateToBills = {
                        selectedTab = 3
                        showBudgetInternal = false
                        planningFeature = PlanningFeature.BILLS
                    },
                    onNavigateToRecurring = {
                        selectedTab = 3
                        showBudgetInternal = false
                        planningFeature = PlanningFeature.RECURRING
                    },
                    externalSettingsScreen = currentSettingsScreen,
                    onSettingsScreenChange = { currentSettingsScreen = it },
                    onAccountIdToEditChange = { accountIdToEdit = it }
                )
                1 -> StatsScreen(viewModel)
                2 -> SearchTransactionsScreen(viewModel)
                3 -> {
                    if (showBudgetInternal) {
                        BudgetScreen(
                            viewModel = viewModel,
                            onBack = { showBudgetInternal = false }
                        )
                    } else {
                        PlanningScreen(
                            viewModel = viewModel,
                            onNavigateToBudget = { showBudgetInternal = true },
                            initialFeature = planningFeature
                        )
                    }
                }
            }

            // Settings Overlay (Google Photos style - covers bottom nav)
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
                        SettingsScreenType.BACKUP -> DataBackupScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.SETTINGS },
                            onNavigateToHistory = { currentSettingsScreen = SettingsScreenType.BACKUP_HISTORY }
                        )
                        SettingsScreenType.BACKUP_HISTORY -> BackupHistoryScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.BACKUP }
                        )
                        SettingsScreenType.CURRENCY -> CurrencyPickerScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.SETTINGS }
                        )
                        SettingsScreenType.CATEGORIES -> CategoriesManagementScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.MANAGE_ACCOUNTS }
                        )
                        SettingsScreenType.ADD_ACCOUNT -> AddAccountScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.NONE }
                        )
                        SettingsScreenType.EDIT_ACCOUNT -> {
                            accountIdToEdit?.let { id ->
                                EditAccountScreen(
                                    accountId = id,
                                    viewModel = viewModel,
                                    onBack = {
                                        currentSettingsScreen = SettingsScreenType.NONE
                                        accountIdToEdit = null
                                    }
                                )
                            }
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    if (exceededCategory != null) {
        AlertDialog(
            onDismissRequest = { exceededCategory = null },
            title = { Text("Budget Warning", color = if (isDarkMode) RedBalance else LightExpense) },
            text = { Text("You have exceeded your budget for $exceededCategory!") },
            confirmButton = {
                TextButton(onClick = { exceededCategory = null }) {
                    Text("OK", color = selectedNavColor)
                }
            },
            containerColor = if (isDarkMode) CardGrey else Color.White,
            titleContentColor = if (isDarkMode) Color.White else LightTextPrimary,
            textContentColor = if (isDarkMode) Color.White else LightTextSecondary
        )
    }
}
