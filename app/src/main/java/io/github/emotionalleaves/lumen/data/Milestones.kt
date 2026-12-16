package io.github.emotionalleaves.lumen.data

/**
 * Small goals Lumen notices on its own, from what it already knows (play time, finished games, streaks, lists).
 * All offline, nothing to sign in to: a quiet nod for the time you've put in, not a chore list.
 */
object Milestones {
    data class Facts(
        val totalMs: Long = 0, val longestGameMs: Long = 0, val games: Int = 0, val systemsPlayed: Int = 0,
        val finished: Int = 0, val bestStreak: Int = 0, val lists: Int = 0, val notes: Int = 0, val daysPlayed: Int = 0,
    )

    data class Milestone(val title: String, val goal: String, val earned: Boolean, val progress: String?)

    private const val H = 3_600_000L

    fun of(f: Facts): List<Milestone> {
        fun m(title: String, goal: String, have: Long, need: Long, unit: (Long) -> String = { "$it" }) =
            Milestone(title, goal, have >= need, if (have >= need) null else "${unit(have.coerceAtLeast(0))} of ${unit(need)}")
        val hrs = { ms: Long -> "${ms / H} h" }
        return listOf(
            m("First steps", "Play a game", f.totalMs.coerceAtMost(1), 1) .copy(progress = null),
            m("One-hour wonder", "Spend an hour in one game", f.longestGameMs, H, hrs),
            m("Ten-hour journey", "Spend 10 hours in one game", f.longestGameMs, 10 * H, hrs),
            m("Fifty-hour epic", "Spend 50 hours in one game", f.longestGameMs, 50 * H, hrs),
            m("Century", "Play 100 hours in all", f.totalMs, 100 * H, hrs),
            m("Finisher", "Finish a game", f.finished.toLong(), 1),
            m("Five down", "Finish five games", f.finished.toLong(), 5),
            m("Twenty-five down", "Finish 25 games", f.finished.toLong(), 25),
            m("Collector", "Have 100 games", f.games.toLong(), 100),
            m("Archivist", "Have 1,000 games", f.games.toLong(), 1000),
            m("Explorer", "Play games on five systems", f.systemsPlayed.toLong(), 5),
            m("On a roll", "Play three days in a row", f.bestStreak.toLong(), 3),
            m("Habit", "Play seven days in a row", f.bestStreak.toLong(), 7),
            m("Regular", "Play on 30 different days", f.daysPlayed.toLong(), 30),
            m("Curator", "Make a list of games", f.lists.toLong(), 1),
            m("Note taker", "Write notes on five games", f.notes.toLong(), 5),
        )
    }
}
