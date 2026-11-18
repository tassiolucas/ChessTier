package app.chesstier.coach.director

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.winPercent
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.analysis.MoveQuality
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.coach.writer.BetterReasons
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.PieceType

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
    private val fenBefore: String,
) {
    fun judge(uci: String): RetryVerdict = when (uci) {
        bestUci -> RetryVerdict.BEST
        in acceptedUci -> RetryVerdict.GOOD
        else -> RetryVerdict.WORSE
    }

    /**
     * What the best move did that [uci] does not, as a phrase for "porque …": a concept the best move has and
     * the played one lacks (engine/detector facts, #61), else the piece it captured; null = nothing concrete to say.
     */
    fun whyBetter(uci: String): String? {
        val game = runCatching { ChessGame.fromFen(fenBefore) }.getOrNull() ?: return null
        val played = InsightBuilder.build(fenBefore, uci, isPlayer = true, quality = MoveQuality.GOOD, ply = 1).concepts.map { it.concept }.toSet()
        InsightBuilder.build(fenBefore, bestUci, isPlayer = true, quality = MoveQuality.BEST, ply = 1).concepts
            .firstOrNull { it.concept in MoveExplanation.BETTER_REASONS && it.concept !in played }
            ?.let { return BetterReasons.text(it.concept) }
        val captured = Move.fromUci(bestUci)?.let { game.pieceAt(it.to) }?.let(PieceType::of) ?: return null
        val playedCaptured = Move.fromUci(uci)?.let { game.pieceAt(it.to) }
        return if (playedCaptured == null) CoachLines.wins(captured) else null
    }

    companion object {
        /** Win-chance points a move may lose against the best and still count. */
        const val DEFAULT_TOLERANCE = 5.0

        /** A judge for a known right answer (a training line, #445): only [bestUci] counts. Null when it is not legal at [fenBefore]. */
        fun forLine(fenBefore: String, bestUci: String): RetryJudge? {
            val game = runCatching { ChessGame.fromFen(fenBefore) }.getOrNull() ?: return null
            val best = Move.fromUci(bestUci)?.takeIf(game::isLegal) ?: return null
            return RetryJudge(bestUci, setOf(bestUci), game.san(best), fenBefore)
        }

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
            return RetryJudge(best, accepted.toSet(), game.san(Move.fromUci(best) ?: return null), mistake.fenBefore)
        }
    }
}
