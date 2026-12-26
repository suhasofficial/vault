package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.*
import java.time.*
import java.math.BigDecimal

// A policy applies from its recorded cycle. Changing a limit starts a fresh
// policy, so old months are never recalculated with the replacement limit.
internal fun effectiveLimits(limits: List<Budget>, rows: List<VaultTransaction>, start: Long,
                             zone: ZoneId = ZoneId.systemDefault()): List<Budget> {
    val earliest = limits.mapNotNull { it.rolloverSince }.minOrNull() ?: return limits
    if (earliest >= start) return limits
    val boundary = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
    val spent = mutableMapOf<Pair<String, YearMonth>, BigDecimal>()
    for (row in rows) {
        val stamp = row.date.toLongOrNull() ?: continue
        if (stamp < earliest || stamp >= start) continue
        val value = row.spending
        if (value == 0.0) continue
        val day = Instant.ofEpochMilli(stamp).atZone(zone).toLocalDate()
        val month = YearMonth.from(day).minusMonths(if (day.dayOfMonth < boundary.dayOfMonth) 1L else 0L)
        val key = row.category to month
        spent[key] = (spent[key] ?: BigDecimal.ZERO) + value.toBigDecimal()
    }
    return limits.map { budget ->
        val since = budget.rolloverSince ?: return@map budget
        val first = Instant.ofEpochMilli(since).atZone(zone).toLocalDate()
        if (first.dayOfMonth != boundary.dayOfMonth || first.year !in 1900..boundary.year) return@map budget
        var month = YearMonth.from(first)
        var carry = BigDecimal.ZERO
        val base = budget.limit.toBigDecimal()
        while (month < YearMonth.from(boundary)) {
            val left = base + carry - (spent[budget.category to month] ?: BigDecimal.ZERO)
            carry = when (budget.rollover) {
                "unused" -> left.max(BigDecimal.ZERO)
                "both" -> left
                else -> BigDecimal.ZERO
            }
            budget.rolloverCap?.let { carry = carry.min(it.toBigDecimal()) }
            month = month.plusMonths(1)
        }
        budget.copy(limit = money((base + carry).max(BigDecimal.ZERO).toDouble()))
    }
}
