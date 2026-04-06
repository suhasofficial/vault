package com.suhasofficially.vault.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun MainScreen(viewModel: MainViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

    val navBarColor = if (isDarkMode) Black else Color.White
    
    // Part 4 — BOTTOM NAVIGATION LIGHT
    val selectedNavColor = if (isDarkMode) accentColor else (if (accentColor == LimeGreen) LightAccent else accentColor)
    val unselectedNavColor = if (isDarkMode) TextSecondary else LightTextTertiary

    var exceededCategory by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.budgetExceededEvent.collectLatest { category ->
            exceededCategory = category
        }
    }

    Scaffold(
        bottomBar = {
            Column {
                if (!isDarkMode) {
                    // Top border for light mode: rgba(0,0,0,0.08)
                    HorizontalDivider(color = LightBorder, thickness = 1.dp)
                }
                NavigationBar(
                    containerColor = navBarColor,
                    tonalElevation = if (isDarkMode) 8.dp else 0.dp
                ) {
                    val tabs = listOf(
                        "HOME" to Icons.Default.Home,
                        "ACCOUNTS" to Icons.Default.AccountBalance,
                        "SEARCH" to Icons.Default.Search,
                        "BUDGET" to Icons.Default.AccountBalanceWallet,
                        "PLANNING" to Icons.Default.CalendarMonth
                    )
                    
                    tabs.forEachIndexed { index, (label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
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
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    viewModel = viewModel,
                    onNavigateToStats = { selectedTab = 1 }
                )
                1 -> StatsScreen(viewModel)
                2 -> SearchTransactionsScreen(viewModel)
                3 -> BudgetScreen(viewModel)
                4 -> PlanningScreen(viewModel)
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
