package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.data.BatteryEstimate as B
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryEstimateTest {
    private val h = 3600_000L

    @Test fun estimatesFromHowFastThePercentFalls() {
        var s = B.record(emptyList(), 0, 80, false)
        s = B.record(s, h / 4, 80, false) // same percent: not stored twice
        assertEquals(1, s.size)
        s = B.record(s, h, 60, false)     // 20% in an hour: 60% lasts 3 hours
        assertEquals(3.0, B.hoursLeft(s)!!, 0.01)
        assertEquals("About 3 h left", B.label(3.0))
        assertEquals("3h", B.short(3.0))
        assertEquals("2h 30m", B.short(2.55))
        assertEquals("About 40 min left", B.label(0.7))
        assertEquals("<10m", B.short(0.1))
    }

    @Test fun noGuessWithTooLittleDataAndChargingStartsOver() {
        val s = B.record(B.record(emptyList(), 0, 80, false), 5 * 60_000L, 78, false)
        assertNull(B.hoursLeft(s)) // 2% in 5 minutes is too little to go on
        assertEquals(emptyList<Pair<Long, Int>>(), B.record(s, h, 70, true))
        assertEquals(listOf(h to 90), B.record(s, h, 90, false)) // charged in between: start from here
        assertEquals(listOf(4 * h to 50), B.record(listOf(0L to 80), 4 * h, 50, false)) // old readings expire
        assertEquals(listOf(1L to 50, 2L to 40), B.decode(B.encode(listOf(1L to 50, 2L to 40))))
    }
}
