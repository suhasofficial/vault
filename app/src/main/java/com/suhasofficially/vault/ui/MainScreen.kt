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
    val baseAccentColor by viewModel.accentColor.collectAsState()
    
    // Dynamic Accent Logic: Dark Theme uses limegreen by default, Light Theme uses 0xFF7AB800
    val accentColor = if (isDarkMode) {
        if (baseAccentColor == Color(0xFF7AB800)) LimeGreen else baseAccentColor
    } else {
        if (baseAccentColor == LimeGreen) Color(0xFF7AB800) else baseAccentColor
    }

    val userName by viewModel.userName.collectAsState()
    val userPhoto by viewModel.userPhoto.collectAsState()

    val navBarColor = if (isDarkMode) Black else Color.White
    
    val selectedNavColor = accentColor
    val unselectedNavColor = if (isDarkMode) TextSecondary else LightTextTertiary

    var exceededCategory by remember { mutableStateOf<String?>(null) }

    // Navigation state for full-screen settings overlays
    var currentSettingsScreen by remember { mutableStateOf(SettingsScreenType.NONE) }
    var accountIdToEdit by remember { mutableStateOf<String?>(null) }
    
    // Navigation state for inner screens
    var showBudgetInternal by remember { mutableStateOf(false) }
    var planningFeature by             remember { mutableStateOf(PlanningFeature.MAIN) }

    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.budgetExceededEvent.collectLatest { category ->
            exceededCategory = category
        }
    }

    // Global BackHandler for settings navigation, internal navigation, and tab navigation
    BackHandler(enabled = currentSettingsScreen != SettingsScreenType.NONE || showBudgetInternal || selectedTab != 0) {
        if (currentSettingsScreen != SettingsScreenType.NONE) {
            currentSettingsScreen = when (currentSettingsScreen) {
                SettingsScreenType.SETTINGS -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.PROFILE_EDIT -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.PERSONALISATION -> SettingsScreenType.SETTINGS
                SettingsScreenType.NOTIFICATIONS -> SettingsScreenType.SETTINGS
                SettingsScreenType.BACKUP -> SettingsScreenType.SETTINGS
                SettingsScreenType.BACKUP_HISTORY -> SettingsScreenType.BACKUP
                SettingsScreenType.CURRENCY -> SettingsScreenType.SETTINGS
                SettingsScreenType.PRIVACY_POLICY -> SettingsScreenType.SETTINGS
                SettingsScreenType.CHANGELOG -> SettingsScreenType.SETTINGS
                SettingsScreenType.CATEGORIES -> SettingsScreenType.MANAGE_ACCOUNTS
                SettingsScreenType.MANAGE_ACCOUNTS -> SettingsScreenType.NONE
                SettingsScreenType.ADD_ACCOUNT -> SettingsScreenType.NONE
                SettingsScreenType.EDIT_ACCOUNT -> SettingsScreenType.NONE
                else -> SettingsScreenType.NONE
            }
        } else if (showBudgetInternal) {
            showBudgetInternal = false
        } else if (selectedTab != 0) {
            selectedTab = 0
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
                        val navItems = listOf(
                            Triple("HOME", Icons.Default.Home, "home"),
                            Triple("STATS", Icons.Default.BarChart, "stats"),
                            Triple("SEARCH", Icons.Default.Search, "search"),
                            Triple("ACCOUNTS", Icons.Default.AccountBalance, "accounts"),
                            Triple("PLANNING", Icons.Default.CalendarMonth, "planning")
                        )
                        
                        navItems.forEachIndexed { index, (label, icon, _) ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { 
                                    selectedTab = index 
                                    if (index != 4) {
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
                        selectedTab = 4
                        showBudgetInternal = true
                    },
                    onNavigateToBills = {
                        selectedTab = 4
                        showBudgetInternal = false
                        planningFeature = PlanningFeature.BILLS
                    },
                    onNavigateToRecurring = {
                        selectedTab = 4
                        showBudgetInternal = false
                        planningFeature = PlanningFeature.RECURRING
                    },
                    externalSettingsScreen = currentSettingsScreen,
                    onSettingsScreenChange = { currentSettingsScreen = it },
                    onAccountIdToEditChange = { accountIdToEdit = it }
                )
                1 -> StatsScreen(viewModel, onBack = { selectedTab = 0 })
                2 -> SearchTransactionsScreen(viewModel)
                3 -> AccountsScreen(viewModel = viewModel)
                4 -> {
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
                            onNotificationsClick = { currentSettingsScreen = SettingsScreenType.NOTIFICATIONS },
                            onBackupClick = { currentSettingsScreen = SettingsScreenType.BACKUP },
                            onCurrencyClick = { currentSettingsScreen = SettingsScreenType.CURRENCY },
                            onPrivacyPolicyClick = { currentSettingsScreen = SettingsScreenType.PRIVACY_POLICY },
                            onChangelogClick = { currentSettingsScreen = SettingsScreenType.CHANGELOG },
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
                        SettingsScreenType.NOTIFICATIONS -> NotificationsSettingsScreen(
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
                        SettingsScreenType.PRIVACY_POLICY -> PrivacyPolicyScreen(
                            viewModel = viewModel,
                            onBack = { currentSettingsScreen = SettingsScreenType.SETTINGS }
                        )
                        SettingsScreenType.CHANGELOG -> ChangelogScreen(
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
                                    onBack = { currentSettingsScreen = SettingsScreenType.NONE }
                                )
                            }
                        }
                        else -> {}
                    }
                }
            }
        }
    }
}
