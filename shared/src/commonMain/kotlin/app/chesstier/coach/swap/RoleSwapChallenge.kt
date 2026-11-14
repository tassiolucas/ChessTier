package app.chesstier.coach.swap

import app.chesstier.analysis.ClassifierThresholds
import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.Side
import app.chesstier.analysis.winPercent
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** Why the opponent's reply is worth a "sit in my seat" challenge. */
enum class RefutationKind { MATE, MATERIAL, WIN_CHANCE }

sealed interface SwapAttempt {
    /** The engine's best move. */
    data object Best : SwapAttempt

    /** Not the best, but within tolerance of it. */
    data object Accepted : SwapAttempt

    data object Wrong : SwapAttempt
}

/**
 * The player sits in the opponent's seat and looks for the move that punishes their own mistake.
 * Pure domain: built from a [MoveAnalysis]; the challenge move never enters the game history.
 */
class RoleSwapChallenge private constructor(
    /** Position after the player's mistake; the player now plays [solver]. */
    val fen: String,
    val solver: Side,
    val kind: RefutationKind,
    val bestUci: String,
    val bestSan: String,
    /** Every move within tolerance of the best, best first. */
    val acceptedUci: List<String>,
    val mistakeSan: String,
) {
    fun attempt(move: Move): SwapAttempt {
        val uci = move.uci()
        return when {
            uci == bestUci -> SwapAttempt.Best
            uci in acceptedUci -> SwapAttempt.Accepted
            else -> SwapAttempt.Wrong
        }
    }

    companion object {
        /** Win-chance points (solver's view) a move may lose against the best and still count. */
        const val DEFAULT_TOLERANCE = 5.0

        /** Roughly a minor piece. */
        const val MATERIAL_SWING_CP = 300

        /** Null when the mistake has no concrete refutation, or the analysis holds an illegal move. */
        fun from(analysis: MoveAnalysis, tolerance: Double = DEFAULT_TOLERANCE): RoleSwapChallenge? {
            val kind = refutationKind(analysis) ?: return null
            val solver = if (analysis.mover == Side.WHITE) Side.BLACK else Side.WHITE
            val game = runCatching { ChessGame.fromFen(analysis.fenAfter) }.getOrNull() ?: return null
            val lines = analysis.after.lines
            val best = lines.firstOrNull() ?: return null
            val bestWin = winFor(best, solver)
            val accepted = lines
                .filter { bestWin - winFor(it, solver) <= tolerance }
                .mapNotNull { line -> line.pvUci.firstOrNull() }
            val bestMove = accepted.firstOrNull()?.let(Move::fromUci)?.takeIf(game::isLegal) ?: return null
            val legalAccepted = accepted.filter { uci -> Move.fromUci(uci)?.let(game::isLegal) == true }
            return RoleSwapChallenge(
                fen = analysis.fenAfter,
                solver = solver,
                kind = kind,
                bestUci = bestMove.uci(),
                bestSan = game.san(bestMove),
                acceptedUci = legalAccepted,
                mistakeSan = analysis.san,
            )
        }

        private fun winFor(line: Line, side: Side): Double = winPercent(line.eval.forSide(side).asCp())

        private fun refutationKind(a: MoveAnalysis): RefutationKind? {
            val afterEval = a.after.best?.eval?.forSide(a.mover) ?: return null
            val beforeEval = a.before.best?.eval?.forSide(a.mover) ?: return null
            val swing = beforeEval.asCp() - afterEval.asCp()
            return when {
                afterEval.mate != null && afterEval.mate < 0 -> RefutationKind.MATE
                swing >= MATERIAL_SWING_CP -> RefutationKind.MATERIAL
                a.winPctLoss >= ClassifierThresholds().mistake -> RefutationKind.WIN_CHANCE
                else -> null
            }
        }
    }
}
