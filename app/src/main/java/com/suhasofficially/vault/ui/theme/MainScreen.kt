package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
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
    val unselectedColor = if (isDarkMode) TextSecondary else Color.Gray

    var exceededCategory by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.budgetExceededEvent.collectLatest { category ->
            exceededCategory = category
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = navBarColor,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("HOME", style = MaterialTheme.typography.labelSmall) },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = accentColor,
                        selectedTextColor = accentColor,
                        unselectedIconColor = unselectedColor,
                        unselectedTextColor = unselectedColor,
                        indicatorColor = Color.Transparent
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("ACCOUNTS", style = MaterialTheme.typography.labelSmall) },
                    icon = { Icon(Icons.Default.AccountBalance, contentDescription = "Accounts") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = accentColor,
                        selectedTextColor = accentColor,
                        unselectedIconColor = unselectedColor,
                        unselectedTextColor = unselectedColor,
                        indicatorColor = Color.Transparent
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = { Text("SEARCH", style = MaterialTheme.typography.labelSmall) },
                    icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = accentColor,
                        selectedTextColor = accentColor,
                        unselectedIconColor = unselectedColor,
                        unselectedTextColor = unselectedColor,
                        indicatorColor = Color.Transparent
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    label = { Text("BUDGET", style = MaterialTheme.typography.labelSmall) },
                    icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Budget") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = accentColor,
                        selectedTextColor = accentColor,
                        unselectedIconColor = unselectedColor,
                        unselectedTextColor = unselectedColor,
                        indicatorColor = Color.Transparent
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    label = { Text("PLANNING", style = MaterialTheme.typography.labelSmall) },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = "Planning") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFFC6FF00),
                        selectedTextColor = Color(0xFFC6FF00),
                        unselectedIconColor = unselectedColor,
                        unselectedTextColor = unselectedColor,
                        indicatorColor = Color.Transparent
                    )
                )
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
            title = { Text("Budget Warning", color = RedBalance) },
            text = { Text("You have exceeded your budget for $exceededCategory!") },
            confirmButton = {
                TextButton(onClick = { exceededCategory = null }) {
                    Text("OK", color = accentColor)
                }
            },
            containerColor = if (isDarkMode) CardGrey else Color.White,
            titleContentColor = if (isDarkMode) Color.White else Color.Black,
            textContentColor = if (isDarkMode) Color.White else Color.Black
        )
    }
}
