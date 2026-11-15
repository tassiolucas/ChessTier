package app.chesstier.game

import app.chesstier.engine.EngineKind
import app.chesstier.engine.MAIA_BINS
import app.chesstier.engine.OPPONENT_ELO_MAX
import app.chesstier.engine.OpponentSpec
import app.chesstier.engine.STOCKFISH_ELO_MAX
import app.chesstier.engine.STOCKFISH_ELO_MIN
import app.chesstier.engine.maiaBinFor
import app.chesstier.engine.opponentFor
import app.chesstier.journey.CommonBoardSet

/** Colour the player asks for in a free match; [RANDOM] is resolved when the match is marked. */
enum class FreeMatchColor { WHITE, BLACK, RANDOM }

/** Everything the player picks before a free match (#269). [clock] null = rising clock, nobody loses on time. */
data class FreeMatchSetup(
    val engine: EngineKind,
    val elo: Int,
    val color: FreeMatchColor,
    val board: CommonBoardSet,
    val clock: TimeControl? = null,
)

/** Elo range [kind] can be offered at in the free match picker. */
fun freeEloRange(kind: EngineKind): IntRange = when (kind) {
    EngineKind.HUMAN_MAIA -> MAIA_BINS.first()..MAIA_BINS.last()
    EngineKind.STOCKFISH -> 0..OPPONENT_ELO_MAX
}

/**
 * Opponent of a free match: the chosen [kind] at the Elo it can actually play.
 * Maia snaps to its rating bins; Stockfish below 1100 is the weakened beginner, from 1100 up it never plays under 1320 (UCI_Elo floor).
 */
fun freeOpponentSpec(kind: EngineKind, elo: Int): OpponentSpec = when (kind) {
    EngineKind.HUMAN_MAIA -> {
        val bin = maiaBinFor(elo.coerceIn(freeEloRange(kind)))
        OpponentSpec(kind, bin, bin, 8, "Maia $bin.")
    }
    EngineKind.STOCKFISH ->
        if (elo < MAIA_BINS.first()) opponentFor(elo)
        else {
            val target = elo.coerceIn(STOCKFISH_ELO_MIN, STOCKFISH_ELO_MAX)
            OpponentSpec(kind, target, 1900, 20, "Stockfish Elo $target.")
        }
}
