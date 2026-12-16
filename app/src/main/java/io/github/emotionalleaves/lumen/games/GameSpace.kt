package io.github.emotionalleaves.lumen.games

/** How much room each system's games take: the answer to "what's filling my card?". */
object GameSpace {
    data class Row(val system: String, val bytes: Long, val games: Int)

    /**
     * Adds up every file of every game (all discs and all versions, each file once), by system, biggest first.
     * Systems with nothing measurable (PC games kept by GameNative, files that vanished) are left out.
     */
    /** Each game's size: all its files (discs, versions), each counted once. */
    fun sizes(games: List<Game>, sizeOf: (String) -> Long): Map<String, Long> =
        games.associate { g -> g.key to (listOf(g.path) + g.discs + g.versions).toSet().sumOf { runCatching { sizeOf(it) }.getOrDefault(0L).coerceAtLeast(0L) } }

    fun bySystem(games: List<Game>, sizeOf: (String) -> Long, name: (Game) -> String): List<Row> =
        games.groupBy(name).map { (sys, gs) ->
            val files = gs.flatMap { g -> listOf(g.path) + g.discs + g.versions }.toSet()
            Row(sys, files.sumOf { runCatching { sizeOf(it) }.getOrDefault(0L).coerceAtLeast(0L) }, gs.size)
        }.filter { it.bytes > 0 }.sortedByDescending { it.bytes }
}
