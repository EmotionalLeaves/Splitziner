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

    /**
     * Dolphin's stick dead zone (`Main Stick/Dead Zone` and `C-Stick/Dead Zone`, percent, factory 0; per Dolphin's
     * InputCommon/ControllerEmu) for the Retroid's own controller sections only. [onlyIfFactory] leaves values
     * someone set by hand alone (Auto); otherwise the given value is written. Null when nothing changes.
     */
    fun dolphinDeadZone(ini: String, percent: Int, onlyIfFactory: Boolean, lumenWrote: Set<String> = emptySet()): String? {
        val keys = listOf("Main Stick/Dead Zone", "C-Stick/Dead Zone")
        val value = String.format(java.util.Locale.US, "%.1f", percent.toDouble())
        val lines = ini.lines().toMutableList()
        var changed = false
        var i = 0
        while (i < lines.size) {
            if (!lines[i].trim().startsWith("[")) { i++; continue }
            val end = (i + 1 until lines.size).firstOrNull { lines[it].trim().startsWith("[") } ?: lines.size
            val device = (i + 1 until end).map { lines[it] }.firstOrNull { it.trim().startsWith("Device") }?.substringAfter('=')?.trim()?.substringAfterLast('/')
            if (device != null && device in DEVICE_NAME.values) {
                var insertAt = end
                for (k in keys) {
                    val at = (i + 1 until insertAt).firstOrNull { lines[it].substringBefore('=').trim() == k }
                    val cur = at?.let { lines[it].substringAfter('=').trim().toDoubleOrNull() }
                    val mayChange = !onlyIfFactory || cur == null || cur == 0.0 || lines.getOrNull(at ?: -1)?.substringAfter('=')?.trim() in lumenWrote
                    if (!mayChange || (cur != null && kotlin.math.abs(cur - percent) < 0.05)) continue
                    if (at != null) lines[at] = "$k = $value" else { lines.add(insertAt, "$k = $value"); insertAt++ }
                    changed = true
                }
                i = insertAt
            } else i = end
        }
        return if (changed) lines.joinToString("\n") else null
    }

    /** Dolphin and its Android forks (any package with "dolphin" in it), and where each keeps its controller files. */
    fun isDolphin(pkg: String) = pkg.contains("dolphin", ignoreCase = true)
    fun dolphinIniPaths(pkg: String) = listOf("GCPadNew.ini", "WiimoteNew.ini").flatMap { f ->
        listOf("/data/media/0/Android/data/$pkg/files/Config/$f", "/data/media/0/dolphin-emu/Config/$f")
    }

    /**
     * Azahar and other Citra-family 3DS emulators (config.ini, [Controls], `button_a = engine:gamepad,code:97`).
     * Per Azahar's source (features/input/GamepadHelper.kt) its auto-map treats only Nintendo-made pads as
     * Nintendo layout, so on a Retroid in Retro mode the 3DS A button lands on the bottom button. Lumen keeps the
     * 3DS buttons where a 3DS has them (A on the right), only when they hold one of the two known layouts.
     */
    fun azahar(ini: String, style: ControllerStyle): String? {
        if (style == ControllerStyle.Other) return null
        val retro = mapOf("button_a" to A, "button_b" to B, "button_x" to X, "button_y" to Y)
        val want = if (style == ControllerStyle.Retro) retro else retro.mapValues { SWAP.getValue(it.value) }
        val lines = ini.lines().toMutableList()
        val start = lines.indexOfFirst { it.trim().equals("[Controls]", ignoreCase = true) }
        if (start < 0) return null
        val end = (start + 1 until lines.size).firstOrNull { lines[it].trim().startsWith("[") } ?: lines.size
        val codeRe = Regex("""^engine:gamepad,code:(\d+)$""")
        val found = (start + 1 until end).mapNotNull { i ->
            val k = lines[i].substringBefore('=').trim()
            val code = codeRe.find(lines[i].substringAfter('=', "").trim())?.groupValues?.get(1)?.toIntOrNull()
            if (k in retro && code != null) k to (i to code) else null
        }.toMap()
        if (found.size != retro.size) return null
        if (found.all { (k, v) -> v.second == want.getValue(k) }) return null
        if (!found.all { (k, v) -> v.second == SWAP.getValue(want.getValue(k)) }) return null // custom: leave it
        found.forEach { (k, v) -> lines[v.first] = "$k = engine:gamepad,code:${want.getValue(k)}" }
        return lines.joinToString("\n")
    }

    /** Citra-family 3DS emulators, and where they may keep config.ini (Azahar lets you pick its folder). */
    fun isCitraFamily(pkg: String) = Regex("(?i)azahar|citra|lime3ds|borked3ds|mandarine").containsMatchIn(pkg)
    fun citraIniPaths(pkg: String) = listOf(
        "/data/media/0/Android/data/$pkg/files/config/config.ini",
        "/data/media/0/azahar/config/config.ini", "/data/media/0/Azahar/config/config.ini",
        "/data/media/0/citra-emu/config/config.ini", "/data/media/0/lime3ds/config/config.ini",
    )

    /**
     * melonDS (files/controller_config.json in its private folder: `{"inputMapper":[{"input":"A","assignment":
     * {"type":"key","deviceId":null,"keyCode":97},...}]}`). Per its source (DefaultControllerConfigurationFactory)
     * the default is the Xbox table (DS A on BUTTON_B), right in Xbox mode and swapped in Retro mode. Same rule as
     * the others: DS A stays on the right-hand button; custom mappings are left alone.
     */
    fun melonDs(json: String, style: ControllerStyle): String? {
        if (style == ControllerStyle.Other) return null
        val retro = mapOf("A" to A, "B" to B, "X" to X, "Y" to Y)
        val want = if (style == ControllerStyle.Retro) retro else retro.mapValues { SWAP.getValue(it.value) }
        fun re(input: String) = Regex(""""input"\s*:\s*"$input"\s*,\s*"assignment"\s*:\s*\{[^{}]*?"keyCode"\s*:\s*(\d+)""")
        val found = retro.keys.associateWith { k -> re(k).find(json) }
        if (found.values.any { it == null }) return null
        val codes = found.mapValues { it.value!!.groupValues[1].toInt() }
        if (codes.all { (k, v) -> v == want.getValue(k) }) return null
        if (!codes.all { (k, v) -> v == SWAP.getValue(want.getValue(k)) }) return null
        var out = json
        retro.keys.forEach { k -> out = re(k).replace(out) { m -> m.value.substring(0, m.groups[1]!!.range.first - m.range.first) + want.getValue(k) } }
        return out
    }

    fun isMelonDs(pkg: String) = pkg.startsWith("me.magnum.melonds")
    fun melonDsPaths(pkg: String) = listOf("/data/data/$pkg/files/controller_config.json")

    /**
     * PPSSPP's own stick settings (ppsspp.ini, [Control]): AnalogSensitivity (default 1.1) and AnalogDeadzone
     * (default 0.15), per PPSSPP's source (Core/Config.cpp). Lumen's percent is relative to PPSSPP's natural feel:
     * 100% = its 1.1. Null values mean Auto: PPSSPP's defaults. Returns null when nothing changes.
     */
    fun ppssppStick(ini: String, sensitivity: Int?, deadZone: Int?): String? {
        val want = mapOf(
            "AnalogSensitivity" to String.format(java.util.Locale.US, "%.6f", 1.1 * (sensitivity ?: 100) / 100.0),
            "AnalogDeadzone" to String.format(java.util.Locale.US, "%.6f", (deadZone ?: 15) / 100.0),
        )
        val lines = ini.lines().toMutableList()
        var start = lines.indexOfFirst { it.trim().equals("[Control]", ignoreCase = true) }
        if (start < 0) { if (lines.lastOrNull()?.isBlank() == true) lines.removeAt(lines.lastIndex); lines += "[Control]"; start = lines.lastIndex }
        val end = (start + 1 until lines.size).firstOrNull { lines[it].trim().startsWith("[") } ?: lines.size
        var changed = false; var insertAt = end
        for ((k, v) in want) {
            val i = (start + 1 until end).firstOrNull { lines[it].substringBefore('=').trim() == k }
            if (i != null) {
                val cur = lines[i].substringAfter('=').trim().toDoubleOrNull()
                if (cur == null || kotlin.math.abs(cur - v.toDouble()) > 1e-4) { lines[i] = "$k = $v"; changed = true }
            } else { lines.add(insertAt, "$k = $v"); insertAt++; changed = true }
        }
        return if (changed) lines.joinToString("\n") else null
    }
    fun ppssppSettingsPaths(pkg: String) = listOf("/data/media/0/PSP/SYSTEM/ppsspp.ini", "/data/media/0/Android/data/$pkg/files/PSP/SYSTEM/ppsspp.ini")

    /** PPSSPP's packages and where each keeps controls.ini (paths as root sees them). */
    val PPSSPP_PACKAGES = listOf("org.ppsspp.ppsspp", "org.ppsspp.ppssppgold")
    fun ppssppIniPaths(pkg: String) = listOf(
        "/data/media/0/PSP/SYSTEM/controls.ini",
        "/data/media/0/Android/data/$pkg/files/PSP/SYSTEM/controls.ini",
    )
}
