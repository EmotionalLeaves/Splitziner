package io.github.emotionalleaves.lumen.data

import java.time.LocalDate

/**
 * Play time per day and game, kept for two weeks: keys are "2026-12-13|game:/path", values milliseconds.
 * Enough for Profile's week chart and this week's most played, without growing forever.
 */
object PlayLog {
    const val KEEP_DAYS = 14L

    fun add(log: Map<String, Long>, key: String, ms: Long, day: LocalDate): Map<String, Long> {
        val k = "$day|$key"
        val cutoff = day.minusDays(KEEP_DAYS)
        return (log + (k to (log[k] ?: 0L) + ms)).filterKeys { runCatching { LocalDate.parse(it.substringBefore('|')) > cutoff }.getOrDefault(false) }
    }

    /** The last 7 days ending [today], oldest first, with the play time on each. */
    fun week(log: Map<String, Long>, today: LocalDate): List<Pair<LocalDate, Long>> =
        (6 downTo 0).map { back -> today.minusDays(back.toLong()) }.map { d -> d to log.filterKeys { it.startsWith("$d|") }.values.sum() }

    /** Days with any play in the log (its keys start with the date). */
    fun days(log: Map<String, Long>): Set<LocalDate> =
        log.keys.mapNotNull { runCatching { LocalDate.parse(it.substringBefore('|')) }.getOrNull() }.toSet()

    /**
     * How many days in a row you've played, counting back from today. A streak still counts until the end of
     * the day after your last play, so it doesn't vanish in the morning before you've had a chance to play.
     */
    fun streak(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    /** The longest run of days in a row in [days]. */
    fun bestStreak(days: Set<LocalDate>): Int =
        days.maxOfOrNull { start -> if (start.minusDays(1) in days) 0 else generateSequence(start) { it.plusDays(1) }.takeWhile { it in days }.count() } ?: 0

    /** Play time and number of games in the 7 days ending [today], and play time in the 7 days before. */
    data class Week(val ms: Long, val games: Int, val lastWeekMs: Long)

    fun week(log: Map<String, Long>, today: LocalDate, compare: Boolean): Week {
        fun day(k: String) = runCatching { LocalDate.parse(k.substringBefore('|')) }.getOrNull()
        val since = today.minusDays(6); val before = today.minusDays(13)
        val thisWeek = log.filterKeys { k -> day(k)?.let { it >= since && it <= today } == true }
        val lastWeek = log.filterKeys { k -> day(k)?.let { it >= before && it < since } == true }
        return Week(thisWeek.values.sum(), thisWeek.keys.map { it.substringAfter('|') }.distinct().size, if (compare) lastWeek.values.sum() else 0L)
    }

    /** "5 h 20 min across 4 games this week, up from 3 h" — null before anything is played this week. */
    fun recap(w: Week, duration: (Long) -> String): String? {
        if (w.ms < 60_000) return null
        val base = "${duration(w.ms)} across ${w.games} game${if (w.games == 1) "" else "s"} this week"
        return when {
            w.lastWeekMs < 60_000 -> base
            w.ms > w.lastWeekMs * 1.1 -> "$base, up from ${duration(w.lastWeekMs)}"
            w.ms < w.lastWeekMs * 0.9 -> "$base, down from ${duration(w.lastWeekMs)}"
            else -> "$base, about the same as last week"
        }
    }

    /** Games played most in the last 7 days. */
    fun topThisWeek(log: Map<String, Long>, today: LocalDate, n: Int = 5): List<Pair<String, Long>> {
        val since = today.minusDays(6)
        return log.entries.filter { runCatching { LocalDate.parse(it.key.substringBefore('|')) >= since }.getOrDefault(false) }
            .groupBy({ it.key.substringAfter('|') }, { it.value }).mapValues { it.value.sum() }
            .entries.sortedByDescending { it.value }.take(n).map { it.key to it.value }
    }
}
