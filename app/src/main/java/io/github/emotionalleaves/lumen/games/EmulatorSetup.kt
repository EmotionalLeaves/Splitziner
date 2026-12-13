package io.github.emotionalleaves.lumen.games

import android.content.Context
import android.net.ConnectivityManager
import io.github.emotionalleaves.lumen.root.Root
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sets emulators up so games just play: installs RetroArch from libretro's official server, writes
 * console-style RetroArch settings, and installs the cores for every system that has games. Root only.
 */
class EmulatorSetup(private val context: Context, private val library: GameLibrary) {
    companion object {
        const val RA = "com.retroarch.aarch64"
        private const val STABLE = "https://buildbot.libretro.com/stable/"

        /** Highest version in the buildbot's listing ("1.21.0" beats "1.9.9"). */
        fun newestVersion(listing: String): String? = Regex("""href="/stable/(\d+)\.(\d+)\.(\d+)/"""").findAll(listing)
            .map { m -> m.groupValues.drop(1).map { it.toInt() } }
            .maxWithOrNull(compareBy<List<Int>>({ it[0] }, { it[1] }, { it[2] }))?.joinToString(".")

        /** RetroArch settings Lumen starts from. Only written once; anything changed later in RetroArch is kept. */
        val DEFAULTS = linkedMapOf(
            "video_fullscreen" to "true",
            "input_autodetect_enable" to "true",
            "input_menu_toggle_gamepad_combo" to "4", // Start + Select opens RetroArch's menu
            "savestate_auto_save" to "true", // leaving a game saves where you were...
            "savestate_auto_load" to "true", // ...and starting it again picks up there
            "config_save_on_exit" to "true",
            "pause_nonactive" to "true",
            "notification_show_autoconfig" to "false",
            "network_cmd_enable" to "true", // lets Lumen's in-game menu save, load and fast-forward
            "network_cmd_port" to "55355",
        )

        /** Settings earlier versions preset that can hang RetroArch on some devices; removed if Lumen put them there. */
        val RETIRED = listOf("video_driver = \"vulkan\"", "audio_latency = \"64\"", "menu_driver = \"ozone\"", "system_directory = \"${Bios.SYSTEM_DIR}\"")

        fun configText(existing: String?): String {
            val lines = existing?.lines()?.filter { it.isNotBlank() && it.trim() !in RETIRED }?.toMutableList() ?: mutableListOf()
            val have = lines.mapNotNull { it.substringBefore('=').trim().takeIf { k -> k.isNotEmpty() } }.toSet()
            DEFAULTS.forEach { (k, v) -> if (k !in have) lines += "$k = \"$v\"" }
            return lines.joinToString("\n") + "\n"
        }
    }


    fun onWifi(): Boolean = runCatching { !context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered }.getOrDefault(false)

    /** RetroArch's own settings file, the one every frontend (and RetroArch itself) uses. */
    fun raConfigPath(pkg: String = RA) = "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg"

    /**
     * Adds Lumen's settings to RetroArch's own settings file (root), keeping everything already there.
     * Only once RetroArch has created that file on its first run.
     */
    fun writeConfig(pkg: String = RA): Boolean {
        if (!Root.available()) return false
        val path = raConfigPath(pkg)
        val existing = Root.run("cat '$path'").takeIf { it.ok }?.out ?: return false
        if (DEFAULTS.keys.all { existing.contains(it) } && RETIRED.none { existing.contains(it) }) return true
        val tmp = File(context.cacheDir, "retroarch.cfg").apply { writeText(configText(existing)) }
        val ok = Root.run("cat '${tmp.absolutePath}' > '$path'").ok
        tmp.delete()
        return ok
    }

    /** Where RetroArch looks for BIOS files: its own setting if set, otherwise its default folder. */
    fun raSystemDir(pkg: String = RA): String {
        val cfg = Root.run("cat '${raConfigPath(pkg)}' 2>/dev/null").out
        val set = Regex("""(?m)^system_directory\s*=\s*"([^"]*)"""").find(cfg)?.groupValues?.get(1)
        return set?.takeIf { it.isNotBlank() && it != "default" && !it.startsWith(":") } ?: "/storage/emulated/0/Android/data/$pkg/files/system"
    }

    /** Copies everything in Lumen's BIOS folder into RetroArch's own BIOS folder (root). */
    fun mirrorBios(pkg: String = RA): Boolean {
        val src = Bios.SYSTEM_DIR
        val dst = raSystemDir(pkg)
        return Root.run("[ -d '$src' ] || exit 0; mkdir -p '$dst' && cp -rn '$src'/. '$dst'/ 2>/dev/null; true").ok
    }

    /**
     * RetroArch unpacks its own files the first time its menu opens. Started straight into a game before
     * that, it can hang ("isn't responding"). This checks for those files and, if missing, opens RetroArch's
     * menu briefly in the background, waits for it to finish, then closes it again.
     */
    fun retroArchReady(pkg: String = RA): Boolean =
        Root.run("ls -d /data/data/$pkg/assets /storage/emulated/0/Android/data/$pkg/files/assets /storage/emulated/0/Android/data/$pkg/files/retroarch.cfg /data/data/$pkg/retroarch.cfg 2>/dev/null | head -1").out.isNotBlank()

    fun warmUpRetroArch(pkg: String = RA, status: (String) -> Unit = {}): Boolean {
        if (!Root.available()) return false
        if (retroArchReady(pkg)) return true
        status("Preparing RetroArch for its first run…")
        Root.run("am start -n $pkg/com.retroarch.browser.mainmenu.MainMenuActivity >/dev/null 2>&1")
        var ok = false
        for (i in 0 until 45) { Thread.sleep(1000); if (retroArchReady(pkg)) { ok = true; break } }
        Thread.sleep(2500) // let it finish writing
        Root.forceStop(pkg)
        Root.run("am start -n ${context.packageName}/.MainActivity >/dev/null 2>&1")
        return ok
    }

    /** Downloads and silently installs the newest stable RetroArch. Calls [progress] with 0..100. */
    fun installRetroArch(progress: (Int) -> Unit): Boolean {
        if (!Root.available()) return false
        val version = runCatching { newestVersion(URL(STABLE).readText()) }.getOrNull() ?: "1.21.0"
        val urls = listOf("${STABLE}$version/android/RetroArch_aarch64.apk", "https://buildbot.libretro.com/nightly/android/RetroArch_aarch64.apk")
        val apk = File(context.cacheDir, "RetroArch.apk")
        for (u in urls) {
            if (download(u, apk, progress)) {
                val ok = Root.install(apk).ok
                apk.delete()
                if (ok) { Root.grantAllFiles(RA); return true }
            }
        }
        return false
    }

    private fun download(url: String, to: File, progress: (Int) -> Unit): Boolean = runCatching {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 10000; readTimeout = 30000 }
        if (c.responseCode != 200) return false
        val total = c.contentLengthLong
        var done = 0L; var last = -1
        c.inputStream.use { input ->
            to.outputStream().use { out ->
                val buf = ByteArray(256 * 1024)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n); done += n
                    if (total > 0) { val p = (done * 100 / total).toInt(); if (p != last) { last = p; progress(p) } }
                }
            }
        }
        total <= 0 || done == total
    }.getOrDefault(false)

    /**
     * Everything needed for the games found: RetroArch if any system has no emulator yet, Lumen's RetroArch
     * settings, and each system's core. Returns a short summary for the person.
     */
    fun setUp(games: List<Game>, preferred: Map<String, String>, status: (String) -> Unit): String {
        if (!Root.available()) return "Setting up emulators needs root"
        val systems = games.map { it.platform }.distinct()
        var installed = library.installedPackages()
        val uncovered = systems.filter { id ->
            val p = library.platforms[id] ?: return@filter false
            p.players.none { it.pkg in installed }
        }
        val raCan = uncovered.any { id -> library.platforms[id]?.players?.any { it.pkg == RA } == true }
        if (raCan && RA !in installed) {
            status("Downloading RetroArch… 0%")
            if (!installRetroArch { status("Downloading RetroArch… $it%") }) return "Couldn't install RetroArch. Try again on Wi-Fi."
            installed = library.installedPackages()
        }
        if (RA in installed) { Root.grantAllFiles(RA); warmUpRetroArch(RA, status); writeConfig() }
        // BIOS files anywhere on the device go where RetroArch will find them.
        status("Looking for BIOS files…")
        val biosAdded = runCatching { Bios.findAndInstall(Bios.check(Bios.forSystems(systems.toSet())).filter { it.found == null }.map { it.req }, library.storageRoots(), true) }.getOrDefault(0)
        if (RA in installed) mirrorBios(RA)
        var cores = 0
        for (id in systems) {
            val p = library.platforms[id] ?: continue
            val sample = games.first { it.platform == id }
            val player = GameLauncher.choose(p, sample.fileName, installed, preferred[id]) { library.cores(it) } ?: continue
            val core = player.core ?: continue
            if (!player.isRetroArch) continue
            val have = library.cores(player.pkg)
            if (have != null && "${core}_libretro_android.so" in have) continue
            status("Getting the ${p.shortName} core…")
            if (library.installCore(player.pkg, core)) cores++
        }
        val left = systems.filter { id -> library.platforms[id]?.let { p -> GameLauncher.options(p, "x", installed).isEmpty() && p.players.none { it.pkg in installed } } == true }
        return buildString {
            append("Emulators are ready")
            if (cores > 0) append(" ($cores cores added)")
            if (biosAdded > 0) append(", $biosAdded BIOS files put in place")
            if (left.isNotEmpty()) append(". Still no emulator for ${left.joinToString { library.platforms[it]?.shortName ?: it }}")
        }
    }
}
