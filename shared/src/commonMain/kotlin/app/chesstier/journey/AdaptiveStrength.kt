package app.chesstier.journey

import app.chesstier.analysis.MoveQuality

/**
 * Challenge engine strength: starts in the middle of the floor's Elo band and follows how the player is doing,
 * always inside the band (the player is told this before the first move).
 */
object AdaptiveStrength {
    private const val STEPS_PER_BAND = 8

    fun start(opponent: Opponent): Int = (opponent.eloMin + opponent.eloMax) / 2

    fun next(current: Int, opponent: Opponent, playerMove: MoveQuality): Int {
        val step = (opponent.eloMax - opponent.eloMin) / STEPS_PER_BAND
        val delta = when (playerMove) {
            MoveQuality.BEST, MoveQuality.ONLY_MOVE -> step
            MoveQuality.EXCELLENT -> step / 2
            MoveQuality.MISTAKE -> -step / 2
            MoveQuality.BLUNDER -> -step
            MoveQuality.BOOK, MoveQuality.GOOD, MoveQuality.INACCURACY -> 0
        }
        return (current + delta).coerceIn(opponent.eloMin, opponent.eloMax)
    }
}
