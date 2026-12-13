package io.github.emotionalleaves.lumen.games

import io.github.emotionalleaves.lumen.root.Root
import java.io.File

/**
 * Finds a game's RetroArch save state (slot 0, "<game>.state", what Save state in Lumen's in-game menu makes):
 * next to the game (RetroArch's default puts it in a core-named folder beside the ROM), or in RetroArch's own
 * states folders (read with root). Newest wins.
 */
object SaveStates {
    data class Found(val path: String, val time: Long)

    /** RetroArch names state files after the game file without its extension. */
    fun fileName(game: Game) = game.setName + ".state"

    /** Pure: the newest of the candidates (path to modified time) that's really this game's slot-0 state. */
    fun newest(game: Game, candidates: List<Pair<String, Long>>): Found? = candidates
        .filter { (p, t) -> t > 0 && p.substringAfterLast('/') == fileName(game) }
        .maxByOrNull { it.second }?.let { Found(it.first, it.second) }

    /**
     * The picture RetroArch saves beside a state ("<state>.png"), as a file Lumen can read: used in place when it
     * can be read directly, otherwise copied into [cache] with root. Null when there isn't one.
     */
    fun thumbnail(found: Found, cache: File): String? {
        val png = File(found.path + ".png")
        if (png.canRead()) return png.path
        if (!Root.available()) return null
        val out = File(cache, "state-" + Integer.toHexString(found.path.hashCode()) + ".png")
        if (out.isFile && out.lastModified() >= found.time) return out.path
        val q = (found.path + ".png").replace("'", "'\\''")
        val r = Root.run("[ -f '$q' ] && cp '$q' '${out.path}' && chmod 644 '${out.path}'", 8)
        return out.path.takeIf { r.ok && out.isFile }
    }

    /** Slow (disk, maybe root): call off the main thread. */
    fun find(game: Game): Found? {
        if (PcGames.isPc(game)) return null
        val name = fileName(game)
        val near = File(game.path).parentFile
        val local = buildList {
            near?.let { d ->
                File(d, name).takeIf { it.isFile }?.let { add(it.path to it.lastModified()) }
                d.listFiles()?.filter { it.isDirectory }?.forEach { sub -> File(sub, name).takeIf { it.isFile }?.let { add(it.path to it.lastModified()) } }
            }
        }
        val rooted = if (!Root.available()) emptyList() else {
            val q = name.replace("'", "'\\''")
            Root.run(
                "for d in /data/media/0/Android/data/com.retroarch.aarch64/files/states /data/media/0/Android/data/com.retroarch/files/states " +
                    "/data/media/0/Android/data/com.retroarch.ra32/files/states /data/media/0/RetroArch/states; do " +
                    "[ -d \$d ] && find \$d -maxdepth 2 -name '$q' -exec stat -c '%Y %n' {} ';' 2>/dev/null; done; true", 15,
            ).out.lines().mapNotNull { l -> l.trim().split(' ', limit = 2).takeIf { it.size == 2 }?.let { it[1] to (it[0].toLongOrNull() ?: 0L) * 1000 } }
        }
        return newest(game, local + rooted)
    }
}
