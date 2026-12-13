package io.github.emotionalleaves.lumen.data

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import android.graphics.Canvas
import io.github.emotionalleaves.lumen.root.Root

data class CleanupItem(
    val pkg: String,
    val label: String,
    val icon: ImageBitmap?,
    val bytes: Long?,
    val lastUsed: Long?,
    val system: Boolean,
    val disabled: Boolean,
)

data class Storage(val free: Long, val total: Long)

/**
 * Finds apps worth removing: ones you can see on the home screen, oldest-used and biggest first.
 * Essential parts of Android, Retroid's own apps, emulators, frontends and Lumen are never offered.
 * Apps that came with the device are turned off (reversible), never deleted.
 */
class Cleanup(private val context: Context) {
    private val pm = context.packageManager

    fun storage(): Storage {
        val s = StatFs(context.filesDir.absolutePath)
        return Storage(s.availableBytes, s.totalBytes)
    }

    fun hasUsageAccess(): Boolean = runCatching {
        val ops = context.getSystemService(android.app.AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == android.app.AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    /** Slow: call off the main thread. */
    fun scan(): List<CleanupItem> {
        val launchable = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.toSet()
        val apps = installed().filter { a ->
            val enabled = a.enabled
            (a.packageName in launchable || !enabled) && !isProtected(a.packageName)
        }
        val usage = lastUsedMap()
        val stats = context.getSystemService(StorageStatsManager::class.java)
        return apps.map { a ->
            val bytes = runCatching {
                val st = stats.queryStatsForPackage(StorageManager.UUID_DEFAULT, a.packageName, Process.myUserHandle())
                st.appBytes + st.dataBytes + st.cacheBytes
            }.getOrNull()
            CleanupItem(
                pkg = a.packageName,
                label = runCatching { pm.getApplicationLabel(a).toString() }.getOrDefault(a.packageName),
                icon = runCatching { icon(pm.getApplicationIcon(a)) }.getOrNull(),
                bytes = bytes,
                lastUsed = usage[a.packageName],
                system = (a.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                disabled = !a.enabled,
            )
        }.sortedWith(compareBy<CleanupItem> { it.disabled }.thenBy { it.lastUsed ?: 0L }.thenByDescending { it.bytes ?: 0L })
    }

    private fun installed(): List<ApplicationInfo> =
        if (Build.VERSION.SDK_INT >= 33) pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong()))
        else @Suppress("DEPRECATION") pm.getInstalledApplications(PackageManager.MATCH_DISABLED_COMPONENTS)

    private fun lastUsedMap(): Map<String, Long> = runCatching {
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        usm.queryAndAggregateUsageStats(now - 365L * 24 * 3600 * 1000, now)
            .mapValues { it.value.lastTimeUsed }.filterValues { it > 0 }
    }.getOrDefault(emptyMap())

    private fun icon(d: android.graphics.drawable.Drawable): ImageBitmap {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 96, 96); d.draw(Canvas(b))
        return b.asImageBitmap()
    }

    /**
     * A hidden Magisk app gets a random package name (often labelled "Settings"): Magisk records which
     * package it is, so ask it (root), once, and never offer that app for removal.
     */
    private val hiddenRootManager: String? by lazy {
        if (!Root.available()) null
        else Root.run("magisk --sqlite \"SELECT value FROM strings WHERE key='requester'\" 2>/dev/null").out
            .substringAfter("value=", "").trim().takeIf { it.isNotEmpty() && it.contains('.') }
    }

    fun isProtected(pkg: String): Boolean {
        if (pkg == context.packageName) return true
        if (pkg == hiddenRootManager) return true
        if (PROTECTED_PREFIXES.any { pkg == it || pkg.startsWith("$it.") }) return true
        val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault("")
        if (Classifier.classify(pkg, label, false, -1).let { it == Kind.Frontend || it == Kind.Emulator }) return true
        // The keyboard in use is needed to type anything.
        val ime = android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        return ime.startsWith("$pkg/")
    }

    // ---- Actions (root) -----------------------------------------------------------------------------

    fun clearCaches(): Boolean = Root.run("pm trim-caches 9999G", 120).ok
    fun uninstall(pkg: String) = Root.run("pm uninstall $pkg", 120)
    fun turnOff(pkg: String) = Root.run("pm disable-user --user 0 $pkg")
    fun turnOn(pkg: String) = Root.run("pm enable $pkg")

    companion object {
        /** Never offered for removal: Android itself, Google's core services, Retroid's system apps and shared components. */
        val PROTECTED_PREFIXES = listOf(
            "android", "com.android.systemui", "com.android.settings", "com.android.phone", "com.android.shell",
            "com.android.providers", "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.documentsui",
            "com.google.android.documentsui", "com.android.externalstorage", "com.android.vending", "com.google.android.gms",
            "com.google.android.gsf", "com.google.android.webview", "com.android.webview", "com.android.bluetooth",
            "com.android.nfc", "com.android.inputmethod", "com.android.server", "com.android.networkstack",
            "com.android.wifi", "com.android.se", "com.qualcomm", "com.qti", "vendor", "com.retroid", "com.topjohnwu.magisk",
            "me.weishu.kernelsu", "io.github.huskydg.magisk", "com.rifsxd.ksunext", "me.bmax.apatch", "io.github.vvb2060.magisk", "com.android.intentresolver", "com.android.launcher3",
            "com.android.traceur", "com.android.emergency", "com.google.android.ext", "com.android.certinstaller",
        )
    }
}
