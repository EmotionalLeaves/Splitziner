package io.github.emotionalleaves.lumen.data

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.emotionalleaves.lumen.root.Root
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** A game ES-DE has launched, with its box art if ES-DE scraped some. */
data class EsGame(
    val system: String,
    val name: String,
    val romFile: String,
    val lastPlayed: Long,
    val playCount: Int,
    val cover: ImageBitmap? = null,
)

/**
 * Reads ES-DE's own files (gamelists and scraped media) to show recently played games.
 * Reads directly when Lumen has all-files access, otherwise through root. Never writes anything.
 */
class EsDe(private val context: Context) {

    private val candidates = listOf("/storage/emulated/0/ES-DE", "/sdcard/ES-DE")

    fun canReadDirectly(): Boolean = Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()

    /** Slow: call off the main thread. Returns the most recently played games, newest first. */
    fun recent(limit: Int = 8, useRoot: Boolean): List<EsGame> {
        val direct = canReadDirectly()
        if (!direct && !useRoot) return emptyList()
        val base = findBase(direct, useRoot) ?: return emptyList()
        val lists = if (direct) readDirect(base) else readViaRoot(base)
        val games = lists.flatMap { (system, xml) -> parseGamelist(system, xml) }
            .filter { it.lastPlayed > 0 }
            .sortedByDescending { it.lastPlayed }
            .take(limit)
        val mediaBase = mediaDir(base, direct)
        return games.map { it.copy(cover = loadCover(mediaBase, it, direct)) }
    }

    private fun findBase(direct: Boolean, useRoot: Boolean): String? {
        val extra = File("/storage").listFiles()?.map { "${it.absolutePath}/ES-DE" } ?: emptyList()
        val all = candidates + extra
        return if (direct) all.firstOrNull { File(it, "gamelists").isDirectory }
        else all.firstOrNull { Root.run("[ -d '$it/gamelists' ]").ok }
    }

    /** ES-DE lets people move the media folder; respect that setting if it's there. */
    private fun mediaDir(base: String, direct: Boolean): String {
        val settings = if (direct) runCatching { File(base, "settings/es_settings.xml").readText() }.getOrNull()
        else Root.run("cat '$base/settings/es_settings.xml'").takeIf { it.ok }?.out
        val custom = settings?.let { Regex("""name="MediaDirectory"\s+value="([^"]+)"""").find(it)?.groupValues?.get(1) }
        return custom?.takeIf { it.isNotBlank() }?.trimEnd('/') ?: "$base/downloaded_media"
    }

    private fun readDirect(base: String): List<Pair<String, String>> =
        File(base, "gamelists").listFiles()?.mapNotNull { dir ->
            val f = File(dir, "gamelist.xml")
            if (f.isFile) dir.name to runCatching { f.readText() }.getOrDefault("") else null
        } ?: emptyList()

    private fun readViaRoot(base: String): List<Pair<String, String>> {
        val out = Root.run("for f in '$base'/gamelists/*/gamelist.xml; do echo \"@@LUMEN@@\$f\"; grep -E '<game|</game>|<path>|<name>|<lastplayed>|<playcount>' \"\$f\"; done", 30)
        if (!out.ok) return emptyList()
        return out.out.split("@@LUMEN@@").filter { it.isNotBlank() }.map { chunk ->
            val path = chunk.substringBefore('\n')
            path.substringBeforeLast("/gamelist.xml").substringAfterLast('/') to chunk.substringAfter('\n')
        }
    }

    private fun loadCover(media: String, g: EsGame, direct: Boolean): ImageBitmap? {
        val stem = g.romFile.substringAfterLast('/').substringBeforeLast('.')
        val names = listOf("covers", "miximages", "screenshots", "titlescreens").flatMap { type ->
            listOf("png", "jpg").map { "$media/${g.system}/$type/$stem.$it" }
        }
        val cacheDir = File(context.cacheDir, "esde").apply { mkdirs() }
        for (path in names) {
            val bytesFile = if (direct) File(path).takeIf { it.isFile } else {
                // Lumen creates the file so it keeps Lumen's own permissions; root only fills it in.
                val dest = File(cacheDir, "${path.hashCode()}.img")
                if (!dest.exists() || dest.length() == 0L) {
                    dest.writeBytes(ByteArray(0))
                    if (!Root.run("[ -f '$path' ] && cat '$path' > '${dest.absolutePath}'").ok) { dest.delete(); null } else dest
                } else dest
            }
            if (bytesFile != null && bytesFile.length() > 0) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(bytesFile.absolutePath, opts)
                opts.inSampleSize = sample(opts.outWidth, opts.outHeight, 420)
                opts.inJustDecodeBounds = false
                BitmapFactory.decodeFile(bytesFile.absolutePath, opts)?.let { return it.asImageBitmap() }
            }
        }
        return null
    }

    companion object {
        private fun sample(w: Int, h: Int, target: Int): Int {
            var s = 1
            while (w / (s * 2) >= target && h / (s * 2) >= target) s *= 2
            return s
        }

        private val gameRe = Regex("""<game[\s>].*?</game>""", RegexOption.DOT_MATCHES_ALL)
        private fun tag(block: String, name: String) =
            Regex("""<$name>(.*?)</$name>""", RegexOption.DOT_MATCHES_ALL).find(block)?.groupValues?.get(1)?.trim()

        fun parseGamelist(system: String, xml: String): List<EsGame> = gameRe.findAll(xml).mapNotNull { m ->
            val b = m.value
            val path = tag(b, "path") ?: return@mapNotNull null
            val stem = path.substringAfterLast('/').substringBeforeLast('.')
            EsGame(
                system = system,
                name = unescape(tag(b, "name") ?: stem),
                romFile = path,
                lastPlayed = parseTime(tag(b, "lastplayed")),
                playCount = tag(b, "playcount")?.toIntOrNull() ?: 0,
            )
        }.toList()

        fun parseTime(s: String?): Long {
            if (s.isNullOrBlank() || s.startsWith("0")) return 0
            return runCatching {
                SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US).apply { timeZone = TimeZone.getDefault() }.parse(s)!!.time
            }.getOrDefault(0)
        }

        private fun unescape(s: String) = s.replace("&amp;", "&").replace("&apos;", "'").replace("&quot;", "\"")
            .replace("&lt;", "<").replace("&gt;", ">")

        /** ES-DE's short system folder names, spelled out for people. */
        fun systemName(id: String): String = when (id) {
            "psx" -> "PlayStation"; "ps2" -> "PlayStation 2"; "psp" -> "PSP"; "psvita" -> "PS Vita"
            "gc" -> "GameCube"; "wii" -> "Wii"; "wiiu" -> "Wii U"; "switch" -> "Switch"; "n3ds" -> "3DS"
            "nds" -> "DS"; "gba" -> "Game Boy Advance"; "gbc" -> "Game Boy Color"; "gb" -> "Game Boy"
            "n64" -> "Nintendo 64"; "snes" -> "SNES"; "nes" -> "NES"; "genesis", "megadrive" -> "Genesis"
            "dreamcast" -> "Dreamcast"; "saturn" -> "Saturn"; "arcade", "mame", "fbneo" -> "Arcade"
            "pcengine" -> "PC Engine"; "mastersystem" -> "Master System"; "gamegear" -> "Game Gear"
            "android", "androidapps", "androidgames" -> "Android"; "ps3" -> "PlayStation 3"
            else -> id.uppercase()
        }
    }
}
