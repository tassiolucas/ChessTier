package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.puzzle.PuzzleSession

class TacticsRun(positions: List<app.chesstier.puzzle.LessonPosition>, rating: Glicko2Rating) {
    var rating: Glicko2Rating = rating
        private set
    val current: PuzzleSession? get() = null
    val finished: Boolean get() = false
    val results: List<Pair<String, Boolean>> get() = emptyList()
    fun attempt(move: Move): PuzzleAttempt = PuzzleAttempt.Illegal
    fun hint(): PuzzleHint? = null
    fun advance() {}
    fun giveUp() {}
}
