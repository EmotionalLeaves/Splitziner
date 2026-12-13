package io.github.emotionalleaves.lumen.games

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import io.github.emotionalleaves.lumen.root.Root
import java.io.File

/**
 * PC games from GameNative (an open-source app that signs into Steam, Epic and GOG, downloads your PC games
 * and runs them on the device). Lumen reads GameNative's own library database with root and starts games
 * through GameNative's public "gamenative://run" link. Lumen never sees your Steam password.
 */
object PcGames {
    const val PKG = "app.gamenative"
    val PLATFORMS = mapOf("steam" to "Steam", "epic" to "Epic", "gog" to "GOG")
    private val SOURCE = mapOf("steam" to "STEAM", "epic" to "EPIC", "gog" to "GOG")

    fun isPc(game: Game) = game.path.startsWith("gamenative://")

    fun runUri(platform: String, id: String) = "gamenative://run?appid=$id&gamesource=${SOURCE.getValue(platform)}"

    /** Steam's portrait library art for a Steam game (cached by Lumen like any box art). */
    fun steamArtUrls(appId: String) = listOf(
        "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/library_600x900_2x.jpg",
        "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/library_600x900.jpg",
        "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/header.jpg",
    )

    data class Row(val platform: String, val id: String, val title: String, val installed: Boolean)

    /** Turns database rows into Lumen games: installed ones by name, the rest marked "Not installed". */
    fun toGames(rows: List<Row>): List<Game> = rows.filter { it.title.isNotBlank() && it.id.toIntOrNull() != null }
        .distinctBy { it.platform to it.id }
        .map { r -> Game(runUri(r.platform, r.id), r.platform, r.title, if (r.installed) null else "Not installed", r.id, 0L) }
        .sortedWith(compareBy<Game> { it.region != null }.thenBy { it.title.lowercase() })

    /** Slow (root, disk): call off the main thread. Empty when GameNative isn't installed or has no account yet. */
    fun read(context: Context): List<Game> {
        if (!Root.available()) return emptyList()
        val dir = File(context.cacheDir, "gamenative").apply { mkdirs() }
        val uid = context.applicationInfo.uid
        // A copy of the database (and its write-ahead log, which holds recent changes) Lumen can open.
        val ok = Root.run(
            "s=/data/data/$PKG/databases; [ -f \$s/pluvia.db ] || exit 3; " +
                "for f in pluvia.db pluvia.db-wal pluvia.db-shm; do rm -f '${dir.absolutePath}'/\$f; [ -f \$s/\$f ] && cp \$s/\$f '${dir.absolutePath}'/\$f; done; " +
                "chown -R $uid:$uid '${dir.absolutePath}'; chmod 600 '${dir.absolutePath}'/*; restorecon -R '${dir.absolutePath}' 2>/dev/null; true", 30,
        ).ok
        val db = File(dir, "pluvia.db")
        if (!ok || !db.isFile) return emptyList()
        val rows = mutableListOf<Row>()
        runCatching {
            SQLiteDatabase.openDatabase(db.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { d ->
                fun q(sql: String, f: (android.database.Cursor) -> Row) = runCatching { d.rawQuery(sql, null).use { c -> while (c.moveToNext()) rows += f(c) } }
                q("SELECT s.id, s.name, COALESCE(a.is_downloaded, 0) FROM steam_app s LEFT JOIN app_info a ON a.id = s.id WHERE s.type = 1") { c ->
                    Row("steam", c.getInt(0).toString(), c.getString(1) ?: "", c.getInt(2) == 1)
                }
                q("SELECT id, title, is_installed FROM epic_games") { c -> Row("epic", c.getInt(0).toString(), c.getString(1) ?: "", c.getInt(2) == 1) }
                q("SELECT id, title, is_installed FROM gog_games") { c -> Row("gog", c.getString(0) ?: "", c.getString(1) ?: "", c.getInt(2) == 1) }
            }
        }
        return toGames(rows)
    }

    /** Downloads and installs the newest GameNative from its GitHub releases (root). */
    fun install(context: Context, progress: (Int) -> Unit): Boolean {
        if (!Root.available()) return false
        val url = runCatching {
            val json = org.json.JSONObject(java.net.URL("https://api.github.com/repos/utkarshdalal/GameNative/releases/latest").readText())
            val assets = json.getJSONArray("assets")
            (0 until assets.length()).map { assets.getJSONObject(it) }
                .filter { it.getString("name").endsWith(".apk") }
                .sortedBy { a -> val n = a.getString("name").lowercase(); if (n.contains("arm64") || !n.contains("x86")) 0 else 1 }
                .firstOrNull()?.getString("browser_download_url")
        }.getOrNull() ?: return false
        val apk = File(context.cacheDir, "gamenative.apk")
        val got = runCatching {
            val c = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply { connectTimeout = 10000; readTimeout = 30000; instanceFollowRedirects = true }
            val total = c.contentLengthLong
            var done = 0L; var last = -1
            c.inputStream.use { i -> apk.outputStream().use { o ->
                val buf = ByteArray(256 * 1024)
                while (true) { val n = i.read(buf); if (n < 0) break; o.write(buf, 0, n); done += n
                    if (total > 0) { val p = (done * 100 / total).toInt(); if (p != last) { last = p; progress(p) } } }
            } }
            apk.length() > 0
        }.getOrDefault(false)
        val ok = got && Root.install(apk).ok
        apk.delete()
        return ok
    }
}
