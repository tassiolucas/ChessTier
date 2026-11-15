package app.chesstier.academy.endgames

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** Where the game stands from the player's point of view. */
enum class EndgameStatus { PLAYING, WON, DRAWN, LOST }

/** One attempt at a lesson: the player moves from [startFen] (side to move), the opponent answers. */
class EndgameSession(private val startFen: String, val goal: EndgameGoal, private val judge: EndgameJudge) {
    var game: ChessGame = ChessGame.fromFen(startFen); private set
    var status: EndgameStatus = EndgameStatus.PLAYING; private set

    /** Plays the player's move and judges it; null when the move is illegal or the game is over. */
    suspend fun play(move: Move): EndgameJudgement? = null

    /** Applies the opponent's reply (from the engine). */
    fun applyOpponent(move: Move) {}

    fun reset() {}

    val achieved: Boolean get() = false

    companion object {
        const val DRAW_HOLD_MOVES = 12
    }
}
