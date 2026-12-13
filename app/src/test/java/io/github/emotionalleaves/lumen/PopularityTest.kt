package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.games.Game
import io.github.emotionalleaves.lumen.games.GameScanner
import io.github.emotionalleaves.lumen.games.Popularity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class PopularityTest {
    companion object {
        @BeforeClass @JvmStatic fun load() {
            val f = listOf("src/main/assets/popularity.tsv.gz", "app/src/main/assets/popularity.tsv.gz").map(::File).first { it.isFile }
            f.inputStream().use { Popularity.load(it) }
        }
    }

    private fun rom(file: String, platform: String): Game {
        val (title, region) = GameScanner.cleanTitle(file.substringBeforeLast('.'))
        return Game("/r/$platform/$file", platform, title, region, file, 0L)
    }

    @Test fun keysMatchTheTableBuilder() {
        // The same results as key() in tools/build-popularity.py.
        assertEquals("legendofzeldaalinktopast", Popularity.key("Legend of Zelda, The - A Link to the Past (USA)"))
        assertEquals("legendofzeldaalinktopast", Popularity.key("The Legend of Zelda: A Link to the Past"))
        assertEquals("pokemonfirered", Popularity.key("Pokemon - Fire Red Version (USA, Europe)"))
        assertEquals("pokemonfirered", Popularity.key("Pokémon FireRed"))
        assertEquals("finalfantasy3", Popularity.key("Final Fantasy III"))
        assertEquals("marioandluigisuperstarsaga", Popularity.key("Mario & Luigi: Superstar Saga"))
    }

    @Test fun ranksRealRomsFromTheShippedTable() {
        assertTrue(Popularity.loaded)
        val smw = Popularity.score(rom("Super Mario World (USA).sfc", "snes"))!!
        val obscure = Popularity.score(rom("Super Bonk (USA).sfc", "snes")) ?: 0
        assertTrue("Super Mario World ($smw) should outrank Super Bonk ($obscure)", smw > obscure)
        assertTrue(Popularity.score(rom("Pokemon - Fire Red Version (USA, Europe) (Rev 1).gba", "gba"))!! >= 20)
        assertTrue(Popularity.score(rom("Sonic The Hedgehog 2 (World).md", "genesis"))!! >= 20)
        assertNull(Popularity.score(rom("Pokemon Unbound.gba", "gba"))) // a ROM hack: unknown, sorted last
        // Add-on systems share their console's games.
        assertEquals(smw, Popularity.score(rom("Super Mario World (USA).sfc", "snesmsu1")))
        // Steam games by app id.
        assertTrue((Popularity.score(Game("gamenative://run?appid=620&gamesource=STEAM", "steam", "Portal 2", null, "620", 0L)) ?: 0) >= 30)
    }
}
