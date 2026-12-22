package com.suhasofficially.vault.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** All image work runs on the IO dispatcher. A gallery grant is needed only until Save. */
internal object ProfilePhotos {
    private const val SIDE = 640
    private const val MAX_BYTES = 1024 * 1024
    private const val PHOTO = "photoJpeg"

    private fun directory(context: Context) = File(context.filesDir, "profile")

    private fun owned(context: Context, uri: Uri): File? {
        if (uri.scheme != "file") return null
        val file = File(uri.path ?: return null).canonicalFile
        return file.takeIf { it.parentFile == directory(context).canonicalFile }
    }

    fun discard(context: Context, value: String) {
        try {
            owned(context, Uri.parse(value))?.delete()
        } catch (_: IOException) {
            // A stale URI must not stop the user from clearing or replacing their profile.
        }
    }

    // Decode at avatar resolution, apply orientation and discard camera metadata.
    private fun jpeg(context: Context, uri: Uri): ByteArray {
        owned(context, uri)?.let {
            if (it.length() !in 1..MAX_BYTES.toLong()) throw IOException()
            return it.readBytes()
        }
        require(uri.scheme == "content" || uri.scheme == "file")
        val source = if (uri.scheme == "file") {
            // A local file can be decoded from a read-only buffer without copying the original into the heap.
            File(requireNotNull(uri.path)).inputStream().channel.use { channel ->
                ImageDecoder.createSource(channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size()))
            }
        } else ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val size = info.size
            val scale = SIDE.toDouble() / maxOf(size.width, size.height)
            if (scale < 1) decoder.setTargetSize(
                (size.width * scale).toInt().coerceAtLeast(1),
                (size.height * scale).toInt().coerceAtLeast(1)
            )
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        return try {
            val bytes = ByteArrayOutputStream()
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, bytes)) throw IOException()
            bytes.toByteArray().also { require(it.size in 1..MAX_BYTES) }
        } finally {
            bitmap.recycle()
        }
    }

    private fun store(context: Context, bytes: ByteArray): File {
        val dir = directory(context)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException()
        val file = File.createTempFile("avatar-", ".jpg", dir)
        try {
            file.writeBytes(bytes)
            return file
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    fun copySelection(context: Context, uri: Uri): String =
        Uri.fromFile(store(context, jpeg(context, uri))).toString()

    // Optional field in the existing backup format. No grant, device path or external URI travels.
    fun snapshot(context: Context): JSONObject {
        val values = context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE).all
        val profile = JSONObject().put("name", values["user_name"] as? String ?: "User")
        val photo = values["user_photo"] as? String
        if (!photo.isNullOrBlank()) {
            try {
                profile.put(PHOTO, Base64.encodeToString(jpeg(context, Uri.parse(photo)), Base64.NO_WRAP))
            } catch (_: IOException) {
                profile.put("photoUnavailable", true)
            } catch (_: SecurityException) {
                profile.put("photoUnavailable", true)
            } catch (_: IllegalArgumentException) {
                profile.put("photoUnavailable", true)
            }
        }
        return profile
    }

    // Validate before touching Room. Legacy "photo" strings are device-specific and untrusted.
    fun stage(context: Context, profile: JSONObject?): File? {
        if (profile == null || !profile.has(PHOTO)) return null
        val encoded = profile.getString(PHOTO)
        require(encoded.length <= 4 * ((MAX_BYTES + 2) / 3))
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        require(bytes.size in 1..MAX_BYTES)
        val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            require(info.mimeType == "image/jpeg" && info.size.width in 1..SIDE && info.size.height in 1..SIDE)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }.recycle()
        return store(context, bytes)
    }
}
