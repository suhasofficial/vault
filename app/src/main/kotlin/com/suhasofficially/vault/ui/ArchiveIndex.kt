package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.VaultTransaction
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class ArchiveFilter(
    val query: String,
    val month: String,
    val type: String,
    val category: String,
    val accountIds: Set<String>?
)

internal class ArchiveResults(
    val filter: ArchiveFilter,
    val transactions: List<VaultTransaction>,
    val groups: List<Pair<String, List<VaultTransaction>>>
)

/** Reuse sort order and localized day labels across all searches on this screen. */
internal class ArchiveIndex(ledger: LedgerIndex, locale: Locale) {
    private class Entry(val tx: VaultTransaction, val time: Long, val month: String?, val label: String)

    private val entries: List<Entry>
    val months: List<String>

    init {
        val monthFormat = DateTimeFormatter.ofPattern("MMM yyyy", locale)
        val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
        val labels = mutableMapOf<LocalDate, Pair<String, String>>()
        val yesterday = ledger.today.minusDays(1)
        val available = linkedSetOf("All time")
        entries = ledger.transactions.map { tx ->
            val day = ledger.dateOf(tx) ?: return@map Entry(tx, 0L, null, "Unknown Date")
            val (month, label) = labels.getOrPut(day) {
                day.format(monthFormat) to when (day) {
                    ledger.today -> "Today"
                    yesterday -> "Yesterday"
                    else -> day.format(dayFormat)
                }
            }
            available += month
            Entry(tx, tx.date.toLong(), month, label)
        }.sortedByDescending { it.time }
        months = available.toList()
    }

    fun search(filter: ArchiveFilter): ArchiveResults {
        val matches = mutableListOf<VaultTransaction>()
        val days = linkedMapOf<String, MutableList<VaultTransaction>>()
        for (entry in entries) {
            val tx = entry.tx
            if (filter.month != "All time" && filter.month != entry.month) continue
            if (filter.type != "All" && !tx.type.equals(filter.type, true)) continue
            if (filter.category != "Show all" && !tx.category.equals(filter.category, true)) continue
            if (filter.accountIds != null && tx.accountId !in filter.accountIds) continue
            if (filter.query.isNotEmpty() && !tx.name.contains(filter.query, true) &&
                !tx.description.contains(filter.query, true) && !tx.category.contains(filter.query, true)
            ) continue
            matches += tx
            days.getOrPut(entry.label) { mutableListOf() }.add(tx)
        }
        return ArchiveResults(filter, matches, days.toList())
    }
}
