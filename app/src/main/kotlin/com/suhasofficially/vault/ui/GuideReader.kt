package com.suhasofficially.vault.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.suhasofficially.vault.R
import java.io.Closeable
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

internal interface GuidePages : Closeable {
    val count: Int
    fun render(index: Int, width: Int): Bitmap
}

// PdfRenderer owns its descriptor and allows one open page. Keep one renderer for the
// visible document, serialize rendering and closing on IO, and release pages immediately.
internal class GuidePdf private constructor(private val renderer: PdfRenderer) : GuidePages {
    override val count = renderer.pageCount
    private var closed = false

    @Synchronized
    override fun render(index: Int, width: Int): Bitmap {
        check(!closed)
        return renderer.openPage(index).use { page ->
            val height = width * page.height / page.width
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }

    @Synchronized
    override fun close() {
        if (!closed) {
            closed = true
            renderer.close()
        }
    }

    companion object {
        fun open(context: Context): GuidePdf {
            val temp = File.createTempFile("vault-guide-", ".pdf", context.cacheDir)
            try {
                context.assets.open(VaultDocument.GUIDE.asset + ".pdf").use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                }
                val fd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = try { PdfRenderer(fd) } catch (error: Exception) {
                    fd.close()
                    throw error
                }
                return GuidePdf(renderer)
            } finally {
                // The open descriptor remains valid after unlinking this private file.
                temp.delete()
            }
        }
    }
}

@Composable
internal fun GuideReader(
    sections: List<DocumentSection>,
    list: LazyListState,
    searchTopics: List<DocumentSection> = emptyList(),
    open: (Context) -> GuidePages = { GuidePdf.open(it) }
) {
    val context = LocalContext.current
    var indexOpen by rememberSaveable { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val book by key(attempt) {
        produceState<Result<GuidePages>?>(null) {
            withContext(Dispatchers.IO) {
                try {
                    open(context).use { pdf ->
                        check(pdf.count > 0)
                        value = Result.success(pdf)
                        awaitCancellation()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    value = Result.failure(error)
                }
            }
        }
    }
    val pdf = book?.getOrNull()
    if (pdf == null) {
        if (book == null) CircularProgressIndicator() else GuideFailure { attempt++ }
        return
    }
    val count = pdf.count
    val page = list.firstVisibleItemIndex.coerceIn(0, count - 1)
    fun jump(target: Int) {
        indexOpen = false
        list.requestScrollToItem(target.coerceIn(0, count - 1))
    }
    if (indexOpen) {
        BackHandler { indexOpen = false }
        GuideIndex(sections, searchTopics, count, page, { indexOpen = false }, ::jump)
        return
    }
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val viewport = maxHeight
            val width = constraints.maxWidth.coerceIn(720, 1200)
            LazyColumn(
                Modifier.fillMaxSize().testTag("guidePages"), state = list,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items(count, key = { it }) { index ->
                    val section = sections.getOrNull(index)
                    val label = stringResource(R.string.display_page_of, index + 1, count)
                    // Give even a short last topic enough room to scroll to the top.
                    Column(Modifier.widthIn(max = 620.dp).fillMaxWidth()
                        .heightIn(min = if (index == count - 1) viewport else 0.dp)) {
                        key(pdf, width) {
                            GuideImage(pdf, index, width, label, section, ::jump) { attempt++ }
                        }
                        if (index < count - 1) HorizontalDivider()
                    }
                }
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(enabled = page > 0, onClick = { jump(page - 1) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.ui_previous_page))
            }
            TextButton(onClick = { indexOpen = true }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.display_page_of, page + 1, count),
                    Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ExpandMore, stringResource(R.string.ui_choose_a_topic))
            }
            IconButton(enabled = page < count - 1, onClick = { jump(page + 1) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.ui_next_page))
            }
        }
    }
}

@Composable
private fun GuideFailure(retry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.guide_cannot_open))
        TextButton(retry) { Text(stringResource(R.string.fr_guide_retry)) }
    }
}

@Composable
private fun GuideImage(pdf: GuidePages, index: Int, width: Int, label: String,
                       section: DocumentSection?,
                       jump: (Int) -> Unit, retry: () -> Unit) {
    val result by produceState<Result<Bitmap>?>(null) {
        value = try {
            Result.success(withContext(Dispatchers.IO) { pdf.render(index, width) })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    val bitmap = result?.getOrNull()
    if (result?.isFailure == true) {
        GuideFailure(retry)
        return
    }
    // Reserve the page dimensions while each image loads, so a fling or index jump stays put.
    Box(Modifier.fillMaxWidth().aspectRatio(420f / 722f), contentAlignment = Alignment.Center) {
        if (bitmap == null) CircularProgressIndicator()
        else Image(bitmap.asImageBitmap(), if (section == null) label else "$label. ${section.title}. ${section.body}",
            Modifier.fillMaxSize().testTag("guidePdfPage-${index + 1}")
                .pointerInput(index, pdf) {
                    detectTapGestures { point ->
                        val x = point.x * 420f / size.width
                        val y = point.y * 722f / size.height
                        guideLink(index, pdf.count, x, y)?.let(jump)
                    }
                }, contentScale = ContentScale.Fit)
    }
}

// Android bitmap previews do not handle PDF link annotations. Mirror the bundled
// PDF's index and footer links in its own page coordinates. Toolbar actions remain
// available independently of these links, including to screen readers.
private val topicStarts = intArrayOf(1, 5, 9, 13, 17, 19, 22, 26, 29, 31, 33)

internal fun guideLink(page: Int, count: Int, x: Float, y: Float): Int? {
    if (count != 36) return null
    if (y >= 674f) return when {
        x < 70f -> if (page == count - 1) 0 else count - 1
        x < 330f -> (page + 1) % count
        else -> null
    }
    if (page != count - 1 || x !in 22f..398f || y < 189f) return null
    val row = (y - 189f) / 43f
    return topicStarts.getOrNull(row.toInt())?.minus(1)
}

@Composable
private fun GuideIndex(sections: List<DocumentSection>, localized: List<DocumentSection>, count: Int, current: Int,
                       dismiss: () -> Unit, select: (Int) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(sections, localized, count, query) {
        val term = query.trim()
        (0 until count).filter { index ->
            val topic = sections.getOrNull(index)
            term.isEmpty() || term == (index + 1).toString() ||
                topic?.title?.contains(term, true) == true || topic?.body?.contains(term, true) == true ||
                localized.getOrNull(index)?.title?.contains(term, true) == true
        }
    }
    Column(Modifier.fillMaxSize().imePadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ui_choose_a_topic), Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium)
            IconButton(dismiss) { Icon(Icons.Default.Close, stringResource(R.string.ui_close)) }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.guide_find)) }, singleLine = true)
        if (matches.isEmpty()) Text(stringResource(R.string.v_no_match), Modifier.padding(12.dp))
        LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("guideTopics")) {
            items(matches, key = { it }) { index ->
                val title = sections.getOrNull(index)?.title ?: stringResource(R.string.display_page_of, index + 1, count)
                TextButton(onClick = { select(index) }, modifier = Modifier.fillMaxWidth()) {
                    Text((index + 1).toString(), Modifier.widthIn(min = 36.dp))
                    Text(title, Modifier.weight(1f), color = if (current == index)
                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
