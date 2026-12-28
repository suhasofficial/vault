package com.suhasofficially.vault.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.suhasofficially.vault.R
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// The developer's receive QR is the only source for the payee name, clipboard and saved image.
// Keep the original encoding and provider identifier in both QR images.
private const val SUPPORT_QR = "upi://pay?pa=suhaskuthnikar0p-1@okaxis&pn=Suhas%20K%20M&aid=uGICAgIDrnKOkCQ"

// The user chooses an amount and confirms in their UPI app. No private ledger data or
// provider-specific QR identifier is sent and returning to Vault never implies payment.
internal fun supportPaymentIntent(): Intent {
    val recipient = Uri.parse(SUPPORT_QR)
    val uri = Uri.Builder().scheme("upi").authority("pay")
        .appendQueryParameter("pa", requireNotNull(recipient.getQueryParameter("pa")))
        .appendQueryParameter("pn", requireNotNull(recipient.getQueryParameter("pn")))
        .appendQueryParameter("cu", "INR")
        .build()
    return Intent(Intent.ACTION_VIEW, uri)
}

internal fun supportQrBitmap(): Bitmap {
    val grid = QRCodeWriter().encode(SUPPORT_QR, BarcodeFormat.QR_CODE, 1, 1)
    val size = grid.width
    val pixels = IntArray(size * size) { index ->
        if (grid[index % size, index / size]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}

internal fun writeSupportQr(code: Bitmap, output: OutputStream) {
    // Use whole modules with a white quiet zone even when the phone uses a dark theme.
    val png = Bitmap.createScaledBitmap(code, code.width * 20, code.height * 20, false)
    try {
        check(png.compress(Bitmap.CompressFormat.PNG, 100, output))
    } finally {
        png.recycle()
    }
}

private fun saveSupportQr(resolver: ContentResolver, code: Bitmap) {
    val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "Vault-Support-QR.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Vault")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = checkNotNull(resolver.insert(collection, values))
    try {
        checkNotNull(resolver.openOutputStream(uri)).use { writeSupportQr(code, it) }
        val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
        check(resolver.update(uri, ready, null, null) == 1)
    } catch (error: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw error
    }
}

@Composable
internal fun SupportVaultLink() {
    var show by remember { mutableStateOf(false) }
    SettingsDetailItemInGroup(Icons.Default.Favorite, stringResource(R.string.tip_title),
        stringResource(R.string.tip_subtitle)) { show = true }
    if (show) Dialog(onDismissRequest = { show = false }) {
        SupportCard { show = false }
    }
}

@Composable
private fun SupportCard(close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val payee = remember { Uri.parse(SUPPORT_QR) }
    val id = requireNotNull(payee.getQueryParameter("pa"))
    val name = requireNotNull(payee.getQueryParameter("pn"))
    val qr = remember { supportQrBitmap() }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableIntStateOf(0) }

    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surface) {
        Column(
            Modifier.widthIn(max = 400.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Favorite, null, tint = colors.primary,
                    modifier = Modifier.background(colors.primary.copy(alpha = .12f), CircleShape).padding(9.dp).size(19.dp))
                Text(stringResource(R.string.tip_title), Modifier.weight(1f), style = type.titleLarge)
                IconButton(close) { Icon(Icons.Default.Close, stringResource(R.string.tip_done)) }
            }
            Text(stringResource(R.string.tip_intro), style = type.bodyMedium, textAlign = TextAlign.Center)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(name, style = type.titleMedium)
                SelectionContainer {
                    Text(id, style = type.bodyMedium.copy(textDirection = TextDirection.Ltr), textAlign = TextAlign.Center)
                }
            }
            Surface(shape = MaterialTheme.shapes.large, color = Color.White) {
                Image(remember(qr) { qr.asImageBitmap() }, stringResource(R.string.tip_qr_label, name),
                    modifier = Modifier.padding(4.dp).widthIn(max = 212.dp).fillMaxWidth().aspectRatio(1f),
                    filterQuality = FilterQuality.None)
            }
            Button(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                onClick = {
                    message = 0
                    try {
                        context.startActivity(supportPaymentIntent())
                    } catch (_: ActivityNotFoundException) {
                        message = R.string.tip_unavailable
                    } catch (_: SecurityException) {
                        message = R.string.tip_unavailable
                    }
                }
            ) {
                Icon(Icons.Default.Payment, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.tip_pay))
            }
            Text(stringResource(R.string.tip_fallback), style = type.bodySmall,
                textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
            if (message == R.string.tip_unavailable) {
                Text(stringResource(message), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = type.bodySmall, color = colors.error, textAlign = TextAlign.Center)
            }
            OutlinedButton(
                enabled = !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                onClick = {
                    if (saving) return@OutlinedButton
                    saving = true
                    message = 0
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { saveSupportQr(context.contentResolver, qr) }
                            message = R.string.tip_saved
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            message = R.string.tip_save_failed
                        } finally {
                            saving = false
                        }
                    }
                }
            ) {
                Icon(Icons.Default.Download, null, Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(if (saving) R.string.tip_saving else R.string.tip_save))
            }
            OutlinedButton(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                message = try {
                    checkNotNull(clipboard).setPrimaryClip(ClipData.newPlainText("UPI ID", id))
                    R.string.tip_copied
                } catch (_: Exception) {
                    R.string.tip_copy_failed
                }
            }) {
                Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.tip_copy))
            }
            if (message != 0 && message != R.string.tip_unavailable) {
                val error = message == R.string.tip_save_failed || message == R.string.tip_copy_failed
                Text(stringResource(message), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = type.bodySmall, color = if (error) colors.error else colors.primary, textAlign = TextAlign.Center)
            }
            Text(stringResource(R.string.tip_verify), style = type.bodySmall, textAlign = TextAlign.Center)
            Text(stringResource(R.string.tip_overseas), style = type.bodySmall,
                color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}
