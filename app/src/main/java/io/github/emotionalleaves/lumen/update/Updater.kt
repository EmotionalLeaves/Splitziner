package io.github.emotionalleaves.lumen.update

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val version: String, val notes: String, val apkUrl: String, val pageUrl: String, val localApk: String? = null)

/** Checks this repo's latest GitHub release. Fails quietly: no network just means no banner. */
class Updater(private val repo: String, private val current: String) {
    /** Files to look through for a newer Lumen APK copied onto the device (for use with no internet). */
    var localFiles: () -> List<File> = { emptyList() }

    /** The newest of: the latest GitHub release, and any newer Lumen-X.Y.Z.apk already on the device. */
    fun check(): UpdateInfo? {
        val online = checkOnline()
        val local = newestLocal(localFiles(), current)?.let { (v, f) ->
            UpdateInfo(v, "Found on this device: ${f.name}", "", "", f.absolutePath)
        }
        return listOfNotNull(online, local).maxWithOrNull { a, b -> if (isNewer(a.version, b.version)) 1 else if (isNewer(b.version, a.version)) -1 else if (a.localApk != null) 1 else -1 }
    }

    private fun checkOnline(): UpdateInfo? = runCatching {
        val conn = (URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000; readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        if (conn.responseCode != 200) return null
        val json = JSONObject(conn.inputStream.bufferedReader().readText())
        val tag = json.getString("tag_name").removePrefix("v")
        if (!isNewer(tag, current)) return null
        val assets = json.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.getString("name").endsWith(".apk") && it.getString("name").startsWith("Lumen") }
            ?: return null
        UpdateInfo(
            version = tag,
            notes = summary(json.optString("body")),
            apkUrl = apk.getString("browser_download_url"),
            pageUrl = json.getString("html_url"),
        )
    }.getOrNull()

    fun download(info: UpdateInfo, into: File): File? = runCatching {
        var url = URL(info.apkUrl)
        var conn: HttpURLConnection
        var hops = 0
        while (true) {
            conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false; connectTimeout = 10000; readTimeout = 30000
            }
            if (conn.responseCode in 300..399 && hops++ < 5) { url = URL(url, conn.getHeaderField("Location")); continue }
            break
        }
        if (conn.responseCode != 200) return null
        val out = File(into, "update.apk")
        conn.inputStream.use { input -> out.outputStream().use { input.copyTo(it) } }
        out
    }.getOrNull()

    companion object {
        /** The newest "Lumen-X.Y.Z.apk" (any capitalisation, "(1)" copies too) that's newer than [current]. */
        fun newestLocal(files: List<File>, current: String): Pair<String, File>? = files.mapNotNull { f ->
            Regex("""(?i)^lumen-(\d+\.\d+\.\d+)(?:\s*\(\d+\))?\.apk$""").find(f.name)?.groupValues?.get(1)?.takeIf { f.isFile && f.length() > 0 }?.let { it to f }
        }.filter { isNewer(it.first, current) }.maxWithOrNull { a, b -> if (isNewer(a.first, b.first)) 1 else if (isNewer(b.first, a.first)) -1 else 0 }

        fun isNewer(candidate: String, current: String): Boolean {
            val a = candidate.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
            val b = current.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }

        /**
         * The changelog's points for every version newer than [since] up to [current], newest first.
         * Each item is (version, line). Blank [since] means everything up to [current].
         */
        fun whatsNew(changelog: String, since: String, current: String, max: Int = 10): List<Pair<String, String>> {
            val out = ArrayList<Pair<String, String>>()
            var version: String? = null
            for (raw in changelog.lines()) {
                val line = raw.trimEnd()
                Regex("""^## v(\d+\.\d+\.\d+)""").find(line)?.let { version = it.groupValues[1]; return@let }
                val v = version ?: continue
                if (line.startsWith("## ")) continue
                val inRange = !isNewer(v, current) && (since.isBlank() || isNewer(v, since))
                if (inRange && line.trimStart().startsWith("- ")) out += v to line.trimStart().removePrefix("- ").replace("**", "")
            }
            return out.take(max)
        }

        /** First meaningful line of the release notes, without markdown symbols. */
        fun summary(body: String): String = body.lines()
            .map { it.trim() }
            .filterNot { it.startsWith("#") }
            .map { it.trimStart('-', '*', ' ') }
            .firstOrNull { it.isNotBlank() && !it.startsWith("Install") }
            ?.take(120) ?: ""
    }
}
