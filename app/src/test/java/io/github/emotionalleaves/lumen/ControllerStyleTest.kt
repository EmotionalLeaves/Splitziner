package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.games.EmulatorSetup
import io.github.emotionalleaves.lumen.input.ButtonLabels
import io.github.emotionalleaves.lumen.input.ControllerStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ControllerStyleTest {
    // Android key codes (KeyEvent isn't available in plain JVM tests, but its constants are inlined).
    private val A = 96; private val B = 97; private val X = 99; private val Y = 100

    @Test fun detectsTheRetroidsModeFromItsController() {
        assertEquals(ControllerStyle.Retro, ControllerStyle.of(8226, 12289, "Retroid Pocket Controller"))
        assertEquals(ControllerStyle.Xbox, ControllerStyle.of(8226, 12290, "Xbox Wireless Controller"))
        assertEquals(ControllerStyle.Retro, ControllerStyle.of(0, 0, "Retroid Pocket Controller"))
        assertNull(ControllerStyle.of(1118, 2835, "Xbox Wireless Controller")) // a real Xbox pad isn't a Retroid
        assertNull(ControllerStyle.of(0, 0, "Virtual"))
        assertEquals(ControllerStyle.Xbox, ControllerStyle.fromSetting("0\n"))
        assertEquals(ControllerStyle.Retro, ControllerStyle.fromSetting("1"))
        assertNull(ControllerStyle.fromSetting("null"))
        assertNull(ControllerStyle.fromSetting("2")) // "Disconnect"
    }

    @Test fun hintsShowTheLetterPrintedOnTheButtonYouPress() {
        // Retro mode: each button sends its own letter.
        assertEquals(listOf("A", "B", "X", "Y"), listOf(A, B, X, Y).map { ButtonLabels.printed(it, ControllerStyle.Retro) })
        // Xbox mode: the bottom button (printed B) sends BUTTON_A, the left one (printed Y) sends BUTTON_X.
        assertEquals(listOf("B", "A", "Y", "X"), listOf(A, B, X, Y).map { ButtonLabels.printed(it, ControllerStyle.Xbox) })
        assertEquals(listOf("A", "B", "X", "Y"), listOf(A, B, X, Y).map { ButtonLabels.printed(it, ControllerStyle.Other) })
    }

    @Test fun retroArchMenuConfirmsWithTheSameButtonAsLumen() {
        assertEquals(false, ButtonLabels.retroArchSwapOk(ControllerStyle.Retro, swap = false)) // right button, both
        assertEquals(true, ButtonLabels.retroArchSwapOk(ControllerStyle.Xbox, swap = false))   // bottom button, both
        assertEquals(true, ButtonLabels.retroArchSwapOk(ControllerStyle.Retro, swap = true))
        assertEquals(false, ButtonLabels.retroArchSwapOk(ControllerStyle.Xbox, swap = true))
    }

    @Test fun retroArchControlsAreSetForBothModesAndLeftAloneOtherwise() {
        assertTrue(EmulatorSetup.controlSettings(ControllerStyle.Other, false).isEmpty())
        val xbox = EmulatorSetup.controlSettings(ControllerStyle.Xbox, false)
        assertEquals("true", xbox["menu_swap_ok_cancel_buttons"])
        assertEquals("nul", xbox["input_player1_a_btn"]) // the official profile decides the face buttons
        val cfg = EmulatorSetup.configText("input_player1_a_btn = \"97\"\nvideo_driver = \"gl\"\n", controls = EmulatorSetup.controlSettings(ControllerStyle.Retro, false))
        assertTrue(cfg.contains("input_player1_a_btn = \"nul\""))
        assertTrue(!cfg.contains("input_player1_a_btn = \"97\""))
        assertTrue(cfg.contains("menu_swap_ok_cancel_buttons = \"false\""))
    }

    @Test fun bundledProfilesAreRetroArchsOfficialOnesForBothModes() {
        val dir = listOf("src/main/assets/autoconfig", "app/src/main/assets/autoconfig").map(::File).first { it.isDirectory }
        val retro = File(dir, "Retroid_Pocket_5.cfg").readText()
        val xbox = File(dir, "Retroid_Pocket_5_Xbox.cfg").readText()
        fun v(cfg: String, k: String) = Regex("""(?m)^$k\s*=\s*"([^"]*)"""").find(cfg)!!.groupValues[1]
        assertEquals("12289", v(retro, "input_product_id")); assertEquals("8226", v(retro, "input_vendor_id"))
        assertEquals("12290", v(xbox, "input_product_id")); assertEquals("8226", v(xbox, "input_vendor_id"))
        // RetroPad A is the right-hand button in both: BUTTON_A in Retro mode, BUTTON_B in Xbox mode.
        assertEquals("96", v(retro, "input_a_btn")); assertEquals("97", v(xbox, "input_a_btn"))
        assertEquals("100", v(retro, "input_y_btn")); assertEquals("99", v(xbox, "input_y_btn"))
        assertEquals(EmulatorSetup.PAD_PROFILES.toSet(), dir.list()!!.filter { it.endsWith(".cfg") }.toSet())
    }

    @Test fun buttonsSettingSaysWhichButtonConfirms() {
        assertEquals("Xbox mode  ·  B confirms (bottom)", io.github.emotionalleaves.lumen.ui.buttonsValue(ControllerStyle.Xbox, false))
        assertEquals("Retro mode  ·  A confirms (right)", io.github.emotionalleaves.lumen.ui.buttonsValue(ControllerStyle.Retro, false))
        assertEquals("Retro mode  ·  B confirms (bottom)  ·  swapped", io.github.emotionalleaves.lumen.ui.buttonsValue(ControllerStyle.Retro, true))
        assertEquals("A confirms", io.github.emotionalleaves.lumen.ui.buttonsValue(ControllerStyle.Other, false))
    }

    @Test fun retroArchIsTunedOnceAndOnlyWhereYouHaventChangedIt() {
        val cfg = "input_overlay_enable = \"true\"\nfastforward_ratio = \"0.000000\"\nnotification_show_remap_load = \"false\"\n"
        val t = EmulatorSetup.tunedSettings(cfg, emptySet())
        assertEquals("false", t["input_overlay_enable"])                  // touch buttons off
        assertEquals("4.000000", t["fastforward_ratio"])
        assertEquals("true", t["input_overlay_hide_when_gamepad_connected"]) // missing from the file: set
        assertNull(t["notification_show_remap_load"])                    // not at RetroArch's default: left as it is
        // Changed by you: left alone.
        assertTrue(EmulatorSetup.tunedSettings("fastforward_ratio = \"2.000000\"\n", emptySet())["fastforward_ratio"] == null)
        // Tuned before: never touched again, whatever it says now.
        assertTrue(EmulatorSetup.tunedSettings(cfg, setOf("input_overlay_enable"))["input_overlay_enable"] == null)
        assertTrue(EmulatorSetup.RUN_AHEAD_OVERRIDE.contains("run_ahead_frames = \"1\""))
    }

    @Test fun coreOptionsSharpen3DOnlyFromDefaults() {
        val n64 = EmulatorSetup.CORE_TUNING.getValue("Mupen64Plus-Next")
        assertEquals("mupen64plus-43screensize = \"1280x960\"\n", EmulatorSetup.tuneOptions(null, n64, emptySet())) // no file yet
        val opt = "mupen64plus-cpucore = \"dynamic_recompiler\"\nmupen64plus-43screensize = \"640x480\"\n"
        assertTrue(EmulatorSetup.tuneOptions(opt, n64, emptySet())!!.contains("mupen64plus-43screensize = \"1280x960\""))
        assertTrue(EmulatorSetup.tuneOptions(opt, n64, emptySet())!!.contains("mupen64plus-cpucore = \"dynamic_recompiler\""))
        assertNull(EmulatorSetup.tuneOptions(opt.replace("640x480", "960x720"), n64, emptySet())) // you chose: left alone
        assertNull(EmulatorSetup.tuneOptions(opt, n64, setOf("mupen64plus-43screensize")))     // tuned before
        val dc = EmulatorSetup.CORE_TUNING.getValue("Flycast")
        assertTrue(EmulatorSetup.tuneOptions("reicast_internal_resolution = \"640x480\"\n", dc, emptySet())!!.contains("1280x960"))
    }

    @Test fun lcdPresetsReferenceRetroArchsOwnShaders() {
        val p = EmulatorSetup.lcdPreset("/data/user/0/com.retroarch/shaders", EmulatorSetup.LCD_FILTERS.getValue("mGBA"))
        assertTrue(p.startsWith(EmulatorSetup.LUMEN_PRESET_MARK))
        assertTrue(p.contains("#reference \"/data/user/0/com.retroarch/shaders/shaders_glsl/handheld/lcd-grid-v2-gba-color.glslp\""))
    }
}
