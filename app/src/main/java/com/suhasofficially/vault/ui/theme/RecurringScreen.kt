package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.RecurringTransaction
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val recurringTransactions by viewModel.recurringTransactions.collectAsState(initial = emptyList())
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColorState by viewModel.accentColor.collectAsState()
    val currentAccent = if (isDarkMode) accentColorState else {
        if (accentColorState == LimeGreen) Color(0xFF7AB800) else accentColorState
    }

    var showAddBottomSheet by remember { mutableStateOf(false) }
    var selectedRt by remember { mutableStateOf<RecurringTransaction?>(null) }

    val backgroundColor = if (isDarkMode) Black else LightBg
    val textColor = if (isDarkMode) Color.White else LightTextPrimary

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(R.string.recurring_appbar_title).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = currentAccent,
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
                onClick = {
                    selectedRt = null
                    showAddBottomSheet = true
                },
                containerColor = currentAccent,
                contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Recurring")
            }
        },
        containerColor = backgroundColor
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            PlanningPageHeader(
                label = stringResource(R.string.recurring_header_label),
                title = stringResource(R.string.recurring_header_title),
                isDarkMode = isDarkMode,
                accentColor = currentAccent
            )
            Spacer(modifier = Modifier.height(24.dp))

            if (recurringTransactions.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Autorenew,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = if (isDarkMode) Color.DarkGray else Color.LightGray
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "No recurring entries yet",
                            color = if (isDarkMode) Color.Gray else Color.DarkGray,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(recurringTransactions) { rt ->
                        RecurringItem(
                            rt = rt,
                            isDarkMode = isDarkMode,
                            accentColor = currentAccent,
                            onEdit = {
                                selectedRt = rt
                                showAddBottomSheet = true
                            },
                            onToggle = { viewModel.toggleRecurringTransaction(rt) },
                            onExecute = { viewModel.executeRecurringTransaction(rt) }
                        )
                    }
                }
            }
        }

        if (showAddBottomSheet) {
            AddRecurringBottomSheet(
                viewModel = viewModel,
                rt = selectedRt,
                onDismiss = { showAddBottomSheet = false }
            )
        }
    }
}

@Composable
fun RecurringItem(
    rt: RecurringTransaction,
    isDarkMode: Boolean,
    accentColor: Color,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onExecute: () -> Unit
) {
    val context = LocalContext.current
    var showExecuteConfirm by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = PlanningCardStyle.cardElevation(isDarkMode),
                shape = PlanningCardStyle.cardShape
            )
            .clickable { onEdit() },
        shape = PlanningCardStyle.cardShape,
        colors = CardDefaults.cardColors(containerColor = PlanningCardStyle.cardBackground(isDarkMode)),
        border = BorderStroke(PlanningCardStyle.cardBorderWidth, PlanningCardStyle.cardBorderColor(isDarkMode))
    ) {
        Column(modifier = Modifier.padding(PlanningCardStyle.cardPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(PlanningCardStyle.iconCircleSize)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (rt.type == "expense") Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(PlanningCardStyle.cardInternalSpacing))
                    Column {
                        Text(
                            text = rt.name,
                            fontSize = PlanningCardStyle.cardTitleSize,
                            fontWeight = PlanningCardStyle.cardTitleWeight,
                            color = PlanningCardStyle.cardTitleColor(isDarkMode)
                        )
                        Text(
                            text = rt.category,
                            fontSize = PlanningCardStyle.cardSubtitleSize,
                            color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 16.dp)) {
                    Text(
                        text = "${if (rt.type == "expense") "-" else "+"}${rt.amount}",
                        fontSize = PlanningCardStyle.amountSize,
                        fontWeight = PlanningCardStyle.amountWeight,
                        color = if (rt.type == "expense") Color(0xFFE57373) else Color(0xFF81C784)
                    )
                    Switch(
                        checked = rt.isActive,
                        onCheckedChange = { onToggle() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accentColor,
                            uncheckedThumbColor = if (isDarkMode) Color.Gray else Color.LightGray,
                            uncheckedTrackColor = if (isDarkMode) Color.DarkGray else Color(0xFFEEEEEE)
                        ),
                        modifier = Modifier.scale(0.7f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = PlanningCardStyle.cardBorderColor(isDarkMode))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(14.dp), tint = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Every ${getFrequencyText(rt)}",
                            fontSize = PlanningCardStyle.cardSubtitleSize,
                            color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(14.dp), tint = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Next: ${getNextExecutionDate(rt)}",
                            fontSize = PlanningCardStyle.cardSubtitleSize,
                            color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                        )
                    }
                }

                Row {
                    IconButton(onClick = { showExecuteConfirm = true }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Run Now", tint = accentColor, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    if (showExecuteConfirm) {
        AlertDialog(
            onDismissRequest = { showExecuteConfirm = false },
            title = { Text("Run Entry Now?", color = PlanningCardStyle.cardTitleColor(isDarkMode)) },
            text = { Text("This will manually record this transaction for today.") },
            confirmButton = {
                TextButton(onClick = {
                    onExecute()
                    showExecuteConfirm = false
                    Toast.makeText(context, "Executed successfully!", Toast.LENGTH_SHORT).show()
                }) { Text("Run", color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showExecuteConfirm = false }) { Text("Cancel", color = PlanningCardStyle.cardTitleColor(isDarkMode)) }
            },
            containerColor = PlanningCardStyle.cardBackground(isDarkMode)
        )
    }
}

fun getFrequencyText(rt: RecurringTransaction): String {
    return when (rt.frequency) {
        "daily" -> "Day"
        "weekly" -> {
            val days = listOf("", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            "Week on ${days.getOrElse(rt.dayOfWeek) { "" }}"
        }
        "monthly" -> "Month on ${rt.dayOfMonth}${VaultDateUtils.getDaySuffix(rt.dayOfMonth)}"
        "yearly" -> {
             val months = listOf("", "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
             "${months.getOrElse(rt.dayOfWeek) { "" }} ${rt.dayOfMonth}"
        }
        else -> rt.frequency
    }
}

fun getNextExecutionDate(rt: RecurringTransaction): String {
    val cal = Calendar.getInstance()
    val sdf = SimpleDateFormat("dd MMM, yyyy", Locale.getDefault())

    when (rt.frequency) {
        "daily" -> cal.add(Calendar.DAY_OF_YEAR, 1)
        "weekly" -> {
            while (cal.get(Calendar.DAY_OF_WEEK) != rt.dayOfWeek) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            // If it's today and already passed or just for clarity, showing next week if today
            if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.WEEK_OF_YEAR, 1)
        }
        "monthly" -> {
            if (cal.getActualMaximum(Calendar.DAY_OF_MONTH) < rt.dayOfMonth) {
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            } else {
                if (cal.get(Calendar.DAY_OF_MONTH) >= rt.dayOfMonth) {
                    cal.add(Calendar.MONTH, 1)
                }
                cal.set(Calendar.DAY_OF_MONTH, rt.dayOfMonth)
            }
        }
        "yearly" -> {
            cal.set(Calendar.MONTH, rt.dayOfWeek - 1)
            cal.set(Calendar.DAY_OF_MONTH, rt.dayOfMonth)
            if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.YEAR, 1)
        }
    }
    return sdf.format(cal.time)
}

private fun Modifier.scale(scale: Float): Modifier = this.then(
    Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(
            (placeable.width * scale).toInt(),
            (placeable.height * scale).toInt()
        ) {
            placeable.placeRelative(0, 0)
        }
    }
)
