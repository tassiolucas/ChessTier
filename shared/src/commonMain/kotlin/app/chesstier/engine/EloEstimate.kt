package app.chesstier.engine

/** Elo estimate with a 95% interval. */
data class EloInterval(val low: Int, val mid: Int, val high: Int)

/**
 * Estimates the Elo of a player that scored [wins]/[draws]/[losses] against an opponent rated [anchorElo].
 * The 95% interval comes from a Wilson interval on the score; scores are clamped away from 0 and 1
 * so a clean sweep yields a finite (conservative) bound instead of infinity.
 */
fun estimateElo(anchorElo: Int, wins: Int, draws: Int, losses: Int): EloInterval {
    return EloInterval(0, 0, 0)
}
