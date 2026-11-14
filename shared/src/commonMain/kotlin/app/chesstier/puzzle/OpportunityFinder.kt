package app.chesstier.puzzle

import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.analysis.winPercent
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlinx.serialization.Serializable

@Serializable
/** A tactic that was on the board in a played game. [found] tells whether the player played [solutionUci]. */
data class GamePuzzle(val fen: String, val solutionUci: String, val concept: Concept, val found: Boolean)

/**
 * Spots puzzle-worthy positions in a played game, with the Lichess idea: the best move wins clearly and the
 * runner-up does not (a unique solution), and the engine's best line has a name the coach can teach.
 */
object OpportunityFinder {
    /** Win chance (%) the best line must give the mover. */
    private const val MIN_WIN_PCT = 70.0

    /** Win-chance gap (points) between the 1st and 2nd line; same bar as an "only move" in the classifier. */
    private const val MIN_GAP = 30.0

    private val teachable = setOf(
        Concept.FORK, Concept.PIN, Concept.SKEWER, Concept.DISCOVERED_ATTACK, Concept.CAPTURES_HANGING, Concept.CHECKMATE,
    )

    fun find(analysis: MoveAnalysis): GamePuzzle? {
        val lines = analysis.before.lines
        val best = lines.firstOrNull() ?: return null
        val second = lines.getOrNull(1) ?: return null
        val solution = best.pvUci.firstOrNull() ?: return null
        val bestWin = winPct(best, analysis.mover)
        if (bestWin < MIN_WIN_PCT || bestWin - winPct(second, analysis.mover) < MIN_GAP) return null
        val concept = conceptOf(analysis, best, solution) ?: return null
        return GamePuzzle(analysis.fenBefore, solution, concept, found = analysis.uci == solution)
    }

    private fun winPct(line: Line, mover: Side): Double = winPercent(line.eval.forSide(mover).asCp())

    private fun conceptOf(analysis: MoveAnalysis, best: Line, solution: String): Concept? {
        if ((best.eval.forSide(analysis.mover).mate ?: 0) > 0) return Concept.CHECKMATE
        val insight = InsightBuilder.build(analysis.fenBefore, solution, quality = MoveQuality.BEST)
        return insight.concepts.firstOrNull { it.concept in teachable }?.concept
    }
}
