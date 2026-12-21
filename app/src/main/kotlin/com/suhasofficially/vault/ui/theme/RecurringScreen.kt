package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    val currentAccent = MaterialTheme.colorScheme.primary

    var showAddBottomSheet by remember { mutableStateOf(false) }
    var selectedRt by remember { mutableStateOf<RecurringTransaction?>(null) }

    val backgroundColor = MaterialTheme.colorScheme.background
    val textColor = if (isDarkMode) Color.White else LightTextPrimary

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(R.string.recurring_appbar_title),
                        style = ScreenTitle,
                        color = textColor
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = vaultText(VaultRes.string.ui_back),
                            tint = textColor
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { selectedRt = null; showAddBottomSheet = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = vaultText(VaultRes.string.ui_add_recurring_transaction), tint = currentAccent)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = backgroundColor
                ),
                windowInsets = WindowInsets(top = 0.dp)
            )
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
                            vaultText(VaultRes.string.ui_no_recurring_entries_yet),
                            color = if (isDarkMode) Color.Gray else Color.DarkGray,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 120.dp)
                ) {
                    items(recurringTransactions) { rt ->
                        RecurringItem(
                            rt = rt, currency = viewModel.currencySymbol.collectAsState().value,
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
            RecurringEditor(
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
    currency: String,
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
                            imageVector = rt.iconId?.let { IconMapper.getIconById(it) } ?: Icons.Default.Repeat,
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
                        text = formatCurrency(rt.amount, currency, when (rt.type) { "expense" -> "−"; "income" -> "+"; else -> "" }),
                        fontSize = PlanningCardStyle.amountSize,
                        fontWeight = PlanningCardStyle.amountWeight,
                        color = when (rt.type) { "expense" -> Color(0xFFE57373); "income" -> Color(0xFF81C784); else -> accentColor }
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
                            text = cycleName(rt),
                            fontSize = PlanningCardStyle.cardSubtitleSize,
                            color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(14.dp), tint = PlanningCardStyle.cardSubtitleColor(isDarkMode))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = nextLabel(rt),
                            fontSize = PlanningCardStyle.cardSubtitleSize,
                            color = PlanningCardStyle.cardSubtitleColor(isDarkMode)
                        )
                    }
                }

                Row {
                    IconButton(enabled = rt.isActive, onClick = { showExecuteConfirm = true }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.rule_run), tint = accentColor, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    if (showExecuteConfirm) {
        AlertDialog(
            onDismissRequest = { showExecuteConfirm = false },
            title = { Text(stringResource(R.string.recurring_run_now_title), color = PlanningCardStyle.cardTitleColor(isDarkMode)) },
            text = { Text(stringResource(R.string.rule_run_info)) },
            confirmButton = {
                TextButton(onClick = {
                    onExecute()
                    showExecuteConfirm = false

                }) { Text(stringResource(R.string.rule_run), color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showExecuteConfirm = false }) { Text(vaultText(VaultRes.string.ui_cancel), color = PlanningCardStyle.cardTitleColor(isDarkMode)) }
            },
            containerColor = PlanningCardStyle.cardBackground(isDarkMode)
        )
    }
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
