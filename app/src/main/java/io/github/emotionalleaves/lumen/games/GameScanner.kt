package io.github.emotionalleaves.lumen.games

import java.io.File

data class Game(
    val path: String,
    val platform: String,
    val title: String,
    val region: String?,
    val fileName: String,
    val added: Long,
) {
    val key get() = "game:$path"
    /** The name as ROM sets spell it, without the extension: what box art sites look it up by. */
    val setName get() = fileName.substringBeforeLast('.')
}

/** A folder of ROMs that was found, and the platform it was matched to. */
data class RomFolder(val dir: File, val platform: Platform)

/**
 * Finds ROM folders without being told where they are, and lists the games in them.
 * Looks where ES-DE, EmuDeck, Daijishou and Retroid's own setup put them, on internal storage and SD cards.
 */
class GameScanner(private val platforms: Platforms) {

    fun candidateRoots(storageRoots: List<File>, extra: List<String> = emptyList()): List<File> {
        val names = listOf("ROMs", "Roms", "roms", "Emulation/roms", "Emulation/ROMs", "ROMS", "Games/ROMs", "Retroid/ROMs")
        return (extra.map { File(it) } + storageRoots.flatMap { root -> names.map { File(root, it) } })
            .filter { it.isDirectory }
            // Android's shared storage ignores letter case, so ROMs, Roms and roms can all be one folder.
            .distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath).lowercase() }
    }

    /** Folders under the roots that are named like a known system and hold at least one game file. */
    fun folders(roots: List<File>): List<RomFolder> = roots.flatMap { root ->
        root.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }?.mapNotNull { dir ->
            platforms.forFolder(dir.name)?.let { RomFolder(dir, it) }
        } ?: emptyList()
    }

    fun scan(folders: List<RomFolder>): List<Game> = folders
        .distinctBy { runCatching { it.dir.canonicalPath }.getOrDefault(it.dir.absolutePath).lowercase() }
        .flatMap { f -> scanFolder(f.dir, f.platform) }
        .distinctBy { it.path.lowercase() }
        .sortedBy { it.title.lowercase() }

    private fun scanFolder(dir: File, platform: Platform, depth: Int = 0): List<Game> {
        val entries = dir.listFiles()?.filter { !it.name.startsWith(".") } ?: return emptyList()
        val files = entries.filter { it.isFile }
        val hidden = referencedByPlaylists(files)
        val games = files
            .filter { it.name !in hidden && !isJunk(it.name) && platform.accepts(it.name) }
            .map { f ->
                val (title, region) = cleanTitle(f.name.substringBeforeLast('.'))
                Game(f.absolutePath, platform.id, title, region, f.name, f.lastModified())
            }
        // One level of subfolders (multi-disc games, Switch updates folders etc.), but not media or BIOS folders.
        val sub = if (depth < 1) entries.filter { it.isDirectory && it.name.lowercase() !in SKIP_DIRS }
            .flatMap { scanFolder(it, platform, depth + 1) } else emptyList()
        return games + sub
    }

    companion object {
        private val SKIP_DIRS = setOf("media", "images", "videos", "manuals", "bios", "saves", "states", "screenshots", "covers", "downloaded_media", "updates", "dlc")
        private val JUNK_EXT = setOf("txt", "xml", "json", "png", "jpg", "jpeg", "gif", "mp4", "nfo", "dat", "db", "ini", "cfg", "srm", "sav", "state", "pdf", "html", "sfv", "md5")

        fun isJunk(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in JUNK_EXT || name.equals("systeminfo.txt", true) || name.startsWith("_")
        }

        /** Files named inside .cue and .m3u playlists are parts of another game, so they are not listed alone. */
        fun referencedByPlaylists(files: List<File>): Set<String> {
            val out = HashSet<String>()
            files.filter { it.extension.equals("cue", true) || it.extension.equals("m3u", true) || it.extension.equals("gdi", true) }
                .forEach { pl ->
                    runCatching { pl.readLines() }.getOrDefault(emptyList()).forEach { line ->
                        Regex("FILE\\s+\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(line)?.let { out += it.groupValues[1].substringAfterLast('/') }
                            ?: line.trim().takeIf { it.isNotEmpty() && !it.startsWith("#") && pl.extension.equals("m3u", true) }?.let { out += it.substringAfterLast('/') }
                    }
                }
            return out
        }

        private val REGIONS = listOf("USA", "Europe", "Japan", "World", "Korea", "Asia", "Australia", "Brazil", "France", "Germany", "Spain", "Italy", "China", "UK", "En", "Ja")

        /** "Legend of Zelda, The - Ocarina of Time (USA) (Rev 1)" -> ("The Legend of Zelda - Ocarina of Time", "USA"). */
        fun cleanTitle(stem: String): Pair<String, String?> {
            val groups = Regex("""\(([^)]*)\)""").findAll(stem).map { it.groupValues[1] }.toList()
            val region = groups.firstOrNull { g -> g.split(',').any { it.trim() in REGIONS } }
            var t = stem.replace(Regex("""\s*[(\[][^)\]]*[)\]]"""), "").replace('_', ' ').trim()
            Regex("""^(.*), (The|A|An)( - .*)?$""").find(t)?.let { m -> t = "${m.groupValues[2]} ${m.groupValues[1]}${m.groupValues[3]}" }
            return t.replace(Regex("\\s+"), " ").ifBlank { stem } to region
        }
    }
}
