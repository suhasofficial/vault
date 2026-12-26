package com.suhasofficially.vault.data.model

import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal fun RecurringTransaction.renewalReminder(today: LocalDate): LocalDate? {
    if (type != "expense" || subscriptionKind == null) return null
    return nextDate(today)?.takeIf { ChronoUnit.DAYS.between(today, it) in 1L..3L }
}

// Actual scheduled charges in [today, today + 1 year), including finite schedules.
internal fun subscriptionCost(rules: List<RecurringTransaction>, today: LocalDate): BigDecimal {
    val end = today.plusYears(1)
    return rules.fold(BigDecimal.ZERO) { total, rule ->
        if (rule.type != "expense" || rule.subscriptionKind == null || !rule.isActive) return@fold total
        var cursor = maxOf(today, storedDate(rule.resumeFrom) ?: today)
        var count = 0
        while (cursor < end) {
            val next = rule.copy(resumeFrom = cursor.toString()).nextDate(today) ?: break
            if (next < cursor || next >= end) break
            count++
            cursor = next.plusDays(1)
        }
        total + rule.amount.toBigDecimal() * count.toBigDecimal()
    }
}
