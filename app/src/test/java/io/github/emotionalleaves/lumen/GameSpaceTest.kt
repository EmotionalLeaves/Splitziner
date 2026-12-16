package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.games.Game
import io.github.emotionalleaves.lumen.games.GameSpace
import org.junit.Assert.assertEquals
import org.junit.Test

class GameSpaceTest {
    @Test fun addsEveryFileOnceBySystemBiggestFirst() {
        val sizes = mapOf("/r/ps2/a.iso" to 4_000L, "/r/ps2/b.iso" to 3_000L, "/r/psx/c1.chd" to 500L, "/r/psx/c2.chd" to 500L, "/r/gba/d.gba" to 16L, "/r/gba/d (Rev 1).gba" to 16L)
        val games = listOf(
            Game("/r/ps2/a.iso", "ps2", "A", null, "a.iso", 0L),
            Game("/r/ps2/b.iso", "ps2", "B", null, "b.iso", 0L),
            Game("/r/psx/c1.chd", "psx", "C", null, "c1.chd", 0L, discs = listOf("/r/psx/c1.chd", "/r/psx/c2.chd")),
            Game("/r/gba/d.gba", "gba", "D", null, "d.gba", 0L, versions = listOf("/r/gba/d.gba", "/r/gba/d (Rev 1).gba")),
            Game("/r/gba/gone.gba", "nes", "Gone", null, "gone.gba", 0L),
        )
        val rows = GameSpace.bySystem(games, { sizes[it] ?: 0L }, { it.platform })
        assertEquals(listOf("ps2", "psx", "gba"), rows.map { it.system })
        assertEquals(listOf(7_000L, 1_000L, 32L), rows.map { it.bytes })
        assertEquals(listOf(2, 1, 1), rows.map { it.games })
        val each = GameSpace.sizes(games, { sizes[it] ?: 0L })
        assertEquals(1_000L, each[games[2].key]); assertEquals(32L, each[games[3].key]); assertEquals(0L, each[games[4].key])
    }
}
