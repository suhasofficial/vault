package com.suhasofficially.vault.ui

import android.text.format.Formatter
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.BuildConfig
import com.suhasofficially.vault.R
import com.suhasofficially.vault.ui.theme.FloatingAction
import java.text.NumberFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun UpdatePrompt(
    state: Int, release: Release?, progress: Int, download: () -> Unit, install: () -> Unit,
    retry: () -> Unit, close: () -> Unit
) {
    if (state == 0) return
    val installing = state == R.string.ota_installing
    val downloading = state == R.string.update_downloading
    val colors = MaterialTheme.colorScheme
    val notes = release?.notes.orEmpty()
    val lines by produceState(emptyList<NoteLine>(), notes) {
        value = if (notes.isBlank()) emptyList() else withContext(Dispatchers.Default) { parseReleaseNotes(notes) }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
        dismissOnClickOutside = false, dismissOnBackPress = !installing
    )) {
        Surface(Modifier.fillMaxSize(), color = colors.background, contentColor = colors.onBackground) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (!installing) IconButton(onClick = close) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.ui_back))
                    }
                    Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp))
                }
                val scroll = rememberLazyListState()
                // Bring the progress and verification result back into view after long notes.
                LaunchedEffect(state) { scroll.scrollToItem(0) }
                LazyColumn(
                    Modifier.widthIn(max = 600.dp).weight(1f).fillMaxWidth().testTag("otaContent"),
                    state = scroll,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item("status") { ReleaseStatus(state, release, progress) }
                    if (state == R.string.update_none || state == R.string.ota_success) {
                        item("alerts") {
                            Surface(Modifier.fillMaxWidth(), color = colors.surface, shape = RoundedCornerShape(24.dp)) {
                                UpdateAlertPreference()
                            }
                        }
                    }
                    if (lines.isNotEmpty()) {
                        if (lines.first().heading == 0) item("notes") {
                            Text(stringResource(R.string.screen_what_s_new_in_vault),
                                Modifier.padding(top = 8.dp).semantics { heading() },
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        items(lines) { line -> ReleaseLine(line) }
                    }
                    item("source") {
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Default.Shield, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.update_source), color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                // Keep the action above system navigation regardless of the length of the notes.
                if (!installing) Box(Modifier.widthIn(max = 600.dp).padding(horizontal = 18.dp, vertical = 8.dp)) {
                    when (state) {
                        R.string.update_found -> FloatingAction(download, Modifier.fillMaxWidth().testTag("otaDownload")) {
                            Icon(Icons.Default.Download, null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.update_download))
                        }
                        in installable -> FloatingAction(install, Modifier.fillMaxWidth().testTag("otaInstall")) {
                            Icon(Icons.Default.SystemUpdate, null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.update_install))
                        }
                        R.string.update_invalid, R.string.update_error -> FloatingAction(retry, Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.ota_retry))
                        }
                        else -> FloatingAction(close, Modifier.fillMaxWidth(), secondary = downloading) {
                            Text(stringResource(if (downloading || state == R.string.update_checking)
                                R.string.common_cancel else R.string.ui_close))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseStatus(state: Int, release: Release?, progress: Int) {
    val colors = MaterialTheme.colorScheme
    val checking = state == R.string.update_checking || state == R.string.ota_installing
    val downloading = state == R.string.update_downloading
    val failed = state == R.string.update_error || state == R.string.update_invalid || state == R.string.ota_failed
    val verified = state == R.string.update_none || state == R.string.ota_success || state == R.string.update_ready
    val accent = if (failed) colors.error else colors.primary
    val container = if (failed) colors.onError else colors.onPrimary
    val context = LocalContext.current
    val fraction = (progress / 100f).coerceIn(0f, 1f)
    val animated = animateFloatAsState(if (downloading) fraction else 0f, tween(160), label = "download")
    Surface(shape = RoundedCornerShape(30.dp), color = colors.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.drawBehind {
            val center = Offset(size.width / 2, 68.dp.toPx())
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .16f), accent.copy(alpha = 0f)),
                center, 158.dp.toPx()), radius = 158.dp.toPx(), center = center)
            for (radius in listOf(58.dp, 82.dp, 110.dp)) {
                drawCircle(accent.copy(alpha = .09f), radius.toPx(), center, style = Stroke(1.dp.toPx()))
            }
        }.animateContentSize(tween(180)).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.vault_), null, Modifier.requiredSize(140.dp))
                if (checking) CircularProgressIndicator(Modifier.fillMaxSize(), strokeWidth = 3.dp)
                if (downloading) CircularProgressIndicator(progress = { animated.value },
                    modifier = Modifier.fillMaxSize(), strokeWidth = 4.dp)
                if (verified || failed || state == R.string.update_found) {
                    val icon = if (failed) Icons.Default.PriorityHigh else if (verified) Icons.Default.Check else Icons.Default.South
                    Icon(icon, null, Modifier.align(Alignment.BottomEnd).size(30.dp)
                        .background(accent, CircleShape).padding(5.dp), tint = container)
                }
            }
            if (release != null) {
                val size = remember(release.size, context) { Formatter.formatFileSize(context, release.size) }
                Text("Vault ${release.tag}", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(if (downloading) NumberFormat.getPercentInstance().format(fraction) + "  ·  " + size else size,
                    style = MaterialTheme.typography.labelLarge, color = accent,
                    modifier = Modifier.background(accent.copy(alpha = .09f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp))
            }
            Text(if (state in installable) reviewText(state) else stringResource(state), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = if (release == null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                color = if (failed) colors.error else colors.onSurface, textAlign = TextAlign.Center)
            Text(stringResource(R.string.extra_installed_1_s_build_2_d, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ReleaseLine(line: NoteLine) {
    if (line.rule) { HorizontalDivider(); return }
    val heading = line.heading > 0
    val typography = MaterialTheme.typography
    Row(Modifier.fillMaxWidth().padding(start = (12 * line.indent).dp, top = if (heading) 8.dp else 0.dp)) {
        if (line.marker.isNotEmpty()) Text(line.marker, Modifier.padding(end = 10.dp),
            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text(line.text, if (heading) Modifier.semantics { heading() } else Modifier,
            style = when (line.heading) {
                0 -> typography.bodyLarge
                1, 2 -> typography.titleLarge
                else -> typography.titleMedium
            }, fontWeight = if (heading) FontWeight.Bold else null)
    }
}
