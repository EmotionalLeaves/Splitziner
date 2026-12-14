package io.github.emotionalleaves.lumen.games

/**
 * "What am I missing?": the best-known games of a system that aren't in your library, worked out offline from
 * two lists shipped inside Lumen: the libretro picture names (which games exist, with their proper titles) and
 * the Wikipedia popularity table (how widely known each one is).
 */
object MissingGames {
    /** How many to list: a screenful, enough to spot the gaps without a wall of text. */
    const val LIMIT = 15

    /** Ignore games with fewer Wikipedia language editions than this: they're obscure enough not to be "missing". */
    const val MIN_SCORE = 3

    /**
     * Up to [limit] (title, popularity) pairs, best known first. [names] are the system's picture names
     * ("Super Mario World (USA)"); [owned] are your games for that system; [score] looks up a name key.
     */
    fun find(names: List<String>, owned: List<Game>, limit: Int = LIMIT, score: (String) -> Int?): List<Pair<String, Int>> {
        val have = owned.flatMap { listOf(it.title, it.fileName.substringBeforeLast('.')) + it.versions.map { v -> v.substringAfterLast('/').substringBeforeLast('.') } }
            .map { Popularity.key(it) }.toHashSet()
        val found = ArtStore.matchTable(names).asSequence()
            .filter { (k, _) -> k !in have }
            .mapNotNull { (k, n) -> score(k)?.takeIf { it >= MIN_SCORE }?.let { n to it } }
            .toList()
        // A Japan-only name with the same score as a western release is almost always the same game under its
        // Japanese title ("Bio Hazard" and "Resident Evil"): keep the western one.
        // The same goes for a game you already have under its western name.
        val westernScores = (found.filter { !japanOnly(it.first) }.map { it.second } + have.mapNotNull(score)).toHashSet()
        return found.filter { !japanOnly(it.first) || it.second !in westernScores }
            .map { display(it.first) to it.second }
            .distinctBy { Popularity.key(it.first) }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
            .take(limit)
    }

    /** Released only in Japan, judged by the bracketed tags alone (a title can contain "World"). */
    private fun japanOnly(name: String): Boolean {
        val tags = Regex("""\(([^)]*)\)""").findAll(name).map { it.groupValues[1] }.toList()
        return tags.any { "Japan" in it } && tags.none { Regex("USA|Europe|World").containsMatchIn(it) }
    }

    /** "Legend of Zelda, The - A Link to the Past (USA) (Rev 1)" → "The Legend of Zelda - A Link to the Past". */
    fun display(name: String): String {
        val plain = name.replace(Regex("""\s*[(\[][^)\]]*[)\]]"""), "").trim()
        val m = Regex("""^(.*?), (The|A|An)( - .*)?$""").find(plain) ?: return plain
        return "${m.groupValues[2]} ${m.groupValues[1]}${m.groupValues[3]}"
    }
}
