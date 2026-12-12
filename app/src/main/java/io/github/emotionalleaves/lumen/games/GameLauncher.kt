package io.github.emotionalleaves.lumen.games

import android.content.ClipData
import android.content.ComponentName
import android.content.Intent
import android.net.Uri

/** The pieces of an `am start` argument string, before Android objects are made from them. */
data class StartSpec(
    val component: Pair<String, String>?,
    val action: String?,
    val data: String?,
    val type: String?,
    val categories: List<String>,
    val extras: List<Extra>,
    val flags: Int,
) {
    sealed interface Extra { val key: String }
    data class Str(override val key: String, val value: String) : Extra
    data class Bool(override val key: String, val value: Boolean) : Extra
    data class IntX(override val key: String, val value: Int) : Extra
    data class StrArray(override val key: String, val value: List<String>) : Extra
}

/**
 * Turns a player's `am start` arguments into an Intent for one game. Game files are passed as a plain
 * path or as a content link from Lumen's own file provider, with permission for the emulator to read it.
 */
object GameLauncher {
    const val FLAG_ACTIVITY_CLEAR_TASK = 0x00008000
    const val FLAG_ACTIVITY_CLEAR_TOP = 0x04000000
    const val FLAG_ACTIVITY_NO_HISTORY = 0x40000000

    /** Splits on whitespace but keeps "quoted strings" together. */
    fun tokenize(args: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var quoted = false
        for (c in args) {
            when {
                c == '"' -> quoted = !quoted
                c.isWhitespace() && !quoted -> if (sb.isNotEmpty()) { out += sb.toString(); sb.clear() }
                else -> sb.append(c)
            }
        }
        if (sb.isNotEmpty()) out += sb.toString()
        return out
    }

    fun parse(args: String, path: String, uri: String): StartSpec {
        val t = tokenize(args).map { it.replace("{file.path}", path).replace("{file.uri}", uri).replace("{file.name}", path.substringAfterLast('/')) }
        var comp: Pair<String, String>? = null
        var action: String? = null; var data: String? = null; var type: String? = null
        val cats = ArrayList<String>(); val extras = ArrayList<StartSpec.Extra>(); var flags = 0
        var i = 0
        fun next() = t.getOrNull(++i) ?: ""
        while (i < t.size) {
            when (t[i]) {
                "-n" -> next().let { c ->
                    val pkg = c.substringBefore('/')
                    val cls = c.substringAfter('/').let { if (it.startsWith(".")) pkg + it else it }
                    comp = pkg to cls
                }
                "-a" -> action = next()
                "-d" -> data = next()
                "-t" -> type = next()
                "-c" -> cats += next()
                "-e", "--es" -> { val k = next(); extras += StartSpec.Str(k, next()) }
                "--ez" -> { val k = next(); extras += StartSpec.Bool(k, next().let { it == "true" || it == "1" }) }
                "--ei" -> { val k = next(); extras += StartSpec.IntX(k, next().toIntOrNull() ?: 0) }
                "--esa" -> { val k = next(); extras += StartSpec.StrArray(k, next().split(',')) }
                "-f" -> flags = flags or (next().removePrefix("0x").toLongOrNull(16)?.toInt() ?: 0)
                "--activity-clear-task" -> flags = flags or FLAG_ACTIVITY_CLEAR_TASK
                "--activity-clear-top" -> flags = flags or FLAG_ACTIVITY_CLEAR_TOP
                "--activity-no-history" -> flags = flags or FLAG_ACTIVITY_NO_HISTORY
                else -> {}
            }
            i++
        }
        return StartSpec(comp, action, data, type, cats, extras, flags)
    }

    /** RetroArch wants the full path of the core library, which depends on the RetroArch package. */
    fun expandCore(spec: StartSpec): StartSpec {
        val pkg = spec.component?.first ?: return spec
        return spec.copy(extras = spec.extras.map { e ->
            if (e is StartSpec.Str && e.key == "LIBRETRO" && !e.value.contains('/')) {
                StartSpec.Str(e.key, "/data/data/$pkg/cores/${e.value}_libretro_android.so")
            } else e
        })
    }

    fun toIntent(spec: StartSpec, contentUri: Uri?): Intent {
        val i = Intent()
        spec.component?.let { (p, c) -> i.component = ComponentName(p, c) }
        spec.action?.let { i.action = it }
        // Paths are passed exactly as Daijishou passes them (a bare path), which is what these emulators expect.
        val dataUri = spec.data?.let { Uri.parse(it) }
        when {
            dataUri != null && spec.type != null -> i.setDataAndType(dataUri, spec.type)
            dataUri != null -> i.data = dataUri
            spec.type != null -> i.type = spec.type
        }
        spec.categories.forEach { i.addCategory(it) }
        spec.extras.forEach { e ->
            when (e) {
                is StartSpec.Str -> i.putExtra(e.key, e.value)
                is StartSpec.Bool -> i.putExtra(e.key, e.value)
                is StartSpec.IntX -> i.putExtra(e.key, e.value)
                is StartSpec.StrArray -> i.putExtra(e.key, e.value.toTypedArray())
            }
        }
        i.addFlags(spec.flags or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (contentUri != null) {
            // Lets the emulator read (and save next to) the game, whether the link is the data or an extra.
            i.clipData = ClipData.newRawUri("game", contentUri)
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        return i
    }

    /**
     * Picks the emulator for a platform with no setup: the person's choice if they made one, otherwise the
     * first installed player in Daijishou's order (standalone emulators come before RetroArch there), and a
     * RetroArch player only if its core is installed when that can be checked.
     */
    fun choose(
        platform: Platform,
        fileName: String,
        installed: Set<String>,
        preferred: String?,
        retroArchCores: (String) -> Set<String>?,
    ): Player? {
        val usable = platform.players.filter { it.pkg in installed && it.accepts(fileName) }
        usable.firstOrNull { it.id == preferred }?.let { return it }
        return usable.firstOrNull { p ->
            if (!p.isRetroArch) true
            else {
                val cores = retroArchCores(p.pkg)
                cores == null || p.core == null || "${p.core}_libretro_android.so" in cores
            }
        } ?: usable.firstOrNull()
    }

    /** Every installed player that could run this file, for the "Emulator" choice. */
    fun options(platform: Platform, fileName: String, installed: Set<String>) =
        platform.players.filter { it.pkg in installed && it.accepts(fileName) }
}
