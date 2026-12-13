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
        // A RetroArch already open (an earlier game, its menu) ignores a new game and stays on a black
        // screen. ES-DE and Daijishou always start it in a fresh task; so does Lumen.
        if (spec.component?.second?.endsWith("RetroActivityFuture") == true) {
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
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
    /**
     * Systems where a dedicated app is clearly better than RetroArch, so it stays first when installed.
     * Everywhere else RetroArch goes first: it opens games by file path, which works every time, while
     * many small standalone apps (Game Boy ones especially) can't open a game handed over by another app.
     */
    val STANDALONE_FIRST = setOf("gc", "wii", "wiiu", "ps2", "psp", "3ds", "switch", "vita", "ps3", "xbox", "xbox360", "triforce", "namcops2")

    /** RetroArch cores that work best (and need no BIOS where possible), tried before Daijishou's order. */
    val BEST_CORES = mapOf(
        "gb" to listOf("gambatte", "sameboy", "mgba"), "gbc" to listOf("gambatte", "sameboy", "mgba"),
        "gba" to listOf("mgba", "vba_next", "vbam", "gpsp"), "nes" to listOf("mesen", "fceumm", "nestopia"),
        "snes" to listOf("snes9x", "bsnes"), "genesis" to listOf("genesis_plus_gx", "picodrive"),
        "master" to listOf("genesis_plus_gx", "picodrive"), "gamegear" to listOf("genesis_plus_gx"),
        "segacd" to listOf("genesis_plus_gx", "picodrive"), "psx" to listOf("pcsx_rearmed", "swanstation", "mednafen_psx_hw"),
        "n64" to listOf("mupen64plus_next_gles3", "mupen64plus_next", "parallel_n64"), "nds" to listOf("melondsds", "melonds", "desmume"),
        "dreamcast" to listOf("flycast"), "saturn" to listOf("yabasanshiro", "mednafen_saturn"),
        "tg16" to listOf("mednafen_pce_fast", "mednafen_pce"), "tgcd" to listOf("mednafen_pce_fast", "mednafen_pce"),
        "mame" to listOf("mame2003_plus", "fbneo", "mame"), "fbneo" to listOf("fbneo"), "ngp" to listOf("mednafen_ngp"),
        "ngpc" to listOf("mednafen_ngp"), "ws" to listOf("mednafen_wswan"), "wsc" to listOf("mednafen_wswan"),
        "lynx" to listOf("handy", "mednafen_lynx"), "atari2600" to listOf("stella", "stella2014"), "virtualboy" to listOf("mednafen_vb"),
    )

    /** Players in the order Lumen tries them for a system. */
    fun ordered(platform: Platform, players: List<Player>): List<Player> {
        val best = BEST_CORES[platform.id].orEmpty()
        val ra = players.filter { it.isRetroArch }.sortedBy { p -> best.indexOf(p.core).let { if (it < 0) best.size else it } }
            .sortedBy { if (it.pkg == "com.retroarch.aarch64") 0 else if (it.pkg == "com.retroarch") 1 else 2 }
        val other = players.filter { !it.isRetroArch }
        return if (platform.id in STANDALONE_FIRST || ra.isEmpty()) other + ra else ra + other
    }

    fun choose(
        platform: Platform,
        fileName: String,
        installed: Set<String>,
        preferred: String?,
        retroArchCores: (String) -> Set<String>?,
        /** Cores Lumen can install into a RetroArch on the spot (its built-in 64-bit ones), by package. */
        canInstall: (pkg: String, core: String) -> Boolean = { _, _ -> false },
    ): Player? {
        val usable = ordered(platform, platform.players.filter { it.pkg in installed && it.accepts(fileName) })
        // A choice made for 32-bit RetroArch doesn't hold once the 64-bit one is installed.
        usable.firstOrNull { it.id == preferred && !(it.pkg == "com.retroarch.ra32" && "com.retroarch.aarch64" in installed) }?.let { return it }
        fun ready(p: Player, avoid: Boolean): Boolean {
            if (!p.isRetroArch) return true
            val core = p.core ?: return true
            if (avoid && core in AVOID) return false
            if (canInstall(p.pkg, core)) return true
            val cores = retroArchCores(p.pkg)
            return cores == null || "${core}_libretro_android.so" in cores
        }
        return usable.firstOrNull { ready(it, avoid = true) } ?: usable.firstOrNull { ready(it, avoid = false) } ?: usable.firstOrNull()
    }

    /** Cores that crash on many devices (gpSP's speed tricks fail under 32-bit RetroArch on new Android): last resort only. */
    val AVOID = setOf("gpsp")

    /** Every installed player that could run this file, for the "Emulator" choice. */
    fun options(platform: Platform, fileName: String, installed: Set<String>) =
        ordered(platform, platform.players.filter { it.pkg in installed && it.accepts(fileName) })
}
