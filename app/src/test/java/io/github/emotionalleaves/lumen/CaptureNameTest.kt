package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.root.Root
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class CaptureNameTest {
    @Test fun capturesAreNamedAfterTheGame() {
        assertEquals("Lumen_Pokemon-Emerald_20261214_183000.png", Root.captureName("Pokémon Emerald", "20261214_183000", "png"))
        assertEquals("Lumen_Ratchet-and-Clank_20261214_183000.mp4", Root.captureName("Ratchet & Clank", "20261214_183000", "mp4"))
        assertEquals("Lumen_20261214_183000.png", Root.captureName(null, "20261214_183000", "png"))
    }

    @Test fun namesAreReadBack() {
        assertEquals("Pokemon Emerald" to LocalDateTime.of(2026, 12, 14, 18, 30, 0), Root.captureInfo("Lumen_Pokemon-Emerald_20261214_183000.png"))
        assertEquals(null to LocalDateTime.of(2026, 12, 14, 18, 30, 0), Root.captureInfo("Lumen_20261214_183000.mp4"))
        assertNull(Root.captureInfo("Screenshot_2026.png"))
    }

    @Test fun theWatcherScriptNamesCapturesTheSameWay() {
        val script = Root.comboScript(io.github.emotionalleaves.lumen.data.Combo.SelectStart, "io.x/.Main", capture = true)
        val fn = Regex("""gamename\(\) \{.*?\n\s*\}""", RegexOption.DOT_MATCHES_ALL).find(script)!!.value
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val xml = java.io.File(dir, "lumen.xml").apply { writeText("<map>\n<string name=\"np_title\">Ratchet &amp; Clank</string>\n<string name=\"np_file\">${Root.captureTitle("Ratchet & Clank: Going Commando!")}</string>\n</map>\n") }
        val sh = fn.replace("/data/data/io.x/shared_prefs/lumen.xml", xml.absolutePath) + "\ngamename\n"
        val out = ProcessBuilder("sh", "-c", sh).redirectErrorStream(true).start().inputStream.bufferedReader().readText().trim()
        assertEquals("Ratchet-and-Clank-Going-Commando_", out)
        xml.delete()
        assertEquals("", ProcessBuilder("sh", "-c", fn.replace("/data/data/io.x/shared_prefs/lumen.xml", xml.absolutePath) + "\ngamename\n").start().inputStream.bufferedReader().readText().trim())
    }
}
