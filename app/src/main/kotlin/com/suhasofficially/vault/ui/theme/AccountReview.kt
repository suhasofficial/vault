package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.ui.elasticScroll
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.AccountChanged
import com.suhasofficially.vault.data.AccountImpact
import com.suhasofficially.vault.data.RecoveryFailed
import com.suhasofficially.vault.data.VerifiedRecovery
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.NumberFormat

@Composable
private fun WalletScreen(title: Int, busy: Boolean, back: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = { if (!busy) back() }, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().formViewport()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = back, enabled = !busy) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
                    }
                    Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                }
                body()
            }
        }
    }
}

@Composable
internal fun ManageWallets(vm: MainViewModel, onBack: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val show by vm.isBalanceVisible.collectAsStateWithLifecycle()
    val symbol by vm.currencySymbol.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val duplicateNames = remember(accounts) {
        accounts.groupingBy { it.name.trim().lowercase() }.eachCount().filterValues { it > 1 }.keys
    }
    var checking by rememberSaveable { mutableStateOf<String?>(null) }
    WalletScreen(R.string.wallet_manage, false, onBack) {
        LazyColumn(Modifier.fillMaxSize().elasticScroll(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 36.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (accounts.isEmpty()) item { Text(stringResource(R.string.wallet_empty)) }
            for (archived in listOf(false, true)) {
                val group = accounts.filter { it.isArchived == archived }
                if (group.isEmpty()) continue
                item {
                    Text(stringResource(if (archived) R.string.wallet_archived else R.string.wallet_live),
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                items(group, key = { it.id }) { wallet ->
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AccountIcon(wallet.icon, tint = MaterialTheme.colorScheme.primary,
                                    backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = .12f))
                                Column(Modifier.weight(1f)) {
                                    val name = if (wallet.name.trim().lowercase() in duplicateNames) {
                                        val code = remember(wallet.id) { com.suhasofficially.vault.data.walletCode(wallet.id) }
                                        "${wallet.name}  ·  …$code"
                                    } else wallet.name
                                    Text(name, style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatCurrency(wallet.balance, symbol, isVisible = show),
                                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            WalletActions(wallet.id, archived, show,
                                check = { checking = wallet.id }, manage = { selected = wallet.id })
                        }
                    }
                }
            }
        }
    }
    checking?.let { id -> com.suhasofficially.vault.ui.WalletCheck(vm, id) { checking = null } }
    selected?.let { id -> AccountReview(vm, id, { selected = null }, { selected = null }) }
}

@Composable
private fun WalletActions(id: String, archived: Boolean, show: Boolean, check: () -> Unit, manage: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)
    val padding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
    val action: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(manage, modifier.heightIn(min = 48.dp).testTag("manageWallet-$id"),
            shape = shape, contentPadding = padding, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
            Icon(if (archived) Icons.Default.Unarchive else Icons.Default.Archive, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(if (archived) R.string.wallet_restore_action else R.string.wallet_archive_action))
        }
    }
    if (archived || !show) {
        action(Modifier.fillMaxWidth())
        return
    }
    val reconcile: @Composable (Modifier) -> Unit = { modifier ->
        Button(check, modifier.heightIn(min = 48.dp).testTag("reconcile-$id"), shape = shape,
            contentPadding = padding, colors = ButtonDefaults.buttonColors(
                containerColor = accent.copy(alpha = .12f), contentColor = accent)) {
            Icon(Icons.AutoMirrored.Filled.FactCheck, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.reconcile_wallet))
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 280.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                reconcile(Modifier.fillMaxWidth())
                action(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                reconcile(Modifier.weight(1.15f))
                action(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Decision(tag: String, text: Int, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().testTag(tag).toggleable(checked, role = Role.Checkbox, onValueChange = change)
        .heightIn(min = 48.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null)
        Text(stringResource(text), Modifier.weight(1f).padding(start = 12.dp))
    }
}

@Composable
private fun LinkedActivity(review: AccountImpact) {
    val links = review.links
    val locale = LocalConfiguration.current.locales[0]
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.wallet_links), fontWeight = FontWeight.Bold)
            for ((label, count) in listOf(
                R.string.ui_transactions to links.entries, R.string.bin_title to links.trashed,
                R.string.wallet_transfers to links.transfers,
                R.string.wallet_loans to links.loans, R.string.wallet_debts to links.debts,
                R.string.wallet_goals to links.goals, R.string.wallet_templates to links.templates,
                R.string.wallet_rules to links.schedules, R.string.wallet_running to review.activeRules.size
            )) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(label), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(numbers.format(count), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun AccountReview(vm: MainViewModel, id: String, dismiss: () -> Unit, committed: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val symbol by vm.currencySymbol.collectAsStateWithLifecycle()
    val show by vm.isBalanceVisible.collectAsStateWithLifecycle()
    var review by remember(id) { mutableStateOf<AccountImpact?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableIntStateOf(0) }
    var keep by remember(review) { mutableStateOf(false) }
    var pause by remember(review) { mutableStateOf(false) }
    var deleting by rememberSaveable(id) { mutableStateOf(false) }
    // Never persist consent or reuse a recovery file after recreation.
    var recovery by remember(review) { mutableStateOf<VerifiedRecovery?>(null) }

    LaunchedEffect(id) {
        try { review = vm.accountImpact(id) }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { error = R.string.wallet_loading_failed }
    }

    fun submit(success: Int?, operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = 0
        scope.launch(Dispatchers.Main.immediate) {
            try {
                operation()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                recovery = null
                error = when {
                    failure is AccountChanged -> R.string.wallet_changed
                    failure is RecoveryFailed || success == null -> R.string.wallet_backup_failed
                    else -> R.string.wallet_failed
                }
                return@launch
            } finally {
                busy = false
            }
            if (success != null) {
                Toast.makeText(context, success, Toast.LENGTH_SHORT).show()
                committed()
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val snapshot = review
        if (uri != null && deleting && snapshot != null) {
            submit(null) { recovery = vm.saveRecovery(snapshot, uri) }
        }
    }
    // The dialog has a separate composition. Use the same review for the title, the
    // action and its enabled state even when Room finishes loading between frames.
    val snapshot = review
    val archived = snapshot?.account?.isArchived == true
    val title = when {
        deleting -> R.string.wallet_remove
        archived -> R.string.wallet_restore
        else -> R.string.wallet_retire
    }
    WalletScreen(title, busy, {
        if (deleting) { deleting = false; recovery = null; error = 0 } else dismiss()
    }) {
        if (snapshot == null) {
            if (error == 0) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            else Text(stringResource(error), Modifier.padding(18.dp))
            return@WalletScreen
        }
        val account = snapshot.account
        val proof = recovery
        val accepted = (snapshot.zeroBalance || keep) && (snapshot.activeRules.isEmpty() || pause)
        val action = when {
            deleting && !snapshot.canDelete -> R.string.common_back
            deleting && proof == null -> R.string.wallet_save_recovery
            deleting -> R.string.wallet_remove
            archived -> R.string.wallet_restore_action
            else -> R.string.wallet_archive_action
        }
        val canSubmit = !busy && (deleting || archived || accepted)
        val scroll = rememberScrollState()
        LaunchedEffect(deleting) { scroll.scrollTo(0) }
        Column(Modifier.weight(1f).fillMaxWidth().elasticScroll().verticalScroll(scroll)
            .padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AccountIcon(account.icon, size = 52.dp, tint = MaterialTheme.colorScheme.primary,
                    backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = .12f))
                Column(Modifier.weight(1f)) {
                    Text(account.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(formatCurrency(account.balance, symbol, isVisible = show),
                        style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (deleting && !snapshot.canDelete) {
                Text(stringResource(R.string.wallet_cannot_delete), color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("deleteBlocked"))
                if (!snapshot.zeroBalance) Text(stringResource(R.string.wallet_balance_block))
                if (snapshot.links.trashed > 0) Text(stringResource(R.string.wallet_trash_block))
                if (snapshot.links.entries > 0) Text(stringResource(R.string.wallet_history_block))
                if (with(snapshot.links) { loans + debts + goals + schedules + templates > 0 })
                    Text(stringResource(R.string.wallet_plan_block))
                LinkedActivity(snapshot)
            } else if (deleting) {
                Text(if (proof == null) stringResource(R.string.wallet_safety)
                    else stringResource(R.string.wallet_verified, account.name))
            } else {
                Text(stringResource(if (archived) R.string.wallet_resume else R.string.wallet_history))
                LinkedActivity(snapshot)
                if (!archived && !snapshot.zeroBalance) Decision("keepBalance", R.string.wallet_keep, keep) { keep = it }
                if (!archived && snapshot.activeRules.isNotEmpty()) Decision("pauseRules", R.string.wallet_pause, pause) { pause = it }
                if (!archived && !snapshot.canDelete) Text(stringResource(R.string.wallet_blocked),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (error != 0) {
                Text(stringResource(error), Modifier.testTag("walletFailure"), color = MaterialTheme.colorScheme.error)
                LaunchedEffect(error) { scroll.scrollTo(scroll.maxValue) }
            }
        }
        if (!deleting && (archived || snapshot.canDelete)) {
            TextButton(enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("requestDelete"),
                onClick = { error = 0; deleting = true }) {
                Text(stringResource(R.string.wallet_remove), color = MaterialTheme.colorScheme.error)
            }
        }
        // Keep the action outside the scrollable review and above the safe window edge.
        Button(
            onClick = {
                when {
                    deleting && !snapshot.canDelete -> { deleting = false; error = 0 }
                    deleting && proof == null -> try {
                        picker.launch("Vault-recovery-" + System.currentTimeMillis() + ".vault")
                    } catch (_: Exception) { error = R.string.wallet_backup_failed }
                    deleting -> submit(R.string.wallet_deleted) { vm.deleteAccount(requireNotNull(proof)) }
                    archived -> submit(R.string.wallet_restored) { vm.restoreAccount(snapshot) }
                    else -> submit(R.string.wallet_retired) { vm.archiveAccount(snapshot, keep, pause) }
                }
            },
            enabled = canSubmit,
            modifier = Modifier.padding(horizontal = 18.dp).padding(top = 8.dp, bottom = 16.dp).fillMaxWidth()
                .heightIn(min = 56.dp).testTag("walletConfirm"),
            shape = RoundedCornerShape(18.dp),
            border = if (canSubmit) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = if (deleting && proof != null) ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError
            ) else ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text(stringResource(action), fontWeight = FontWeight.Bold)
        }
    }
}
