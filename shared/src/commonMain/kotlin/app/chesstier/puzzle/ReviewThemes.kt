package app.chesstier.puzzle

import app.chesstier.insight.Concept
import app.chesstier.lessons.LessonsProgress

/** One theme row of the free-play home: the puzzles of [concept] that are due for review today. */
data class ThemeReview(val concept: Concept, val due: List<String>)

/** Which themes the player met in the lessons and how many of their puzzles are due (#309). */
object ReviewThemes {
    /** Themes met in the lessons, in trail order; only the ones the puzzle bank can serve. */
    fun seen(lessons: LessonsProgress): List<Concept> = emptyList()

    /** One row per seen theme; a due puzzle counts for the first seen theme it belongs to. */
    fun themes(seen: List<Concept>, training: PuzzleTraining, bank: PuzzleBank, nowMs: Long): List<ThemeReview> = emptyList()
}
