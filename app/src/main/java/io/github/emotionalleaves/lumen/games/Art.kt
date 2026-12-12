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
        // 1. ES-DE's own scraped media, if the person uses ES-DE too.
        for (media in esdeMedia()) {
            val dirName = File(game.path).parentFile?.name ?: continue
            for (ext in listOf("png", "jpg")) {
                File(media, "$dirName/${kind.folder}/${game.setName}.$ext").takeIf { it.isFile }?.let { return it }
            }
        }
        // 2. Lumen's own cache, then the libretro thumbnail library.
        val dir = File(cacheRoot, "${game.platform}/${kind.name}").apply { mkdirs() }
        val hit = File(dir, safe(game.setName) + ".png")
        if (hit.isFile && hit.length() > 0) return hit
        val miss = File(dir, safe(game.setName) + ".miss2") // ".miss" files from before the GitHub mirror are ignored
        if (miss.isFile && System.currentTimeMillis() - miss.lastModified() < WEEK) return null
        val system = platform?.libretro ?: return null
        if (!downloads) return null
        for (name in libretroNames(game)) {
            for (url in libretroUrls(system, kind, name)) if (download(url, hit)) return hit
        }
        runCatching { miss.writeText("") ; miss.setLastModified(System.currentTimeMillis()) }
        return null
    }

    /** The last download problem, for diagnosing art that never shows up. */
    @Volatile var lastError: String? = null

    private fun download(url: String, to: File): Boolean = runCatching {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000; readTimeout = 10000; instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Lumen/3 (Android game launcher; +https://github.com/EmotionalLeaves/Splitziner)")
            setRequestProperty("Accept", "image/png,image/*")
        }
        if (c.responseCode != 200) { lastError = "HTTP ${c.responseCode} for $url"; return false }
        val tmp = File(to.parentFile, to.name + ".part")
        c.inputStream.use { i -> tmp.outputStream().use { i.copyTo(it) } }
        tmp.length() > 0 && tmp.renameTo(to)
    }.getOrElse { lastError = "${it.javaClass.simpleName}: ${it.message} for $url"; false }

    private fun decode(f: File, maxSize: Int): ImageBitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        var s = 1
        while (o.outWidth / (s * 2) >= maxSize && o.outHeight / (s * 2) >= maxSize) s *= 2
        BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })?.asImageBitmap()
    }.getOrNull()

    companion object {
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
        fun libretroNames(game: Game): List<String> {
            val exact = game.setName
            val noBrackets = exact.replace(Regex("""\s*\[[^\]]*]"""), "").trim()
            val firstGroup = Regex("""^(.*?\([^)]*\))""").find(noBrackets)?.groupValues?.get(1)?.trim()
            return listOfNotNull(exact, noBrackets, firstGroup).distinct()
        }
    }
}
