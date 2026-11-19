package app.chesstier.puzzle

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept

sealed interface PuzzleAttempt {
    /** [reply] is the opponent's scripted answer; null when the puzzle ended. */
    data class Correct(val reply: Move?, val solved: Boolean) : PuzzleAttempt
    data object Wrong : PuzzleAttempt
    /** Not a legal move here: not a mistake, the caller just re-asks. */
    data object Illegal : PuzzleAttempt
}

/** Hints in steps: the theme, then the piece to move, then the move itself. */
sealed interface PuzzleHint {
    data class Theme(val concepts: Set<Concept>) : PuzzleHint
    data class FromSquare(val square: String) : PuzzleHint
    data class FullMove(val move: Move) : PuzzleHint
}

/**
 * One run through a [Puzzle]: the player plays the even solution plies, the odd ones are scripted replies.
 * Any checkmate also counts as the answer, so alternative mates are accepted.
 */
class PuzzleSession private constructor(val puzzle: Puzzle, private val script: List<Move>, private val game: ChessGame) {
    private var ply = 0
    private var hintLevel = 0
    var mistakes: Int = 0
        private set
    var hintsUsed: Int = 0
        private set
    var isSolved: Boolean = false
        private set

    /** Solved without a wrong move or a hint: what feeds the rating and the review queue. */
    val isClean: Boolean get() = mistakes == 0 && hintsUsed == 0

    fun fen(): String = game.fen()

    /** The side the player moves for: fixed by the puzzle's first position, so it never flips as plies are played (#493). */
    val playerIsWhite: Boolean = puzzle.fen.split(' ').getOrNull(1) != "b"

    fun attempt(move: Move): PuzzleAttempt {
        if (isSolved || !game.isLegal(move)) return PuzzleAttempt.Illegal
        val after = game.copy().also { it.applyMove(move) }
        if (move != script[ply] && !after.isCheckmate()) {
            mistakes++
            return PuzzleAttempt.Wrong
        }
        game.applyMove(move)
        hintLevel = 0
        ply++
        val solved = ply >= script.size || after.isCheckmate()
        if (solved) {
            isSolved = true
            return PuzzleAttempt.Correct(reply = null, solved = true)
        }
        val reply = script[ply]
        game.applyMove(reply)
        ply++
        return PuzzleAttempt.Correct(reply, solved = false)
    }

    /** Next step of help for the current move, or null once the move itself was shown. */
    fun hint(): PuzzleHint? {
        if (isSolved) return null
        val expected = script[ply]
        val hint = when (hintLevel) {
            0 -> PuzzleHint.Theme(puzzle.concepts)
            1 -> PuzzleHint.FromSquare(expected.from)
            2 -> PuzzleHint.FullMove(expected)
            else -> return null
        }
        hintLevel++
        hintsUsed++
        return hint
    }

    companion object {
        /** Boundary: null when the puzzle's FEN or solution is not playable. */
        fun of(puzzle: Puzzle): PuzzleSession? {
            val game = runCatching { ChessGame.fromFen(puzzle.fen) }.getOrNull() ?: return null
            val script = puzzle.solution.map { Move.fromUci(it) ?: return null }
            if (script.isEmpty()) return null
            val probe = game.copy()
            if (script.any { !probe.applyMove(it) }) return null
            return PuzzleSession(puzzle, script, game)
        }
    }
}
