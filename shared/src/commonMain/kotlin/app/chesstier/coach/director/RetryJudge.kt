package app.chesstier.coach.director

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.winPercent
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** How the new attempt after "try again" compares with the engine's lines (#63). */
enum class RetryVerdict { BEST, GOOD, WORSE }

/**
 * Judges the move the player tries after taking back a mistake. "Good" = among the engine's lines
 * with a small win-chance loss against the best (same tolerance as the role-swap challenge, #64).
 * Pure: built from the analysis of the mistaken move, looks at the position before it.
 */
class RetryJudge private constructor(
    private val bestUci: String,
    private val acceptedUci: Set<String>,
    val bestSan: String,
) {
    fun judge(uci: String): RetryVerdict = when (uci) {
        bestUci -> RetryVerdict.BEST
        in acceptedUci -> RetryVerdict.GOOD
        else -> RetryVerdict.WORSE
    }

    companion object {
        /** Win-chance points a move may lose against the best and still count. */
        const val DEFAULT_TOLERANCE = 5.0

        /** null = no usable best move in the position before the mistake. */
        fun from(mistake: MoveAnalysis, tolerance: Double = DEFAULT_TOLERANCE): RetryJudge? {
            val game = runCatching { ChessGame.fromFen(mistake.fenBefore) }.getOrNull() ?: return null
            val lines = mistake.before.lines
            val bestWin = lines.firstOrNull()?.let { winPercent(it.eval.forSide(mistake.mover).asCp()) } ?: return null
            val accepted = lines
                .filter { bestWin - winPercent(it.eval.forSide(mistake.mover).asCp()) <= tolerance }
                .mapNotNull { it.pvUci.firstOrNull() }
                .filter { uci -> Move.fromUci(uci)?.let(game::isLegal) == true }
            val best = accepted.firstOrNull() ?: return null
            return RetryJudge(best, accepted.toSet(), game.san(Move.fromUci(best) ?: return null))
        }
    }
}
