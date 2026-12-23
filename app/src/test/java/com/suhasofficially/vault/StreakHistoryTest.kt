package com.suhasofficially.vault

import com.suhasofficially.vault.ui.streakSummaryFromActivity
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakHistoryTest {
    @Test fun unorderedHistoryMatchesChronologicalRuns() {
        val today = LocalDate.of(2024, 3, 1)
        val rng = Random(42)
        for (length in listOf(0, 1, 3, 30, 365, 10000)) {
            val dates = List(length) { today.minusDays(it.toLong()) }.shuffled(rng)
            val rows = dates.filter { rng.nextInt(4) != 0 }.associateWith { 2 }
            val noSpend = dates.filter { rng.nextBoolean() }.toSet()
            val days = rows.keys + noSpend
            var longest = 0
            var run = 0
            var previous: LocalDate? = null
            days.sorted().forEach {
                run = if (previous?.plusDays(1) == it) run + 1 else 1
                previous = it
                longest = maxOf(longest, run)
            }
            val result = streakSummaryFromActivity(rows, rows.size * 2, today, noSpend)
            assertEquals(longest, result.longestStreak)
            assertEquals(days.size, result.totalActiveDays)
        }
    }
}
