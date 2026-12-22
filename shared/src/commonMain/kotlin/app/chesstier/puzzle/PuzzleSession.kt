package app.chesstier.puzzle

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.insight.PieceType

sealed interface PuzzleAttempt {
    /** [reply] is the opponent's scripted answer; null when the puzzle ended. */
    data class Correct(val reply: Move?, val solved: Boolean) : PuzzleAttempt
    data object Wrong : PuzzleAttempt
    /** Not a legal move here: not a mistake, the caller just re-asks. */
    data object Illegal : PuzzleAttempt
}

/** What the player is after in a puzzle position, for the first rung of the hint ladder (#63, #480). */
enum class PuzzleObjective { MATE, WIN_MATERIAL, PROMOTE, BEST_MOVE }

/** A piece and its worth in pawns (queen = 9, rook = 5, bishop and knight = 3, pawn = 1). */
data class PieceWorth(val piece: PieceType, val points: Int)

/** Hints in steps: the goal (or theme), then the piece to move, then the move itself. */
sealed interface PuzzleHint {
    /** Rung 1 when the puzzle has no bank concept (every lesson position): the goal and the worth of the pieces involved. */
    data class Goal(val objective: PuzzleObjective, val worth: List<PieceWorth>) : PuzzleHint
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
    /** Right moves the player has made so far (the scripted replies are not counted). */
    var playerMoves: Int = 0
        private set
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

    /** The move the puzzle waits for now (the player's next scripted move); null once solved. */
    fun expectedMove(): Move? = if (isSolved) null else script.getOrNull(ply)

    /** The piece (lower case letter) that makes the move the puzzle waits for, read from the live position; null once solved (AC-AUL-46). */
    fun expectedPiece(): Char? = expectedMove()?.let { game.pieceAt(it.from) }?.lowercaseChar()

    /** The moves left in the line, the player's and the scripted replies, in play order; empty once solved (#619). */
    fun remainingLine(): List<Move> = if (isSolved) emptyList() else script.drop(ply)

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
        playerMoves++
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
            0 -> if (puzzle.concepts.isEmpty()) goal(expected) else PuzzleHint.Theme(puzzle.concepts)
            1 -> PuzzleHint.FromSquare(expected.from)
            2 -> PuzzleHint.FullMove(expected)
            else -> return null
        }
        hintLevel++
        hintsUsed++
        return hint
    }

    private fun goal(expected: Move): PuzzleHint.Goal {
        val mover = game.pieceAt(expected.from)?.let(PieceType::of)
        val captured = game.pieceAt(expected.to)?.let(PieceType::of)
        val objective = when {
            endsInMate() -> PuzzleObjective.MATE
            expected.promotion != null -> PuzzleObjective.PROMOTE
            captured != null -> PuzzleObjective.WIN_MATERIAL
            else -> PuzzleObjective.BEST_MOVE
        }
        val worth = listOfNotNull(mover, captured).distinct().filter { it != PieceType.KING }
            .map { PieceWorth(it, it.value / 100) }.sortedByDescending { it.points }
        return PuzzleHint.Goal(objective, worth)
    }

    /** True when playing the whole script ends in checkmate (mate in one, two, ...). */
    private fun endsInMate(): Boolean {
        val probe = game.copy()
        script.drop(ply).forEach { probe.applyMove(it) }
        return probe.isCheckmate()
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
