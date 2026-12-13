package io.github.emotionalleaves.lumen.games

/**
 * Reads what RetroArch logged while starting a game and says whether the game is running. Only RetroArch's
 * own unmistakable failures count (the game file couldn't be opened, the core couldn't be loaded, a crash):
 * anything else, a game that's running is never closed because of a harmless line in the log.
 */
object LaunchCheck {
    data class Verdict(val failed: Boolean, val summary: String)

    private val FAILURES = listOf(
        Regex("(?i)RetroArch.*(Could not read content file|Failed to load content)[^\n]*") to "RetroArch couldn't open the game file.",
        Regex("(?i)RetroArch.*(Failed to open libretro core|dlopen failed[^\n]*libretro)[^\n]*") to "RetroArch couldn't load the emulator core.",
    )

    /**
     * [pid] is RetroArch's process id (blank if it isn't running) and [pkg] its package: a crash only counts
     * when it's RetroArch's own. Crashes of anything else (another app, a command-line tool named "main")
     * are never blamed on the game.
     */
    fun read(log: String, pid: String = "", pkg: String = ""): Verdict {
        for ((re, why) in FAILURES) re.find(log)?.let { return Verdict(true, why + " (" + it.value.substringAfter("): ").trim().take(120) + ")") }
        if (pkg.isNotEmpty()) {
            val lines = log.lines()
            val tomb = lines.indexOfFirst { it.contains(">>> $pkg <<<") }
            val ownCrash = tomb >= 0 || (pid.isNotBlank() && lines.any { it.contains("Fatal signal") && it.contains("($pid)") })
            if (ownCrash) {
                val why = lines.drop(maxOf(tomb, 0)).firstOrNull { it.contains("Abort message") }?.substringAfter("Abort message:")?.trim()?.trim('\'')
                return Verdict(true, "RetroArch crashed while starting the game" + (why?.let { " ($it)" } ?: "."))
            }
        }
        val loaded = Regex("(?i)(Loading content file|Content ran for|\\[Core\\] Geometry|SET_SYSTEM_AV_INFO|\\[Video\\] Set video size)").containsMatchIn(log)
        return when {
            loaded -> Verdict(false, "Game running")
            log.isBlank() -> Verdict(false, "Started (RetroArch's log is off, so no details)")
            else -> Verdict(false, "Started; RetroArch hadn't reported loading the game yet")
        }
    }
}
