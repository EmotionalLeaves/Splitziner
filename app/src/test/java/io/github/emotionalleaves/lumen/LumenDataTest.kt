package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.data.LumenData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumenDataTest {
    private val prefs: Map<String, Any> = mapOf(
        "playTime" to """{"game:/a.gba":3600000}""",
        "favorites" to setOf("game:/a.gba", "game:/b.sfc"),
        "lists" to """{"Couch co-op":"game:/a.gba\ngame:/b.sfc"}""",
        "lastBackup" to 1_780_000_000_000L,
        "nintendoLayout" to true,
        "volumeStep" to 3,
        "stick" to 0.75f,
        // Left out: this install's running game, sleep timer and one-time flags.
        "np_file" to "Pokemon Emerald",
        "np_pkg" to "com.retroarch",
        "sleep_at" to 1_780_000_100_000L,
        "flag_cores_com.retroarch_412" to true,
    )

    @Test fun roundTripKeepsEveryKindAndDropsTheRest() {
        val text = LumenData.export(prefs, 1_780_000_000_000L)
        val back = LumenData.import(text)!!
        assertEquals(prefs.filterKeys { LumenData.keep(it) }, back)
        assertFalse("np_file" in back); assertFalse("np_pkg" in back); assertFalse("sleep_at" in back); assertFalse(back.keys.any { it.startsWith("flag_") })
        assertEquals(1_780_000_000_000L, LumenData.savedAt(text))
        // A list's stored text (a JSON map with escaped newlines inside) comes back exactly.
        assertEquals(prefs["lists"], back["lists"])
    }

    @Test fun notADataFileIsRefused() {
        assertNull(LumenData.import("not json"))
        assertNull(LumenData.import("""{"prefs":{}}"""))
        // A broken entry is skipped, the rest kept.
        val ok = LumenData.import("""{"lumen":1,"prefs":{"a":{"t":"l","v":"x"},"b":{"t":"s","v":"y"},"c":{"t":"?","v":1}}}""")!!
        assertEquals(mapOf("b" to "y"), ok)
    }

    @Test fun aFreshInstallHasNoHistory() {
        assertFalse(LumenData.hasHistory(emptyMap<String, Any>()))
        assertFalse(LumenData.hasHistory(mapOf("playTime" to "{}", "favorites" to emptySet<String>(), "nintendoLayout" to true)))
        assertTrue(LumenData.hasHistory(prefs))
        assertTrue(LumenData.hasHistory(mapOf("favorites" to setOf("game:/x"))))
    }
}
