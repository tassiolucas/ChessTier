package app.chesstier.puzzle

import app.chesstier.chess.Move

sealed interface PuzzleAttempt {
    /** [reply] is the opponent's scripted answer, null when the puzzle ended. */
    data class Correct(val reply: Move?, val solved: Boolean) : PuzzleAttempt
    data object Wrong : PuzzleAttempt
    data object Illegal : PuzzleAttempt
}

sealed interface PuzzleHint {
    data class Theme(val concepts: Set<app.chesstier.insight.Concept>) : PuzzleHint
    data class FromSquare(val square: String) : PuzzleHint
    data class FullMove(val move: Move) : PuzzleHint
}

class PuzzleSession private constructor(val puzzle: Puzzle) {
    var mistakes: Int = 0
        private set
    var hintsUsed: Int = 0
        private set
    val isSolved: Boolean get() = false
    val isClean: Boolean get() = false

    fun fen(): String = puzzle.fen
    fun attempt(move: Move): PuzzleAttempt = PuzzleAttempt.Illegal
    fun hint(): PuzzleHint? = null

    companion object {
        fun of(puzzle: Puzzle): PuzzleSession? = PuzzleSession(puzzle)
    }
}
