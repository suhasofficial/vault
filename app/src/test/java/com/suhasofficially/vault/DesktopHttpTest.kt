package com.suhasofficially.vault

import com.suhasofficially.vault.ui.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigInteger
import java.net.*
import java.security.*
import java.security.interfaces.ECPublicKey
import java.security.spec.*
import java.util.Base64
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.*
import javax.crypto.spec.*

class DesktopHttpTest {
    private val ip = InetAddress.getByName("127.0.0.1") as Inet4Address
    @Volatile private var advance = 0L
    private val server = DesktopServer(now = { System.nanoTime() + TimeUnit.SECONDS.toNanos(advance) })
    private val peers = LinkedBlockingQueue<DesktopPeer>()
    private val connected = AtomicBoolean(true)
    private lateinit var url: String
    private lateinit var key: SecretKeySpec
    private val b64 = Base64.getEncoder()

    private fun running(block: (Future<*>) -> Unit) {
        val ready = CompletableFuture<String>()
        val service = Executors.newSingleThreadExecutor()
        val assets = DesktopAssets("phone=@@PUBLIC@@".trim(), byteArrayOf(), byteArrayOf())
        val task = service.submit {
            try {
                server.serve(ip,assets,connected::get,{ ready.complete(it) },{},{ peers.add(it) },preferredPort=0)
            } catch (e: Throwable) { ready.completeExceptionally(e); throw e }
        }
        try {
            url = ready.get(15,TimeUnit.SECONDS)
            block(task)
        } finally {
            server.close()
            service.shutdownNow()
        }
    }

    private fun request(path: String = "/", payload: String = "", token: String = "",
                        origin: String = url, host: String = URI(url).authority, rev: String = "0"): String {
        val method = if (path == "/") "GET" else "POST"
        val raw = "$method $path HTTP/1.1\r\nHost: $host\r\nOrigin: $origin\r\n" +
            "X-Vault-Session: $token\r\nX-Vault-Revision: $rev\r\nUser-Agent: Linux Firefox/131\r\n" +
            "Content-Length: ${payload.length}\r\nConnection: close\r\n\r\n$payload"
        return Socket(ip,URI(url).port).use { s ->
            s.soTimeout = 4500
            s.getOutputStream().apply { write(raw.toByteArray()); flush() }
            s.getInputStream().readBytes().toString(Charsets.ISO_8859_1)
        }
    }

    private fun proof(phone: String, pin: String): String {
        val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val own = pair.public as ECPublicKey
        val raw = own.encoded.takeLast(65).toByteArray()
        val pub = Base64.getDecoder().decode(phone)
        val point = ECPoint(BigInteger(1,pub.copyOfRange(1,33)), BigInteger(1,pub.copyOfRange(33,65)))
        val peer = KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(point,own.params))
        val secret = KeyAgreement.getInstance("ECDH").run { init(pair.private); doPhase(peer,true); generateSecret() }
        val salt = MessageDigest.getInstance("SHA-256").digest(pub+raw)
        val keys = Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(salt,algorithm))
            init(SecretKeySpec(doFinal(secret),algorithm))
            doFinal("Vault Desktop v1\u0001".toByteArray())
        }
        key = SecretKeySpec(keys,16,16,"AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,SecretKeySpec(keys,0,16,"AES"))
        val proof = cipher.doFinal(pin.toByteArray())
        return listOf(raw,cipher.iv,proof).joinToString("."){ b64.encodeToString(it) }
    }

    @Test(timeout=30000L) fun phoneApprovalRequiredAndOnlyPairedBrowserGetsEncryptedUpdates() = running { task ->
        assertTrue(url.startsWith("http://"))
        assertTrue(request(host="example.org").isEmpty())
        val login = Socket(ip,URI(url).port).use { request() } // idle preconnect
        assertTrue(login.contains("Cache-Control: no-store"))
        assertFalse(login.contains(server.pin))
        assertFalse(server.approve())
        val phone = login.substringAfter("phone=")
        assertTrue(request("/pair",proof(phone,"00000000")).contains("403 Forbidden"))
        val valid = proof(phone,server.pin)
        assertTrue(request("/pair",valid,origin="http://example.org").contains("403 Forbidden"))
        val response = request("/pair",valid)
        assertTrue(response.startsWith("HTTP/1.1 200 OK"))
        val session = response.substringAfter("\r\n\r\n")
        assertTrue(request("/pair",valid).contains("403 Forbidden"))
        assertTrue(request("/data",token="another").contains("403 Forbidden"))
        assertTrue(peers.isEmpty())
        assertTrue(request("/data",token=session).contains("202 Accepted"))
        assertEquals("Firefox · Linux",peers.remove().name)
        assertTrue(server.approve())
        server.publish("private ledger".toByteArray())
        assertTrue(request("/data").contains("403 Forbidden"))
        assertTrue(request("/data",token=session,origin="http://other").contains("403 Forbidden"))
        val report = request("/data",token=session)
        assertFalse(report.contains("private ledger"))
        val bytes = report.substringAfter("\r\n\r\n").toByteArray(Charsets.ISO_8859_1)
        fun read() = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,bytes,0,12))
            doFinal(bytes,12,bytes.size-12).decodeToString()
        }
        assertEquals("private ledger",read())
        bytes[14] = (bytes[14].toInt() xor 1).toByte()
        assertTrue(runCatching { read() }.isFailure)
        assertTrue(request("/data",token=session,rev="1").contains("204 No Content"))
        server.publish("new ledger".toByteArray())
        assertTrue(request("/data",token=session,rev="1").contains("X-Vault-Revision: 2"))
        assertTrue(request("/stop",token=session).contains("204 No Content"))
        task.get(5,TimeUnit.SECONDS)
        assertTrue(runCatching { request() }.isFailure)
    }

    @Test(timeout=30000L) fun activeBrowserOutlivesFiveMinutesThenDisconnectedBrowserExpires() = running { task ->
        val valid = proof(request().substringAfter("phone="),server.pin)
        val token = request("/pair",valid).substringAfter("\r\n\r\n")
        assertTrue(request("/data",token=token).contains("202 Accepted"))
        assertTrue(request("/draft","invalid",token).contains("403 Forbidden"))
        assertTrue(server.approve())
        server.publish("data".toByteArray())
        repeat(10) {
            advance += 60L
            assertTrue(request("/data",token=token,rev="1").contains("204 No Content"))
        }
        assertTrue(server.connected)
        assertTrue(request("/draft","a".repeat(80),token).contains("403 Forbidden"))
        advance += 121L
        assertFalse(server.connected)
        assertTrue(runCatching { task.get(5,TimeUnit.SECONDS) }.exceptionOrNull()?.cause is DesktopServer.Expired)
    }

    @Test(timeout=20000L) fun locksAfterFiveInvalidAttempts() = running { task ->
        repeat(5) { runCatching { request("/pair","invalid") } }
        assertTrue(runCatching { task.get(5,TimeUnit.SECONDS) }.exceptionOrNull()?.cause is DesktopServer.Locked)
    }

    @Test(timeout=20000L) fun wifiChangeClosesTheListener() = running { task ->
        connected.set(false)
        assertTrue(runCatching { task.get(5,TimeUnit.SECONDS) }.exceptionOrNull()?.cause is DesktopServer.NetworkChanged)
        assertTrue(runCatching { request() }.isFailure)
    }
}
