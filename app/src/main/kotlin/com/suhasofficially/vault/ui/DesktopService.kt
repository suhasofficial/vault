package com.suhasofficially.vault.ui

import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Network
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.suhasofficially.vault.MainActivity
import com.suhasofficially.vault.R
import com.suhasofficially.vault.VaultApplication
import com.suhasofficially.vault.data.model.VaultTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import java.net.Inet4Address
import java.net.SocketException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal const val DESKTOP_CHANNEL = "desktop_sharing"
private const val START = "vault.desktop.START"
private const val STOP = "vault.desktop.STOP"
private const val NOTICE = 70629

internal data class DesktopStatus(
    val id: String? = null, val background: Boolean = false,
    val pin: String = "", val endpoint: String? = null, val expires: Long = 0,
    val peer: DesktopPeer? = null, val reached: Boolean = false, val approved: Boolean = false,
    val pending: DesktopDraft? = null, val busy: Boolean = false, val error: Int? = null
)

// Only explicit starts from the visible Activity can create a new session. No credentials on disk.
internal class DesktopSharing(private val app: VaultApplication) {
    val state = MutableStateFlow(DesktopStatus())
    var service: DesktopService? = null
    private val notices get() = app.getSystemService(NotificationManager::class.java)
    fun canNotify() = ContextCompat.checkSelfPermission(app,android.Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED && notices.areNotificationsEnabled() &&
        notices.getNotificationChannel(DESKTOP_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    fun start() {
        if (state.value.id != null) return
        try {
            notices.createNotificationChannel(NotificationChannel(DESKTOP_CHANNEL,app.getString(R.string.desktop_title),
                NotificationManager.IMPORTANCE_LOW).apply { setSound(null,null); enableVibration(false); setShowBadge(false) })
            val id = UUID.randomUUID().toString()
            state.value = DesktopStatus(id,canNotify(),expires = SystemClock.elapsedRealtime() + 300_000)
            checkNotNull(ContextCompat.startForegroundService(app,
                Intent(app,DesktopService::class.java).setAction(START).setIdentifier(id)))
        } catch (_: Exception) { state.value = DesktopStatus(error = R.string.desktop_error) }
    }

    fun stop() {
        service?.finish() ?: run { state.value = DesktopStatus() }
    }
}

internal open class DesktopService : Service() {
    companion object { const val OPEN = "vault.desktop.OPEN" }
    private val app get() = application as VaultApplication
    private val sharing get() = app.desktop
    private val state get() = sharing.state
    private val prefs by lazy { getSharedPreferences("vault_prefs",MODE_PRIVATE) }
    private val visible get() = prefs.getBoolean("is_balance_visible",true)
    private val currency get() = prefs.getString("currency_symbol","₹") ?: "₹"
    private var current: Session? = null
    val lastContact get() = current?.server?.lastContact ?: 0L

    internal open fun network(): Pair<Network?,Inet4Address> = wifiAddress()
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.identifier
        when {
            id != null && id == state.value.id && intent.action == STOP -> {
                sharing.stop()
                stopSelfResult(startId)
            }
            id != null && id == state.value.id && intent.action == START && current == null -> {
                sharing.service = this
                try {
                    ServiceCompat.startForeground(this,NOTICE,notice(id),ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
                    val session = Session()
                    current = session
                    state.update { it.copy(pin = session.server.pin) }
                    session.serve()
                } catch (_: Exception) { finish(R.string.desktop_error) }
            }
            current == null -> stopSelfResult(startId)
        }
        return START_NOT_STICKY
    }

    private fun notice(id: String): Notification {
        val immutable = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val stop = PendingIntent.getService(this,0,
            Intent(this,DesktopService::class.java).setAction(STOP).setIdentifier(id),immutable)
        val open = PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).setAction(OPEN)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),immutable)
        val status = state.value
        val message = when {
            status.pending != null -> R.string.desktop_review_notice
            status.approved -> R.string.desktop_sharing
            status.peer != null -> R.string.desktop_verify
            else -> R.string.desktop_wait
        }
        return NotificationCompat.Builder(this,DESKTOP_CHANNEL).setSmallIcon(R.drawable.ic_notification_small)
            .setContentTitle(getString(R.string.desktop_title)).setContentText(getString(message))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setOnlyAlertOnce(true).setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true).setContentIntent(open).setDeleteIntent(stop)
            .addAction(0,getString(R.string.desktop_stop),stop).build()
    }

    private fun refresh() {
        val id = state.value.id ?: return
        if (sharing.canNotify()) {
            try { getSystemService(NotificationManager::class.java).notify(NOTICE,notice(id)) }
            catch (_: SecurityException) { finish(R.string.desktop_permission) }
        }
    }

    fun finish(error: Int? = null) {
        val old = current
        current = null
        old?.close()
        if (sharing.service === this) {
            sharing.service = null
            state.value = DesktopStatus(error = error)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        finish()
        super.onDestroy()
    }

    fun approve() { current?.approve() }
    fun answer(draft: DesktopDraft, save: Boolean, posted: suspend (VaultTransaction) -> Unit) {
        current?.answer(draft,save,posted)
    }

    private data class Offer(val ticket: String, val book: DesktopBook)
    private inner class Session {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val offer = AtomicReference<Offer?>()
        private val reviewing = AtomicBoolean()
        private val outcome = MutableStateFlow("")
        private val symbol = currency
        private val background = state.value.background
        private var pendingTicket = ""
        val server = DesktopServer(now = { TimeUnit.MILLISECONDS.toNanos(SystemClock.elapsedRealtime()) },draft = ::receive)

        fun close() {
            scope.cancel()
            offer.set(null)
            server.close()
        }

        fun serve() = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val wifi = network()
                    fun asset(name: String) = assets.open(name).use { it.readBytes() }
                    val files = DesktopAssets(asset("desktop-viewer.html").decodeToString(),
                        asset("desktop.js"),asset("desktop-pairing.js"))
                    server.serve(wifi.second,files,
                        { network() == wifi && visible && currency == symbol && (!background || sharing.canNotify()) },
                        { url -> scope.launch { state.update { it.copy(endpoint = url) } } },
                        { scope.launch { state.update { it.copy(reached = true) } } },
                        { peer -> scope.launch { state.update { it.copy(peer = peer) }; refresh() } })
                }
                finish()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (current === this@Session) finish(when (e) {
                    is WifiUnavailable -> e.messageId
                    is DesktopServer.Locked -> R.string.desktop_locked
                    is DesktopServer.Expired -> R.string.desktop_timeout
                    is DesktopServer.NetworkChanged -> R.string.desktop_changed
                    is DesktopServer.ProbeFailed -> R.string.desktop_probe
                    is SecurityException -> R.string.desktop_permission
                    is SocketException -> R.string.desktop_bind
                    else -> R.string.desktop_error
                })
            }
        }

        fun approve() {
            if (state.value.approved || !visible || !server.approve()) return
            state.update { it.copy(approved = true, pin = "") }
            refresh()
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        app.database.desktopBooks().combine(outcome) { book, result -> book to result }
                            .collect { (book, result) ->
                                val item = Offer(UUID.randomUUID().toString(),book)
                                val data = desktopReport(book.accounts,book.rows,book.categories,symbol,
                                    book.today,book,item.ticket,result)
                                if (visible && server.connected) {
                                    offer.set(item)
                                    server.publish(data)
                                }
                            }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { if (current === this@Session) finish(R.string.desktop_error) }
            }
        }

        // Socket workers can offer exactly one draft per snapshot. Only the phone can commit it.
        private fun receive(bytes: ByteArray): Boolean {
            val item = offer.get() ?: return false
            val draft = try {
                val json = JSONObject(bytes.decodeToString())
                if (json.getString("ticket") != item.ticket) return false
                item.book.parseDraft(json)
            } catch (_: Exception) { return false }
            if (!server.connected || !visible || !reviewing.compareAndSet(false,true)) return false
            if (!offer.compareAndSet(item,null)) {
                reviewing.set(false)
                return false
            }
            scope.launch {
                pendingTicket = item.ticket
                state.update { it.copy(pending = draft, error = null) }
                refresh()
            }
            return true
        }

        fun answer(draft: DesktopDraft, save: Boolean, posted: suspend (VaultTransaction) -> Unit) {
            val status = state.value
            if (status.pending !== draft || status.busy) return
            val newEntry = draft.original == null
            state.value = status.copy(busy = true)
            scope.launch {
                val saved = if (!save) null else try {
                    withContext(Dispatchers.IO) {
                        draft.commit(app.database) { server.connected && visible && currency == symbol }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { null }
                val result = if (!save) "rejected" else if (saved == null) "failed" else "saved"
                state.update { it.copy(pending = null, busy = false,
                    error = if (result == "failed") R.string.desktop_stale else null) }
                offer.set(null)
                reviewing.set(false)
                outcome.value = "$pendingTicket:$result"
                refresh()
                if (saved != null && newEntry) {
                    // The ledger commit succeeded. A secondary alert must never trigger a retry.
                    try { withContext(Dispatchers.IO) { posted(saved) } }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { /* Alerts are best effort. */ }
                }
            }
        }
    }
}
