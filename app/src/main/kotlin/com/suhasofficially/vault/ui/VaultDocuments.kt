package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal enum class VaultDocument(val title: Int, val asset: String) {
    GUIDE(VaultRes.string.screen_beginner_s_guide, "Vault-Beginners-Guide"),
    PRIVACY(VaultRes.string.screen_privacy_policy, "Vault-Privacy-Policy"),
    CHANGELOG(VaultRes.string.screen_changelog, "Vault-Changelog")
}

// Keep the underlying profile or setup step mounted, including its scroll position.
@Composable
internal fun DocumentLink(document: VaultDocument, icon: ImageVector? = null, detail: String = "") {
    var open by rememberSaveable { mutableStateOf(false) }
    if (icon == null) {
        TextButton(onClick = { open = true }) { Text(vaultText(VaultRes.string.ui_read_the_privacy_policy)) }
    } else {
        SettingsDetailItemInGroup(icon, vaultText(document.title), detail) { open = true }
    }
    if (open) {
        Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            DocumentScreen(document) { open = false }
        }
    }
}

internal data class DocumentSection(val title: String, val body: String)

// These bundled documents work offline. Each level-two heading starts a section.
internal fun readSections(markdown: String): List<DocumentSection> =
    markdown.replace("\r\n", "\n").split("\n## ").drop(1).map {
        DocumentSection(it.substringBefore('\n').trim(), it.substringAfter('\n', "").trim())
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentScreen(document: VaultDocument, close: () -> Unit) {
    val context = LocalContext.current
    val contents by produceState<String?>(null, document) {
        value = withContext(Dispatchers.IO) {
            try {
                context.assets.open(document.asset + ".md").bufferedReader().use { it.readText() }
            } catch (_: java.io.IOException) { "" }
        }
    }
    val guide = document == VaultDocument.GUIDE
    val preview = vaultText(when (document) {
        VaultDocument.GUIDE -> VaultRes.string.reading_guide
        VaultDocument.PRIVACY -> VaultRes.string.reading_privacy
        VaultDocument.CHANGELOG -> VaultRes.string.reading_changes
    })
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    var textMode by rememberSaveable { mutableStateOf(preview.isNotBlank()) }
    var translated by rememberSaveable(document, language.language) {
        mutableStateOf(preview.isNotBlank() && document != VaultDocument.PRIVACY)
    }
    val display = if (translated && (textMode || !guide)) preview else contents
    val sections = remember(display) { display?.let(::readSections).orEmpty() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vaultText(document.title), style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = close) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back))
                    }
                },
                actions = {
                    if (guide) {
                        TextButton(onClick = { textMode = !textMode }) { Text(if (textMode) vaultText(VaultRes.string.choice_pdf) else vaultText(VaultRes.string.choice_text)) }
                        SaveGuideButton()
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (preview.isNotBlank() && (textMode || !guide)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(vaultText(VaultRes.string.extra_translation_preview_check_the_english_original),
                        Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { translated = !translated }) {
                        Text(if (translated) "English" else language.getDisplayLanguage(language))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                contents == null -> CircularProgressIndicator()
                sections.isEmpty() -> Text(vaultText(VaultRes.string.ui_couldn_t_open_this_document))
                guide -> GuideReader(sections, textMode)
                else -> {
                    val subtitle = if (document == VaultDocument.CHANGELOG) {
                        vaultText(VaultRes.string.extra_installed_1_s_build_2_d, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
                    } else display.orEmpty().substringAfter('\n').substringBefore("\n## ").trim()
                    LazyColumn(
                        Modifier.fillMaxSize().elasticScroll(),
                        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        item { Text(subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(sections) { SectionText(it) }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SectionText(section: DocumentSection) {
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(section.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            Text(section.body, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun SaveGuideButton() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = VaultDocument.GUIDE.asset + ".pdf"
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            val message = withContext(Dispatchers.IO) {
                try {
                    context.assets.open(file).use { input ->
                        checkNotNull(context.contentResolver.openOutputStream(uri)).use { input.copyTo(it) }
                    }
                    context.getString(VaultRes.string.extra_guide_saved)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    context.getString(VaultRes.string.extra_couldn_t_save_the_guide_try_a)
                }
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
    IconButton(onClick = { save.launch(file) }) {
        Icon(Icons.Default.Download, contentDescription = vaultText(VaultRes.string.ui_save_pdf))
    }
}

@Composable
private fun GuideReader(sections: List<DocumentSection>, textMode: Boolean) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    var indexOpen by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var rendered by remember { mutableStateOf<Pair<Int, Bitmap>?>(null) }

    // One seekable file per visit. Keep only the current page and do all PDF work off the UI thread.
    LaunchedEffect(context) {
        try {
            withContext(Dispatchers.IO) {
                val file = File.createTempFile("vault-guide-", ".pdf", context.cacheDir)
                try {
                    context.assets.open(VaultDocument.GUIDE.asset + ".pdf").use { input ->
                        file.outputStream().use { input.copyTo(it) }
                    }
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                        PdfRenderer(descriptor).use { pdf ->
                            check(pdf.pageCount == sections.size)
                            snapshotFlow { page }.collect { number ->
                                pdf.openPage(number).use { sheet ->
                                    val bitmap = Bitmap.createBitmap(1080, 1080 * sheet.height / sheet.width,
                                        Bitmap.Config.ARGB_8888)
                                    bitmap.eraseColor(android.graphics.Color.WHITE)
                                    sheet.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    rendered = number to bitmap
                                }
                            }
                        }
                    }
                } finally {
                    file.delete()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }

    Column(Modifier.fillMaxSize()) {
        val section = sections[page]
        val bitmap = rendered?.takeIf { it.first == page }?.second
        key(page, textMode) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                if (textMode || failed) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(22.dp)) {
                        if (failed && !textMode) Text(vaultText(VaultRes.string.extra_showing_text_because_the_pdf_could_not))
                        SectionText(section)
                    }
                } else if (bitmap != null) {
                    Image(bitmap.asImageBitmap(), "${section.title}. ${section.body}",
                        Modifier.verticalScroll(rememberScrollState()).widthIn(max = 620.dp).fillMaxWidth()
                            .aspectRatio(bitmap.width.toFloat() / bitmap.height),
                        contentScale = ContentScale.FillWidth)
                } else CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(enabled = page > 0, onClick = { page = (page - 1).coerceAtLeast(0) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, vaultText(VaultRes.string.ui_previous_page))
            }
            Box {
                TextButton(onClick = { indexOpen = true }) {
                    Text(vaultText(VaultRes.string.display_page_of, page + 1, sections.size))
                    Icon(Icons.Default.ExpandMore, vaultText(VaultRes.string.ui_choose_a_topic))
                }
                DropdownMenu(expanded = indexOpen, onDismissRequest = { indexOpen = false }) {
                    sections.forEachIndexed { index, item ->
                        DropdownMenuItem(text = { Text("${index + 1}. ${item.title}") },
                            onClick = { page = index; indexOpen = false })
                    }
                }
            }
            IconButton(enabled = page < sections.lastIndex, onClick = { page = (page + 1).coerceAtMost(sections.lastIndex) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, vaultText(VaultRes.string.ui_next_page))
            }
        }
    }
}
