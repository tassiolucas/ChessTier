package app.chesstier.coach.director

import app.chesstier.insight.Concept

/** One rung of the hint ladder (#63). [arrow] is only set on the last rung. */
data class Hint(val level: Int, val text: String, val squares: Set<String>, val arrow: BoardArrow?)

object HintLadder {
    /** Skeleton: real rungs come after the red test. */
    fun from(fenBefore: String, bestUci: String, reason: Concept?): List<Hint>? = null
}
