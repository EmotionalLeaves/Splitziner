package io.github.emotionalleaves.lumen.data

/**
 * "About 3 h left": how long the battery will last, from how fast its percentage has actually been falling.
 *
 * Instant power draw would say "12 hours" on Home and "2 hours" mid-game; the real drop between checks
 * includes the time you spent playing (Lumen checks when you come back), so it predicts the next session better.
 */
object BatteryEstimate {
    /** Samples older than this are dropped: an estimate from yesterday's game says little about today's. */
    const val WINDOW_MS = 3 * 3600_000L

    /** Don't guess before the battery has fallen this much: one or two percent is mostly rounding. */
    const val MIN_DROP = 3

    /** …nor from less time than this. */
    const val MIN_SPAN_MS = 15 * 60_000L

    /**
     * Adds a reading to [samples] (time, percent), oldest first. Charging clears them (the next estimate starts
     * fresh), and a reading with the same percent as the last one isn't stored again.
     */
    fun record(samples: List<Pair<Long, Int>>, now: Long, percent: Int, charging: Boolean): List<Pair<Long, Int>> {
        if (charging) return emptyList()
        val kept = samples.filter { now - it.first <= WINDOW_MS && it.first <= now }
            // A higher percent than before means it was charged in between: start again from here.
            .let { s -> if (s.isNotEmpty() && percent > s.last().second) emptyList() else s }
        return if (kept.lastOrNull()?.second == percent) kept else kept + (now to percent)
    }

    /** Hours left at the recent rate, or null when there's not enough to go on. */
    fun hoursLeft(samples: List<Pair<Long, Int>>): Double? {
        if (samples.size < 2) return null
        val (t0, p0) = samples.first(); val (t1, p1) = samples.last()
        val drop = p0 - p1; val span = t1 - t0
        if (drop < MIN_DROP || span < MIN_SPAN_MS) return null
        val perHour = drop / (span / 3600_000.0)
        return p1 / perHour
    }

    /** "About 3 h 20 min left", rounded to 10 minutes; "Under 10 min left" near the end. */
    fun label(hours: Double): String {
        val mins = (hours * 60 / 10).toInt() * 10
        return when {
            mins < 10 -> "Under 10 min left"
            mins < 60 -> "About $mins min left"
            mins % 60 == 0 -> "About ${mins / 60} h left"
            else -> "About ${mins / 60} h ${mins % 60} min left"
        }
    }

    /** The short form for the top bar: "3h 20m", "40m", "<10m". */
    fun short(hours: Double): String {
        val mins = (hours * 60 / 10).toInt() * 10
        return when { mins < 10 -> "<10m"; mins < 60 -> "${mins}m"; mins % 60 == 0 -> "${mins / 60}h"; else -> "${mins / 60}h ${mins % 60}m" }
    }

    fun encode(samples: List<Pair<Long, Int>>) = samples.joinToString(";") { "${it.first},${it.second}" }
    fun decode(s: String?): List<Pair<Long, Int>> = s.orEmpty().split(';').mapNotNull { p ->
        val (t, v) = p.split(',').takeIf { it.size == 2 } ?: return@mapNotNull null
        t.toLongOrNull()?.let { tt -> v.toIntOrNull()?.let { tt to it } }
    }
}
