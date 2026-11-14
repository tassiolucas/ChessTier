package app.chesstier.coach.threat

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.chess.Move

/** What the opponent would do if it were his turn again: [move] wins [gainCp] (or mates) on [target]. */
data class Threat(val target: String, val move: Move, val gainCp: Int, val mate: Boolean)

class ThreatFinder(private val engine: AnalysisEngine, private val minGainCp: Int = 200) {
    /** [fen] is the position after the opponent's move (player to move). */
    suspend fun threatAfter(fen: String): Threat? = null
}
