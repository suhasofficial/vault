package com.suhasofficially.vault.data.model

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** A reminder owns a due date, never an automatic debit. An unpaid occurrence stays overdue. */
internal fun Bill.asRule(today: LocalDate): RecurringTransaction {
    val start = storedDate(firstDue) ?: YearMonth.from(today).day(dayOfMonth)
    return RecurringTransaction(id, name, amount, "expense", category, "", cycle ?: "monthly",
        dayOfMonth, start.dayOfWeek.value % 7 + 1, start.toString(), "", true,
        endDate = untilDate, intervalCount = every, intervalUnit = unit)
}

internal fun Bill.nextDue(today: LocalDate): LocalDate? {
    if (firstDue == null) {
        val month = YearMonth.from(today)
        val paid = isPaid && (storedDate(lastPaidDate)?.let { YearMonth.from(it) == month } ?: true)
        return when {
            isPaid && !isRecurring -> null
            paid -> month.plusMonths(1).day(dayOfMonth)
            else -> month.day(dayOfMonth)
        }
    }
    if (!isRecurring) return if (isPaid) null else storedDate(firstDue)
    return asRule(today).copy(lastOccurrence = coveredThrough).nextDate(today)
}

internal fun Bill.covered(today: LocalDate): Boolean {
    if (!isPaid) return false
    val next = nextDue(today) ?: return true
    if (firstDue == null) return storedDate(lastPaidDate)?.let { YearMonth.from(it) == YearMonth.from(today) } ?: true
    return today < next.minusDays(reminderDaysBefore.coerceAtLeast(0).toLong())
}

internal fun Bill.markCovered(today: LocalDate, timestamp: Long): Bill {
    val due = requireNotNull(nextDue(today))
    return copy(isPaid = true, lastPaidDate = timestamp.toString(), lastNotified = "",
        coveredThrough = due.toString(), isActive = isRecurring && isActive)
}

internal fun Bill.reopen(): Bill = copy(isPaid = false, isActive = true, lastPaidDate = "",
    lastNotified = "", coveredThrough = storedDate(coveredThrough)?.minusDays(1)?.toString())

internal fun Bill.shouldNotify(today: LocalDate): Boolean {
    val due = nextDue(today) ?: return false
    if (!isActive || covered(today) || storedDate(lastNotified) == today) return false
    if (lastNotified.startsWith("snooze:")) return storedDate(lastNotified.substringAfter(':'))?.let { today >= it } == true
    if (today < due.minusDays(reminderDaysBefore.coerceAtLeast(0).toLong())) return false
    val sent = storedDate(lastNotified) ?: return true
    // One advance reminder and one on or after the due day. A late wake-up still gets the reminder.
    return if (today >= due) sent < due else sent < due.minusDays(reminderDaysBefore.toLong())
}

internal fun Bill.calendarDates(month: YearMonth, today: LocalDate): List<LocalDate> {
    if (!isActive) return emptyList()
    val due = nextDue(today) ?: return emptyList()
    if (!isRecurring) return listOf(due).filter { YearMonth.from(it) == month }
    if (firstDue == null) return listOf(month.day(dayOfMonth)).filter { it >= due }
    val rule = asRule(today)
    var cursor = maxOf(month.atDay(1), due)
    return buildList {
        while (cursor <= month.atEndOfMonth()) {
            val date = rule.copy(resumeFrom = cursor.toString()).nextDate(today) ?: break
            if (date > month.atEndOfMonth()) break
            add(date)
            cursor = date.plusDays(1)
        }
    }
}

internal fun LocalDate.displayDate(): String =
    format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))

internal fun Bill.daysToDue(today: LocalDate): Long =
    nextDue(today)?.let { ChronoUnit.DAYS.between(today, it) } ?: Long.MAX_VALUE
