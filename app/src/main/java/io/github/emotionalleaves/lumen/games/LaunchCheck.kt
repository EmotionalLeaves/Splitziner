package io.github.emotionalleaves.lumen.games

/**
 * Reads what RetroArch logged while starting a game and says, in plain words, whether the game is running.
 * Lines come from logcat (tags RetroArch / libretro), e.g. "[INFO] [Content]: Loading content file: …".
 */
object LaunchCheck {
    data class Verdict(val failed: Boolean, val summary: String)

    private val FAILURES = listOf(
        Regex("(?i)dlopen failed[^\n]*") to "RetroArch couldn't load the emulator core (wrong or broken core file).",
        Regex("(?i)failed to (load|open) (core|libretro)[^\n]*") to "RetroArch couldn't load the emulator core.",
        Regex("(?i)(failed to load content|content: failed to load|could not read content|failed to load rom)[^\n]*") to "RetroArch couldn't open the game file.",
        Regex("(?i)(permission denied|EACCES)[^\n]*") to "RetroArch wasn't allowed to read the game file.",
        Regex("(?i)(firmware|bios)[^\n]*(missing|not found)[^\n]*") to "This system needs a BIOS file that's missing.",
        Regex("(?i)(FATAL EXCEPTION|Fatal signal)[^\n]*") to "RetroArch crashed while starting the game.",
    )

    fun read(log: String): Verdict {
        for ((re, why) in FAILURES) re.find(log)?.let { return Verdict(true, why + " (" + it.value.trim().take(120) + ")") }
        val loaded = Regex("(?i)(Loading content file|content loaded|Content ran for|\\[Core\\]: Version|SET_SYSTEM_AV_INFO|\\[Video\\]: Set video size)").containsMatchIn(log)
        return when {
            loaded -> Verdict(false, "Game running")
            log.isBlank() -> Verdict(false, "RetroArch logged nothing (log not readable)")
            else -> Verdict(false, "Started; RetroArch hadn't reported loading the game yet")
        }
    }
}
