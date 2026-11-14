package app.chesstier.puzzle

import kotlinx.serialization.Serializable
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/** Training rating (simple Glicko-1 against a fixed-rating puzzle), separate from the match Elo. */
@Serializable
data class PuzzleRating(val rating: Double = 1500.0, val deviation: Double = 350.0) {
    /** One puzzle result; [solvedClean] means solved without a wrong move or hint. */
    fun after(puzzleRating: Int, solvedClean: Boolean): PuzzleRating {
        val expected = 1.0 / (1.0 + 10.0.pow((puzzleRating - rating) / 400.0))
        val precision = Q * Q * expected * (1.0 - expected)
        val newDeviation = 1.0 / sqrt(1.0 / (deviation * deviation) + precision)
        val score = if (solvedClean) 1.0 else 0.0
        return PuzzleRating(
            rating = rating + Q * newDeviation * newDeviation * (score - expected),
            deviation = maxOf(MIN_DEVIATION, newDeviation),
        )
    }

    private companion object {
        val Q = ln(10.0) / 400.0
        const val MIN_DEVIATION = 30.0
    }
}
