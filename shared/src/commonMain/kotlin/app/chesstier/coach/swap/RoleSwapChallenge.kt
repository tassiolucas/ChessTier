package app.chesstier.coach.swap

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.Side
import app.chesstier.chess.Move

/** Why the opponent's reply is worth a "sit in my seat" challenge. */
enum class RefutationKind { MATE, MATERIAL, WIN_CHANCE }

sealed interface SwapAttempt {
    /** The engine's best move. */
    data object Best : SwapAttempt

    /** Not the best, but within tolerance of it. */
    data object Accepted : SwapAttempt

    data object Wrong : SwapAttempt
}

class RoleSwapChallenge private constructor(
    /** Position after the player's mistake; the player now plays [solver]. */
    val fen: String,
    val solver: Side,
    val kind: RefutationKind,
    val bestUci: String,
    val bestSan: String,
    val acceptedUci: List<String>,
    val mistakeSan: String,
) {
    fun attempt(move: Move): SwapAttempt = SwapAttempt.Wrong

    companion object {
        const val DEFAULT_TOLERANCE = 5.0
        const val MATERIAL_SWING_CP = 300

        fun from(analysis: MoveAnalysis, tolerance: Double = DEFAULT_TOLERANCE): RoleSwapChallenge? = null
    }
}
