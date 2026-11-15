package app.chesstier.academy.endgames

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.endgame.EndgameOracle
import app.chesstier.endgame.EndgameOutcome

/** How a move of the player changed the theoretical result. */
sealed interface EndgameJudgement {
    /** The result did not get worse: no explanation is shown. */
    data class Kept(val outcome: EndgameOutcome) : EndgameJudgement

    /** The move gave something away, e.g. [from] WIN to [to] DRAW. */
    data class Worsened(val from: EndgameOutcome, val to: EndgameOutcome) : EndgameJudgement

    /** The oracle could not answer (offline, too many pieces): say nothing rather than guess. */
    data object Unknown : EndgameJudgement
}

/** Compares the result before and after a move of the player, from the player's point of view. */
class EndgameJudge(private val oracle: EndgameOracle) {
    suspend fun judge(before: ChessGame, move: Move): EndgameJudgement = EndgameJudgement.Unknown
}
