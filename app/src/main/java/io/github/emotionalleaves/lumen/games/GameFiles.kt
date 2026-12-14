package io.github.emotionalleaves.lumen.games

import java.io.File

/** Space one system's games take. */
data class SystemFiles(val platform: String, val name: String, val games: Int, val bytes: Long, val merged: Int = 0)

/** A loose game and the system folder it should live in. */
data class Move(val game: Game, val files: List<File>, val toDir: File)

/** Sorting, measuring and deleting game files. Pure where possible so it can be tested on its own. */
object GameFiles {
    /**
     * The files that belong to one game: the file itself plus the tracks a .cue, .gdi or .m3u points at
     * (in the same folder), so moving or deleting a disc game never leaves half of it behind.
     */
    fun companions(file: File): List<File> {
        val ext = file.extension.lowercase()
        if (ext !in setOf("cue", "gdi", "m3u")) return listOf(file)
        val text = runCatching { file.readText() }.getOrNull() ?: return listOf(file)
        val names = when (ext) {
            "cue" -> Regex("""(?im)^\s*FILE\s+"([^"]+)"""").findAll(text).map { it.groupValues[1] }.toList() +
                Regex("""(?im)^\s*FILE\s+([^\s"]+)\s""").findAll(text).map { it.groupValues[1] }.toList()
            "gdi" -> text.lines().drop(1).mapNotNull { l -> Regex(""""([^"]+)"|\S+\.(?:bin|raw|iso)""", RegexOption.IGNORE_CASE).find(l)?.let { it.groupValues[1].ifEmpty { it.value } } }
            else -> text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        }
        val dir = file.parentFile
        val extra = names.map { File(dir, it.substringAfterLast('/').substringAfterLast('\\')) }.filter { it.isFile }
            // An .m3u lists .cue files, which list their own tracks.
            .flatMap { if (it.extension.equals("cue", true)) companions(it) else listOf(it) }
        return (listOf(file) + extra).distinctBy { it.absolutePath.lowercase() }
    }

    /** Where a system's games go: its existing folder if there is one, otherwise a new one under [root]. */
    fun targetDir(platform: String, folders: List<RomFolder>, root: File): File =
        folders.firstOrNull { it.platform.id == platform }?.dir ?: File(root, platform)

    /** The ROM root new system folders go in: where most existing system folders are, or ROMs on internal storage. */
    fun pickRoot(folders: List<RomFolder>, internal: File): File =
        folders.groupingBy { it.dir.parentFile?.absolutePath }.eachCount().maxByOrNull { it.value }?.key?.let { File(it) }
            ?: File(internal, "ROMs")

    fun planMoves(loose: List<Game>, folders: List<RomFolder>, root: File): List<Move> = loose.mapNotNull { g ->
        val f = File(g.path)
        if (!f.isFile) return@mapNotNull null
        val to = targetDir(g.platform, folders, root)
        if (f.parentFile?.absolutePath.equals(to.absolutePath, true)) null else Move(g, companions(f), to)
    }

    /** Moves the files (rename when possible, copy then delete across storage). Returns how many games moved. */
    fun apply(moves: List<Move>): Int = moves.count { m ->
        m.toDir.mkdirs()
        m.files.all { f ->
            val dest = File(m.toDir, f.name)
            if (dest.exists()) return@all dest.length() == f.length() && f.delete()
            f.renameTo(dest) || runCatching { f.copyTo(dest); f.delete() }.getOrDefault(false)
        }
    }

    /** Every file of a game: each disc of a multi-disc game, with each disc's tracks. */
    private fun filesOf(game: Game) = game.discs.ifEmpty { listOf(game.path) }.flatMap { companions(File(it)) }.distinct()

    fun delete(game: Game): Boolean = filesOf(game).map { it.delete() }.all { it }

    fun sizeOf(game: Game): Long = filesOf(game).sumOf { it.length() }

    fun stats(games: List<Game>, nameOf: (String) -> String): List<SystemFiles> =
        games.groupBy { it.platform }.map { (p, gs) -> SystemFiles(p, nameOf(p), gs.size, gs.sumOf { sizeOf(it) }, gs.sumOf { maxOf(0, it.versions.size - 1) }) }
            .sortedByDescending { it.bytes }
}
