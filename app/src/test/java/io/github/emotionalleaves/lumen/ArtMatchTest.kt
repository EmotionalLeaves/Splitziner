package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.games.ArtStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtMatchTest {
    // Real names from libretro-thumbnails/Nintendo_-_Super_Nintendo_Entertainment_System/Named_Boxarts.
    private val snes = listOf(
        "Super Mario All-Stars + Super Mario World (USA)",
        "Super Mario World (Europe) (Rev 1)", "Super Mario World (Europe)", "Super Mario World (USA)",
        "Super Mario World (USA, Europe) (Virtual Console, Classic Mini, Switch Online)",
        "Super Mario World - Super Mario Bros. 4 (Japan)",
        "Super Mario World 2 - Yoshi's Island (Europe) (En,Fr,De) (Rev 1)",
        "Legend of Zelda, The - A Link to the Past (USA)", "Chrono Trigger (USA) (Beta)", "Chrono Trigger (Japan)",
    )

    @Test fun findsArtForLooselyNamedRoms() {
        assertEquals("Super Mario World (USA)", ArtStore.bestMatch(snes, listOf("Super Mario World", "super mario world")))
        assertEquals("Legend of Zelda, The - A Link to the Past (USA)", ArtStore.bestMatch(snes, listOf("The Legend of Zelda: A Link to the Past")))
        assertEquals("Chrono Trigger (Japan)", ArtStore.bestMatch(snes, listOf("Chrono Trigger"))) // never the beta
        assertNull(ArtStore.bestMatch(snes, listOf("Super Mario World Hack Deluxe"))) // no near-miss pictures
        assertNull(ArtStore.bestMatch(snes, listOf("SM")))
    }

    @Test fun readsGitHubTreeAnswers() {
        // The shape of api.github.com/repos/{owner}/{repo}/git/trees/{sha}.
        val json = """{"sha":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","url":"x","tree":[
            {"path":"Named_Boxarts","mode":"040000","type":"tree","sha":"0123456789abcdef0123456789abcdef01234567","url":"u"},
            {"path":"Yoshi's Island \"Deluxe\" (USA).png","mode":"100644","type":"blob","sha":"89abcdef0123456789abcdef0123456789abcdef","size":1,"url":"u"},
            {"path":"Pokémon (USA).png","mode":"100644","type":"blob","sha":"1111111111111111111111111111111111111111","size":2,"url":"u"}],"truncated":false}"""
        val e = ArtStore.treeEntries(json)
        assertEquals(listOf("Named_Boxarts", "Yoshi's Island \"Deluxe\" (USA).png", "Pokémon (USA).png"), e.map { it.first })
        assertEquals("0123456789abcdef0123456789abcdef01234567", e[0].second)
    }

    @Test fun bundledPictureListMatchesRomsOffline() {
        val f = listOf("src/main/assets/art-index.tsv.gz", "app/src/main/assets/art-index.tsv.gz").map { java.io.File(it) }.first { it.isFile }
        fun names(system: String, kind: Char) = java.util.zip.GZIPInputStream(f.inputStream()).bufferedReader().useLines { l ->
            l.filter { it.startsWith("$system\t") }.map { it.split('\t') }.filter { kind in it[2] }.map { it[1] }.toList()
        }
        val t0 = System.nanoTime()
        val nes = ArtStore.matchTable(names("Nintendo - Nintendo Entertainment System", 'B'))
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue("indexing NES pictures took $ms ms", ms < 5000)
        assertEquals("Super Mario Bros. 3 (USA)", nes[io.github.emotionalleaves.lumen.games.Popularity.key("Super Mario Bros 3")])
        val gba = ArtStore.matchTable(names("Nintendo - Game Boy Advance", 'B'))
        assertTrue(gba[io.github.emotionalleaves.lumen.games.Popularity.key("Pokemon - Emerald Version")]!!.startsWith("Pokemon - Emerald Version (USA"))
        assertTrue(names("Sony - PlayStation", 'S').size > 1000) // screenshots too
    }

    private fun assertTrue(m: String, b: Boolean) = org.junit.Assert.assertTrue(m, b)
    private fun assertTrue(b: Boolean) = org.junit.Assert.assertTrue(b)
}
