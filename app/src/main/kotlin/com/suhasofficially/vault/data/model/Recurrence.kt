package com.suhasofficially.vault.data.model

import java.time.*
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

// ISO local dates are independent of timezone. Older rows used epoch millis and Calendar.SUNDAY = 1.
internal fun RecurringTransaction.nextDate(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
    if (!isActive) return null
    val start = storedDate(startDate, zone) ?: return null
    val cursor = storedDate(lastOccurrence, zone) ?: storedDate(lastExecuted, zone)
    val from = maxOf(start, cursor?.plusDays(1) ?: (if (startDate.toLongOrNull() != null) today else start), storedDate(resumeFrom, zone) ?: start)
    val interval = (intervalCount ?: 1).toLong()
    if (interval !in 1..10000) return null
    val cycle = frequency.lowercase()
    val unit = if (cycle == "custom") intervalUnit else cycle
    val step = when (unit) {
        "daily", "days" -> interval
        "weekly", "weeks" -> 7L * interval
        "biweekly" -> 14L
        "monthly", "months" -> interval
        "quarterly" -> 3L
        "yearly" -> 12L
        else -> return null
    }
    val date = if (unit in listOf("daily","days","weekly","weeks","biweekly")) {
        val anchor = if (unit == "weekly" && dayOfWeek in 1..7)
            start.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(if (dayOfWeek == 1) 7 else dayOfWeek - 1)))
        else start
        val days = ChronoUnit.DAYS.between(anchor, maxOf(from, anchor))
        anchor.plusDays((days + step - 1) / step * step)
    } else {
        val legacy = startDate.toLongOrNull() != null
        val anchor = if (legacy && cycle == "yearly" && dayOfWeek in 1..12)
            YearMonth.of(start.year, dayOfWeek) else YearMonth.from(start)
        val day = if (legacy && cycle in listOf("monthly", "yearly")) dayOfMonth else start.dayOfMonth
        val elapsed = ChronoUnit.MONTHS.between(anchor, YearMonth.from(from)).coerceAtLeast(0)
        val month = anchor.plusMonths(elapsed / step * step)
        month.day(day).takeIf { it >= from } ?: month.plusMonths(step).day(day)
    }
    return date.takeIf { endDate.isNullOrBlank() || storedDate(endDate, zone)?.let { end -> it <= end } == true }
}
