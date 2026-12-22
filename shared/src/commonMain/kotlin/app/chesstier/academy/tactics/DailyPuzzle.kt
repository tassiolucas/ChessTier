package app.chesstier.academy.tactics

import app.chesstier.puzzle.LessonPosition

object DailyPuzzle {
    /** Knuth's multiplicative constant (prime): consecutive days land on different slots. */
    private const val MIX = 2_654_435_761L

    /** The same position for everyone on [epochDay] (days since 1970-01-01), whatever the order of [positions]. */
    fun pick(positions: List<LessonPosition>, epochDay: Long): LessonPosition? = pick(positions, epochDay) { it.id }

    /** Same choice over anything with an id, so the index picks without loading the positions. */
    fun <T> pick(items: List<T>, epochDay: Long, id: (T) -> String): T? {
        if (items.isEmpty()) return null
        val sorted = items.sortedBy(id)
        val slot = ((epochDay % sorted.size) * (MIX % sorted.size)) % sorted.size
        return sorted[((slot + sorted.size) % sorted.size).toInt()]
    }

    /** How far above the Elo the puzzle aims (a little harder than where the person is) and how many puzzles around that aim the day picks from. */
    const val MARGIN = 150
    const val WINDOW = 30

    /**
     * AC-TRE-29 / AC-ACA-20 (#975): the daily puzzle for a player of [elo]. Aims at `elo + MARGIN` and takes the [WINDOW] unsolved
     * puzzles whose rating is closest to it; the day then picks one of them (same day and Elo, same puzzle). Elo 0 lands on the easiest
     * of the bank; a puzzle in [solved] never comes back. The window slides along the bank when the nearest ones are solved.
     */
    fun <T> pickForElo(items: List<T>, epochDay: Long, elo: Int, solved: Set<String>, rating: (T) -> Int, id: (T) -> String): T? {
        val aim = elo.coerceAtLeast(0) + MARGIN
        val window = items.asSequence().filter { id(it) !in solved }
            .sortedWith(compareBy<T> { kotlin.math.abs(rating(it) - aim) }.thenBy(id))
            .take(WINDOW).toList()
        return pick(window, epochDay, id)
    }
}
