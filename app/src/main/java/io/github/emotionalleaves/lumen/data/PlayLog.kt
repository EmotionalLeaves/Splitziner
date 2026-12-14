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

    /** Games played most in the last 7 days. */
    fun topThisWeek(log: Map<String, Long>, today: LocalDate, n: Int = 5): List<Pair<String, Long>> {
        val since = today.minusDays(6)
        return log.entries.filter { runCatching { LocalDate.parse(it.key.substringBefore('|')) >= since }.getOrDefault(false) }
            .groupBy({ it.key.substringAfter('|') }, { it.value }).mapValues { it.value.sum() }
            .entries.sortedByDescending { it.value }.take(n).map { it.key to it.value }
    }
}
