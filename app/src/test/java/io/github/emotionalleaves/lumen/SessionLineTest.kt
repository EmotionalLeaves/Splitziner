package io.github.emotionalleaves.lumen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionLineTest {
    private val now = 1_781_000_000_000L

    @Test fun showsThisSittingAndTheTotal() {
        assertEquals("Playing for 42 min", sessionLine(now - 42 * 60_000L, now, 20 * 60_000L))
        assertEquals("Playing for 1 h 5 min  ·  13 h 5 min in all", sessionLine(now - 65 * 60_000L, now, 12 * 3600_000L))
        assertEquals("Started just now", sessionLine(now - 20_000L, now, 0L))
    }

    @Test fun staleOrUnknownStartsShowNothing() {
        assertNull(sessionLine(0L, now, 0L))
        assertNull(sessionLine(now + 60_000L, now, 0L))
        assertNull(sessionLine(now - 25 * 3600_000L, now, 0L))
    }
}
