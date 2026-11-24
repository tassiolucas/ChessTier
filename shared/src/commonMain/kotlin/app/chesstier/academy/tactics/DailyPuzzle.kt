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
}
