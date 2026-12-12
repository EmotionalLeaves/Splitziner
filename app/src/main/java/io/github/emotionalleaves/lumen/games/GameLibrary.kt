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
    val art = ArtStore(File(context.filesDir, "art"), { esdeMediaDirs() })
    private val coresCache = ConcurrentHashMap<String, Set<String>>()

    @Volatile var folders: List<RomFolder> = emptyList(); private set

    fun hasFileAccess(): Boolean = Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()

    /** Internal storage plus any SD card. */
    private fun storageRoots(): List<File> {
        val out = mutableListOf(Environment.getExternalStorageDirectory())
        File("/storage").listFiles()?.filter { it.isDirectory && it.name != "emulated" && it.name != "self" && it.canRead() }?.let { out += it }
        return out
    }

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
        val roots = scanner.candidateRoots(storageRoots(), esdeRomDirs())
        folders = scanner.folders(roots)
        return scanner.scan(folders)
    }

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
