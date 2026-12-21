package com.suhasofficially.vault.ui

import android.content.Context
import java.time.LocalDate

object NoSpendDayStore {
    private const val PREFS_NAME = "vault_streaks"
    private const val KEY_NO_SPEND_DAYS = "no_spend_dates"

    @Synchronized
    fun read(context: Context): Set<LocalDate> =
        storedDates(context).mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()

    @Synchronized
    fun markToday(context: Context, today: LocalDate = LocalDate.now(), durable: Boolean = false): Set<LocalDate> {
        val dates = storedDates(context).toMutableSet()
        dates += today.toString()
        save(context, dates, durable)
        return dates.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
    }

    @Synchronized
    fun clearDates(context: Context, datesToClear: Set<LocalDate>): Set<LocalDate> {
        if (datesToClear.isEmpty()) return read(context)
        val dates = read(context)
        if (dates.none { it in datesToClear }) return dates
        val remaining = dates.filterNotTo(mutableSetOf()) { it in datesToClear }
        save(context, remaining.mapTo(mutableSetOf()) { it.toString() })
        return remaining
    }

    private fun storedDates(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_NO_SPEND_DAYS, emptySet())?.toSet().orEmpty()

    private fun save(context: Context, dates: Set<String>, durable: Boolean = false) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_NO_SPEND_DAYS, dates.toSet())
        if (durable) check(editor.commit()) else editor.apply()
    }
}
