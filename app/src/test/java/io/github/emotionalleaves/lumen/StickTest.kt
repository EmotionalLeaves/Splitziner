package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.input.Stick
import io.github.emotionalleaves.lumen.input.StickSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StickTest {
    @Test fun autoIsTunedPerSystem() {
        assertEquals(115 to 10, Stick.auto("n64"))
        assertEquals(100 to 8, Stick.auto("psx"))
        assertEquals(130 to 10, Stick.effective(StickSetting(sensitivity = 130), "n64")) // own sensitivity, Auto dead zone
    }

    @Test fun stepsGoThroughAutoAndTheChoices() {
        val c = Stick.SENSITIVITY
        assertEquals(110, Stick.step(null, 1, c, 100))   // from Auto: just above the Auto value
        assertEquals(90, Stick.step(null, -1, c, 100))   // or just below
        assertEquals(120, Stick.step(110, 1, c, 100))
        assertNull(Stick.step(200, 1, c, 100))           // past the end: back to Auto
        assertNull(Stick.step(50, -1, c, 100))
        assertEquals(0, Stick.step(null, -1, Stick.DEAD_ZONE, 2))
    }

    @Test fun storesAndWritesRetroArchValues() {
        assertEquals("130,a", StickSetting(130, null).encode())
        assertEquals(StickSetting(130, null), StickSetting.decode("130,a"))
        assertEquals(StickSetting(), StickSetting.decode(null))
        assertEquals(mapOf("input_analog_sensitivity" to "1.150000", "input_analog_deadzone" to "0.100000"), Stick.retroArch(115, 10))
    }
}
