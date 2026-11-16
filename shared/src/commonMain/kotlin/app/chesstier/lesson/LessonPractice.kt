package app.chesstier.lesson

import app.chesstier.chess.Move
import app.chesstier.puzzle.LichessThemes
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.puzzle.PuzzleRating
import app.chesstier.puzzle.PuzzleSession
import kotlin.math.roundToInt

/** Outcome of one puzzle served by a practice step. */
data class PracticeResult(val puzzleId: String, val clean: Boolean)

/** Runs a [LessonStep.Practice]: serves up to `count` puzzles of the theme, one after another. */
class LessonPractice(
    private val step: LessonStep.Practice,
    private val bank: PuzzleBank,
    rating: PuzzleRating,
    solved: Set<String>,
) {
    var rating: PuzzleRating = rating
        private set
    private val done = mutableListOf<PracticeResult>()
    private val seen = solved.toMutableSet()
    private val concept = LichessThemes.concept(step.theme)

    var session: PuzzleSession? = null
        private set
    val results: List<PracticeResult> get() = done.toList()
    val finished: Boolean get() = session == null

    init { serve() }

    fun attempt(move: Move): PuzzleAttempt = session?.attempt(move) ?: PuzzleAttempt.Illegal

    fun hint(): PuzzleHint? = session?.hint()

    /** Moves on after a solved puzzle: records it, updates the rating and serves the next one. */
    fun advance() {
        val current = session?.takeIf { it.isSolved } ?: return
        done += PracticeResult(current.puzzle.id, current.isClean)
        rating = rating.after(current.puzzle.rating, current.isClean)
        serve()
    }

    private fun serve() {
        session = null
        if (concept == null) return
        while (done.size < step.count) {
            val puzzle = bank.next(concept, rating.rating.roundToInt(), seen) ?: return
            seen += puzzle.id
            PuzzleSession.of(puzzle)?.let { session = it; return }
        }
    }
}
