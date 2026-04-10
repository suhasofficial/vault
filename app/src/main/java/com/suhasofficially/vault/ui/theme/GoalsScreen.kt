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
import androidx.compose.ui.draw.shadow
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

    val backgroundColor = if (isDarkMode) Black else LightBg
    val textColor = if (isDarkMode) Color.White else LightTextPrimary

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "GOALS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        letterSpacing = 2.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = textColor
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = backgroundColor
                ),
                windowInsets = WindowInsets(top = 0.dp)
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            PlanningPageHeader(
                label = "SAVINGS GOALS",
                title = "Track your targets",
                isDarkMode = isDarkMode
            )
            Spacer(modifier = Modifier.height(24.dp))

            if (goals.isEmpty()) {
                EmptyGoalsState(accentColor, isDarkMode, onAddClick = { showAddSheet = true }, modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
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
                                color = if (isDarkMode) TextSecondary else LightTextSecondary,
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
                }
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
            .shadow(
                elevation = PlanningCardStyle.cardElevation(isDarkMode),
                shape = PlanningCardStyle.cardShape
            ),
        colors = CardDefaults.cardColors(containerColor = PlanningCardStyle.cardBackground(isDarkMode)),
        shape = PlanningCardStyle.cardShape,
        border = BorderStroke(PlanningCardStyle.cardBorderWidth, PlanningCardStyle.cardBorderColor(isDarkMode))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Active Goals", style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) TextSecondary else LightTextSecondary)
                    Text("${activeGoals.size}", fontSize = PlanningCardStyle.amountSize, fontWeight = FontWeight.Bold, color = PlanningCardStyle.cardTitleColor(isDarkMode))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Total Target", style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) TextSecondary else LightTextSecondary)
                    Text(formatCurrency(totalTarget, currencySymbol), fontSize = PlanningCardStyle.amountSize, fontWeight = FontWeight.Bold, color = PlanningCardStyle.cardTitleColor(isDarkMode))
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Total Saved So Far", fontSize = 12.sp, color = if (isDarkMode) TextSecondary else LightTextSecondary)
                Text(formatCurrency(totalSaved, currencySymbol), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accentColor)
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            LinearProgressIndicator(
                progress = { animatedOverallProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PlanningCardStyle.progressBarHeight)
                    .clip(PlanningCardStyle.progressBarRadius),
                color = if (overallProgress >= 1f) Color(0xFF4CAF50) else accentColor,
                trackColor = PlanningCardStyle.progressBarTrack(isDarkMode)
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
            .shadow(
                elevation = PlanningCardStyle.cardElevation(isDarkMode),
                shape = PlanningCardStyle.cardShape
            )
            .clickable { onEdit() },
        colors = CardDefaults.cardColors(containerColor = PlanningCardStyle.cardBackground(isDarkMode)),
        shape = PlanningCardStyle.cardShape,
        border = BorderStroke(PlanningCardStyle.cardBorderWidth, PlanningCardStyle.cardBorderColor(isDarkMode))
    ) {
        Column(modifier = Modifier.padding(PlanningCardStyle.cardPadding)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(PlanningCardStyle.iconCircleSize)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    CategoryIcon(
                        iconId = goal.emoji,
                        size = 24.dp,
                        backgroundColors = Color.Transparent,
                        tint = accentColor
                    )
                }
                Spacer(modifier = Modifier.width(PlanningCardStyle.cardInternalSpacing))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        goal.name,
                        fontSize = PlanningCardStyle.cardTitleSize,
                        fontWeight = PlanningCardStyle.cardTitleWeight,
                        color = PlanningCardStyle.cardTitleColor(isDarkMode)
                    )
                    Text(
                        "${formatCurrency(goal.currentAmount, currencySymbol)} of ${formatCurrency(goal.targetAmount, currencySymbol)} saved (${(progress * 100).roundToInt()}% )",
                        fontSize = PlanningCardStyle.cardSubtitleSize,
                        color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                    )
                }
                
                IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = PlanningCardStyle.cardSubtitleColor(isDarkMode), modifier = Modifier.size(16.dp))
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PlanningCardStyle.progressBarHeight)
                    .clip(PlanningCardStyle.progressBarRadius),
                color = progressColor,
                trackColor = PlanningCardStyle.progressBarTrack(isDarkMode)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (isDarkMode) Color(0xFF2A2A2A) else Color(0xFFF0F0F0),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(12.dp), tint = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Linked", fontSize = 10.sp, color = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Due: ${if (goal.deadline.isEmpty()) "No date" else VaultDateUtils.formatDate(goal.deadline)}",
                        fontSize = 10.sp,
                        color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                    )
                }
                
                if (goal.isCompleted) {
                    Surface(
                        color = Color(0xFF4CAF50).copy(alpha = 0.1f),
                        shape = PlanningCardStyle.badgeShape
                    ) {
                        Text(
                            "Achieved 🎉",
                            modifier = Modifier.padding(horizontal = PlanningCardStyle.badgePaddingH, vertical = PlanningCardStyle.badgePaddingV),
                            fontSize = PlanningCardStyle.badgeTextSize,
                            color = Color(0xFF4CAF50),
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        "${formatCurrency(remaining, currencySymbol)} to go",
                        fontSize = 10.sp,
                        color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                    )
                }
            }
            
            if (!goal.isCompleted) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAddMoney,
                    modifier = Modifier.fillMaxWidth().height(PlanningCardStyle.primaryButtonHeight),
                    shape = PlanningCardStyle.primaryButtonShape,
                    colors = PlanningCardStyle.primaryButtonColors(accentColor),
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
            color = if (isDarkMode) Color.White else LightTextPrimary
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
            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Text("Create First Goal", fontWeight = FontWeight.Bold)
        }
    }
}
