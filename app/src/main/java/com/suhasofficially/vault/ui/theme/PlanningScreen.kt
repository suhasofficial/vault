package com.suhasofficially.vault.ui.theme

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.Locale

enum class PlanningFeature { MAIN, BILLS, RECURRING, GOALS, DEBT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanningScreen(viewModel: MainViewModel, resetFeature: (() -> Unit)? = null) {
    var currentFeature by remember { mutableStateOf(PlanningFeature.MAIN) }
    
    LaunchedEffect(resetFeature) {
        currentFeature = PlanningFeature.MAIN
    }

    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    
    val bills by viewModel.bills.collectAsState(initial = emptyList())
    val recurring by viewModel.recurringTransactions.collectAsState(initial = emptyList())
    val goals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    val upcomingBillsCount = bills.filter { it.isActive }.size
    val activeRecurringCount = recurring.filter { it.isActive }.size
    val activeGoalsCount = goals.filter { !it.isCompleted }.size
    val totalDebtAmount = debts.filter { !it.isSettled }.sumOf { 
        if (it.type == "lent") it.amount else -it.amount 
    }

    BackHandler(enabled = currentFeature != PlanningFeature.MAIN) {
        currentFeature = PlanningFeature.MAIN
    }

    Box(modifier = Modifier.fillMaxSize().background(if (isDarkMode) Color.Black else Color(0xFFF5F5F5))) {
        when (currentFeature) {
            PlanningFeature.MAIN -> {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    "PLANNING",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    letterSpacing = 2.sp
                                )
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = Color.Transparent
                            ),
                            windowInsets = WindowInsets(top = 0.dp)
                        )
                    }
                ) { padding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(horizontal = 16.dp)
                    ) {
                        item {
                            Text(
                                "Bills, Goals & More",
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (isDarkMode) Color.White else Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(32.dp))
                        }

                        item {
                            PlanningCard(
                                icon = "🔔",
                                title = "Bills & Reminders",
                                subtitle = "Never miss a due date",
                                badgeText = "$upcomingBillsCount active",
                                accentColor = accentColor,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.BILLS }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = "🔄",
                                title = "Recurring Transactions",
                                subtitle = "Auto add repeating transactions",
                                badgeText = "$activeRecurringCount active",
                                accentColor = accentColor,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.RECURRING }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = "🎯",
                                title = "Savings Goals",
                                subtitle = "Track your financial targets",
                                badgeText = "$activeGoalsCount active",
                                accentColor = accentColor,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.GOALS }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        item {
                            PlanningCard(
                                icon = "🤝",
                                title = "Debt Tracker",
                                subtitle = "Track money lent and borrowed",
                                badgeText = "$currencySymbol${String.format(Locale.getDefault(), "%.0f", Math.abs(totalDebtAmount))}",
                                accentColor = accentColor,
                                isDarkMode = isDarkMode,
                                onClick = { currentFeature = PlanningFeature.DEBT }
                            )
                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }
                }
            }
            PlanningFeature.BILLS -> {
                BillsScreen(viewModel, onBack = { currentFeature = PlanningFeature.MAIN })
            }
            PlanningFeature.RECURRING -> {
                RecurringScreen(viewModel, onBack = { currentFeature = PlanningFeature.MAIN })
            }
            PlanningFeature.GOALS -> {
                GoalsScreen(viewModel, onBack = { currentFeature = PlanningFeature.MAIN })
            }
            PlanningFeature.DEBT -> {
                DebtScreen(viewModel, onBack = { currentFeature = PlanningFeature.MAIN })
            }
        }
    }
}

@Composable
fun PlanningCard(
    icon: String,
    title: String,
    subtitle: String,
    badgeText: String,
    accentColor: Color,
    isDarkMode: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(BorderStroke(0.5.dp, accentColor.copy(alpha = 0.3f)), RoundedCornerShape(20.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
        )
    ) {
        Row(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Text(icon, fontSize = 24.sp)
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isDarkMode) Color.White else Color.Black,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDarkMode) Color.White.copy(alpha = 0.5f) else Color.Gray
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Surface(
                    color = accentColor.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Icon(
                Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isDarkMode) Color.White.copy(alpha = 0.3f) else Color.Gray
            )
        }
    }
}
