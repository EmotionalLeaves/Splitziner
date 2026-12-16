package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.data.YearRecap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class YearRecapTest {
    private val h = 3_600_000L

    @Test fun monthlyLogAddsUpAndForgetsOldMonths() {
        var log = YearRecap.addMonth(emptyMap(), "game:/a", h, LocalDate.of(2026, 12, 3))
        log = YearRecap.addMonth(log, "game:/a", h, LocalDate.of(2026, 12, 20))
        assertEquals(2 * h, log["2026-12|game:/a"])
        log = YearRecap.addMonth(log + ("2024-11|game:/old" to h), "game:/b", h, LocalDate.of(2026, 12, 21))
        assertNull(log["2024-11|game:/old"]) // more than two years back
    }

    @Test fun recapCountsOnlyThisYearAndGamesStillHere() {
        val months = mapOf("2026-11|game:/a" to 5 * h, "2026-12|game:/a" to 2 * h, "2026-12|game:/b" to 4 * h, "2025-12|game:/a" to 50 * h, "2026-12|game:/gone" to 9 * h)
        val days = setOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 3), LocalDate.of(2026, 6, 1), LocalDate.of(2025, 12, 31))
        val t2026 = LocalDate.of(2026, 5, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val t2025 = LocalDate.of(2025, 5, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val r = YearRecap.of(2026, months, days, mapOf("game:/a" to t2026, "game:/b" to t2025), mapOf("game:/b" to t2026, "game:/a" to 0L), setOf("game:/a", "game:/b"), ZoneOffset.UTC)
        assertEquals(4, r.daysPlayed)
        assertEquals(3, r.bestStreak)
        assertEquals(1, r.finished)
        assertEquals(1, r.added)
        assertEquals(20 * h, r.ms) // the year's hours, gone game included in the total
        assertEquals(listOf("game:/a" to 7 * h, "game:/b" to 4 * h), r.topGames)
        assertEquals(YearMonth.of(2026, 12), r.busiestMonth?.first)
    }
}
