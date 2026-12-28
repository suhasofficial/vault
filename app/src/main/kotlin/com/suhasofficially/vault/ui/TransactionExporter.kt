package com.suhasofficially.vault.ui

import android.app.Activity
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
            fun relations(vararg targets: Pair<String, String>) = buildString {
                append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                targets.forEachIndexed { index, (type, path) ->
                    append("""<Relationship Id="rId${index+1}" Type="$office/$type" Target="$path"/>""")
                }
                append("</Relationships>")
            }
            entry("[Content_Types].xml", """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                </Types>""")
            entry("_rels/.rels", relations("officeDocument" to "xl/workbook.xml"))
            entry("xl/workbook.xml", """<workbook xmlns="$sheet" xmlns:r="$office"><sheets><sheet name="Vault" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            entry("xl/_rels/workbook.xml.rels", relations("worksheet" to "worksheets/sheet1.xml", "styles" to "styles.xml"))
            entry("xl/styles.xml", """<styleSheet xmlns="$sheet">
                <numFmts count="2">
                  <numFmt numFmtId="164" formatCode="&quot;+&quot;#,##0.00;&quot;-&quot;#,##0.00;0.00"/>
                  <numFmt numFmtId="165" formatCode="yyyy-mm-dd"/>
                </numFmts>
                <fonts count="4">
                  <font><sz val="11"/><color rgb="FF181B22"/><name val="Calibri"/></font>
                  <font><b/><sz val="11"/><color rgb="FFC6FF00"/><name val="Calibri"/></font>
                  <font><b/><sz val="11"/><color rgb="FF006F4A"/><name val="Calibri"/></font>
                  <font><b/><sz val="11"/><color rgb="FFB72436"/><name val="Calibri"/></font>
                </fonts>
                <fills count="3">
                  <fill><patternFill patternType="none"/></fill>
                  <fill><patternFill patternType="gray125"/></fill>
                  <fill><patternFill patternType="solid"><fgColor rgb="FF2A292F"/><bgColor indexed="64"/></patternFill></fill>
                </fills>
                <borders count="1"><border/></borders>
                <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                <cellXfs count="6">
                  <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment wrapText="1" vertical="center"/></xf>
                  <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFill="1" applyFont="1" applyAlignment="1"><alignment vertical="center"/></xf>
                  <xf numFmtId="164" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyNumberFormat="1"/>
                  <xf numFmtId="164" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyNumberFormat="1"/>
                  <xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                  <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                </cellXfs>
                <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
                </styleSheet>""")
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val writer = zip.bufferedWriter()
            writer.write("""<worksheet xmlns="$sheet">
                <sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>
                <cols>""")
            listOf(17,38,26,20,27,25,45).forEachIndexed { i, width ->
                writer.write("""<col min="${i+1}" max="${i+1}" width="$width" customWidth="1"/>""")
            }
            writer.write("</cols><sheetData>")
            var last = 0
            var end = 'F'
            val epoch = java.time.LocalDate.of(1899,12,30)
            rows.forEachIndexed { i, row ->
                require(i < 1_048_576)
                last = i + 1
                if (i == 0) end = 'A' + row.lastIndex
                writer.write(if (i == 0) """<row r="1" ht="25" customHeight="1">""" else """<row r="$last">""")
                row.forEachIndexed { column, value ->
                    val ref = "${'A'+column}$last"
                    val day = if (i > 0 && column == 0) runCatching { java.time.LocalDate.parse(value) }.getOrNull() else null
                    if (i > 0 && column == 5) {
                        val amount = value.toBigDecimal()
                        val style = when (amount.signum()) { 1 -> 2; -1 -> 3; else -> 5 }
                        writer.write("""<c r="$ref" s="$style"><v>${amount.toPlainString()}</v></c>""")
                    } else if (day != null && day.year in 1901..9999) {
                        writer.write("""<c r="$ref" s="4"><v>${day.toEpochDay()-epoch.toEpochDay()}</v></c>""")
                    } else {
                        val style = if (i == 0) 1 else 0
                        writer.write("""<c r="$ref" s="$style" t="inlineStr"><is><t xml:space="preserve">${xml(value)}</t></is></c>""")
                    }
                }
                writer.write("</row>")
            }
            writer.write("</sheetData>")
            if (last > 0) writer.write("""<autoFilter ref="A1:$end$last"/>""")
            writer.write("</worksheet>")
            writer.flush()
            zip.closeEntry()
        }
    }

}

private class ExportJob(val write: (OutputStream) -> Unit)

// Keep the exact rows confirmed at launch. Never substitute a newer, less restrictive filter.
@Composable
internal fun ReportExportActions(report: FinancialReport, pages: List<PdfExporter.Page>?,
                                 format: ExportFormat, visible: Boolean) {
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
    fun create() {
        val snapshot = report
        pending = ExportJob { out ->
            when (format) {
                ExportFormat.PDF -> PdfExporter.write(context, out, requireNotNull(pages))
                ExportFormat.Excel -> TransactionExporter.writeSheet(out,requireNotNull(snapshot.spreadsheet).asSequence(),true)
            }
        }
        val name = "Vault_" + snapshot.kind.name + "_" + java.time.LocalDate.now() + "." + format.extension
        try {
            picker.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(format.mime).putExtra(Intent.EXTRA_TITLE,name))
        } catch (_: Exception) { pending = null; message(false) }
    }
    val ready = when (format) {
        ExportFormat.PDF -> !pages.isNullOrEmpty()
        ExportFormat.Excel -> report.spreadsheet != null
    }
    if (visible && ready) {
        Button(::create, enabled = !busy && pending == null,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 8.dp, bottom = 16.dp)
                .heightIn(min = 52.dp)) {
            Text(stringResource(if (format == ExportFormat.Excel) R.string.fr_excel else R.string.fr_pdf))
        }
    }
}
