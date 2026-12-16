package io.github.emotionalleaves.lumen.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * "Your year in Lumen": the days you played, your best streak, what you finished and added, and (from the
 * monthly log) where the hours went. Months before the log existed simply aren't in the hours.
 */
object YearRecap {
    /** Months of play time kept per game: two years, enough for this year's and last year's recap. */
    const val KEEP_MONTHS = 24L

    /** Adds play time to the monthly log ("2026-12|game:…" → ms), dropping months older than [KEEP_MONTHS]. */
    fun addMonth(log: Map<String, Long>, key: String, ms: Long, day: LocalDate): Map<String, Long> {
        val month = YearMonth.from(day)
        val k = "$month|$key"
        val cutoff = month.minusMonths(KEEP_MONTHS)
        return (log + (k to (log[k] ?: 0L) + ms)).filterKeys { runCatching { YearMonth.parse(it.substringBefore('|')) > cutoff }.getOrDefault(false) }
    }

    data class Recap(
        val year: Int, val daysPlayed: Int, val bestStreak: Int, val finished: Int, val added: Int,
        val ms: Long, val topGames: List<Pair<String, Long>>, val busiestMonth: Pair<YearMonth, Long>?,
    )

    fun of(year: Int, months: Map<String, Long>, days: Set<LocalDate>, finishedAt: Map<String, Long>, firstSeen: Map<String, Long>, known: Set<String>, zone: ZoneId = ZoneId.systemDefault()): Recap {
        fun inYear(t: Long) = t > 0 && java.time.Instant.ofEpochMilli(t).atZone(zone).year == year
        val yearDays = days.filter { it.year == year }.toSet()
        val entries = months.entries.mapNotNull { (k, v) ->
            val m = runCatching { YearMonth.parse(k.substringBefore('|')) }.getOrNull() ?: return@mapNotNull null
            if (m.year != year) null else Triple(m, k.substringAfter('|'), v)
        }
        val byGame = entries.groupBy { it.second }.mapValues { (_, l) -> l.sumOf { it.third } }
        val byMonth = entries.groupBy { it.first }.mapValues { (_, l) -> l.sumOf { it.third } }
        return Recap(
            year = year, daysPlayed = yearDays.size, bestStreak = PlayLog.bestStreak(yearDays),
            finished = finishedAt.count { (k, t) -> k in known && inYear(t) },
            added = firstSeen.count { (k, t) -> k in known && inYear(t) },
            ms = entries.sumOf { it.third },
            topGames = byGame.entries.filter { it.key in known }.sortedByDescending { it.value }.take(3).map { it.key to it.value },
            busiestMonth = byMonth.maxByOrNull { it.value }?.toPair(),
        )
    }
}
