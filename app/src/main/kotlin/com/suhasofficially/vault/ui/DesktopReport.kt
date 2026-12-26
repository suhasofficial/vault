package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.*
import java.math.RoundingMode
import java.time.LocalDate
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** Only display fields cross the device boundary. Amounts travel as decimal minor-unit strings. */
internal fun desktopReport(accounts: List<Account>, rows: List<VaultTransaction>, categories: List<Category>,
                           symbol: String, today: LocalDate = LocalDate.now(),
                           book: DesktopBook? = null, ticket: String = "", outcome: String = ""): ByteArray {
    fun cents(amount: Double) = amount.toBigDecimal().setScale(2, RoundingMode.HALF_UP).unscaledValue().toString()
    val active = accounts.filterNot { it.isArchived }
    val index = active.mapIndexed { i, a -> a.id to i }.toMap()
    val wallets = JSONArray()
    val colors = categories.associate { (it.name.lowercase() to it.type.lowercase()) to it.color }
    val valid = Regex("#[a-fA-F0-9]{6}")
    fun color(value: String?) = value?.takeIf(valid::matches) ?: "#C6FF00"
    for (a in active) wallets.put(JSONObject().put("name",a.name).put("amount",cents(a.balance))
        .put("color",color(a.color)).put("kind", if (a.creditCard) "card" else if (
            a.icon.contains("cash",true) || a.category.contains("wallet",true)) "cash" else "bank"))
    val items = JSONArray()
    for ((i,row) in rows.withIndex()) {
        if (row.deletedAt != null) continue
        val wallet = index[row.accountId] ?: continue
        val day = storedDate(row.date)
        val report = row.reportEntry()
        val type = if (row.internalMove) "transfer" else row.type.lowercase()
        val category = row.category.ifBlank { "Other" }
        val hue = colors[category.lowercase() to (report?.type ?: type).lowercase()]
        items.put(JSONObject().put("edit",if (row.desktopEditable && book?.linked?.contains(row.id) != true) i else -1).put("name",row.name).put("wallet",wallet)
            .put("day",day?.toString().orEmpty()).put("category",category).put("color",color(hue))
            .put("type",type).put("amount",cents(row.cashDelta))
            .put("spent",cents(report?.takeIf { it.type.equals("expense",true) }?.amount ?: 0.0))
            .put("earned",cents(report?.takeIf { it.type.equals("income",true) }?.amount ?: 0.0)))
    }
    val report = JSONObject().put("accounts",wallets).put("rows",items).put("symbol",symbol)
        .put("today",today.toString()).put("locale",Locale.getDefault().toLanguageTag())
    if (book != null) {
        report.put("ticket",ticket).put("outcome",outcome)
        report.put("choices",JSONArray().apply {
            for (c in categories) put(JSONObject().put("name",c.name).put("type",c.type))
        })
        report.put("templates",JSONArray().apply {
            for (t in book.templates) put(JSONObject().put("name",t.name).put("type",t.type)
                .put("amount",t.amount?.let(::cents).orEmpty()).put("wallet",index[t.accountId] ?: -1)
                .put("destination",index[t.destinationId] ?: -1)
                .put("category",categories.indexOfFirst { it.id == t.categoryId && it.type == t.type }))
        })
        report.put("bills",JSONArray().apply {
            for (b in book.bills) put(JSONObject().put("name",b.name).put("amount",cents(b.amount))
                .put("category",b.category).put("due",b.nextDue(today)?.toString().orEmpty()))
        })
    }
    return report.toString().toByteArray()
}
