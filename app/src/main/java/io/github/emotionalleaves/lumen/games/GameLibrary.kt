package io.github.emotionalleaves.lumen.games

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import io.github.emotionalleaves.lumen.root.Root
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Everything Lumen knows about the games on this device, found with no setup. */
class GameLibrary(private val context: Context) {
    val platforms: Platforms = Platforms(context.assets.open("platforms.json").bufferedReader().readText())
    private val scanner = GameScanner(platforms)
    val art = ArtStore(File(context.filesDir, "art"), { esdeMediaDirs() }).apply {
        thumbnailRoots = { storageRoots().flatMap { listOf(File(it, "RetroArch/thumbnails"), File(it, "retroarch/thumbnails")) }.filter { it.isDirectory } + raThumbMirror() }
        online = { this@GameLibrary.online() }
        // The libretro library's picture names ship inside Lumen, so matching needs no lookups.
        bundledIndexFile = { context.assets.open("art-index.dat") }
    }

    /** RetroArch's own thumbnails folder sits in its hidden Android/data; with root, Lumen keeps a readable copy. */
    private fun raThumbMirror(): List<File> = File(context.filesDir, "ra-thumbnails").takeIf { it.isDirectory }?.let { listOf(it) } ?: emptyList()

    /** With root: copies RetroArch's downloaded thumbnails where Lumen can read them (offline box art). */
    fun mirrorRetroArchThumbnails() {
        if (!Root.available()) return
        val dst = File(context.filesDir, "ra-thumbnails").apply { mkdirs() }
        val uid = context.applicationInfo.uid
        Root.run("for p in com.retroarch.aarch64 com.retroarch; do s=/data/media/0/Android/data/\$p/files/thumbnails; [ -d \$s ] && cp -rn \$s/. '${dst.absolutePath}'/ 2>/dev/null; done; " +
            "chown -R $uid:$uid '${dst.absolutePath}'; restorecon -R '${dst.absolutePath}' 2>/dev/null; true", 120)
    }
    private val coresCache = ConcurrentHashMap<String, Set<String>>()

    @Volatile var folders: List<RomFolder> = emptyList(); private set
    /** Games found outside any system folder (in Download, say), for Game files to sort. */
    @Volatile var loose: List<Game> = emptyList(); private set

    fun hasFileAccess(): Boolean = Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()

    /** Internal storage plus any SD card or USB drive. */
    fun storageRoots(): List<File> {
        val out = mutableListOf(Environment.getExternalStorageDirectory())
        if (Build.VERSION.SDK_INT >= 30) runCatching {
            context.getSystemService(android.os.storage.StorageManager::class.java).storageVolumes.mapNotNull { it.directory }.forEach { out += it }
        }
        File("/storage").listFiles()?.filter { it.isDirectory && it.name != "emulated" && it.name != "self" && it.canRead() }?.let { out += it }
        return out.distinctBy { it.absolutePath }
    }

    /** Folders the person added by hand in Settings (they're also searched like everything else). */
    var extraRoots: List<String> = emptyList()

    /** Where the last search looked, for Settings to show when nothing is found. */
    @Volatile var searched: List<String> = emptyList(); private set

    private fun esdeBases(): List<File> = storageRoots().map { File(it, "ES-DE") }.filter { it.isDirectory }

    private fun esdeMediaDirs(): List<File> = esdeBases().map { base ->
        val custom = runCatching { File(base, "settings/es_settings.xml").readText() }.getOrNull()
            ?.let { Regex("""name="MediaDirectory"\s+value="([^"]+)"""").find(it)?.groupValues?.get(1) }
        File(custom?.takeIf { it.isNotBlank() } ?: File(base, "downloaded_media").path)
    }.filter { it.isDirectory }

    /** ES-DE remembers where the ROMs are; use that too if it's set. */
    private fun esdeRomDirs(): List<String> = esdeBases().mapNotNull { base ->
        runCatching { File(base, "settings/es_settings.xml").readText() }.getOrNull()
            ?.let { Regex("""name="ROMDirectory"\s+value="([^"]+)"""").find(it)?.groupValues?.get(1) }
            ?.takeIf { it.isNotBlank() }
    }

    /** Slow: call off the main thread. */
    fun scan(): List<Game> {
        if (!hasFileAccess()) return emptyList()
        val vols = storageRoots()
        searched = (vols + extraRoots.map { File(it) }).map { it.absolutePath }
        // The usual places first (fast), then a search of everything for ROMs kept anywhere else.
        val roots = scanner.candidateRoots(vols, esdeRomDirs() + extraRoots)
        val named = scanner.folders(roots)
        val picked = extraRoots.map { File(it) }.mapNotNull { d -> platforms.forFolder(d.name)?.let { RomFolder(d, it) } }
        val (deep, loose) = scanner.discover(vols + extraRoots.map { File(it) })
        folders = (named + picked + deep).distinctBy { runCatching { it.dir.canonicalPath }.getOrDefault(it.dir.absolutePath).lowercase() }
        val inFolders = scanner.scan(folders)
        val known = inFolders.map { it.path.lowercase() }.toHashSet()
        this.loose = loose.filter { it.path.lowercase() !in known }
        return (inFolders + loose.filter { it.path.lowercase() !in known }).distinctBy { it.path.lowercase() }.sortedBy { it.title.lowercase() }
    }

    /** The last scan's library check: files skipped per system (by type) and unrecognized game folders. */
    val skippedFiles get() = scanner.skipped
    val unknownFolders get() = scanner.unknownFolders

    fun installedPackages(): Set<String> = runCatching {
        if (Build.VERSION.SDK_INT >= 33) context.packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        else @Suppress("DEPRECATION") context.packageManager.getInstalledApplications(0)
    }.getOrDefault(emptyList()).map { it.packageName }.toSet()

    fun cores(pkg: String): Set<String>? {
        coresCache[pkg]?.let { return it }
        if (!Root.available()) return null
        return Root.retroArchCores(pkg)?.also { coresCache[pkg] = it }
    }

    fun forgetCores() = coresCache.clear()

    /**
     * Downloads a RetroArch core from libretro's build server and installs it into RetroArch (root), so a
     * game for a system you haven't set up yet still just starts.
     */
    /** Cores that ship inside Lumen (arm64), so they install with no internet. */
    val bundledCores: Set<String> by lazy {
        runCatching { context.assets.list("cores")?.map { it.removeSuffix("_libretro_android.so.zip") }?.toSet() }.getOrNull() ?: emptySet()
    }

    private fun unzipSo(input: java.io.InputStream, to: File): Boolean = runCatching {
        java.util.zip.ZipInputStream(input).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                if (e.name.endsWith(".so")) { to.outputStream().use { zip.copyTo(it) }; break }
                e = zip.nextEntry
            }
        }
        to.length() > 0
    }.getOrDefault(false)

    private fun online(): Boolean = runCatching {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }.getOrDefault(false)

    fun installCore(pkg: String, core: String): Boolean {
        if (!Root.available()) return false
        // RetroArch 32 is 32-bit ARM, RetroArch 64 is 64-bit ARM; the all-in-one "com.retroarch" runs as
        // whatever the device is (x86_64 on the CI emulator).
        val abi = when {
            pkg.endsWith("ra32") -> "armeabi-v7a"
            pkg == "com.retroarch" -> android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
            else -> "arm64-v8a"
        }
        val name = "${core}_libretro_android.so"
        val dir = File(context.cacheDir, "cores").apply { mkdirs() }
        val so = File(dir, name)
        // The copy inside Lumen first (works offline); the internet only for cores Lumen doesn't carry.
        val ok = (abi == "arm64-v8a" && core in bundledCores && runCatching { unzipSo(context.assets.open("cores/$name.zip"), so) }.getOrDefault(false)) ||
            (online() && runCatching {
                val c = (java.net.URL("https://buildbot.libretro.com/nightly/android/latest/$abi/$name.zip").openConnection() as java.net.HttpURLConnection)
                    .apply { connectTimeout = 5000; readTimeout = 20000 }
                c.responseCode == 200 && unzipSo(c.inputStream, so)
            }.getOrDefault(false))
        if (!ok) return false
        val dest = "/data/data/$pkg/cores"
        val r = Root.run(
            "mkdir -p $dest && cp '${so.absolutePath}' $dest/$name && u=\$(stat -c %u /data/data/$pkg) && " +
                "chown \$u:\$u $dest $dest/$name && chmod 755 $dest && chmod 644 $dest/$name && " +
                // RetroArch's own SELinux label (with its private categories), so it's allowed to load the core.
                "c=\$(stat -c %C /data/data/$pkg) && chcon -R \"\$c\" $dest; " +
                // RetroArch only notices new cores once its core cache is rebuilt.
                "rm -f /data/data/$pkg/info/core_info.cache; true",
            60,
        )
        // Also where RetroArch's own settings say its cores are (its "Load Core" list reads that folder),
        // and a copy in Download/RetroArch cores for RetroArch's "Install or Restore a Core".
        Root.run(
            "cfg=/data/media/0/Android/data/$pkg/files/retroarch.cfg; " +
                "d=\$(grep -m1 '^libretro_directory' \$cfg 2>/dev/null | sed 's/^[^\"]*\"//; s/\".*//'); " +
                "case \"\$d\" in ''|default|:*|$dest|$dest/) ;; *) d=\$(echo \"\$d\" | sed 's#^/storage/emulated/0/#/data/media/0/#; s#^/data/user/0/#/data/data/#'); " +
                "mkdir -p \"\$d\" && cp '${so.absolutePath}' \"\$d/$name\" && u=\$(stat -c %u /data/data/$pkg) && chown \$u:\$u \"\$d/$name\" && chmod 644 \"\$d/$name\"; restorecon \"\$d/$name\" 2>/dev/null ;; esac; " +
                "mkdir -p '/data/media/0/Download/RetroArch cores' && cp '${so.absolutePath}' '/data/media/0/Download/RetroArch cores/$name' && chmod 666 '/data/media/0/Download/RetroArch cores/$name'; true",
            60,
        )
        so.delete()
        coresCache.remove(pkg)
        return r.ok
    }

    fun requestsAllFiles(pkg: String): Boolean = runCatching {
        val info = if (Build.VERSION.SDK_INT >= 33) context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        else @Suppress("DEPRECATION") context.packageManager.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
        info.requestedPermissions?.contains("android.permission.MANAGE_EXTERNAL_STORAGE") == true
    }.getOrDefault(false)

    /** Downloads box art for games ahead of time so the library fills in on its own. */
    fun prefetchBoxArt(games: List<Game>, onEach: () -> Unit) {
        for (g in games) {
            if (Thread.currentThread().isInterrupted) return
            art.load(g, platforms[g.platform], ArtKind.Box, 320)?.let { onEach() }
        }
    }
}
