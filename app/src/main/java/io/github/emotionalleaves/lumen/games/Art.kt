package io.github.emotionalleaves.lumen.games

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class ArtKind(val folder: String, val libretro: String) {
    Box("covers", "Named_Boxarts"),
    Snap("screenshots", "Named_Snaps"),
}

/**
 * Finds box art and screenshots for games: first ES-DE's scraped media if it exists, then the free
 * libretro thumbnail library, cached on the device. Misses are remembered for a week so nothing is
 * downloaded twice.
 */
class ArtStore(private val cacheRoot: File, private val esdeMedia: () -> List<File>, var downloads: Boolean = true) {
    /** Thumbnail folders RetroArch keeps (its "thumbnails" folder), searched before going online. */
    var thumbnailRoots: () -> List<File> = { emptyList() }
    /** Whether there's an internet connection right now; offline, nothing is downloaded or marked missing. */
    var online: () -> Boolean = { true }

    private val memory = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun cached(game: Game, kind: ArtKind): ImageBitmap? = memory.get(memKey(game, kind))

    /** Slow (disk and network): call off the main thread. */
    fun load(game: Game, platform: Platform?, kind: ArtKind, maxSize: Int): ImageBitmap? {
        memory.get(memKey(game, kind))?.let { return it }
        val file = find(game, platform, kind) ?: return null
        val bmp = decode(file, maxSize) ?: return null
        memory.put(memKey(game, kind), bmp)
        return bmp
    }

    /** Makes sure the art file is on disk (downloading it if needed) without decoding it. */
    fun ensure(game: Game, platform: Platform?, kind: ArtKind): Boolean = find(game, platform, kind) != null

    private fun memKey(g: Game, k: ArtKind) = "${k.name}:${g.path}"

    private fun find(game: Game, platform: Platform?, kind: ArtKind): File? {
        // 0. Art kept next to the games (a same-name image, or media / boxart / covers folders).
        localNextToGame(File(game.path), game.setName, kind)?.let { return it }
        // 1. ES-DE's own scraped media, if the person uses ES-DE too.
        for (media in esdeMedia()) {
            val dirName = File(game.path).parentFile?.name ?: continue
            for (ext in listOf("png", "jpg")) {
                File(media, "$dirName/${kind.folder}/${game.setName}.$ext").takeIf { it.isFile }?.let { return it }
            }
        }
        // 1b. RetroArch's downloaded thumbnails.
        platform?.libretro?.let { sys ->
            for (root in thumbnailRoots()) for (name in libretroNames(game)) {
                File(root, "$sys/${kind.libretro}/${libretroSafe(name)}.png").takeIf { it.isFile }?.let { return it }
            }
        }
        // 2. Lumen's own cache, then the libretro thumbnail library.
        val dir = File(cacheRoot, "${game.platform}/${kind.name}").apply { mkdirs() }
        val hit = File(dir, safe(game.setName) + ".png")
        if (hit.isFile && hit.length() > 0) return hit
        val miss = File(dir, safe(game.setName) + ".miss3") // older ".miss" notes (made before the bundled picture list) are ignored
        if (miss.isFile && System.currentTimeMillis() - miss.lastModified() < WEEK) return null
        // Steam games (through GameNative): Steam's own library art.
        if (game.platform == "steam" && downloads && online()) {
            for (url in PcGames.steamArtUrls(game.fileName)) if (download(url, hit) == Fetch.Got) return hit
            return null
        }
        val system = platform?.libretro ?: return null
        if (!downloads || !online()) return null
        var definite = true
        for (name in libretroNames(game)) {
            for (url in libretroUrls(system, kind, name)) when (download(url, hit)) {
                Fetch.Got -> return hit
                Fetch.Failed -> definite = false
                Fetch.NotThere -> {}
            }
        }
        // 3. The ROM isn't named the way the library names it ("Super Mario World.sfc" vs "Super Mario World (USA)"):
        //    look the name up in the library's own list of pictures for this system.
        indexedName(system, kind, game)?.let { name ->
            for (url in libretroUrls(system, kind, name)) when (download(url, hit)) {
                Fetch.Got -> return hit
                Fetch.Failed -> definite = false
                Fetch.NotThere -> {}
            }
        }
        // Remember the miss only when the library really answered "not there", never for a dropped connection.
        if (definite) runCatching { miss.writeText(""); miss.setLastModified(System.currentTimeMillis()) }
        return null
    }

    /**
     * The library's picture list for one system and kind (from its GitHub mirror, two small API calls), kept on the
     * device for a month. Null when it can't be fetched right now.
     */
    private fun index(system: String, kind: ArtKind): List<String>? {
        val repo = system.replace(' ', '_')
        val file = File(cacheRoot, "index/${safe(repo)}-${kind.libretro}.txt").apply { parentFile?.mkdirs() }
        if (file.isFile && System.currentTimeMillis() - file.lastModified() < 30 * DAY) return file.readLines()
        val root = apiGet("https://api.github.com/repos/libretro-thumbnails/${enc(repo)}/git/trees/master")
            ?: return if (file.isFile) file.readLines() else null
        val sha = treeEntries(root).firstOrNull { it.first == kind.libretro }?.second ?: return null
        val sub = apiGet("https://api.github.com/repos/libretro-thumbnails/${enc(repo)}/git/trees/$sha") ?: return null
        val names = treeEntries(sub).map { it.first }.filter { it.endsWith(".png") }.map { it.removeSuffix(".png") }
        runCatching { file.writeText(names.joinToString("\n")) }
        return names
    }

    private fun indexedName(system: String, kind: ArtKind, game: Game): String? {
        // The list shipped inside Lumen first (works offline, no lookups); the live list for systems it lacks.
        val byKey = synchronized(indexes) {
            indexes.getOrPut("$system/${kind.name}") { matchTable(bundledIndex(system, kind) ?: index(system, kind) ?: return null) }
        }
        return listOf(game.title, game.setName).map { Popularity.key(it) }.firstNotNullOfOrNull { byKey[it] }
    }
    private val indexes = HashMap<String, Map<String, String>>()

    /** Opens Lumen's bundled picture list (assets/art-index.dat), set by the app. */
    var bundledIndexFile: (() -> java.io.InputStream)? = null

    /** Box-art names for several systems in one pass over the bundled list (it's big: read it once, not per system). */
    fun knownGames(systems: Set<String>): Map<String, List<String>> {
        val open = bundledIndexFile ?: return emptyMap()
        val out = HashMap<String, MutableList<String>>()
        runCatching {
            java.util.zip.GZIPInputStream(open()).bufferedReader().useLines { lines ->
                for (l in lines) {
                    val tab = l.indexOf('\t'); if (tab <= 0) continue
                    val sys = l.substring(0, tab); if (sys !in systems) continue
                    val parts = l.split('\t'); if (parts.size >= 3 && 'B' in parts[2]) out.getOrPut(sys) { ArrayList() } += parts[1]
                }
            }
        }
        return out
    }

    /** Every game the picture library knows for a system (from the bundled list), or null. */
    fun knownGames(system: String): List<String>? = bundledIndex(system, ArtKind.Box)

    /** One system's picture names of one kind from the bundled list; null when the list doesn't have the system. */
    private fun bundledIndex(system: String, kind: ArtKind): List<String>? {
        val open = bundledIndexFile ?: return null
        val prefix = "$system\t"; val k = if (kind == ArtKind.Box) 'B' else 'S'
        val names = runCatching {
            java.util.zip.GZIPInputStream(open()).bufferedReader().useLines { lines ->
                lines.filter { it.startsWith(prefix) }.mapNotNull { l ->
                    val parts = l.split('\t'); if (parts.size >= 3 && k in parts[2]) parts[1] else null
                }.toList()
            }
        }.getOrNull()
        return names?.takeIf { it.isNotEmpty() }
    }

    private fun apiGet(url: String): String? = runCatching {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000; readTimeout = 15000
            setRequestProperty("User-Agent", "Lumen/3 (Android game launcher; +https://github.com/EmotionalLeaves/Splitziner)")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        if (c.responseCode != 200) { lastError = "HTTP ${c.responseCode} for $url"; return null }
        c.inputStream.bufferedReader().use { it.readText() }
    }.getOrNull()

    /** The last download problem, for diagnosing art that never shows up. */
    @Volatile var lastError: String? = null

    private enum class Fetch { Got, NotThere, Failed }

    private fun download(url: String, to: File): Fetch = runCatching {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000; readTimeout = 10000; instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Lumen/3 (Android game launcher; +https://github.com/EmotionalLeaves/Splitziner)")
            setRequestProperty("Accept", "image/png,image/*")
        }
        val code = c.responseCode
        if (code != 200) { lastError = "HTTP $code for $url"; return if (code == 404) Fetch.NotThere else Fetch.Failed }
        val tmp = File(to.parentFile, to.name + ".part")
        c.inputStream.use { i -> tmp.outputStream().use { i.copyTo(it) } }
        if (tmp.length() > 0 && tmp.renameTo(to)) Fetch.Got else Fetch.Failed
    }.getOrElse { lastError = "${it.javaClass.simpleName}: ${it.message} for $url"; Fetch.Failed }

    private fun decode(f: File, maxSize: Int): ImageBitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        var s = 1
        while (o.outWidth / (s * 2) >= maxSize && o.outHeight / (s * 2) >= maxSize) s *= 2
        BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })?.asImageBitmap()
    }.getOrNull()

    companion object {
        /** Folders next to ROMs where other frontends and scrapers keep images, per kind. */
        private val LOCAL_FOLDERS = mapOf(
            ArtKind.Box to listOf("media/covers", "media/boxart", "media/box2dfront", "media/images", "boxart", "covers", "images", "Imgs", "box2dfront"),
            ArtKind.Snap to listOf("media/screenshots", "media/snaps", "snaps", "screenshots", "snap"),
        )

        fun localNextToGame(rom: File, setName: String, kind: ArtKind): File? {
            val dir = rom.parentFile ?: return null
            val names = listOf(setName, rom.name).distinct()
            val folders = (if (kind == ArtKind.Box) listOf("") else emptyList()) + LOCAL_FOLDERS.getValue(kind)
            for (f in folders) {
                val d = if (f.isEmpty()) dir else File(dir, f)
                if (f.isNotEmpty() && !d.isDirectory) continue
                for (n in names) for (ext in listOf("png", "jpg", "jpeg", "webp")) File(d, "$n.$ext").takeIf { it.isFile && it.length() > 0 }?.let { return it }
            }
            return null
        }

        private const val WEEK = 7L * 24 * 3600 * 1000

        private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9 ._()-]"), "_").take(150)

        /** libretro-thumbnails replaces these characters with underscores in file names. */
        fun libretroSafe(name: String) = name.replace(Regex("""[&*/:`<>?\\|"]"""), "_")

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

        fun libretroUrl(system: String, kind: ArtKind, name: String): String =
            "https://thumbnails.libretro.com/${enc(system)}/${kind.libretro}/${enc(libretroSafe(name))}.png"

        /** libretro's GitHub mirror of the same library (its own server has been returning 404s). */
        fun githubUrl(system: String, kind: ArtKind, name: String): String =
            "https://raw.githubusercontent.com/libretro-thumbnails/${system.replace(' ', '_')}/master/${kind.libretro}/${enc(libretroSafe(name))}.png"

        fun libretroUrls(system: String, kind: ArtKind, name: String) = listOf(githubUrl(system, kind, name), libretroUrl(system, kind, name))

        /** The exact set name first, then without trailing extra tags like (Rev 1) or [!]. */
        const val DAY = 24L * 3600 * 1000

        /** (path, sha) of each entry in a GitHub git-trees API answer, read without a JSON library. */
        fun treeEntries(json: String): List<Pair<String, String>> =
            Regex(""""path"\s*:\s*"((?:[^"\\]|\\.)*)"[^{}]*?"sha"\s*:\s*"([0-9a-f]{40})"""").findAll(json)
                .map { m -> m.groupValues[1].replace("\\\"", "\"").replace("\\\\", "\\").replace(Regex("""\\u([0-9a-fA-F]{4})""")) { it.groupValues[1].toInt(16).toChar().toString() } to m.groupValues[2] }
                .toList()

        /**
         * The library picture that is this game, matched by [Popularity.key] (spelling, punctuation and region
         * tags don't matter), preferring USA, then World, Europe and Japan releases, and never betas or demos.
         * Null when nothing matches: a wrong picture is worse than none.
         */
        fun bestMatch(names: List<String>, titles: List<String>): String? {
            val table = matchTable(names)
            return titles.map { Popularity.key(it) }.firstNotNullOfOrNull { table[it] }
        }

        /** Name key to the best picture for it (see [bestMatch]), built once per system so lookups are instant. */
        fun matchTable(names: List<String>): Map<String, String> {
            val skip = Regex("(?i)\\((beta|proto|demo|sample|kiosk)")
            fun rank(n: String) = when {
                n.contains("(USA") -> 0; n.contains("(World") -> 1; n.contains("Europe") -> 2; n.contains("(Japan") -> 3; else -> 4
            }
            val best = HashMap<String, String>()
            for (n in names) {
                if (skip.containsMatchIn(n)) continue
                val k = Popularity.key(n); if (k.length < 3) continue
                val cur = best[k]
                if (cur == null || rank(n) < rank(cur) || (rank(n) == rank(cur) && n.length < cur.length)) best[k] = n
            }
            return best
        }

        fun libretroNames(game: Game): List<String> {
            val exact = game.setName
            val noBrackets = exact.replace(Regex("""\s*\[[^\]]*]"""), "").trim()
            val firstGroup = Regex("""^(.*?\([^)]*\))""").find(noBrackets)?.groupValues?.get(1)?.trim()
            return listOfNotNull(exact, noBrackets, firstGroup).distinct()
        }
    }
}
