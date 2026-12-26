package com.suhasofficially.vault.ui

import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Network
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.common.BitMatrix
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.platform.testTag
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.model.*
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.suhasofficially.vault.R
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.*
import java.net.*
import java.util.Date

internal class WifiUnavailable(val messageId: Int) : Exception()

internal fun Context.wifiAddress(): Pair<Network, Inet4Address> {
    val manager = getSystemService(ConnectivityManager::class.java)
    val network = manager.activeNetwork ?: throw WifiUnavailable(R.string.desktop_wifi)
    val caps = manager.getNetworkCapabilities(network) ?: throw WifiUnavailable(R.string.desktop_wifi)
    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) throw WifiUnavailable(R.string.desktop_vpn)
    if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) throw WifiUnavailable(R.string.desktop_wifi)
    val address = manager.getLinkProperties(network)?.linkAddresses?.map { it.address }
        ?.filterIsInstance<Inet4Address>()?.firstOrNull { it.isSiteLocalAddress }
        ?: throw WifiUnavailable(R.string.desktop_ip)
    return network to address
}

internal fun desktopQr(url: String): BitMatrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 1, 1)

private fun DrawScope.drawQr(matrix: BitMatrix) {
    val block = (size.minDimension / matrix.width).toInt().coerceAtLeast(1).toFloat()
    val margin = ((size.minDimension - block * matrix.width) / 2).toInt().toFloat()
    drawRect(Color.White)
    for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
        if (matrix[x,y]) drawRect(Color.Black, Offset(margin+x*block,margin+y*block), Size(block,block))
    }
}

@Composable
internal fun DesktopDialog(vm: MainViewModel, close: () -> Unit) {
    val context = LocalContext.current
    val sharing = (context.applicationContext as VaultApplication).desktop
    val status by sharing.state.collectAsState()
    val visible by vm.isBalanceVisible.collectAsState()
    val symbol by vm.currencySymbol.collectAsState()
    val active = status.id != null
    var canNotify by remember { mutableStateOf(sharing.canNotify()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { canNotify = sharing.canNotify() }
    fun leave() {
        val current = sharing.state.value
        if (current.id != null && !current.background) sharing.stop()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { leave() }
    DisposableEffect(sharing) { onDispose { leave() } }
    LaunchedEffect(visible) { if (!visible) sharing.stop() }
    ProfilePage(label(R.string.desktop_title),close,secure = true,fitActions = true) {
        key(status.id,status.pending) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                status.error?.let { Text(label(it),color = MaterialTheme.colorScheme.error) }
                if (!visible) Text(label(R.string.desktop_hidden))
                else {
                    if (!canNotify || (active && !status.background)) {
                        Text(label(R.string.desktop_foreground_only))
                        if (!active) OutlinedButton(onClick = {
                            val action = if (context.getSystemService(android.app.NotificationManager::class.java)
                                .getNotificationChannel(DESKTOP_CHANNEL)?.importance == android.app.NotificationManager.IMPORTANCE_NONE)
                                Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS
                            context.startActivity(Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName)
                                .putExtra(Settings.EXTRA_CHANNEL_ID,DESKTOP_CHANNEL))
                        }) { Text(label(R.string.desktop_settings)) }
                    }
                    if (active) {
                        status.pending?.let { draft ->
                            DesktopReview(draft,symbol,status.busy) { save ->
                                sharing.service?.answer(draft,save,vm::onNewLedgerRow)
                            }
                        }
                        DesktopSession(status,sharing)
                    } else {
                        Surface(shape = RoundedCornerShape(24.dp),color = MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Icon(Icons.Default.Devices,null,Modifier.size(40.dp),tint = MaterialTheme.colorScheme.primary)
                                Text(label(R.string.desktop_heading),style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold)
                                Text(label(R.string.desktop_intro))
                            }
                        }
                        Text(label(R.string.desktop_warning),style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        BrowserDetails(null,0L,sharing::stop)
                    }
                }
            }
        }
        if (visible) Button(onClick = { if (active) sharing.stop() else sharing.start() },
            modifier = Modifier.padding(horizontal = 18.dp).padding(top = 8.dp,bottom = 20.dp)
                .fillMaxWidth().heightIn(min = 56.dp).testTag("desktopAction"),
            colors = if (!active) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,contentColor = MaterialTheme.colorScheme.onErrorContainer)) {
            Text(label(if (!active) R.string.desktop_start else R.string.desktop_stop))
        }
    }
}

@Composable
private fun DesktopReview(draft: DesktopDraft, symbol: String, busy: Boolean, answer: (Boolean) -> Unit) {
    Surface(Modifier.fillMaxWidth(),shape = RoundedCornerShape(24.dp),color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label(when {
                draft.bill != null -> R.string.desktop_bill
                draft.original != null -> R.string.desktop_edit
                draft.template != null -> R.string.desktop_template
                else -> R.string.desktop_new
            }),color = MaterialTheme.colorScheme.primary,fontWeight = FontWeight.Bold)
            draft.original?.let { old ->
                Text(label(R.string.desktop_before))
                Text(listOf(old.name,displayMoney(old.amount,symbol),draft.originalAccount?.name,
                    old.category,storedDate(old.date)?.displayDate()).joinToString(" · "))
                HorizontalDivider()
                Text(label(R.string.desktop_after))
            }
            val row = draft.row
            Text(row.name,style = MaterialTheme.typography.titleLarge)
            val type = label(when (row.type) {
                "expense" -> R.string.ui_expense
                "income" -> R.string.ui_income
                else -> R.string.home_action_transfer
            })
            Text(type + " · " + displayMoney(row.amount,symbol),style = MaterialTheme.typography.titleMedium)
            Text(draft.from.name + (draft.to?.let { " → " + it.name } ?: (" · " + row.category)))
            Text(draft.day.displayDate())
            draft.bill?.nextDue(draft.day)?.let { Text(label(R.string.desktop_due,it.displayDate())) }
            draft.template?.let { Text(label(R.string.desktop_source,it.name)) }
            if (row.description.isNotBlank()) Text(row.description)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ answer(false) },Modifier.weight(1f),enabled = !busy) { Text(label(R.string.desktop_reject)) }
                Button({ answer(true) },Modifier.weight(1f).testTag("desktopSave"),enabled = !busy) {
                    Text(label(R.string.ui_save))
                }
            }
        }
    }
}

@Composable
private fun DesktopSession(status: DesktopStatus, sharing: DesktopSharing) {
    val context = LocalContext.current
    val approved = status.approved
    val reached = status.reached
    val address = status.endpoint
    val client = status.peer
    var seen by remember { mutableLongStateOf(0L) }
    var seconds by remember { mutableIntStateOf(300) }
    LaunchedEffect(status.id,approved) {
        while (isActive) {
            seen = sharing.service?.lastContact ?: 0L
            seconds = ((status.expires - SystemClock.elapsedRealtime()).coerceAtLeast(0) / 1000L).toInt()
            delay(1000)
        }
    }
    if (!approved) Text(label(R.string.desktop_time,seconds / 60, seconds % 60),style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(18.dp),verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when {
                approved -> {
                    Text(label(R.string.desktop_live),style = MaterialTheme.typography.titleLarge)
                    Text(client?.address.orEmpty(),fontFamily = FontFamily.Monospace)
                    if (status.background) Text(label(R.string.desktop_stay))
                }
                client != null -> {
                    Text(label(R.string.desktop_approve,client.address),style = MaterialTheme.typography.titleMedium)
                    Text(client.code, style = MaterialTheme.typography.headlineLarge, fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(label(R.string.desktop_match))
                    Button(onClick = { sharing.service?.approve() },modifier = Modifier.fillMaxWidth()) {
                        Text(label(R.string.desktop_yes))
                    }
                }
                address == null -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(label(R.string.desktop_testing))
                }
                else -> {
                    Text(label(if (reached) R.string.desktop_connected else R.string.desktop_wait),
                        style = MaterialTheme.typography.titleMedium)
                    val qr = remember(address) { desktopQr(address) }
                    Canvas(Modifier.size(166.dp).align(Alignment.CenterHorizontally)) { drawQr(qr) }
                    Text(label(R.string.desktop_open),style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(address,Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = {
                            context.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("Vault Desktop",address))
                        }) { Icon(Icons.Default.ContentCopy,label(R.string.desktop_copy)) }
                    }
                    Text(label(R.string.desktop_code),style = MaterialTheme.typography.bodyMedium)
                    Text(status.pin.chunked(4).joinToString(" "),fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineMedium,fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    BrowserDetails(client.takeIf { approved },seen,sharing::stop)
}

@Composable
private fun BrowserDetails(client: DesktopPeer?, seen: Long, disconnect: () -> Unit) {
    val context = LocalContext.current
    val recent = client != null && System.currentTimeMillis() - seen in 0L..10000L
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(),shape = RoundedCornerShape(20.dp),color = colors.surfaceVariant) {
        Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label(R.string.desktop_browsers),Modifier.weight(1f),fontWeight = FontWeight.Bold)
                Text(if (recent) "1" else "0",color = colors.primary,fontWeight = FontWeight.Bold)
            }
            if (client == null) Text(label(R.string.desktop_none),style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant)
            else {
                Text(client.name,fontWeight = FontWeight.SemiBold)
                Text(client.address,style = MaterialTheme.typography.bodyMedium)
                val time = android.text.format.DateFormat.getTimeFormat(context).format(Date(seen))
                Text(label(if (recent) R.string.desktop_seen else R.string.desktop_idle,time),
                    style = MaterialTheme.typography.bodyMedium,color = colors.onSurfaceVariant)
                TextButton(onClick = disconnect,modifier = Modifier.align(Alignment.End)) {
                    Text(label(R.string.desktop_disconnect),color = colors.error)
                }
            }
        }
    }
    Surface(Modifier.fillMaxWidth(),shape = RoundedCornerShape(20.dp),color = colors.surfaceVariant) {
        Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label(R.string.desktop_tips),fontWeight = FontWeight.Bold)
            for (tip in listOf(R.string.desktop_wifi,R.string.desktop_help,R.string.desktop_stay)) {
                Text(label(tip),style = MaterialTheme.typography.bodyMedium,color = colors.onSurfaceVariant)
            }
        }
    }
}
