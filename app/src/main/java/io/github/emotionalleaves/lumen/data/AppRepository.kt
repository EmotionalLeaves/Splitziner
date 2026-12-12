package io.github.emotionalleaves.lumen.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

/** Reads the installed launchable apps, their icons and a tint color for each. */
class AppRepository(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    private val iconCache = ConcurrentHashMap<String, Pair<androidx.compose.ui.graphics.ImageBitmap?, Int>>()

    /** Slow (icons): call off the main thread. */
    fun load(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") pm.queryIntentActivities(intent, 0)
        }
        return infos
            .filter { it.activityInfo.packageName != context.packageName }
            .map { ri ->
                val ai = ri.activityInfo
                val app = ai.applicationInfo
                val label = ri.loadLabel(pm).toString().ifBlank { ai.packageName }
                @Suppress("DEPRECATION")
                val isGame = app.category == ApplicationInfo.CATEGORY_GAME ||
                    (app.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                val key = "${ai.packageName}/${ai.name}"
                val (icon, tint) = iconCache.getOrPut(key) {
                    runCatching {
                        val bmp = drawableToBitmap(ri.loadIcon(pm), 192)
                        bmp.asImageBitmap() to pickTint(bmp)
                    }.getOrElse { null to DEFAULT_TINT }
                }
                AppEntry(
                    pkg = ai.packageName,
                    activity = ai.name,
                    label = label,
                    kind = Classifier.classify(ai.packageName, label, isGame, app.category),
                    icon = icon,
                    tint = tint,
                )
            }
            .distinctBy { it.key }
            .sortedBy { it.label.lowercase() }
    }

    fun forget(pkg: String) {
        iconCache.keys.removeAll { it.startsWith("$pkg/") }
    }

    fun launchIntent(app: AppEntry): Intent =
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.pkg, app.activity))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    private fun drawableToBitmap(d: android.graphics.drawable.Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, size, size)
        d.draw(c)
        return bmp
    }

    companion object {
        const val DEFAULT_TINT = 0xFF1E3C8C.toInt()

        /**
         * Picks the icon's most prominent saturated color, then settles it into a range that works
         * as a dark background tint (never neon, never mud).
         */
        fun pickTint(bmp: Bitmap): Int {
            val small = Bitmap.createScaledBitmap(bmp, 16, 16, true)
            val pixels = IntArray(256)
            small.getPixels(pixels, 0, 16, 0, 0, 16, 16)
            return TintPicker.pick(pixels) ?: DEFAULT_TINT
        }
    }
}

/** Pure color math, kept apart from Android so it can be unit-tested. */
object TintPicker {
    fun pick(argb: IntArray): Int? {
        val weight = DoubleArray(12)
        val sumR = DoubleArray(12); val sumG = DoubleArray(12); val sumB = DoubleArray(12)
        for (p in argb) {
            val a = (p ushr 24) and 0xFF
            if (a < 200) continue
            val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
            val hsv = rgbToHsv(r, g, b)
            val score = hsv[1] * hsv[2]
            if (score < 0.08) continue
            val bucket = ((hsv[0] / 30.0).toInt()).coerceIn(0, 11)
            weight[bucket] += score
            sumR[bucket] += r * score; sumG[bucket] += g * score; sumB[bucket] += b * score
        }
        val best = weight.indices.maxByOrNull { weight[it] } ?: return null
        if (weight[best] <= 0.0) return null
        val r = (sumR[best] / weight[best]).toInt()
        val g = (sumG[best] / weight[best]).toInt()
        val b = (sumB[best] / weight[best]).toInt()
        val hsv = rgbToHsv(r, g, b)
        val s = hsv[1].coerceIn(0.45, 0.85)
        val v = hsv[2].coerceIn(0.50, 0.72)
        return hsvToArgb(hsv[0], s, v)
    }

    fun rgbToHsv(r: Int, g: Int, b: Int): DoubleArray {
        val rf = r / 255.0; val gf = g / 255.0; val bf = b / 255.0
        val max = maxOf(rf, gf, bf); val min = minOf(rf, gf, bf); val d = max - min
        val h = when {
            d == 0.0 -> 0.0
            max == rf -> 60 * (((gf - bf) / d) % 6)
            max == gf -> 60 * (((bf - rf) / d) + 2)
            else -> 60 * (((rf - gf) / d) + 4)
        }.let { if (it < 0) it + 360 else it }
        val s = if (max == 0.0) 0.0 else d / max
        return doubleArrayOf(h, s, max)
    }

    fun hsvToArgb(h: Double, s: Double, v: Double): Int {
        val c = v * s
        val x = c * (1 - kotlin.math.abs((h / 60) % 2 - 1))
        val m = v - c
        val (r, g, b) = when ((h / 60).toInt() % 6) {
            0 -> Triple(c, x, 0.0); 1 -> Triple(x, c, 0.0); 2 -> Triple(0.0, c, x)
            3 -> Triple(0.0, x, c); 4 -> Triple(x, 0.0, c); else -> Triple(c, 0.0, x)
        }
        fun ch(f: Double) = ((f + m) * 255).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }
}
