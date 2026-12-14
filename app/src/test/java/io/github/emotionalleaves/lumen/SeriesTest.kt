package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.games.Series
import org.junit.Assert.assertEquals
import org.junit.Test

class SeriesTest {
    @Test fun knownSeriesAreFoundFromTitles() {
        val cases = mapOf(
            "Pokemon - FireRed Version (USA, Europe) (Rev 1)" to "Pokémon",
            "Pokémon Unbound" to "Pokémon",
            "Super Mario World (USA)" to "Mario",
            "Mario Kart 64 (USA)" to "Mario",
            "Paper Mario" to "Mario",
            "Yoshi's Island - Super Mario Advance 3 (USA)" to "Yoshi",
            "Wario Land - Super Mario Land 3 (World)" to "Wario",
            "Donkey Kong Country 2 - Diddy's Kong Quest (USA)" to "Donkey Kong",
            "Legend of Zelda, The - A Link to the Past (USA)" to "Zelda",
            "Super Metroid (Japan, USA)" to "Metroid",
            "Mega Man X (USA)" to "Mega Man",
            "Megaman Battle Network 3" to "Mega Man",
            "Sonic the Hedgehog 2 (World)" to "Sonic",
            "Final Fantasy VII (USA) (Disc 1)" to "Final Fantasy",
            "Final Fight (USA)" to "Final Fight",
            "Shin Megami Tensei - Persona 3 FES (USA)" to "Megami Tensei",
            "Crash Bandicoot - Warped (USA)" to "Crash Bandicoot",
            "F-Zero GX (USA)" to "F-Zero",
            "Ratchet & Clank (USA)" to "Ratchet & Clank",
            "EarthBound (USA)" to "Mother",
            "Mother 3 (Japan)" to "Mother",
            "Tales of Symphonia (USA)" to "Tales of",
        )
        cases.forEach { (title, series) -> assertEquals(title, series, Series.of(title)) }
    }

    @Test fun unrelatedTitlesHaveNoSeries() {
        listOf("Tetrisphere", "Marionette Handler", "Golden Axe", "Starfield", "Ico", "Contraption Zack", "Doomsday Warrior")
            .forEach { assertEquals(it, null, Series.of(it)) }
    }

    @Test fun onlyTheBiggestSeriesGetTabs() {
        val list = List(9) { "Pokémon" } + List(5) { "Mario" } + List(3) { "Zelda" } + List(4) { "Kirby" } + listOf(null, null)
        assertEquals(listOf("Pokémon" to 9, "Mario" to 5, "Kirby" to 4), Series.tabs(list))
    }
}
