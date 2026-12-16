package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.data.Milestones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestonesTest {
    private val h = 3_600_000L

    @Test fun nothingYetOnAFreshStart() {
        val all = Milestones.of(Milestones.Facts())
        assertTrue(all.none { it.earned })
        assertEquals(16, all.size)
        assertEquals("0 h of 1 h", all.first { it.title == "One-hour wonder" }.progress)
    }

    @Test fun earnedAndProgressFollowTheFacts() {
        val all = Milestones.of(Milestones.Facts(totalMs = 12 * h, longestGameMs = 11 * h, games = 140, systemsPlayed = 3, finished = 2, bestStreak = 4, lists = 1, notes = 1, daysPlayed = 9)).associateBy { it.title }
        assertTrue(all.getValue("First steps").earned)
        assertTrue(all.getValue("Ten-hour journey").earned)
        assertFalse(all.getValue("Fifty-hour epic").earned)
        assertEquals("11 h of 50 h", all.getValue("Fifty-hour epic").progress)
        assertTrue(all.getValue("Collector").earned)
        assertEquals("2 of 5", all.getValue("Five down").progress)
        assertTrue(all.getValue("On a roll").earned)
        assertEquals("4 of 7", all.getValue("Habit").progress)
        assertEquals("3 of 5", all.getValue("Explorer").progress)
        assertTrue(all.getValue("Curator").earned)
    }
}
