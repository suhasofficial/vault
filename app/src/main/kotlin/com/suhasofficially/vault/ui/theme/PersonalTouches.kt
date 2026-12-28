package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.displayDate
import com.suhasofficially.vault.ui.RecoveryPreference
import com.suhasofficially.vault.ui.LanguagePreference
import com.suhasofficially.vault.ui.SettingsSection
import com.suhasofficially.vault.ui.SettingsDetailItemInGroup
import com.suhasofficially.vault.ui.SettingsDivider
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.time.*

@Composable
internal fun ProfileSections(vm: MainViewModel, accounts: (() -> Unit)? = null, categories: (() -> Unit)? = null,
                            personalisation: () -> Unit, alerts: () -> Unit, backup: () -> Unit,
                            currency: () -> Unit, language: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val locked by vm.isBiometricEnabled.collectAsState()
    if (accounts != null && categories != null) {
        SettingsSection(label(R.string.v_organise), accent) {
            SettingsDetailItemInGroup(Icons.Default.AccountBalanceWallet, label(R.string.wallet_manage),
                label(R.string.wallet_manage_hint), onClick = accounts)
            SettingsDivider()
            SettingsDetailItemInGroup(Icons.Default.Category, label(R.string.display_categories),
                label(R.string.display_manage_income_and_expense_categories), onClick = categories)
        }
        Spacer(Modifier.height(16.dp))
    }
    SettingsSection(label(R.string.v_appearance), accent) {
        SettingsDetailItemInGroup(Icons.Default.Palette, label(R.string.display_personalisation),
            label(R.string.display_themes_and_colors), onClick = personalisation)
        SettingsDivider()
        LanguagePreference(language)
        SettingsDivider()
        SettingsDetailItemInGroup(Icons.Default.CurrencyExchange, label(R.string.display_currency),
            label(R.string.display_change_currency_symbol), onClick = currency)
    }
    Spacer(Modifier.height(16.dp))
    SettingsSection(label(R.string.v_protection), accent) {
        ListItem(headlineContent = { Text(label(R.string.ui_app_lock)) },
            supportingContent = { Text(label(R.string.ui_biometric_device_lock)) },
            leadingContent = { Icon(Icons.Default.Lock, null) },
            trailingContent = { Switch(locked, vm::toggleBiometric) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent))
        SettingsDivider()
        SettingsDetailItemInGroup(Icons.Default.Backup, label(R.string.display_backup_restore),
            backupHealth(), onClick = backup)
        SettingsDivider()
        RecoveryPreference(vm)
    }
    Spacer(Modifier.height(16.dp))
    SettingsSection(label(R.string.v_tools), accent) {
        SettingsDetailItemInGroup(Icons.Default.Notifications, label(R.string.display_notifications_reminders),
            label(R.string.display_daily_review_and_bill_alerts), onClick = alerts)
        SettingsDivider()
        val suggest by vm.suggest.collectAsState()
        ListItem(headlineContent = { Text(label(R.string.smart_suggest)) },
            supportingContent = { Text(label(R.string.smart_hint)) },
            leadingContent = { Icon(Icons.Default.AutoAwesome, null) },
            trailingContent = { Switch(suggest, vm::suggestionsEnabled) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent))
        SettingsDivider()
        var rules by rememberSaveable { mutableStateOf(false) }
        SettingsDetailItemInGroup(Icons.Default.Rule, label(R.string.merchant_rule_manage), label(R.string.merchant_rule_hint)) {
            rules = true
        }
        if (rules) com.suhasofficially.vault.ui.RuleList(vm) { rules = false }
        SettingsDivider()
        SettingsDetailItemInGroup(Icons.Default.Devices, label(R.string.desktop_title),
            label(R.string.desktop_sub)) { vm.showDesktop.value = true }
    }
}

@Composable
private fun backupHealth(): String {
    val prefs = LocalContext.current.getSharedPreferences("backup_prefs", 0)
    var timestamp by remember { mutableLongStateOf(prefs.getLong("last_backup_time", 0L)) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        today = LocalDate.now()
        timestamp = prefs.getLong("last_backup_time", 0L)
    }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { source, key ->
            if (key == "last_backup_time" || key == null) timestamp = source.getLong("last_backup_time", 0L)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
    return when {
        timestamp <= 0 -> label(R.string.v_backup_none)
        today == date -> label(R.string.v_backup_today)
        date < today.minusDays(7) -> label(R.string.v_backup_old, date.displayDate())
        else -> label(R.string.v_backup_when, date.displayDate())
    }
}

@Composable
internal fun AccentPicker(current: Color, select: (Color) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val names = stringArrayResource(R.array.v_accents)
    val palette = listOf(LimeGreen, Color(0xFFFE752F), Color(0xFF52EDBA), Color(0xFFC1A2FF),
        Color(0xFF55E2ED), Color(0xFFFF869E), Color(0xFFFFDE75), Color(0xFF84B9FF))
    val all = if (current in palette) palette else palette + current
    Text(label(R.string.ui_accent_color_alt), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(12.dp))
    Surface(shape = RoundedCornerShape(22.dp), color = colors.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label(R.string.v_preview), style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(names.getOrNull(palette.indexOf(current)) ?: label(R.string.v_current),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Icon(Icons.Default.CheckCircle, null, tint = colors.primary)
            }
            LinearProgressIndicator(progress = { .68f }, modifier = Modifier.fillMaxWidth(),
                trackColor = colors.primary.copy(alpha = .16f))
        }
    }
    Spacer(Modifier.height(14.dp))
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        all.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEachIndexed { col, color ->
                    val active = current == color
                    Surface(Modifier.weight(1f), color = color, contentColor = color.contrastingText(),
                        shape = RoundedCornerShape(18.dp)) {
                        Row(Modifier.selectable(active, role = Role.RadioButton) { select(color) }
                            .heightIn(min = 60.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(names.getOrNull(row * 2 + col) ?: label(R.string.v_current), Modifier.weight(1f),
                                style = MaterialTheme.typography.labelLarge)
                            if (active) Icon(Icons.Default.Check, null, Modifier.size(20.dp))
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    TextButton(onClick = { select(LimeGreen) }, enabled = current != LimeGreen) { Text(label(R.string.v_rest_default)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EntryCalculator(initial: String, dismiss: () -> Unit, accept: (String) -> Unit) {
    var expression by rememberSaveable { mutableStateOf(initial.takeUnless { it == "0" }.orEmpty()) }
    val answer = remember(expression) { calculateAmount(expression)?.takeIf { it.signum() > 0 }?.stripTrailingZeros()?.toPlainString() }
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface, contentColor = colors.onSurface) {
        ClearDialogNavigation()
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
            .padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label(R.string.ui_calculator), style = MaterialTheme.typography.titleMedium)
            Text(expression.replace('*','×').replace('/','÷').ifEmpty { "0" }, Modifier.fillMaxWidth(),
                textAlign = TextAlign.End, style = MaterialTheme.typography.titleLarge, color = colors.onSurfaceVariant)
            Text(answer ?: "—", Modifier.fillMaxWidth(), textAlign = TextAlign.End, style = MaterialTheme.typography.headlineLarge,
                color = colors.primary, fontWeight = FontWeight.Bold)
            if (answer == null && expression.isNotEmpty() && expression.last() !in "+-*/×÷")
                Text(label(R.string.v_calc_error), style = MaterialTheme.typography.bodySmall, color = colors.error)
            listOf("789÷","456×","123-",".0⌫+").forEach { keys ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    keys.forEach { key ->
                        val operator = key in "+-×÷"
                        FilledTonalButton(onClick = {
                            expression = when {
                                key == '⌫' -> expression.dropLast(1)
                                operator && expression.isBlank() -> expression
                                operator && expression.last() in "+-×÷*/" -> expression.dropLast(1) + key
                                expression.length >= 96 -> expression
                                key == '.' && '.' in expression.takeLastWhile { it !in "+-×÷*/" } -> expression
                                else -> expression + key
                            }
                        }, modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                            contentPadding = PaddingValues(6.dp), shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (operator) colors.primary.copy(alpha = .15f) else colors.surfaceContainerHigh,
                                contentColor = if (operator) colors.primary else colors.onSurface)) {
                            if (key == '⌫') Icon(Icons.AutoMirrored.Filled.Backspace,label(R.string.ui_backspace))
                            else Text(key.toString(), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ expression = "" }, Modifier.heightIn(min = 52.dp)) { Text(label(R.string.v_clear)) }
                Button({ answer?.let(accept) }, Modifier.weight(1f).heightIn(min = 52.dp), enabled = answer != null) {
                    Text(label(R.string.v_use_amount))
                }
            }
        }
    }
}

// Never interpolate financial values or keep a previously visible amount on screen after masking.
@Composable
internal fun <T> BalanceChange(value: T, visible: Boolean, content: @Composable (T) -> Unit) {
    if (!visible || !android.animation.ValueAnimator.areAnimatorsEnabled()) content(value)
    else androidx.compose.animation.Crossfade(value, animationSpec = androidx.compose.animation.core.tween(165),
        label = "Balance", content = content)
}
