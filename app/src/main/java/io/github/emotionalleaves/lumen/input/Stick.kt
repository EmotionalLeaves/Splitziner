package io.github.emotionalleaves.lumen.input

import java.util.Locale

/**
 * Analog stick sensitivity and dead zone, per game, set from the in-game menu.
 *
 * Each game can be on Auto (tuned for its system) or on your own values. Lumen writes them into RetroArch
 * (input_analog_sensitivity / input_analog_deadzone, which it applies to every core) just before the game starts.
 */
data class StickSetting(val sensitivity: Int? = null, val deadZone: Int? = null) {
    /** As stored in Lumen's settings: "130,a" = 130% sensitivity, Auto dead zone. */
    fun encode() = "${sensitivity ?: "a"},${deadZone ?: "a"}"

    companion object {
        fun decode(s: String?): StickSetting {
            val p = s?.split(',') ?: return StickSetting()
            return StickSetting(p.getOrNull(0)?.toIntOrNull(), p.getOrNull(1)?.toIntOrNull())
        }
    }
}

object Stick {
    /** Sensitivity choices (percent) and dead zone choices (percent of the stick's travel). */
    val SENSITIVITY = (50..200 step 10).toList()
    val DEAD_ZONE = (0..30 step 2).toList()

    /**
     * Auto values per system: (sensitivity %, dead zone %). The Retroid's Hall-effect sticks barely drift, so a small
     * dead zone (about 8%) only hides jitter at rest without making small movements feel sticky. N64 games are made
     * for the N64's short stick throw, so a bit more sensitivity lets the Retroid's stick reach full tilt; the 3D
     * consoles get a little too. Everything else plays at RetroArch's natural 100%.
     */
    fun auto(platform: String?): Pair<Int, Int> = when (platform) {
        "n64" -> 115 to 10
        "dreamcast", "saturn", "gc", "wii", "ps2" -> 105 to 8
        // PSP: PPSSPP's own natural feel (its 15% dead zone), which Auto leaves in place there.
        "psp", "pspminis" -> 100 to 15
        "nds", "3ds" -> 100 to 10
        else -> 100 to 8
    }

    /** What actually applies to a game: its own values where set, Auto for the rest. */
    fun effective(s: StickSetting, platform: String?): Pair<Int, Int> {
        val (a, d) = auto(platform)
        return (s.sensitivity ?: a) to (s.deadZone ?: d)
    }

    /**
     * One step left/right. From Auto, right goes to the first choice above the Auto value and left to the first
     * below it; stepping past either end of the choices comes back to Auto.
     */
    fun step(current: Int?, dir: Int, choices: List<Int>, autoValue: Int): Int? {
        if (current == null) {
            return if (dir > 0) choices.firstOrNull { it > autoValue } ?: choices.last()
            else choices.lastOrNull { it < autoValue } ?: choices.first()
        }
        val i = choices.indexOfFirst { it >= current }.let { if (it < 0) choices.lastIndex else it }
        val j = i + dir
        return if (j < 0 || j > choices.lastIndex) null else choices[j]
    }

    /** RetroArch's settings for these values (it stores floats with six decimals). */
    fun retroArch(sensitivity: Int, deadZone: Int): Map<String, String> = mapOf(
        "input_analog_sensitivity" to String.format(Locale.US, "%.6f", sensitivity / 100.0),
        "input_analog_deadzone" to String.format(Locale.US, "%.6f", deadZone / 100.0),
    )

    fun label(own: Int?, auto: Int) = if (own == null) "Auto ($auto%)" else "$own%"
}
