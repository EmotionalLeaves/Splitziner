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

    // As Azahar's auto-map writes it for a non-Nintendo pad (its "Xbox" table).
    private val azaharXboxTable = """
        [Controls]
        button_a = engine:gamepad,code:97
        button_b = engine:gamepad,code:96
        button_x = engine:gamepad,code:100
        button_y = engine:gamepad,code:99
        button_start = engine:gamepad,code:108
        [Layout]
        layout_option = 0
    """.trimIndent()

    @Test fun threeDsAStaysOnTheRightButton() {
        assertNull(StandaloneControls.azahar(azaharXboxTable, ControllerStyle.Xbox)) // right already: A sends BUTTON_B there
        val retro = StandaloneControls.azahar(azaharXboxTable, ControllerStyle.Retro)!!
        assertTrue(retro.contains("button_a = engine:gamepad,code:96\nbutton_b = engine:gamepad,code:97\nbutton_x = engine:gamepad,code:99\nbutton_y = engine:gamepad,code:100"))
        assertTrue(retro.contains("button_start = engine:gamepad,code:108"))
        assertEquals(azaharXboxTable, StandaloneControls.azahar(retro, ControllerStyle.Xbox))
        assertNull(StandaloneControls.azahar(azaharXboxTable.replace("code:100", "code:102"), ControllerStyle.Retro)) // custom
        assertTrue(StandaloneControls.isCitraFamily("org.azahar_emu.azahar") && !StandaloneControls.isCitraFamily("org.ppsspp.ppsspp"))
    }

    private val melonDefault = """{"inputMapper":[{"input":"A","assignment":{"type":"key","deviceId":null,"keyCode":97},"altAssignment":{"type":"none","deviceId":null}},{"input":"B","assignment":{"type":"key","deviceId":null,"keyCode":96}},{"input":"SELECT","assignment":{"type":"key","deviceId":null,"keyCode":109}},{"input":"X","assignment":{"type":"key","deviceId":null,"keyCode":100}},{"input":"Y","assignment":{"type":"key","deviceId":null,"keyCode":99}}]}"""

    @Test fun melonDsKeepsDsAOnTheRight() {
        assertNull(StandaloneControls.melonDs(melonDefault, ControllerStyle.Xbox))
        val retro = StandaloneControls.melonDs(melonDefault, ControllerStyle.Retro)!!
        assertTrue(retro.contains(""""input":"A","assignment":{"type":"key","deviceId":null,"keyCode":96}"""))
        assertTrue(retro.contains(""""input":"Y","assignment":{"type":"key","deviceId":null,"keyCode":100}"""))
        assertTrue(retro.contains(""""keyCode":109"""))
        assertEquals(melonDefault, StandaloneControls.melonDs(retro, ControllerStyle.Xbox))
        assertNull(StandaloneControls.melonDs(melonDefault.replace(""""keyCode":99""", """"keyCode":102"""), ControllerStyle.Retro))
    }

    @Test fun dolphinDeadZoneOnlyForTheRetroidController() {
        val ini = "[GCPad1]\nDevice = Android/0/Xbox Wireless Controller\nButtons/A = `Button B`\n[GCPad2]\nDevice = Android/1/Other Pad\n"
        val auto = StandaloneControls.dolphinDeadZone(ini, 8, onlyIfFactory = true)!!
        assertTrue(auto.contains("Buttons/A = `Button B`\nMain Stick/Dead Zone = 8.0\nC-Stick/Dead Zone = 8.0\n[GCPad2]"))
        assertTrue(auto.endsWith("[GCPad2]\nDevice = Android/1/Other Pad\n")) // another pad: untouched
        assertNull(StandaloneControls.dolphinDeadZone(auto, 8, onlyIfFactory = true))
        // Auto doesn't override a value set in Dolphin by hand...
        val hand = auto.replace("Main Stick/Dead Zone = 8.0", "Main Stick/Dead Zone = 25.5")
        assertTrue(StandaloneControls.dolphinDeadZone(hand, 10, onlyIfFactory = true, lumenWrote = setOf("8.0"))!!.contains("Main Stick/Dead Zone = 25.5"))
        // ...but the game's own value from the menu does.
        assertTrue(StandaloneControls.dolphinDeadZone(hand, 4, onlyIfFactory = false)!!.contains("Main Stick/Dead Zone = 4.0"))
    }
}
