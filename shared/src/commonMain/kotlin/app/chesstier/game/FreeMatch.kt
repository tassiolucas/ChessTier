package app.chesstier.game

import app.chesstier.engine.EngineKind
import app.chesstier.engine.OpponentSpec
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

/** Opponent of a free match: the chosen [kind] at the Elo it can actually play. */
fun freeOpponentSpec(kind: EngineKind, elo: Int): OpponentSpec = opponentFor(elo)
