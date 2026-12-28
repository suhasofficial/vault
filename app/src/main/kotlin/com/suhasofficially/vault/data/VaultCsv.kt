package com.suhasofficially.vault.data

import androidx.room.withTransaction
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.data.model.internalMove
import com.suhasofficially.vault.data.model.money
import com.suhasofficially.vault.data.model.reportDeduction
import kotlinx.coroutines.flow.first
import java.io.InputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.nio.charset.CodingErrorAction
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.UUID

internal data class CsvIssue(val line: Int, val reason: Int, val wallet: String = "")
internal data class CsvReview(
    val rows: List<VaultTransaction>,
    val issues: List<CsvIssue>,
    val legacy: Boolean,
    val wallets: Map<String, String>
)

private const val V1 = "# VAULT_APP_TRANSACTIONS_CSV_V1"
private const val V2 = "# VAULT_APP_TRANSACTIONS_CSV_V2"
private const val COLUMNS = "Date,Title,Description,Amount,Type,Category,Account"
private const val EXTENDED = "$COLUMNS,RecordKey,RefundOf,Excluded,NonPersonalAmount"
private val dateFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)
private val importId = Regex("csv:[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}")

// Opaque keys let an exported record find the same purchase on either side of a round trip.
// Never trust a CSV to allocate IDs in the recurring, transfer or plan namespaces.
private fun key(id: String): String = if (importId.matches(id)) id else
    "csv:" + UUID.nameUUIDFromBytes(id.toByteArray())

private fun quote(text: String): String {
    // Protect spreadsheet formulas. Double an existing prefix so this is reversible.
    val guard = text.startsWith("'") || text.trimStart().firstOrNull() in listOf('=', '+', '-', '@')
    return "\"" + (if (guard) "'" else "") + text.replace("\"", "\"\"") + "\""
}

internal fun writeVaultCsv(stream: OutputStream?, rows: List<VaultTransaction>, accounts: List<Account>) {
    val names = accounts.associate { it.id to it.name }
    checkNotNull(stream).bufferedWriter(Charsets.UTF_8).use { out ->
        out.appendLine(V2)
        out.appendLine(EXTENDED)
        for (tx in rows) {
            val excluded = tx.isPassThrough || tx.internalMove || tx.debtId != null
            val part = if (excluded) null else tx.sharedAmount ?: tx.reportDeduction
            out.appendLine(listOf(quote(tx.date), quote(tx.name), quote(tx.description),
                tx.amount.toBigDecimal().toPlainString(), quote(tx.type), quote(tx.category),
                quote(names.getValue(tx.accountId)), key(tx.id), tx.refundOfTransactionId?.let(::key).orEmpty(),
                excluded.toString(), part?.toBigDecimal()?.toPlainString().orEmpty()).joinToString(","))
        }
    }
}

private data class Record(val line: Int, val fields: List<String>, val malformed: Boolean)

// Physical line numbers are for review. CR, LF and doubled quotes inside fields are data.
private fun records(text: String): Sequence<Record> = sequence {
    var i = 0
    var line = 1
    while (i < text.length) {
        val start = line
        val fields = mutableListOf<String>()
        var bad = false
        do {
            val value = StringBuilder()
            val quoted = text.getOrNull(i) == '"'
            if (quoted) {
                i++
                var closed = false
                while (i < text.length) {
                    val c = text[i++]
                    if (c == '"') {
                        if (text.getOrNull(i) != '"') {
                            closed = true
                            break
                        }
                        i++
                    }
                    if (c == '\n' || (c == '\r' && text.getOrNull(i) != '\n')) line++
                    value.append(c)
                }
                if (!closed) bad = true
            }
            while (i < text.length && text[i] != ',' && text[i] != '\r' && text[i] != '\n') {
                if (text[i] == '"' || quoted) bad = true
                value.append(text[i++])
            }
            if (fields.size < 12) fields.add(value.toString()) else bad = true
            if (text.getOrNull(i) != ',') break
            i++
        } while (true)
        if (text.getOrNull(i) == '\r') i++
        if (text.getOrNull(i) == '\n') i++
        line++
        if (bad || fields.size != 1 || fields.first().isNotBlank()) yield(Record(start, fields, bad))
    }
}

private fun dateMillis(text: String): String? = text.toLongOrNull()?.toString() ?: try {
    LocalDateTime.parse(text, dateFormat).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli().toString()
} catch (_: java.time.DateTimeException) { null }

private data class Candidate(val line: Int, val row: VaultTransaction)
private data class Parsed(val candidates: List<Candidate>, val issues: List<CsvIssue>, val legacy: Boolean)

private fun legacyKey(row: VaultTransaction, repeats: MutableMap<String, Int>): String {
    // Count identical purchases separately, even in the same millisecond.
    val data = listOf(row.date, row.name, row.description, row.amount.toString(), row.type,
        row.category, row.accountId).joinToString("") { "${it.length}:$it" }
    val occurrence = repeats.getOrDefault(data, 0)
    repeats[data] = occurrence + 1
    return key("legacy:$occurrence:$data")
}

private fun parseVaultCsv(input: InputStream, wallets: List<Account>): Parsed {
    val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
    val text = java.io.InputStreamReader(input, decoder).use { reader ->
        val buf = CharArray(8192)
        buildString {
            while (true) {
                val count = reader.read(buf)
                if (count < 0) break
                require(length + count <= 32 * 1024 * 1024)
                append(buf, 0, count)
            }
        }
    }.removePrefix("\uFEFF")
    val iterator = records(text).iterator()
    val signature = iterator.next().also { require(!it.malformed) }.fields.first().trim()
    val legacy = signature != V2
    require(!legacy || signature == V1 || signature.startsWith("# Vault"))
    val header = iterator.next()
    val names = if (legacy) COLUMNS else EXTENDED
    require(!header.malformed && header.fields.map { it.trim() } == names.split(','))
    val byName = wallets.groupBy { it.name.trim().lowercase(Locale.ROOT) }
    val candidates = mutableListOf<Candidate>()
    val issues = mutableListOf<CsvIssue>()
    val repeats = mutableMapOf<String, Int>()
    val seen = hashSetOf<String>()
    for ((line, fields, malformed) in iterator) {
        fun reject(reason: Int, wallet: String = "") { issues.add(CsvIssue(line, reason, wallet)) }
        if (malformed || fields.size != header.fields.size) {
            reject(R.string.csv_bad_columns)
            continue
        }
        fun field(i: Int) = if (legacy) fields[i] else fields[i].removePrefix("'")
        val date = dateMillis(field(0).trim())
        val amount = fields[3].trim().toBigDecimalOrNull()
        val type = field(4).trim().lowercase(Locale.ROOT)
        val wallet = field(6)
        val accounts = byName[wallet.trim().lowercase(Locale.ROOT)]
        val account = accounts?.singleOrNull()
        when {
            date == null -> reject(R.string.csv_bad_date)
            amount == null || !amount.toDouble().isFinite() || amount.toDouble() <= 0 ||
                amount.compareTo(amount.toDouble().toBigDecimal()) != 0 -> reject(R.string.csv_bad_amount)
            type !in listOf("income", "expense", "transfer") -> reject(R.string.csv_bad_type)
            account == null -> reject(R.string.csv_no_wallet, wallet)
            account.isArchived -> reject(R.string.csv_archived, wallet)
            else -> {
                val row = VaultTransaction("", field(1), field(2), amount.toDouble(), type, field(5),
                    account.id, date, historyOnly = true)
                val id = if (legacy) legacyKey(row, repeats) else fields[7]
                val refund = fields.getOrNull(8)?.ifEmpty { null }
                val excluded = if (legacy) false else fields[9].toBooleanStrictOrNull()
                val part = fields.getOrNull(10).orEmpty()
                val fraction = part.toDoubleOrNull()
                if (!importId.matches(id) || excluded == null ||
                    (part.isNotEmpty() && (fraction == null || fraction !in 0.0..amount.toDouble() || excluded))) {
                    reject(R.string.csv_bad_columns)
                } else if (!seen.add(id)) {
                    reject(R.string.csv_duplicate)
                } else {
                    candidates.add(Candidate(line, row.copy(id = id, refundOfTransactionId = refund,
                        isPassThrough = excluded, principalPaid = fraction)))
                }
            }
        }
    }
    return Parsed(candidates, issues, legacy)
}

private fun VaultTransaction.canRefund(purchase: VaultTransaction?, already: BigDecimal): Boolean =
    type == "income" && !isPassThrough && principalPaid == null && purchase != null &&
        purchase.type == "expense" && !purchase.internalMove && !purchase.isPassThrough &&
        purchase.sharedAmount == null && purchase.loanId == null && purchase.debtId == null &&
        purchase.principalPaid == null && already + amount.toBigDecimal() <= purchase.amount.toBigDecimal()

internal suspend fun AppDatabase.reviewCsv(input: InputStream): CsvReview {
    val wallets = accountDao().getAll().first()
    val parsed = parseVaultCsv(input, wallets)
    return withTransaction {
        val dao = transactionDao()
        // Include recently deleted IDs. A retry must never resurrect a deliberately removed row.
        val existing = dao.allRecordIds().associateByTo(mutableMapOf(), ::key)
        if (parsed.legacy) {
            // Earlier importers assigned random IDs. Match their exact history-only rows too.
            val repeats = mutableMapOf<String, Int>()
            for (row in dao.legacyImports()) existing[legacyKey(row, repeats)] = row.id
        }
        val issues = parsed.issues.toMutableList()
        val rows = parsed.candidates.filter {
            val duplicate = it.row.id in existing
            if (duplicate) issues.add(CsvIssue(it.line, R.string.csv_duplicate))
            !duplicate
        }
        val purchases = rows.filter { it.row.refundOfTransactionId == null }.associate { it.row.id to it.row }
        val totals = mutableMapOf<String, BigDecimal>()
        val ready = rows.mapNotNull { (line, row) ->
            val ref = row.refundOfTransactionId ?: return@mapNotNull row
            val originalId = existing[ref] ?: ref
            val purchase = purchases[ref] ?: existing[ref]?.let { dao.getById(it) }
            val previous = totals.getOrPut(ref) {
                if (ref in existing) money(dao.refunded(originalId, "")).toBigDecimal() else BigDecimal.ZERO
            }
            if (!row.canRefund(purchase, previous)) {
                issues.add(CsvIssue(line, R.string.csv_bad_refund))
                null
            } else {
                totals[ref] = previous + row.amount.toBigDecimal()
                row.copy(refundOfTransactionId = originalId)
            }
        }
        CsvReview(ready, issues.sortedBy { it.line }, parsed.legacy, wallets.associate { it.id to it.name })
    }
}

// The review can be open while another window archives a wallet, posts a refund or imports the file.
internal suspend fun AppDatabase.commitCsv(review: CsvReview): Int = withTransaction {
    require(review.rows.isNotEmpty())
    val dao = transactionDao()
    val names = accountDao().getAll().first().groupBy { it.name.trim().lowercase(Locale.ROOT) }
    for (walletId in review.rows.map { it.accountId }.distinct()) {
        val name = review.wallets.getValue(walletId)
        val wallet = names[name.trim().lowercase(Locale.ROOT)]?.singleOrNull()
        check(wallet != null && wallet.id == walletId && !wallet.isArchived)
    }
    val existing = dao.allRecordIds().mapTo(hashSetOf(), ::key)
    val rows = review.rows.filter { it.id !in existing }
    for (row in rows.sortedBy { it.refundOfTransactionId != null }) {
        require(row.historyOnly == true && importId.matches(row.id))
        row.refundOfTransactionId?.let { id ->
            check(row.canRefund(dao.getById(id), money(dao.refunded(id, "")).toBigDecimal()))
        }
        dao.insert(row)
    }
    rows.size
}
