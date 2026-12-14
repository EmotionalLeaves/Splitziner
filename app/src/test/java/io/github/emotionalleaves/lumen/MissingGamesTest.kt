package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.games.Game
import io.github.emotionalleaves.lumen.games.MissingGames
import io.github.emotionalleaves.lumen.games.Popularity
import org.junit.Assert.assertEquals
import org.junit.Test

class MissingGamesTest {
    @Test fun listsBestKnownGamesYouDontHave() {
        val names = listOf(
            "Super Mario World (USA)", "Super Mario World (Europe)", "Legend of Zelda, The - A Link to the Past (USA)",
            "Super Metroid (Japan, USA)", "Chrono Trigger (USA)", "Obscure Thing (Japan)", "Super Metroid (Beta)",
            "Chrono Torigaa (Japan)", "Super Metroid - Japanese Title (Japan)", "Tales of Phantasia (Japan)",
        )
        val scores = mapOf("supermarioworld" to 46, "legendofzeldaalinktopast" to 40, "supermetroid" to 30, "chronotrigger" to 35, "obscurething" to 1, "chronotorigaa" to 35, "talesofphantasia" to 20, "supermetroidjapanesetitle" to 30)
        val owned = listOf(Game("/r/snes/Super Metroid (USA).sfc", "snes", "Super Metroid", "USA", "Super Metroid (USA).sfc", 0L))
        val out = MissingGames.find(names, owned) { k -> scores[k] }
        assertEquals(listOf("Super Mario World" to 46, "The Legend of Zelda - A Link to the Past" to 40, "Chrono Trigger" to 35, "Tales of Phantasia" to 20), out)
        assertEquals("legendofzeldaalinktopast", Popularity.key("Legend of Zelda, The - A Link to the Past (USA)"))
    }

    @Test fun coverageCountsYourShareOfTheBestKnown() {
        val names = listOf("Alpha (USA)", "Beta (USA)", "Gamma (USA)", "Gamma Japan Title (Japan)", "Tiny (USA)")
        val scores = mapOf("alpha" to 30, "beta" to 20, "gamma" to 10, "gammajapantitle" to 10, "tiny" to 1)
        val owned = listOf(Game("/r/snes/Beta (USA).sfc", "snes", "Beta", "USA", "Beta (USA).sfc", 0L))
        assertEquals(1 to 3, MissingGames.coverage(names, owned) { scores[it] })
        assertEquals(null, MissingGames.coverage(listOf("Tiny (USA)"), owned) { scores[it] })
        assertEquals("4 games  ·  1 of the 3 best-known", io.github.emotionalleaves.lumen.ui.systemCheck(io.github.emotionalleaves.lumen.games.SystemFiles("snes", "SNES", 4, 0), emptyMap(), 1 to 3))
    }

    @Test fun displayNamesReadNaturally() {
        assertEquals("The Legend of Zelda - A Link to the Past", MissingGames.display("Legend of Zelda, The - A Link to the Past (USA) (Rev 1)"))
        assertEquals("The Simpsons", MissingGames.display("Simpsons, The (Europe)"))
        assertEquals("Pokemon - Emerald Version", MissingGames.display("Pokemon - Emerald Version (USA, Europe)"))
    }
}

class MissingGamesRealDataTest {
    @Test fun realListsLeaveOutGamesYouHaveUnderAnyName() {
        Popularity.load(java.io.File("src/main/assets/popularity.dat").inputStream())
        val names = java.util.zip.GZIPInputStream(java.io.File("src/main/assets/art-index.dat").inputStream()).bufferedReader().useLines { l ->
            l.filter { it.startsWith("Nintendo - Super Nintendo Entertainment System\t") && 'B' in it.split('\t')[2] }.map { it.split('\t')[1] }.toList()
        }
        val owned = listOf(Game("/r/snes/Super Mario World (USA).sfc", "snes", "Super Mario World", "USA", "Super Mario World (USA).sfc", 0L))
        val out = MissingGames.find(names, owned) { k -> Popularity.scoreFor("snes", k) }
        org.junit.Assert.assertTrue(out.toString(), out.none { it.first.startsWith("Super Mario World") })
        val cov = MissingGames.coverage(names, owned) { k -> Popularity.scoreFor("snes", k) }!!
        assertEquals(1 to 50, cov) // Super Mario World is one of the 50 best-known SNES games, counted once
    }
}
