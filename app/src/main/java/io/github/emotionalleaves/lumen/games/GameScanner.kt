package io.github.emotionalleaves.lumen.games

import java.io.File

data class Game(
    val path: String,
    val platform: String,
    val title: String,
    val region: String?,
    val fileName: String,
    val added: Long,
    /** For a game split over several discs: every disc's file, in order (the game itself is disc 1). */
    val discs: List<String> = emptyList(),
    /** The same game in other files (other regions, revisions or copies): every version's file, this one first. */
    val versions: List<String> = emptyList(),
    /** The name worked out from the file, kept when you've renamed the game (see ui.applyNames); null when not renamed. */
    val fileTitle: String? = null,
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

    /**
     * Searches whole storage volumes for ROMs wherever they are: any folder named like a system (snes, gba,
     * psx, "Nintendo - Game Boy Advance"…) that holds game files, at any depth, plus loose ROM files whose
     * file type only one system uses (.gba, .sfc, .nds…). Skips Android's own and media folders.
     * Returns system folders and loose files found.
     */
    fun discover(roots: List<File>, maxDepth: Int = 7, maxDirs: Int = 8000): Pair<List<RomFolder>, List<Game>> {
        val found = ArrayList<RomFolder>()
        val loose = ArrayList<Game>()
        val unknown = ArrayList<Pair<String, Int>>()
        var visited = 0
        val queue = ArrayDeque(roots.map { it to 0 })
        val seen = HashSet<String>()
        while (queue.isNotEmpty() && visited < maxDirs) {
            val (dir, depth) = queue.removeFirst()
            val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath).lowercase()
            if (!seen.add(key)) continue
            visited++
            val entries = dir.listFiles()?.filter { !it.name.startsWith(".") } ?: continue
            val platform = if (depth > 0) platforms.forFolder(dir.name) else null
            if (platform != null && hasGames(dir, platform)) { found += RomFolder(dir, platform); continue }
            entries.filter { it.isFile }.forEach { f -> byExtension(f.name)?.let { p -> loose += gameFor(f, p) } }
            // A folder full of game files whose name isn't a system Lumen knows: worth telling about.
            if (depth > 0) {
                val gameish = entries.count { it.isFile && it.name.substringAfterLast('.', "").lowercase() in GAMEISH && byExtension(it.name) == null }
                if (gameish >= 2) unknown += dir.absolutePath to gameish
            }
            if (depth < maxDepth) entries.filter { it.isDirectory && it.name.lowercase() !in SKIP_SEARCH && it.name.lowercase() !in SKIP_DIRS }
                .forEach { queue.addLast(it to depth + 1) }
        }
        unknownFolders = unknown.sortedByDescending { it.second }
        return found to loose
    }

    private fun hasGames(dir: File, p: Platform): Boolean {
        val entries = dir.listFiles() ?: return false
        return entries.any { it.isFile && !isJunk(it.name) && p.accepts(it.name) } ||
            entries.any { d -> d.isDirectory && d.name.lowercase() !in SKIP_DIRS && (d.listFiles()?.any { it.isFile && !isJunk(it.name) && p.accepts(it.name) } == true) }
    }

    /** Loose files are only placed by file type when exactly one system uses that type. */
    fun byExtension(name: String): Platform? = UNIQUE_EXT[name.substringAfterLast('.', "").lowercase()]?.let { platforms[it] }

    private fun gameFor(f: File, p: Platform): Game {
        val (title, region) = cleanTitle(f.name.substringBeforeLast('.'))
        return Game(f.absolutePath, p.id, title, region, f.name, f.lastModified())
    }

    /** From the last scan: per system, files in its folders that its emulators can't open, counted by type. */
    @Volatile var skipped: Map<String, Map<String, Int>> = emptyMap(); private set
    private val skipping = HashMap<String, HashMap<String, Int>>()

    /** From the last search: folders whose name isn't a known system but that hold game-like files (path to count). */
    @Volatile var unknownFolders: List<Pair<String, Int>> = emptyList(); private set

    fun scan(folders: List<RomFolder>): List<Game> = folders.also { synchronized(skipping) { skipping.clear() } }
        .distinctBy { runCatching { it.dir.canonicalPath }.getOrDefault(it.dir.absolutePath).lowercase() }
        .flatMap { f -> scanFolder(f.dir, f.platform) }
        .distinctBy { it.path.lowercase() }
        .sortedBy { it.title.lowercase() }
        .also { skipped = synchronized(skipping) { skipping.mapValues { HashMap(it.value) } } }

    private fun scanFolder(dir: File, platform: Platform, depth: Int = 0): List<Game> {
        val entries = dir.listFiles()?.filter { !it.name.startsWith(".") } ?: return emptyList()
        val files = entries.filter { it.isFile }
        val hidden = referencedByPlaylists(files)
        // Files that look like games but aren't a type this system's emulators open: counted for the library check.
        files.filter { it.name !in hidden && !isJunk(it.name) && !platform.accepts(it.name) }.forEach { f ->
            val ext = f.name.substringAfterLast('.', "").lowercase().ifEmpty { "no type" }
            synchronized(skipping) { skipping.getOrPut(platform.id) { HashMap() }.merge(".$ext", 1, Int::plus) }
        }
        val games = files
            .filter { it.name !in hidden && !isJunk(it.name) && platform.accepts(it.name) }
            .map { f ->
                val (title, region) = cleanTitle(f.name.substringBeforeLast('.'))
                Game(f.absolutePath, platform.id, title, region, f.name, f.lastModified())
            }
            .let { groupDiscs(it) }
        // Up to three levels of subfolders (series folders, multi-disc games, a folder per game), but not media,
        // BIOS or save folders.
        val sub = if (depth < MAX_SUBFOLDER_DEPTH) entries.filter { it.isDirectory && it.name.lowercase() !in SKIP_DIRS }
            .flatMap { scanFolder(it, platform, depth + 1) } else emptyList()
        return games + sub
    }

    companion object {
        /** How deep inside a system folder games are looked for: system/series/game/disc. */
        const val MAX_SUBFOLDER_DEPTH = 3

        /** A version's region and release tags, for telling versions apart: "USA", "Europe, Rev 1", "Japan". */
        fun versionLabel(fileName: String): String {
            val tags = Regex("""\(([^)]*)\)|\[([^\]]*)]""").findAll(fileName.substringBeforeLast('.'))
                .map { (it.groupValues[1].ifEmpty { it.groupValues[2] }).trim() }.filter { it.isNotEmpty() }.toList()
            val ext = fileName.substringAfterLast('.', "").uppercase()
            return (tags.ifEmpty { listOf("no region") } + listOfNotNull(ext.takeIf { it.isNotEmpty() })).joinToString(", ")
        }

        /** How good a version is to show first: USA, World, Europe, Japan, then the rest; betas and demos last. */
        private fun versionRank(fileName: String): Int {
            val n = fileName
            val region = when { n.contains("(USA") -> 0; n.contains("(World") -> 1; n.contains("Europe") -> 2; n.contains("(Japan") -> 3; else -> 4 }
            val rough = if (Regex("(?i)\\((beta|proto|demo|sample|kiosk|hack)").containsMatchIn(n)) 10 else 0
            return region + rough
        }

        /**
         * The same game in several files becomes one game: other regions, revisions, a copy in another folder, a .zip
         * next to the unpacked file. The version shown is the one you played most recently, otherwise the best by
         * [versionRank]; the rest stay one press away in its menu. PC games (one per store id) are left alone.
         */
        fun groupVersions(games: List<Game>, lastUsed: Map<String, Long>): List<Game> {
            val pc = setOf("steam", "epic", "gog")
            val (grouped, alone) = games.partition { it.platform !in pc && Popularity.key(it.title).length >= 3 }
            val out = ArrayList<Game>(games.size)
            out += alone
            grouped.groupBy { it.platform + "|" + Popularity.key(it.title) }.values.forEach { set ->
                if (set.size == 1) { out += set[0]; return@forEach }
                val best = set.sortedWith(
                    compareByDescending<Game> { lastUsed[it.key] ?: 0L }.thenBy { versionRank(it.fileName) }.thenBy { it.fileName.length },
                )
                out += best[0].copy(versions = best.map { it.path })
            }
            return out.sortedBy { it.title.lowercase() }
        }

        /** File types that usually hold a game but don't say which system (so a folder name has to). */
        private val GAMEISH = setOf("zip", "7z", "chd", "cue", "iso", "bin", "cso", "pbp", "rvz", "wbfs", "nsp", "xci", "cia", "cdi", "gdi", "m3u", "md", "rom", "img")

        /** Folders never worth searching for games. */
        private val SKIP_SEARCH = setOf("android", "dcim", "pictures", "music", "movies", "alarms", "ringtones", "notifications",
            "podcasts", "recordings", "audiobooks", "lost.dir", ".trash", "es-de", "retroarch", "thumbnails", "cache", "logs", "system")
        private val UNIQUE_EXT = mapOf(
            "gba" to "gba", "gbc" to "gbc", "gb" to "gb", "nes" to "nes", "fds" to "fds", "sfc" to "snes", "smc" to "snes",
            "n64" to "n64", "z64" to "n64", "v64" to "n64", "nds" to "nds", "3ds" to "3ds", "cci" to "3ds", "cia" to "3ds",
            "gen" to "genesis", "smd" to "genesis", "sms" to "master", "gg" to "gamegear", "pce" to "tg16", "ngp" to "ngp",
            "ngc" to "ngpc", "ws" to "ws", "wsc" to "wsc", "lnx" to "lynx", "a26" to "atari2600", "a78" to "atari7800",
            "vb" to "virtualboy", "rvz" to "gc", "gcz" to "gc", "wbfs" to "wii", "wua" to "wiiu", "cso" to "psp",
            "xci" to "switch", "nsp" to "switch", "32x" to "sega32x", "pbp" to "psx",
        )
        private val SKIP_DIRS = setOf("media", "images", "videos", "manuals", "bios", "saves", "states", "screenshots", "covers", "downloaded_media", "updates", "dlc")
        private val JUNK_EXT = setOf("txt", "xml", "json", "png", "jpg", "jpeg", "gif", "mp4", "nfo", "dat", "db", "ini", "cfg", "srm", "sav", "state", "pdf", "html", "sfv", "md5")

        fun isJunk(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in JUNK_EXT || name.equals("systeminfo.txt", true) || name.startsWith("_")
        }

        private val DISC = Regex("""\s*[(\[]\s*(?:Disc|Disk|CD)\s*(\d+)(?:\s*of\s*\d+)?\s*[)\]]""", RegexOption.IGNORE_CASE)

        /** "Final Fantasy VII (USA) (Disc 2).cue" -> 2; null when the name has no disc number. */
        fun discNumber(fileName: String): Int? = DISC.find(fileName)?.groupValues?.get(1)?.toIntOrNull()

        /**
         * Multi-disc games become one game: disc 1 stands for the set, and [Game.discs] lists every disc so you can
         * pick one to start from. Discs of the same game share a folder, a name apart from the disc number, and a type.
         */
        fun groupDiscs(games: List<Game>): List<Game> {
            val (multi, single) = games.partition { discNumber(it.fileName) != null }
            val grouped = multi.groupBy { Triple(it.path.substringBeforeLast('/'), it.fileName.replace(DISC, "").lowercase(), it.platform) }
                .values.map { set ->
                    val sorted = set.sortedBy { discNumber(it.fileName) }
                    if (sorted.size == 1) sorted[0] else sorted[0].copy(discs = sorted.map { it.path })
                }
            val order = games.map { it.path }.withIndex().associate { it.value to it.index }
            return (single + grouped).sortedBy { order[it.path] }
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
