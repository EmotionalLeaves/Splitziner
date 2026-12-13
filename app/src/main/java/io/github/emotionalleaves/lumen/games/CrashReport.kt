package io.github.emotionalleaves.lumen.games

/** Turns an Android tombstone (crash report) into one readable line: the signal, the reason, where it died. */
object CrashReport {
    fun summarize(tombstone: String): String? {
        if (tombstone.isBlank()) return null
        val signal = Regex("""signal \d+ \((SIG\w+)\)""").find(tombstone)?.groupValues?.get(1)
        val abort = Regex("""Abort message: '([^']*)'""").find(tombstone)?.groupValues?.get(1)?.take(140)
        // "#03 pc 0000…  /data/app/…/lib/arm64/libfoo.so (func+12)" -> "libfoo.so (func)"
        val frames = Regex("""#\d+ pc [0-9a-f]+\s+(\S+)(?:\s+\(([^)+]+))?""").findAll(tombstone).map { m ->
            val lib = m.groupValues[1].substringAfterLast('/')
            val fn = m.groupValues[2].takeIf { it.isNotBlank() && !it.startsWith("BuildId") }
            if (fn != null) "$lib ($fn)" else lib
        }.filter { !it.startsWith("libc.so") && !it.startsWith("[") }.distinct().take(3).toList()
        if (signal == null && abort == null && frames.isEmpty()) return null
        return listOfNotNull(signal?.let { "Crash: $it" }, abort?.let { "'$it'" }, frames.takeIf { it.isNotEmpty() }?.let { "in " + it.joinToString(" › ") })
            .joinToString(" · ")
    }
}
