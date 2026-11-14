package app.chesstier.lesson

import app.chesstier.chess.Move
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.puzzle.PuzzleRating
import app.chesstier.puzzle.PuzzleSession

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
    val results: List<PracticeResult> get() = TODO()
    val session: PuzzleSession? get() = TODO()
    val finished: Boolean get() = TODO()

    fun attempt(move: Move): PuzzleAttempt = TODO()
    fun hint(): PuzzleHint? = TODO()
    /** Moves on after a solved puzzle. */
    fun advance(): Unit = TODO()
}
