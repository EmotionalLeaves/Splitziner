package io.github.emotionalleaves.lumen.games

import io.github.emotionalleaves.lumen.input.ControllerStyle

/**
 * Keeps standalone emulators' face buttons in the right place for the Retroid's Xbox/Retro controller style.
 *
 * Emulators save one mapping and keep it, so switching the Retroid's mode later swaps A/B and X/Y in them.
 * Before a game starts, Lumen rewrites only the four face buttons, and only when they still hold one of the
 * two known layouts: a mapping you changed by hand is never touched.
 */
object StandaloneControls {
    // Android key codes (PPSSPP's NKCODE values are the same numbers).
    private const val A = 96; private const val B = 97; private const val X = 99; private const val Y = 100

    /** Every key swapped between the two modes: the bottom/right pair and the left/top pair. */
    private val SWAP = mapOf(A to B, B to A, X to Y, Y to X)

    /**
     * PPSSPP (controls.ini, [ControlMapping], entries like `Cross = 10-96,1-52`; device 10 = the first pad).
     * Facts from PPSSPP's source (Core/KeyMapDefaults.cpp): its Android default puts Cross on BUTTON_A (Xbox
     * positions), and on Retroid devices it picks Cross = BUTTON_B (Retro positions) once, on first run.
     */
    private val PPSSPP_XBOX = mapOf("Cross" to A, "Circle" to B, "Square" to X, "Triangle" to Y)

    /** controls.ini with the face buttons set for [style], or null when nothing should change. */
    fun ppsspp(ini: String, style: ControllerStyle): String? {
        if (style == ControllerStyle.Other) return null
        val want = if (style == ControllerStyle.Xbox) PPSSPP_XBOX else PPSSPP_XBOX.mapValues { SWAP.getValue(it.value) }
        val lines = ini.lines().toMutableList()
        val start = lines.indexOfFirst { it.trim().equals("[ControlMapping]", ignoreCase = true) }
        if (start < 0) return null
        val end = (start + 1 until lines.size).firstOrNull { lines[it].trim().startsWith("[") } ?: lines.size
        // The first pad's keys on each face button, e.g. Cross -> {97}.
        val found = HashMap<String, Pair<Int, List<String>>>() // name -> (line index, mappings)
        for (i in start + 1 until end) {
            val name = lines[i].substringBefore('=').trim()
            if (name in PPSSPP_XBOX) found[name] = i to lines[i].substringAfter('=', "").split(',').map { it.trim() }.filter { it.isNotEmpty() }
        }
        if (found.size != PPSSPP_XBOX.size) return null
        fun padKeys(maps: List<String>) = maps.mapNotNull { m -> m.takeIf { !it.contains(':') && it.startsWith("10-") }?.removePrefix("10-")?.toIntOrNull() }
        val current = found.mapValues { (_, v) -> padKeys(v.second) }
        if (current.all { (k, v) -> v == listOf(want.getValue(k)) }) return null // already right
        val otherLayout = want.mapValues { SWAP.getValue(it.value) }
        if (!current.all { (k, v) -> v == listOf(otherLayout.getValue(k)) }) return null // custom mapping: leave it
        found.forEach { (name, v) ->
            val (i, maps) = v
            val fixed = maps.map { m -> if (!m.contains(':') && m.startsWith("10-")) "10-${want.getValue(name)}" else m }
            lines[i] = "$name = " + fixed.joinToString(",")
        }
        return lines.joinToString("\n")
    }

    /** The name the Retroid's controller reports in each mode (from RetroArch's official Pocket 5 profiles). */
    private val DEVICE_NAME = mapOf(ControllerStyle.Retro to "Retroid Pocket Controller", ControllerStyle.Xbox to "Xbox Wireless Controller")
    private val BUTTON_SWAP = mapOf("Button A" to "Button B", "Button B" to "Button A", "Button X" to "Button Y", "Button Y" to "Button X")

    /**
     * Dolphin (GCPadNew.ini / WiimoteNew.ini). Each controller section names its device, e.g.
     * `Device = Android/0/Retroid Pocket Controller`, and binds buttons by Android key name (`Button A`), per
     * Dolphin's source (InputCommon/ControllerInterface/Android). The device name tells which mode a mapping was
     * made in. When it's the other mode, the device is renamed (or Dolphin wouldn't find the controller at all)
     * and A/B and X/Y are swapped, which keeps every button in the same physical place, custom mappings included.
     * Returns null when nothing should change.
     */
    fun dolphin(ini: String, style: ControllerStyle): String? {
        val want = DEVICE_NAME[style] ?: return null
        val other = DEVICE_NAME.entries.first { it.key != style }.value
        val out = StringBuilder(); var changed = false; var convert = false
        val swapRe = Regex("Button [ABXY]\\b")
        for (line in ini.lines()) {
            val t = line.trim()
            var l = line
            if (t.startsWith("[")) convert = false
            else if (t.startsWith("Device") && t.substringAfter('=').trim().substringAfterLast('/') == other) {
                convert = true; l = line.replace("/$other", "/$want")
            } else if (convert && '=' in line) {
                val (k, v) = line.substringBefore('=') to line.substringAfter('=')
                l = k + "=" + v.replace(swapRe) { BUTTON_SWAP.getValue(it.value) }.replace(":$other:", ":$want:").replace("/$other:", "/$want:")
            }
            if (l != line) changed = true
            out.append(l).append('\n')
        }
        return if (changed) out.toString().removeSuffix("\n") else null
    }

    /** Dolphin and its Android forks (any package with "dolphin" in it), and where each keeps its controller files. */
    fun isDolphin(pkg: String) = pkg.contains("dolphin", ignoreCase = true)
    fun dolphinIniPaths(pkg: String) = listOf("GCPadNew.ini", "WiimoteNew.ini").flatMap { f ->
        listOf("/data/media/0/Android/data/$pkg/files/Config/$f", "/data/media/0/dolphin-emu/Config/$f")
    }

    /** PPSSPP's packages and where each keeps controls.ini (paths as root sees them). */
    val PPSSPP_PACKAGES = listOf("org.ppsspp.ppsspp", "org.ppsspp.ppssppgold")
    fun ppssppIniPaths(pkg: String) = listOf(
        "/data/media/0/PSP/SYSTEM/controls.ini",
        "/data/media/0/Android/data/$pkg/files/PSP/SYSTEM/controls.ini",
    )
}
