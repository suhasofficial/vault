package com.suhasofficially.vault.ui

import org.json.JSONObject

internal const val UPDATE_FEED = "https://raw.githubusercontent.com/suhasofficial/Vault-releases/main/version.json"
internal const val MAX_NOTES = 65_536
internal const val MAX_APK = 350L * 1024 * 1024
internal data class Release(val tag: String, val notes: String, val url: String, val size: Long,
                            val hash: String, val versionCode: Int)

internal fun releaseFor(json: JSONObject, installed: Int): Release? {
    fun number(key: String): Long {
        val value = json.get(key)
        require(value is Int || value is Long)
        return (value as Number).toLong()
    }
    val code = number("versionCode")
    require(code in 1L..2_100_000_000L)
    val name = json.get("versionName") as String
    require(name.matches(Regex("[0-9][A-Za-z0-9.+_-]{0,63}")))
    val size = number("sizeBytes")
    require(size in 1..MAX_APK)
    val hash = json.get("sha256") as String
    require(hash.matches(Regex("[a-fA-F0-9]{64}")))
    val url = json.get("apkUrl") as String
    val prefix = "https://github.com/suhasofficial/Vault-releases/releases/download/"
    require(url.startsWith(prefix) && url.removePrefix(prefix).matches(
        Regex("[A-Za-z0-9][A-Za-z0-9._+-]{0,127}/[A-Za-z0-9][A-Za-z0-9._+-]{0,180}[.]apk")))
    val notes = if (json.has("releaseNotes")) json.get("releaseNotes") as String else ""
    require(notes.length <= MAX_NOTES)
    return if (code <= installed) null else Release("v$name", notes, url, size, hash, code.toInt())
}
