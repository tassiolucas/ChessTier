package app.chesstier.academy.tactics

import app.chesstier.puzzle.LessonPosition

object DailyPuzzle {
    /** Knuth's multiplicative constant (prime): consecutive days land on different slots. */
    private const val MIX = 2_654_435_761L

    /** The same position for everyone on [epochDay] (days since 1970-01-01), whatever the order of [positions]. */
    fun pick(positions: List<LessonPosition>, epochDay: Long): LessonPosition? {
        if (positions.isEmpty()) return null
        val sorted = positions.sortedBy { it.id }
        val slot = ((epochDay % sorted.size) * (MIX % sorted.size)) % sorted.size
        return sorted[((slot + sorted.size) % sorted.size).toInt()]
    }
}
