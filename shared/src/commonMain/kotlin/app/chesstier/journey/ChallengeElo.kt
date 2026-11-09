package app.chesstier.journey

import kotlin.math.pow
import kotlin.math.roundToInt

object ChallengeElo {
    const val MIN_RATING = 100
    const val MAX_RATING = 3200
    private const val K = 40

    /** Classic Elo against the floor's engine rating. score: 1.0 win, 0.5 draw, 0.0 loss. A win never lowers the rating. */
    fun update(rating: Int, opponentElo: Int, score: Double): Int {
        require(score in 0.0..1.0) { "score out of range: $score" }
        val expected = 1.0 / (1.0 + 10.0.pow((opponentElo - rating) / 400.0))
        val next = rating + (K * (score - expected)).roundToInt()
        val lowest = if (score == 1.0) rating.coerceIn(MIN_RATING, MAX_RATING) else MIN_RATING
        return next.coerceIn(lowest, MAX_RATING)
    }
}
