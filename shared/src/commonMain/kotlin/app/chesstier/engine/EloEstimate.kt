package app.chesstier.engine

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Elo estimate with a 95% interval. */
data class EloInterval(val low: Int, val mid: Int, val high: Int)

private const val Z95 = 1.96

/**
 * Estimates the Elo of a player that scored [wins]/[draws]/[losses] against an opponent rated [anchorElo].
 * The 95% interval comes from a Wilson interval on the score; scores are clamped away from 0 and 1
 * so a clean sweep yields a finite (conservative) bound instead of infinity.
 */
fun estimateElo(anchorElo: Int, wins: Int, draws: Int, losses: Int): EloInterval {
    val n = wins + draws + losses
    require(n > 0) { "no games" }
    val p = (wins + draws / 2.0) / n
    val z2 = Z95 * Z95
    val centre = (p + z2 / (2 * n)) / (1 + z2 / n)
    val half = Z95 * sqrt(p * (1 - p) / n + z2 / (4.0 * n * n)) / (1 + z2 / n)
    return EloInterval(
        low = anchorElo + eloDiff(centre - half, n),
        mid = anchorElo + eloDiff(p, n),
        high = anchorElo + eloDiff(centre + half, n),
    )
}

/** Logistic Elo difference for a score, clamped to [0.5/n, 1 - 0.5/n] so sweeps stay finite. */
private fun eloDiff(score: Double, n: Int): Int {
    val eps = 0.5 / n
    val s = min(max(score, eps), 1 - eps)
    return (-400 * log10(1 / s - 1)).roundToInt()
}
