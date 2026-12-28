package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.*
import com.suhasofficially.vault.ui.theme.formViewport
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun ProfilePage(title: String, close: () -> Unit, actions: @Composable RowScope.() -> Unit = {},
                         secure: Boolean = false,
                         fitActions: Boolean = false,
                         content: @Composable ColumnScope.() -> Unit) {
    Dialog(close,properties = DialogProperties(usePlatformDefaultWidth = false,decorFitsSystemWindows = false,
        securePolicy = if (secure) androidx.compose.ui.window.SecureFlagPolicy.SecureOn
            else androidx.compose.ui.window.SecureFlagPolicy.Inherit)) {
        Surface(Modifier.fillMaxSize(),color = MaterialTheme.colorScheme.background) {
            val page = Modifier.fillMaxSize()
            Column(if (fitActions) page.formViewport() else page.windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp,vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = close) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, label(R.string.common_back))
                    }
                    Text(title, Modifier.weight(1f),style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold)
                    actions()
                }
                content()
            }
        }
    }
}

// Settings and the full list share expiry and transfer grouping rules.
internal fun visibleBinGroups(rows: List<VaultTransaction>, now: Long) =
    rows.filter { (it.deletedAt ?: 0L) > now - BIN_LIFETIME }
        .groupBy { it.pairId ?: it.id }.values.toList()

@Composable
internal fun RecycleBin(vm: MainViewModel, close: () -> Unit) {
    val accounts by vm.accounts.collectAsState()
    val symbol by vm.currencySymbol.collectAsState()
    val visible by vm.isBalanceVisible.collectAsState()
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<VaultTransaction>?>(null) }
    var failure by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        now = System.currentTimeMillis()
        refresh++
    }
    LaunchedEffect(refresh) {
        failure = null
        try { vm.recentlyDeleted.collect { rows = it } }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failure = R.string.bin_read_failed }
    }
    LaunchedEffect(Unit) {
        while (isActive) { delay(60_000); now = System.currentTimeMillis() }
    }
    val groups = remember(rows,now) {
        visibleBinGroups(rows.orEmpty(), now)
    }
    ProfilePage(label(R.string.bin_title),close,actions = {
        IconButton(onClick = { refresh++ },enabled = busy == null) {
            Icon(Icons.Default.Refresh, label(R.string.bin_refresh))
        }
    }) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(label(R.string.bin_description),color = MaterialTheme.colorScheme.onSurfaceVariant)
                failure?.let { Text(label(it),color = MaterialTheme.colorScheme.error) }
            }
            if (rows == null && failure == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (rows != null && failure == null && groups.isEmpty()) item { Text(label(R.string.bin_empty)) }
            items(groups,key = { it.first().id }) { group ->
                val row = group.firstOrNull { it.type == "expense" } ?: group.first()
                val wallets = group.mapNotNull { leg -> accounts.find { it.id == leg.accountId } }
                val archived = wallets.any { it.isArchived }
                val expiry = Instant.ofEpochMilli(requireNotNull(row.deletedAt) + BIN_LIFETIME)
                    .atZone(ZoneId.systemDefault()).toLocalDate()
                Surface(modifier = Modifier.fillMaxWidth().testTag("deleted-" + row.id),
                    shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(row.name, style = MaterialTheme.typography.titleMedium,fontWeight = FontWeight.Bold)
                        Text(listOfNotNull(if (visible) displayMoney(row.amount,symbol) else "••••",
                            storedDate(row.date)?.displayDate(), wallets.joinToString(" · ") { it.name })
                            .joinToString("  ·  "))
                        when {
                            row.historyOnly == true -> Text(label(R.string.bin_history_info))
                            row.debtId != null -> Text(label(R.string.ui_debt))
                            row.loanId != null -> Text(label(R.string.ui_loan))
                            row.sharedAmount != null -> Text(label(R.string.bin_split))
                        }
                        if (row.pairId != null) Text(label(R.string.bin_transfer))
                        if (archived) Text(label(R.string.wallet_restore_first),color = MaterialTheme.colorScheme.error)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label(R.string.bin_expires,expiry.displayDate()),Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall)
                            FilledTonalButton(enabled = busy == null && !archived,onClick = {
                                busy = row.id
                                failure = null
                                scope.launch {
                                    try { vm.restoreFromBin(row.id) }
                                    catch (e: CancellationException) { throw e }
                                    catch (_: Exception) { failure = R.string.bin_restore_failed }
                                    finally { busy = null }
                                }
                            }) { Text(label(R.string.bin_restore)) }
                        }
                    }
                }
            }
            if (groups.isNotEmpty()) item {
                TextButton(enabled = busy == null,onClick = { confirm = true }) {
                    Text(label(R.string.bin_clear),color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text(label(R.string.bin_confirm)) },
        confirmButton = { TextButton(onClick = { vm.emptyBin(); confirm = false }) { Text(label(R.string.bin_clear)) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(label(android.R.string.cancel)) } })
}
