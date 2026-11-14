package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.random.Random

/** Below this Elo the opponent is Stockfish, which cannot play weaker than ~1320 by itself. */
const val WEAK_PLAY_ELO_CEILING = 1100

/** Probability of replacing the engine move by a random legal move at Elo 0. */
const val BLUNDER_RATE_AT_ZERO = 0.60

/** Probability at Elo 400 (the top of the first floor band). */
const val BLUNDER_RATE_AT_400 = 0.40

/**
 * Chance that the opponent ignores the engine and plays a random legal move.
 * Stockfish `Skill Level 0` still plays near 1300, so Elo below [WEAK_PLAY_ELO_CEILING]
 * gets deliberate mistakes on top of it. Linear: 0 -> 0.60, 400 -> 0.40, 1100 -> 0.
 */
fun blunderRateFor(elo: Int): Double = when {
    elo >= WEAK_PLAY_ELO_CEILING -> 0.0
    elo <= 0 -> BLUNDER_RATE_AT_ZERO
    elo <= 400 -> BLUNDER_RATE_AT_ZERO + (BLUNDER_RATE_AT_400 - BLUNDER_RATE_AT_ZERO) * elo / 400.0
    else -> BLUNDER_RATE_AT_400 * (WEAK_PLAY_ELO_CEILING - elo) / (WEAK_PLAY_ELO_CEILING - 400).toDouble()
}

/** Returns [engineMove], or with probability [blunderRate] a random legal move of [game]. */
fun applyWeakPlay(game: ChessGame, engineMove: Move, blunderRate: Double, random: Random): Move {
    if (blunderRate <= 0.0 || random.nextDouble() >= blunderRate) return engineMove
    return game.legalMoves().randomOrNull(random) ?: engineMove
}
