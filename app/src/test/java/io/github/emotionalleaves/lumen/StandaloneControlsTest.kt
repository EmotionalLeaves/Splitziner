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

    private val dolphinRetro = """
        [GCPad1]
        Device = Android/0/Retroid Pocket Controller
        Buttons/A = `Button A`
        Buttons/B = `Button B`
        Buttons/X = `Button Y`
        Buttons/Y = `Button X`
        Buttons/Z = `Button R1`
        Buttons/Start = `Button Start`
        Main Stick/Up = `Axis 1-`
        Triggers/L = `Button L2` | `Android/0/Retroid Pocket Controller:Button B`
        [GCPad2]
        Device = Android/1/Some Other Pad
        Buttons/A = `Button A`
    """.trimIndent()

    @Test fun dolphinMappingsFollowTheModeSwitch() {
        val xbox = StandaloneControls.dolphin(dolphinRetro, ControllerStyle.Xbox)!!
        assertTrue(xbox.contains("Device = Android/0/Xbox Wireless Controller"))
        assertTrue(xbox.contains("Buttons/A = `Button B`"))   // the right-hand button sends BUTTON_B in Xbox mode
        assertTrue(xbox.contains("Buttons/B = `Button A`"))
        assertTrue(xbox.contains("Buttons/X = `Button X`"))
        assertTrue(xbox.contains("Buttons/Y = `Button Y`"))
        assertTrue(xbox.contains("Buttons/Start = `Button Start`")) // not a face button
        assertTrue(xbox.contains("`Button L2` | `Android/0/Xbox Wireless Controller:Button A`"))
        assertTrue(xbox.contains("[GCPad2]\nDevice = Android/1/Some Other Pad\nButtons/A = `Button A`")) // other pads untouched
        assertEquals(dolphinRetro, StandaloneControls.dolphin(xbox, ControllerStyle.Retro))         // and back
        assertNull(StandaloneControls.dolphin(dolphinRetro, ControllerStyle.Retro))
        assertNull(StandaloneControls.dolphin(dolphinRetro, ControllerStyle.Other))
    }
}
