package com.suhasofficially.vault.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.ui.theme.readableAccent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun moneyColor(tone: ReportTone): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    return when (tone) {
        ReportTone.IN -> if (dark) Color(0xFF6CE5A9) else Color(0xFF006F4A)
        ReportTone.OUT -> if (dark) Color(0xFFFF918C) else Color(0xFFB72436)
        ReportTone.DEFAULT -> MaterialTheme.colorScheme.onSurface
    }
}

@Composable
internal fun ReportAmountRow(line: ReportLine) {
    ReviewRow(line.label, line.value, moneyColor(line.tone))
}

@Composable
internal fun ColumnScope.ReportPreview(report: FinancialReport, visible: Boolean, back: () -> Unit) {
    val context = LocalContext.current
    val accent = readableAccent(MaterialTheme.colorScheme.primary, true).toArgb()
    var format by remember(report) { mutableStateOf(ExportFormat.PDF) }
    var failed by remember(report, accent) { mutableStateOf(false) }
    val pages by key(report, accent) {
        produceState<List<PdfExporter.Page>?>(null) {
            try {
                value = withContext(Dispatchers.Default) { PdfExporter.layout(context, report, accent) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { failed = true }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).testTag("reportPreview"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, label(R.string.common_back)) }
        Text(label(R.string.fr_preview_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        if (report.spreadsheet != null) {
            for (choice in ExportFormat.entries) {
                FilterChip(selected = choice == format, onClick = { format = choice },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = .16f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary), label = {
                    Text(label(if (choice == ExportFormat.PDF) R.string.fr_pdf_tab else R.string.fr_excel_tab))
                })
            }
        }
    }
    val ready = pages
    val listState = rememberLazyListState()
    var zoom by remember(report) { mutableIntStateOf(100) }
    if (format == ExportFormat.Excel && report.spreadsheet != null) {
        SpreadsheetPreview(report)
    } else if (ready != null) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(label(R.string.fr_page, listState.firstVisibleItemIndex + 1, ready.size),
                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            IconButton({ zoom -= 50 }, enabled = zoom > 100) {
                Icon(Icons.Default.Remove, label(R.string.fr_zoom_out))
            }
            Text("$zoom%", style = MaterialTheme.typography.labelLarge)
            IconButton({ zoom += 50 }, enabled = zoom < 300) {
                Icon(Icons.Default.Add, label(R.string.fr_zoom_in))
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp)) {
            val width = maxWidth * (zoom / 100f)
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                LazyColumn(Modifier.width(width).fillMaxHeight().testTag("previewPages"), state = listState,
                    verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(ready.size) { index ->
                        val page = ready[index]
                        val description = remember(page) { page.description }
                        Canvas(Modifier.fillMaxWidth().clipToBounds().aspectRatio(PdfExporter.WIDTH.toFloat()/PdfExporter.HEIGHT)
                            .semantics { contentDescription = description }) {
                            scale(size.width / PdfExporter.WIDTH, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                                drawIntoCanvas { page.draw(context, it.nativeCanvas) }
                            }
                        }
                    }
                }
            }
        }
    } else {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (failed) Text(label(R.string.fr_preview_error)) else CircularProgressIndicator()
        }
    }
    ReportExportActions(report, ready, format, visible)
}

@Composable
private fun ColumnScope.SpreadsheetPreview(report: FinancialReport) {
    val rows = requireNotNull(report.spreadsheet)
    val widths = listOf(122, 202, 145, 116, 160, 158, 230).take(rows.first().size)
    Text(report.period, Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge)
    Column(Modifier.weight(1f).fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("previewSheet")) {
        Row(Modifier.background(Color(0xFF2A292F))) {
            rows.first().forEachIndexed { i, title ->
                Text(title, Modifier.width(widths[i].dp).padding(12.dp),
                    style = MaterialTheme.typography.labelLarge, color = Color(0xFFC6FF00))
            }
        }
        LazyColumn(Modifier.width(widths.sum().dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(report.lines.size) { index ->
                val line = report.lines[index]
                val values = rows[index+1]
                Row(Modifier.background(if (index % 2 == 0) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)) {
                    values.forEachIndexed { i, value ->
                        val amount = i == 5
                        Text(if (amount) line.value else value, Modifier.width(widths[i].dp).padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (amount) moneyColor(line.tone) else MaterialTheme.colorScheme.onSurface,
                            textAlign = if (amount) TextAlign.End else TextAlign.Start,
                            fontWeight = if (amount) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}
