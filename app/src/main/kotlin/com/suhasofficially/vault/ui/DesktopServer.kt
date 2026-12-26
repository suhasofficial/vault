package com.suhasofficially.vault.ui

import java.io.*
import java.net.*
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicBoolean

internal data class DesktopAssets(val html: String, val script: ByteArray, val pairing: ByteArray)
internal data class DesktopPeer(val address: String, val code: String, val name: String)

// Only friendly labels reach the UI. A user agent is never an authentication factor.
internal fun browserName(agent: String): String {
    val browser = when {
        "Edg/" in agent -> "Edge"
        "OPR/" in agent -> "Opera"
        "Firefox/" in agent || "FxiOS/" in agent -> "Firefox"
        "Chrome/" in agent || "CriOS/" in agent -> "Chrome"
        "Safari/" in agent -> "Safari"
        else -> "Browser"
    }
    val os = when {
        "Android" in agent -> "Android"
        "iPhone" in agent || "iPad" in agent -> "iOS"
        "Windows" in agent -> "Windows"
        "CrOS" in agent -> "ChromeOS"
        "Macintosh" in agent -> "macOS"
        "Linux" in agent -> "Linux"
        else -> return browser
    }
    return "$browser · $os"
}

internal class DesktopServer(
    private val now: () -> Long = System::nanoTime,
    private val draft: (ByteArray) -> Boolean = { false }
) : Closeable {
    private val random = SecureRandom()
    val pin = (10000000 + random.nextInt(90000000)).toString()
    private val token = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
    private val keys by lazy { DesktopKeys() }
    @Volatile private var channel: DesktopChannel? = null
    @Volatile private var approved = false
    private class Frame(val revision: Int, val bytes: ByteArray)
    @Volatile private var frame: Frame? = null
    @Volatile private var deadline = Long.MAX_VALUE
    @Volatile private var html = ByteArray(0)
    @Volatile private var closed = false
    @Volatile private var listener: ServerSocket? = null
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    @Volatile var lastContact = 0L
        private set
    private val pairedLock = Any()
    @Volatile private var paired: InetAddress? = null
    @Volatile private var attempts = 0
    private val browserSeen = AtomicBoolean()
    private val notified = AtomicBoolean()
    private val workers = ThreadPoolExecutor(0, 6, 15, TimeUnit.SECONDS, SynchronousQueue())

    override fun close() {
        closed = true
        synchronized(pairedLock) {
            approved = false
            channel = null
            frame = null
        }
        runCatching { listener?.close() }
        workers.shutdownNow()
        clients.forEach { runCatching { it.close() } }
    }

    val connected get() = approved && !closed && now() < deadline

    fun approve() = synchronized(pairedLock) {
        if (closed || now() >= deadline || channel == null || !notified.get()) false else {
            approved = true
            deadline = now() + TimeUnit.MINUTES.toNanos(2)
            true
        }
    }

    // Encryption happens on the Room collector, never on the main thread or per poll.
    fun publish(data: ByteArray) {
        try {
            val current = channel ?: return
            if (!approved || closed) return
            val sealed = current.seal(data)
            synchronized(pairedLock) {
                if (!closed && approved && current === channel) frame = Frame((frame?.revision ?: 0)+1,sealed)
            }
        } finally { data.fill(0) }
    }

    fun serve(ip: Inet4Address, assets: DesktopAssets, connected: () -> Boolean, ready: (String) -> Unit,
              reached: () -> Unit, request: (DesktopPeer) -> Unit, preferredPort: Int = 8080) {
        require(ip.isSiteLocalAddress || ip.isLoopbackAddress)
        val address = requireNotNull(ip.hostAddress)
        deadline = now() + TimeUnit.MINUTES.toNanos(5)
        html = assets.html.replace("@@PUBLIC@@",keys.encoded).toByteArray()
        val socket = ServerSocket()
        listener = socket
        try {
            if (closed) return
            socket.reuseAddress = true
            try { socket.bind(InetSocketAddress(ip, preferredPort), 8) }
            catch (_: BindException) { socket.bind(InetSocketAddress(ip, 0), 8) }
            socket.soTimeout = 500
            val host = "$address:${socket.localPort}"
            val endpoint = "http://$host"
            val check = workers.submit(Callable { probe(ip, socket.localPort, host) })
            var verified = false
            var nextCheck = 0L
            while (!closed && attempts < 5) {
                if (now() >= deadline) throw Expired()
                if (now() >= nextCheck) {
                    if (!connected()) throw NetworkChanged()
                    nextCheck = now() + TimeUnit.SECONDS.toNanos(1)
                }
                if (!verified && check.isDone) {
                    try { check.get() } catch (e: ExecutionException) { throw ProbeFailed(e.cause) }
                    verified = true
                    ready(endpoint)
                }
                val client = try { socket.accept() } catch (_: SocketTimeoutException) { continue }
                clients.add(client)
                if (closed) { client.close(); break }
                try {
                    workers.execute {
                        try {
                            client.use {
                                it.soTimeout = 5000
                                handle(it,host,assets,reached,request)
                            }
                        } catch (_: IOException) {
                            // A browser can cancel a preconnect or close a tab.
                        } catch (_: IllegalArgumentException) {
                            // Unsupported request. Never echo input or log the PIN.
                        } finally { clients.remove(client) }
                    }
                } catch (_: RejectedExecutionException) {
                    clients.remove(client)
                    client.close()
                }
            }
            if (attempts >= 5) throw Locked()
        } catch (e: SocketException) {
            if (!closed) throw e
        } finally { close() }
    }

    class NetworkChanged : IOException()
    class Locked : IOException()
    class ProbeFailed(cause: Throwable?) : IOException(cause)

    class Expired : IOException()

    private fun probe(ip: Inet4Address, port: Int, host: String) {
        Socket().use { socket ->
            socket.soTimeout = 4000
            socket.connect(InetSocketAddress(ip,port),3000)
            socket.getOutputStream().apply {
                write("GET /health HTTP/1.1\r\nHost: $host\r\nConnection: close\r\n\r\n".toByteArray())
                flush()
            }
            require(socket.getInputStream().bufferedReader().readLine() == "HTTP/1.1 204 No Content")
        }
    }

    // Read outside the state lock. An idle browser connection must never block a second connection.
    private fun handle(socket: Socket, host: String, assets: DesktopAssets,
                        reached: () -> Unit = {}, request: (DesktopPeer) -> Unit = {}) {
        val peer = socket.inetAddress
        if (closed || attempts >= 5 || now() >= deadline) return
        if (!peer.isLoopbackAddress && !peer.isSiteLocalAddress) return
        val input = socket.getInputStream().buffered()
        var budget = 12288
        fun line(): String = buildString {
            while (true) {
                require(--budget > 0)
                val c = input.read()
                if (c == 13) { require(input.read() == 10); break }
                require(c in 32..126 || c == 9)
                append(c.toChar())
            }
        }
        val method = line()
        val headers = mutableMapOf<String,String>()
        while (true) {
            val field = line()
            if (field.isEmpty()) break
            require(':' in field)
            val key = field.substringBefore(':').lowercase()
            require(headers.put(key,field.substringAfter(':').trim()) == null)
        }
        require(headers["host"] == host && "transfer-encoding" !in headers)
        if (closed || attempts >= 5 || now() >= deadline) return
        if (paired != null && peer != paired) return respond(socket,"403 Forbidden")
        when (method) {
            "GET /health HTTP/1.1", "GET /favicon.ico HTTP/1.1" -> return respond(socket,"204 No Content")
            "GET / HTTP/1.1" -> {
                if (paired != null) return respond(socket,"409 Conflict",
                    "Already paired. Restart sharing on the phone to reconnect.".toByteArray())
                if (browserSeen.compareAndSet(false,true)) reached()
                return respond(socket,"200 OK",html,"text/html")
            }
            "GET /desktop.js HTTP/1.1" -> return respond(socket,"200 OK",assets.script,"text/javascript")
            "GET /pairing.js HTTP/1.1" -> return respond(socket,"200 OK",assets.pairing,"text/javascript")
        }
        if (headers["origin"] != "http://$host") return respond(socket,"403 Forbidden")
        if (method == "POST /pair HTTP/1.1") {
            val length = requireNotNull(headers["content-length"]?.toIntOrNull())
            require(length in 1..256)
            val body = ByteArray(length)
            DataInputStream(input).readFully(body)
            val accepted = synchronized(pairedLock) {
                if (closed || attempts >= 5 || paired != null) return@synchronized false
                val result = keys.accept(String(body,Charsets.US_ASCII),pin)
                if (result == null) { attempts++; false }
                else { channel = result; paired = peer; true }
            }
            if (accepted) respond(socket,"200 OK",token.toByteArray())
            else respond(socket,"403 Forbidden")
            return
        }
        if (peer != paired || headers["x-vault-session"] != token) return respond(socket,"403 Forbidden")
        if (method == "POST /stop HTTP/1.1") {
            respond(socket,"204 No Content")
            close()
            return
        }
        if (method == "POST /draft HTTP/1.1") {
            val current = channel
            if (!approved || current == null || frame == null) return respond(socket,"403 Forbidden")
            val size = headers["content-length"]?.toIntOrNull() ?: 0
            if (size !in 29..8192) return respond(socket,"400 Bad Request")
            val bytes = ByteArray(size)
            DataInputStream(input).readFully(bytes)
            val clear = try { current.openDraft(bytes) } catch (_: Exception) { return respond(socket,"403 Forbidden") }
            val accepted = try {
                !closed && approved && now() < deadline && draft(clear)
            } finally { clear.fill(0) }
            return respond(socket,if (accepted) "202 Accepted" else "409 Conflict")
        }
        if (method != "POST /data HTTP/1.1") return respond(socket,"404 Not Found")
        val current = channel ?: return
        // Only an approved, paired browser polling our data endpoint keeps a session alive.
        if (approved) deadline = now() + TimeUnit.MINUTES.toNanos(2)
        lastContact = System.currentTimeMillis()
        if (notified.compareAndSet(false,true)) {
            request(DesktopPeer(peer.hostAddress.orEmpty(),current.code,browserName(headers["user-agent"].orEmpty())))
        }
        val report = frame
        when {
            !approved || report == null -> respond(socket,"202 Accepted")
            headers["x-vault-revision"] == report.revision.toString() -> respond(socket,"204 No Content")
            else -> respond(socket,"200 OK",report.bytes,"application/octet-stream",
                "X-Vault-Revision: ${report.revision}\r\n")
        }
    }

    private fun respond(socket: Socket, status: String, bytes: ByteArray = ByteArray(0),
                        type: String = "text/plain", extra: String = "") {
        if (closed || now() >= deadline) return
        val headers = "HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: same-origin\r\n" +
            "Content-Security-Policy: default-src 'none'; script-src 'self'; style-src 'unsafe-inline'; " +
            "connect-src 'self'; frame-ancestors 'none'; form-action 'none'; base-uri 'none'\r\n" +
            "Cross-Origin-Resource-Policy: same-origin\r\nConnection: close\r\n" + extra + "\r\n"
        socket.getOutputStream().apply { write(headers.toByteArray()); write(bytes); flush() }
    }
}
