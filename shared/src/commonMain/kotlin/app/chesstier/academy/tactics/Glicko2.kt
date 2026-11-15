package app.chesstier.academy.tactics

import kotlinx.serialization.Serializable

/** One game against an opponent: [score] 1.0 win, 0.5 draw, 0.0 loss. */
data class Glicko2Result(val opponentRating: Double, val opponentDeviation: Double, val score: Double)

@Serializable
data class Glicko2Rating(val rating: Double = 1500.0, val deviation: Double = 350.0, val volatility: Double = 0.06) {
    fun update(results: List<Glicko2Result>, tau: Double = 0.5): Glicko2Rating = this
    /** One puzzle: the puzzle is an opponent with a fixed rating and a small deviation. */
    fun afterPuzzle(puzzleRating: Int, solvedClean: Boolean): Glicko2Rating = this
}
