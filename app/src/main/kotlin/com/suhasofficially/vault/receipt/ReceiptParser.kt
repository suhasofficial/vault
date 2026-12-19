package com.suhasofficially.vault.receipt

import com.suhasofficially.vault.data.model.Account
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale

internal data class ReceiptFields(
    val name: String = "",
    val amount: String = "",
    val note: String = "",
    val type: String = "expense",
    val dateMillis: Long? = null,
    val accountEnding: String? = null,
    val unconfirmed: Boolean = false
) {
    fun matchingAccount(accounts: List<Account>): String? {
        val ending = accountEnding ?: return accounts.singleOrNull()?.id
        return accounts.singleOrNull { account ->
            listOfNotNull(account.accountNumber, account.cardNumber).any {
                it.filter(Char::isDigit).takeLast(4) == ending
            }
        }?.id
    }
}

/** Only use amounts with explicit payment context. Bare numbers may be UTRs, PINs or account IDs. */
internal object ReceiptParser {
    private const val MONEY = """((?:\d{1,3}(?:,\d{2})*,\d{3}|\d{1,9})(?:\.\d{1,2})?)(?!\d|[.,]\d|[:/]\d)"""
    private const val RUPEE = """(?:₹|\bINR|\bRs\.?)"""
    private val spaces = Regex("""\s+""")
    private val currencyAmount = Regex("""(?i)$RUPEE\s*$MONEY""")
    private val labeledAmount = Regex(
        """(?i)\b(?:grand total|total paid|amount(?: paid| transferred| received)?|total amount|paid|sent|received|debited|credited)\s*[:=-]?\s*(?:$RUPEE\s*)?$MONEY"""
    )
    private val uncertain = Regex("""(?i)\b(?:pending|failed|declined|cancelled|canceled|reversed|unsuccessful|processing)\b""")
    private val incoming = Regex("""(?i)\b(?:received(?:\s+from)?|credited(?:\s+to)?|money in)\b""")
    private val outgoing = Regex("""(?i)\b(?:paid to|payment to|sent to|debited from|you paid|you sent)\b""")
    private val reference = Regex(
        """(?i)\b(?:UPI\s*(?:transaction|txn|ref(?:erence)?)|UTR|transaction|txn|bank ref(?:erence)?)\s*(?:id|no\.?|number)?\s*[:#-]?\s*([A-Z0-9]{8,32})\b"""
    )
    private val debitAccount = Regex("""(?i)\b(?:debited from|paid from|from (?:a/c|account)|debited a/c)\b""")
    private val creditAccount = Regex("""(?i)\b(?:credited to|received in|to (?:a/c|account))\b""")
    private val maskedAccount = Regex("""(?i)(?:[x*•·]{2,}|ending(?: in)?|a/c|bank\s*[-–])\s*[-:]?\s*(\d{4})\b""")
    private val datePattern = Regex("""(?i)\b(?:\d{1,2}\s+[a-z]{3,9},?\s+\d{4}|\d{1,2}[-/.]\d{1,2}[-/.]\d{4}|\d{4}-\d{2}-\d{2})\b""")
    private val timePattern = Regex("""(?i)\b(\d{1,2}):(\d{2})(?::\d{2})?\s*(am|pm)?\b""")
    private val dates = listOf("d MMM uuuu", "d MMMM uuuu", "d/M/uuuu", "uuuu-MM-dd").map {
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(it)
            .toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT)
    }

    fun parse(text: String, zone: ZoneId = ZoneId.systemDefault()): ReceiptFields {
        val lines = text.take(32_000).lineSequence()
            .map { it.replace('\u00a0', ' ').trim().replace(spaces, " ") }
            .filter(String::isNotBlank).toList()
        val entire = lines.joinToString("\n")
        val income = incoming.containsMatchIn(entire) && !outgoing.containsMatchIn(entire)
        val unconfirmed = uncertain.containsMatchIn(entire)
        val referenceId = reference.findAll(entire).map { it.groupValues[1] }
            .firstOrNull { id -> id.any(Char::isDigit) }
        val accountLabel = if (income) creditAccount else debitAccount
        val endings = lines.mapIndexedNotNull { index, line ->
            if (!accountLabel.containsMatchIn(line)) return@mapIndexedNotNull null
            val section = lines.subList(index, minOf(index + 3, lines.size)).takeWhile { !reference.containsMatchIn(it) }
            maskedAccount.find(section.joinToString(" "))?.groupValues?.get(1)
        }
        return ReceiptFields(
            name = findParty(lines, income),
            amount = if (unconfirmed) "" else findAmount(entire),
            note = referenceId?.let { "Payment ref " + it }.orEmpty(),
            type = if (income) "income" else "expense",
            dateMillis = findDate(entire, zone),
            accountEnding = endings.distinct().singleOrNull(),
            unconfirmed = unconfirmed
        )
    }

    private fun findAmount(text: String): String {
        fun values(pattern: Regex) = pattern.findAll(text).mapNotNull {
            it.groupValues[1].replace(",", "").toBigDecimalOrNull()
                ?.takeIf { n -> n.signum() > 0 && n.precision() - n.scale() <= 9 }
                ?.stripTrailingZeros()?.toPlainString()
        }.distinct().toList()
        val labelled = values(labeledAmount)
        return (if (labelled.isEmpty()) values(currencyAmount) else labelled).singleOrNull().orEmpty()
    }

    private fun findParty(lines: List<String>, income: Boolean): String {
        val label = if (income) """received from|from|sender|payer"""
            else """(?:money )?paid to|payment to|sent to|transferred to|merchant(?: name)?|payee|recipient|receiver|to"""
        val pattern = Regex("""(?i)^(?:$label)\b\s*[:\-]?\s*(.*)""")
        val inline = Regex("""(?i)\b(?:paid|sent|received|transferred|payment of)\s+(?:$RUPEE\s*)?$MONEY\s+""" +
            (if (income) "from" else "to") + """\s+(.+)""")
        val stop = Regex("""(?i)\s+(?:via\b|using\b|on \d|at \d|from |for |UPI\b|₹|Rs\.? |INR |to your\b).*""")
        for ((i, line) in lines.withIndex()) {
            val match = pattern.matchEntire(line)
            val raw = if (match != null) match.groupValues[1].ifBlank { lines.getOrNull(i + 1).orEmpty() }
                else inline.find(line)?.groupValues?.last() ?: continue
            val name = raw.replace(stop, "").trim(' ', ':', '-', '.', ',')
            if (name.length !in 2..80 || name.none(Char::isLetter) || '@' in name || "://" in name) continue
            if (Regex("""(?i)^(?:UPI|A/C|bank account|account|payment|transaction|debited|credited|amount|INR|Rs)\b""").containsMatchIn(name)) continue
            if (!maskedAccount.containsMatchIn(name) && !datePattern.containsMatchIn(name)) return name
        }
        return ""
    }

    private fun findDate(text: String, zone: ZoneId): Long? {
        val match = datePattern.find(text) ?: return null
        val raw = match.value.replace(",", "").replace(Regex("(?i)Sept "), "Sep ")
        val dateText = if (raw.matches(Regex("""\d{1,2}[-.].+"""))) raw.replace('-', '/').replace('.', '/') else raw
        val date = dates.firstNotNullOfOrNull { format ->
            runCatching { LocalDate.parse(dateText, format) }.getOrNull()
        } ?: return null
        val near = text.substring((match.range.first - 20).coerceAtLeast(0), (match.range.last + 21).coerceAtMost(text.length))
        val time = timePattern.find(near)?.destructured?.let { (h, m, meridiem) ->
            val hour = h.toInt()
            val minute = m.toInt()
            if (minute > 59 || hour > 23 || (meridiem.isNotBlank() && hour !in 1..12)) return@let null
            val adjusted = when (meridiem.lowercase()) {
                "am" -> hour % 12
                "pm" -> hour % 12 + 12
                else -> hour
            }
            LocalTime.of(adjusted, minute)
        }
        return date.atTime(time ?: LocalTime.MIDNIGHT).atZone(zone).toInstant().toEpochMilli()
    }
}
