package app.chesstier.academy.tactics

import app.chesstier.puzzle.LessonPosition
import kotlin.math.abs

object TacticsSelector {
    /**
     * Unsolved positions of [themeKey], closest to [rating] first. Positions inside ±[band] come first;
     * when none is left the whole theme is offered (still closest first), so a theme never runs dry early.
     */
    fun select(positions: List<LessonPosition>, themeKey: String, rating: Int, solved: Set<String>, band: Int = 300): List<LessonPosition> {
        val pool = positions.filter { themeKey in it.themes && it.id !in solved }
        val near = pool.filter { abs(it.rating - rating) <= band }
        return (near.ifEmpty { pool }).sortedWith(compareBy<LessonPosition> { abs(it.rating - rating) }.thenBy { it.id })
    }
}
