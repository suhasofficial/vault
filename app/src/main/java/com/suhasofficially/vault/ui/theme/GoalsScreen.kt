package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.SavingsGoal
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.flow.collectLatest
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val goals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColorState by viewModel.accentColor.collectAsState()
    val accentColor = if (isDarkMode) accentColorState else Color(0xFF7AB800)

    var showAddSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var goalToAddMoney by remember { mutableStateOf<SavingsGoal?>(null) }
    var celebratedGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    LaunchedEffect(Unit) {
        viewModel.goalAchievedEvent.collectLatest { goal ->
            celebratedGoal = goal
        }
    }

    val activeGoals = goals.filter { !it.isCompleted }
    val completedGoals = goals.filter { it.isCompleted }

    Scaffold(
        containerColor = if (isDarkMode) Color.Black else Color(0xFFF5F5F5),
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text("SAVINGS GOALS", style = MaterialTheme.typography.labelSmall, color = accentColor, fontWeight = FontWeight.Bold)
                        Text("Track your targets", style = MaterialTheme.typography.titleMedium, color = if (isDarkMode) Color.White else Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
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
                contentColor = if (accentColor.luminance() > 0.5f) Color.Black else Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Goal")
            }
        }
    ) { padding ->
        if (goals.isEmpty()) {
            EmptyGoalsState(accentColor, isDarkMode, onAddClick = { showAddSheet = true }, modifier = Modifier.padding(padding))
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    GoalsSummaryCard(activeGoals, currencySymbol, accentColor, isDarkMode)
                }

                if (activeGoals.isNotEmpty()) {
                    items(activeGoals, key = { it.id }) { goal ->
                        GoalCard(
                            goal = goal,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            onAddMoney = { goalToAddMoney = goal },
                            onEdit = { editingGoal = goal }
                        )
                    }
                }

                if (completedGoals.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "ACHIEVED GOALS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    items(completedGoals, key = { it.id }) { goal ->
                        GoalCard(
                            goal = goal,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            onAddMoney = {},
                            onEdit = { editingGoal = goal }
                        )
                    }
                }
                
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }

    if (showAddSheet) {
        AddGoalBottomSheet(viewModel, onDismiss = { showAddSheet = false })
    }

    if (editingGoal != null) {
        AddGoalBottomSheet(
            viewModel = viewModel,
            goal = editingGoal,
            onDismiss = { editingGoal = null }
        )
    }

    if (goalToAddMoney != null) {
        AddMoneyBottomSheet(
            goal = goalToAddMoney!!,
            viewModel = viewModel,
            onDismiss = { goalToAddMoney = null }
        )
    }

    if (celebratedGoal != null) {
        GoalCelebrationScreen(
            goal = celebratedGoal!!,
            currencySymbol = currencySymbol,
            onDismiss = { celebratedGoal = null }
        )
    }
}

@Composable
fun GoalsSummaryCard(
    activeGoals: List<SavingsGoal>,
    currencySymbol: String,
    accentColor: Color,
    isDarkMode: Boolean
) {
    val totalTarget = activeGoals.sumOf { it.targetAmount }
    val totalSaved = activeGoals.sumOf { it.currentAmount }
    val overallProgress = if (totalTarget > 0) (totalSaved / totalTarget).toFloat() else 0f
    
    val animatedOverallProgress by animateFloatAsState(
        targetValue = overallProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1000),
        label = "overallGoalProgress"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)), RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Active Goals", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text("${activeGoals.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Total Target", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text(formatCurrency(totalTarget, currencySymbol), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color.Black)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Total Saved So Far", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                Text(formatCurrency(totalSaved, currencySymbol), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = accentColor)
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            LinearProgressIndicator(
                progress = { animatedOverallProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = if (overallProgress >= 1f) Color(0xFF4CAF50) else accentColor,
                trackColor = accentColor.copy(alpha = 0.1f)
            )
        }
    }
}

@Composable
fun GoalCard(
    goal: SavingsGoal,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onAddMoney: () -> Unit,
    onEdit: () -> Unit
) {
    val progress = (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f)
    val remaining = (goal.targetAmount - goal.currentAmount).coerceAtLeast(0.0)
    
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 1000),
        label = "goalCardProgress"
    )
    
    val progressColor = when {
        goal.isCompleted -> Color(0xFF4CAF50)
        progress >= 0.9f -> Color(0xFF4CAF50)
        progress >= 0.6f -> Color(0xFF4CAF50)
        progress >= 0.3f -> accentColor
        else -> Color.Gray
    }

    val cardAlpha = if (goal.isCompleted) 0.7f else 1f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
            .clickable { onEdit() },
        colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White),
        shape = RoundedCornerShape(20.dp),
        border = if (goal.isCompleted) BorderStroke(1.dp, Color(0xFF4CAF50).copy(alpha = 0.3f)) else null
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    CategoryIcon(
                        iconId = goal.emoji,
                        size = 32.dp,
                        backgroundColors = Color.Transparent,
                        tint = accentColor
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkMode) Color.White else Color.Black
                    )
                    Text(
                        "${formatCurrency(goal.currentAmount, currencySymbol)} of ${formatCurrency(goal.targetAmount, currencySymbol)} saved (${(progress * 100).roundToInt()}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
                
                IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.Gray, modifier = Modifier.size(16.dp))
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = progressColor,
                trackColor = if (isDarkMode) Color(0xFF333333) else Color(0xFFE0E0E0)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (isDarkMode) Color(0xFF2A2A2A) else Color(0xFFF0F0F0),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color.Gray)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Linked", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Due: ${if (goal.deadline.isEmpty()) "No date" else VaultDateUtils.formatDate(goal.deadline)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
                
                if (goal.isCompleted) {
                    Surface(
                        color = Color(0xFF4CAF50).copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "Achieved 🎉",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF4CAF50),
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        "${formatCurrency(remaining, currencySymbol)} to go",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }
            
            if (!goal.isCompleted) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAddMoney,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor.copy(alpha = 0.1f),
                        contentColor = accentColor
                    ),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Money", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun EmptyGoalsState(accentColor: Color, isDarkMode: Boolean, onAddClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = accentColor
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            "No savings goals yet",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (isDarkMode) Color.White else Color.Black
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Set a target and watch\nyour savings grow!",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Gray,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onAddClick,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = if (accentColor.luminance() > 0.5f) Color.Black else Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Text("Create First Goal", fontWeight = FontWeight.Bold)
        }
    }
}
