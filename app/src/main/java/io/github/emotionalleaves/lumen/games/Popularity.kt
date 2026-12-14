package io.github.emotionalleaves.lumen.games

import java.io.InputStream
import java.text.Normalizer
import java.util.zip.GZIPInputStream

/**
 * How well known each game is, for the "Most popular" sort: the number of Wikipedia language editions with an
 * article about it (a common popularity measure). The table is built from Wikidata (CC0) by
 * tools/build-popularity.py and shipped in assets/popularity.dat, so it works offline.
 *
 * Rows are `platform<TAB>name key<TAB>score`; Steam games use their app id as the key.
 */
object Popularity {
    private val ROMAN = mapOf("ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9")
    private val DROP = setOf("the", "version", "edition")
    private val BRACKETS = Regex("""\([^)]*\)|\[[^\]]*]""")
    private val NON_ALNUM = Regex("[^a-z0-9]+")
    private val MARKS = Regex("\\p{M}+")

    /**
     * A game name reduced so different spellings meet: "Legend of Zelda, The - A Link to the Past (USA)" and
     * "The Legend of Zelda: A Link to the Past" both become "legendofzeldaalinktopast". Must match key() in
     * tools/build-popularity.py exactly.
     */
    fun key(name: String): String {
        val plain = MARKS.replace(Normalizer.normalize(name, Normalizer.Form.NFKD), "").lowercase().replace("&", " and ")
        return NON_ALNUM.split(BRACKETS.replace(plain, " "))
            .filter { it.isNotEmpty() && it !in DROP }
            .joinToString("") { ROMAN[it] ?: it }
    }

    /** Lumen systems that share another system's games (arcade boards, add-ons, sub-formats). */
    private val SAME_AS = mapOf(
        "snesmsu1" to "snes", "satellaview" to "snes", "genesismsu" to "genesis", "ndsi" to "nds", "wiiware" to "wii",
        "pspminis" to "psp", "ngpc" to "ngp", "wsc" to "ws", "supergrafx" to "tg16", "tgcd" to "tg16",
        "mame" to "arcade", "fbneo" to "arcade", "cps1" to "arcade", "cps2" to "arcade", "cps3" to "arcade",
        "naomi" to "arcade", "atomiswave" to "arcade", "model3" to "arcade", "stv" to "arcade", "namcops2" to "arcade",
    )

    @Volatile private var table: Map<String, Int> = emptyMap()
    @Volatile private var anywhere: Map<String, Int> = emptyMap()
    val loaded get() = table.isNotEmpty()

    /** Reads the shipped table (gzip). Slow-ish (a few hundred ms): call off the main thread. */
    fun load(gz: InputStream) {
        val t = HashMap<String, Int>(90_000); val any = HashMap<String, Int>(70_000)
        GZIPInputStream(gz).bufferedReader().useLines { lines ->
            lines.forEach { l ->
                if (l.startsWith("#")) return@forEach
                val a = l.indexOf('\t'); val b = l.indexOf('\t', a + 1)
                if (a < 0 || b < 0) return@forEach
                val platform = l.substring(0, a); val k = l.substring(a + 1, b); val v = l.substring(b + 1).toIntOrNull() ?: return@forEach
                t["$platform|$k"] = v
                if (platform != "steam") any[k] = maxOf(any[k] ?: 0, v)
            }
        }
        table = t; anywhere = any
    }

    /**
     * The game's score, or null when it isn't known (ROM hacks, homebrew). A name found only under another
     * system (a port, or a system Wikidata files differently) counts for half.
     */
    /** The score of a name key on one platform (no cross-platform fallback). */
    fun scoreFor(platform: String, key: String): Int? = table["${SAME_AS[platform] ?: platform}|$key"]

    fun score(game: Game): Int? {
        if (table.isEmpty()) return null
        if (game.platform == "steam") return table["steam|${game.fileName}"]
        val platform = SAME_AS[game.platform] ?: game.platform
        val keys = listOf(key(game.title), key(game.fileName.substringBeforeLast('.'))).filter { it.length >= 2 }.distinct()
        for (k in keys) table["$platform|$k"]?.let { return it }
        for (k in keys) anywhere[k]?.let { return it / 2 }
        return null
    }
}
