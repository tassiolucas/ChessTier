package app.chesstier.puzzle

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.insight.Concept

/** A tactic that was on the board in a played game. [found] tells whether the player played [solutionUci]. */
data class GamePuzzle(val fen: String, val solutionUci: String, val concept: Concept, val found: Boolean)

object OpportunityFinder {
    fun find(analysis: MoveAnalysis): GamePuzzle? = null
}
