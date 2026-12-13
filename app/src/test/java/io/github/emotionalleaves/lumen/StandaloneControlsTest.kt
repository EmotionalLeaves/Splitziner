package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.games.StandaloneControls
import io.github.emotionalleaves.lumen.input.ControllerStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StandaloneControlsTest {
    // As PPSSPP writes it on a Retroid (its Retroid default: Cross on BUTTON_B), keyboard keys on device 1.
    private val retroidDefault = """
        [ControlMapping]
        Up = 1-51,10-19,10-4003
        Down = 1-47,10-20,10-4002
        Circle = 1-38,10-96
        Cross = 1-39,10-97
        Square = 1-37,10-100
        Triangle = 1-49,10-99
        Start = 1-62,10-108
        [Other]
        Cross = 10-97
    """.trimIndent()

    private fun keys(ini: String, name: String) =
        ini.lines().takeWhile { !it.startsWith("[Other") }.first { it.startsWith("$name =") }.substringAfter('=').trim()

    @Test fun xboxModeMovesCrossToTheBottomButton() {
        val fixed = StandaloneControls.ppsspp(retroidDefault, ControllerStyle.Xbox)!!
        assertEquals("1-39,10-96", keys(fixed, "Cross"))
        assertEquals("1-38,10-97", keys(fixed, "Circle"))
        assertEquals("1-37,10-99", keys(fixed, "Square"))
        assertEquals("1-49,10-100", keys(fixed, "Triangle"))
        assertEquals("1-51,10-19,10-4003", keys(fixed, "Up")) // everything else untouched
        assertTrue(fixed.contains("[Other]\nCross = 10-97"))
        // And back again for Retro mode.
        assertEquals(retroidDefault, StandaloneControls.ppsspp(fixed, ControllerStyle.Retro))
    }

    @Test fun leavesRightOrCustomMappingsAlone() {
        assertNull(StandaloneControls.ppsspp(retroidDefault, ControllerStyle.Retro)) // already right
        assertNull(StandaloneControls.ppsspp(retroidDefault, ControllerStyle.Other))
        val custom = retroidDefault.replace("Square = 1-37,10-100", "Square = 1-37,10-102")
        assertNull(StandaloneControls.ppsspp(custom, ControllerStyle.Xbox))
        assertNull(StandaloneControls.ppsspp("[General]\nFoo = 1\n", ControllerStyle.Xbox))
    }
}
