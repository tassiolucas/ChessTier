package app.chesstier.academy.tactics

import app.chesstier.puzzle.LessonPosition

object TacticsSelector {
    /** Unsolved positions of [themeKey] near [rating], closest first. */
    fun select(positions: List<LessonPosition>, themeKey: String, rating: Int, solved: Set<String>, band: Int = 300): List<LessonPosition> = emptyList()
}
