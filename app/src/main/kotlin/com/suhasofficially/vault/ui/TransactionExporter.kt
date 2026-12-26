package com.suhasofficially.vault.ui

import android.app.Activity
import androidx.compose.ui.graphics.toArgb
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import kotlinx.coroutines.*
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal enum class ExportFormat(val mime: String, val extension: String) {
    PDF("application/pdf", "pdf"),
    Excel("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx")
}

internal object TransactionExporter {
    // Quoting alone does not stop a spreadsheet from evaluating a user-entered formula.
    internal fun csv(value: String): String {
        val untrusted = value.trimStart { it.isWhitespace() || it.isISOControl() || it == '\uFEFF' }
        val prefix = if (untrusted.firstOrNull() in listOf('=', '+', '-', '@', '＝', '＋', '－', '＠')) "'" else ""
        return "\"" + prefix + value.replace("\"", "\"\"") + "\""
    }

    private fun xml(value: String) = value.filter { it >= ' ' || it in "\t\n\r" }
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    // Inline strings keep text inert, preserve leading zeroes and avoid an in-memory string table.
    internal fun writeSheet(out: OutputStream, rows: Sequence<List<String>>, excel: Boolean) {
        if (!excel) {
            out.bufferedWriter().apply {
                write("\uFEFF")
                rows.forEach { row -> write(row.joinToString(",", transform = ::csv)); write("\r\n") }
                flush()
            }
            return
        }
        ZipOutputStream(out).use { zip ->
            fun entry(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
            val office = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
            val sheet = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
            fun relation(type: String, path: String) =
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="$office/$type" Target="$path"/></Relationships>"""
            entry("[Content_Types].xml", """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                </Types>""")
            entry("_rels/.rels", relation("officeDocument","xl/workbook.xml"))
            entry("xl/workbook.xml", """<workbook xmlns="$sheet" xmlns:r="$office"><sheets><sheet name="Vault" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            entry("xl/_rels/workbook.xml.rels", relation("worksheet","worksheets/sheet1.xml"))
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val writer = zip.bufferedWriter()
            writer.write("""<worksheet xmlns="$sheet"><cols><col min="1" max="7" width="23" customWidth="1"/></cols><sheetData>""")
            rows.forEachIndexed { i, row ->
                require(i < 1_048_576)
                writer.write("<row>")
                row.forEachIndexed { column, value ->
                    if (i > 0 && column == 5) writer.write("<c><v>" + value.toBigDecimal().toPlainString() + "</v></c>")
                    else writer.write("""<c t="inlineStr"><is><t xml:space="preserve">${xml(value)}</t></is></c>""")
                }
                writer.write("</row>")
            }
            writer.write("</sheetData></worksheet>")
            writer.flush()
            zip.closeEntry()
        }
    }

}

private class ExportJob(val write: (OutputStream) -> Unit)

// Keep the exact rows confirmed at launch. Never substitute a newer, less restrictive filter.
@Composable
internal fun ReportExportActions(report: FinancialReport?, visible: Boolean) {
    val accent = com.suhasofficially.vault.ui.theme.readableAccent(MaterialTheme.colorScheme.primary,true).toArgb()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<ExportJob?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun message(ok: Boolean) = Toast.makeText(context, if (ok) R.string.v_export_ok else R.string.v_export_error,
        Toast.LENGTH_SHORT).show()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val job = pending
        pending = null
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        if (uri == null || job == null || !visible) { message(false); return@rememberLauncherForActivityResult }
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use(job.write)
                }
                message(true)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message(false) }
            finally { busy = false }
        }
    }
    fun create(format: ExportFormat) {
        val snapshot = report ?: return
        pending = ExportJob { out ->
            when (format) {
                ExportFormat.PDF -> PdfExporter.write(context,out,snapshot,accent)
                ExportFormat.Excel -> TransactionExporter.writeSheet(out,requireNotNull(snapshot.spreadsheet),true)
            }
        }
        val name = "Vault_" + snapshot.kind.name + "_" + java.time.LocalDate.now() + "." + format.extension
        try {
            picker.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(format.mime).putExtra(Intent.EXTRA_TITLE,name))
        } catch (_: Exception) { pending = null; message(false) }
    }
    if (visible && report != null) {
        val allowed = !busy && pending == null
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 8.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (report.spreadsheet != null) OutlinedButton({ create(ExportFormat.Excel) },
                Modifier.weight(1f).heightIn(min = 52.dp),enabled = allowed) { Text(stringResource(R.string.fr_excel)) }
            Button({ create(ExportFormat.PDF) },Modifier.weight(1f).heightIn(min = 52.dp),enabled = allowed) {
                Text(stringResource(R.string.fr_pdf))
            }
        }
    }
}
