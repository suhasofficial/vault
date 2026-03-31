package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.SavingsGoal
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val goals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor = Color(0xFFC6FF00)

    var showAddSheet by remember { mutableStateOf(false) }
    var goalToAddMoney by remember { mutableStateOf<SavingsGoal?>(null) }
    var showCompletionDialog by remember { mutableStateOf<SavingsGoal?>(null) }

    Scaffold(
        containerColor = if (isDarkMode) Color.Black else Color(0xFFF5F5F5),
        topBar = {
            TopAppBar(
                title = { Text("Savings Goals", color = if (isDarkMode) Color.White else Color.Black) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = if (isDarkMode) Color.White else Color.Black)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = accentColor,
                contentColor = Color.Black,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Goal")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(goals) { goal ->
                GoalCard(
                    goal = goal,
                    currencySymbol = currencySymbol,
                    isDarkMode = isDarkMode,
                    accentColor = accentColor,
                    onAddMoney = { goalToAddMoney = goal },
                    onDelete = { viewModel.deleteSavingsGoal(goal) }
                )
            }
        }
    }

    if (showAddSheet) {
        AddGoalSheet(
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { showAddSheet = false },
            onSave = { name, emoji, target, current, deadline, notes ->
                viewModel.addSavingsGoal(name, emoji, target, current, deadline, "", notes)
                showAddSheet = false
            }
        )
    }

    if (goalToAddMoney != null) {
        AddMoneySheet(
            goal = goalToAddMoney!!,
            currencySymbol = currencySymbol,
            isDarkMode = isDarkMode,
            accentColor = accentColor,
            onDismiss = { goalToAddMoney = null },
            onConfirm = { amount ->
                viewModel.addMoneyToGoal(goalToAddMoney!!, amount)
                if (goalToAddMoney!!.currentAmount + amount >= goalToAddMoney!!.targetAmount) {
                    showCompletionDialog = goalToAddMoney
                }
                goalToAddMoney = null
            }
        )
    }

    if (showCompletionDialog != null) {
        AlertDialog(
            onDismissRequest = { showCompletionDialog = null },
            title = { Text("🎉 Goal Achieved!", color = accentColor) },
            text = { Text("Congratulations! You saved ${formatCurrency(showCompletionDialog!!.targetAmount, currencySymbol)} for '${showCompletionDialog!!.name}'") },
            confirmButton = {
                Button(onClick = { showCompletionDialog = null }, colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)) {
                    Text("Awesome!")
                }
            },
            containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White
        )
    }
}

@Composable
fun GoalCard(
    goal: SavingsGoal,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onAddMoney: () -> Unit,
    onDelete: () -> Unit
) {
    val progress = (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f)
    val remaining = (goal.targetAmount - goal.currentAmount).coerceAtLeast(0.0)
    
    val progressColor = when {
        goal.isCompleted -> Color(0xFF4CAF50)
        progress > 0.8f -> Color(0xFF4CAF50)
        progress > 0.5f -> accentColor
        else -> Color.Gray
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(progressColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (goal.isCompleted) "🎉" else goal.emoji, fontSize = 24.sp)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(goal.name, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black, style = MaterialTheme.typography.titleMedium)
                    Text("Target: ${formatCurrency(goal.targetAmount, currencySymbol)}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("${(progress * 100).toInt()}% saved", style = MaterialTheme.typography.labelSmall, color = progressColor, fontWeight = FontWeight.Bold)
                if (!goal.isCompleted) {
                    Text("${formatCurrency(remaining, currencySymbol)} more to reach", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = progressColor,
                trackColor = progressColor.copy(alpha = 0.1f)
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            if (!goal.isCompleted) {
                Button(
                    onClick = onAddMoney,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor.copy(alpha = 0.1f), contentColor = accentColor)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Money", fontWeight = FontWeight.Bold)
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF4CAF50).copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        "Goal Completed! 🎉",
                        modifier = Modifier.padding(vertical = 10.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = Color(0xFF4CAF50),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGoalSheet(
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🎯") }
    var target by remember { mutableStateOf("") }
    var current by remember { mutableStateOf("0") }
    
    val emojis = listOf("🎯", "🚗", "🏠", "💻", "📱", "🌴", "🎓", "💍", "🚲", "⌚")

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White) {
        Column(modifier = Modifier.padding(24.dp).fillMaxWidth().navigationBarsPadding()) {
            Text("New Savings Goal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Goal Name") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Pick an Emoji", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Row(modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                emojis.forEach { e ->
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape)
                            .background(if (emoji == e) accentColor.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { emoji = e },
                        contentAlignment = Alignment.Center
                    ) { Text(e, fontSize = 18.sp) }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Target ($currencySymbol)") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = current, onValueChange = { current = it }, label = { Text("Initial ($currencySymbol)") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            }

            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = {
                    if (name.isNotEmpty() && target.isNotEmpty()) {
                        onSave(name, emoji, target.toDoubleOrNull() ?: 0.0, current.toDoubleOrNull() ?: 0.0, "", "")
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
            ) { Text("Create Goal", fontWeight = FontWeight.Bold) }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMoneySheet(
    goal: SavingsGoal,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amount by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White) {
        Column(modifier = Modifier.padding(24.dp).fillMaxWidth().navigationBarsPadding()) {
            Text("Add Savings to ${goal.name}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount ($currencySymbol)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt > 0) onConfirm(amt)
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black)
            ) { Text("Confirm Add", fontWeight = FontWeight.Bold) }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
