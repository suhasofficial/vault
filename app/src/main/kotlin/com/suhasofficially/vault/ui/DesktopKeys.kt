package com.suhasofficially.vault.ui

import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * A fresh P-256 key for each foreground session. HTTP delivers the viewer itself, so a
 * hostile network could replace it. Encrypting PIN and reports protects against passive
 * observers only. The user must still verify the code and trust the local network.
 */
internal class DesktopKeys {
    private val pair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()
    private val public = pair.public as ECPublicKey
    private fun coordinate(n: BigInteger) = (ByteArray(32) + n.toByteArray()).takeLast(32).toByteArray()
    private val raw = byteArrayOf(4) + coordinate(public.w.affineX) + coordinate(public.w.affineY)
    val encoded: String = Base64.getEncoder().encodeToString(raw)

    fun accept(body: String, pin: String): DesktopChannel? = runCatching {
        val parts = body.split('.')
        require(parts.size == 3)
        val (client, nonce, proof) = parts.map { Base64.getDecoder().decode(it) }
        require(client.size == 65 && client[0] == 4.toByte() && nonce.size == 12 && proof.size == 24)
        val point = ECPoint(BigInteger(1,client.copyOfRange(1,33)), BigInteger(1,client.copyOfRange(33,65)))
        val key = KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(point,public.params))
        val secret = KeyAgreement.getInstance("ECDH").run {
            init(pair.private)
            doPhase(key,true)
            generateSecret()
        }
        val salt = MessageDigest.getInstance("SHA-256").digest(raw + client)
        // RFC 5869, SHA-256, separate PIN, report and draft keys.
        fun hmac(key: ByteArray, data: ByteArray) = Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key,"HmacSHA256"))
            doFinal(data)
        }
        val prk = hmac(salt,secret)
        secret.fill(0)
        val keys = hmac(prk,"Vault Desktop v1".toByteArray() + 1.toByte())
        // The second HKDF expand block is reserved for browser-to-phone drafts.
        val draftKey = hmac(prk,keys + "Vault Desktop v1".toByteArray() + 2.toByte())
        prk.fill(0)
        try {
            val entered = Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(keys,0,16,"AES"), GCMParameterSpec(128,nonce))
                doFinal(proof)
            }
            require(MessageDigest.isEqual(pin.toByteArray(),entered))
            val code = salt.take(3).joinToString("") { "%02X".format(Locale.ROOT,it) }
            DesktopChannel(code, SecretKeySpec(keys,16,16,"AES"), SecretKeySpec(draftKey,0,16,"AES"))
        } finally { keys.fill(0); draftKey.fill(0) }
    }.getOrNull()
}

internal class DesktopChannel(val code: String, private val key: SecretKeySpec,
                              private val incoming: SecretKeySpec) {
    fun openDraft(data: ByteArray): ByteArray = Cipher.getInstance("AES/GCM/NoPadding").run {
        require(data.size in 29..8192)
        init(Cipher.DECRYPT_MODE,incoming,GCMParameterSpec(128,data,0,12))
        doFinal(data,12,data.size-12)
    }

    fun seal(data: ByteArray): ByteArray = Cipher.getInstance("AES/GCM/NoPadding").run {
        init(Cipher.ENCRYPT_MODE,key)
        check(iv.size == 12)
        iv + doFinal(data)
    }
}
