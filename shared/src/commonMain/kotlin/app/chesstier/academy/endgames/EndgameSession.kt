package app.chesstier.academy.endgames

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** Where the game stands from the player's point of view. */
enum class EndgameStatus { PLAYING, WON, DRAWN, LOST }

/** One attempt at a lesson: the player moves from [startFen] (side to move), the opponent answers. */
class EndgameSession(private val startFen: String, val goal: EndgameGoal, private val judge: EndgameJudge) {
    private val playerSide = startFen.split(' ')[1].single()

    var game: ChessGame = ChessGame.fromFen(startFen); private set
    var status: EndgameStatus = EndgameStatus.PLAYING; private set
    private var heldMoves = 0
    private var gaveAway = false

    /** Plays the player's move and judges it; null when the move is illegal or the game is over. */
    suspend fun play(move: Move): EndgameJudgement? {
        if (status != EndgameStatus.PLAYING || !game.isLegal(move)) return null
        val judgement = judge.judge(game, move)
        record(move)
        game.applyMove(move)
        heldMoves++
        if (judgement is EndgameJudgement.Worsened) gaveAway = true
        refreshStatus()
        return judgement
    }

    /** Applies the opponent's reply (from the engine). Ignored when illegal or the game is over. */
    fun applyOpponent(move: Move) {
        if (status != EndgameStatus.PLAYING || !game.isLegal(move)) return
        record(move)
        game.applyMove(move)
        refreshStatus()
    }

    /** SAN of every move played so far (player and opponent), in order; feeds the lesson's move bar. */
    val sans: List<String> get() = played.map { it.second }

    /** Board placement after the first [ply] moves of this attempt (0 = the lesson's start position). */
    fun placementAt(ply: Int): String {
        val replay = ChessGame.fromFen(startFen)
        played.take(ply).forEach { replay.applyMove(it.first) }
        return replay.placement
    }

    private val played = mutableListOf<Pair<Move, String>>()

    private fun record(move: Move) {
        played += move to game.san(move)
    }

    /** The game so far as one string (given-away flag, then the moves in UCI) that survives a configuration change (#609). */
    val saved: String get() = (if (gaveAway) "1" else "0") + played.joinToString("") { " " + it.first.uci() }

    /** Replays [saved] on a fresh session of the same lesson; stops at the first move that is not legal. The tablebase is not asked again. */
    fun restore(saved: String) {
        reset()
        val parts = saved.split(' ')
        for (uci in parts.drop(1).filter { it.isNotEmpty() }) {
            val move = Move.fromUci(uci)?.takeIf { game.isLegal(it) } ?: break
            if (game.sideToMove == playerSide) heldMoves++
            record(move)
            game.applyMove(move)
            refreshStatus()
        }
        gaveAway = parts.firstOrNull() == "1"
    }

    fun reset() {
        game = ChessGame.fromFen(startFen)
        played.clear()
        status = EndgameStatus.PLAYING
        heldMoves = 0
        gaveAway = false
    }

    val playerToMove: Boolean get() = status == EndgameStatus.PLAYING && game.sideToMove == playerSide

    /** WIN goals need the mate; DRAW goals need a draw or [DRAW_HOLD_MOVES] moves without giving the draw away. */
    val achieved: Boolean
        get() = when (goal) {
            EndgameGoal.WIN -> status == EndgameStatus.WON
            EndgameGoal.DRAW -> status == EndgameStatus.DRAWN || (status == EndgameStatus.PLAYING && !gaveAway && heldMoves >= DRAW_HOLD_MOVES)
        }

    private fun refreshStatus() {
        status = when {
            game.isCheckmate() -> if (game.sideToMove == playerSide) EndgameStatus.LOST else EndgameStatus.WON
            game.isStalemate() || game.isDrawByRule() -> EndgameStatus.DRAWN
            else -> EndgameStatus.PLAYING
        }
    }

    companion object {
        const val DRAW_HOLD_MOVES = 12
    }
}
