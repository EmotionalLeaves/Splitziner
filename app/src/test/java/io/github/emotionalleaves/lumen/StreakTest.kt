package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.data.PlayLog
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakTest {
    private val today = LocalDate.of(2026, 12, 14)
    private fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()

    @Test fun countsDaysInARowEndingTodayOrYesterday() {
        assertEquals(3, PlayLog.streak(days(0, 1, 2, 4), today))
        assertEquals(2, PlayLog.streak(days(1, 2), today)) // not played yet today: the streak still stands
        assertEquals(0, PlayLog.streak(days(2, 3), today))
        assertEquals(0, PlayLog.streak(emptySet(), today))
    }

    @Test fun bestStreakAndDaysFromTheLog() {
        assertEquals(4, PlayLog.bestStreak(days(0, 2, 3, 4, 5, 9)))
        assertEquals(setOf(LocalDate.of(2026, 12, 13)), PlayLog.days(mapOf("2026-12-13|game:/a" to 5L, "bad|x" to 1L)))
    }
}

class WeekRecapTest {
    @Test fun recapsThisWeekAgainstLast() {
        val today = LocalDate.of(2026, 12, 14)
        val log = mapOf("2026-12-14|game:/a" to 2 * 3600_000L, "2026-12-10|game:/b" to 3600_000L, "2026-12-05|game:/a" to 3600_000L, "2026-11-30|game:/c" to 9 * 3600_000L)
        val w = PlayLog.week(log, today, compare = true)
        assertEquals(PlayLog.Week(3 * 3600_000L, 2, 3600_000L), w)
        assertEquals("3h across 2 games this week, up from 1h", PlayLog.recap(w) { "${it / 3600_000}h" })
        assertEquals(null, PlayLog.recap(PlayLog.Week(0, 0, 0)) { "" })
        assertEquals("1h across 1 game this week, down from 3h", PlayLog.recap(PlayLog.Week(3600_000L, 1, 3 * 3600_000L)) { "${it / 3600_000}h" })
    }
}
