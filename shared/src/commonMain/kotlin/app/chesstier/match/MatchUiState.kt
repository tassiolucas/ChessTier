package app.chesstier.match

import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.game.opposite

/** Opponent portrait pose during a match: waiting for the player, or calculating a reply. */
enum class MatchPose { Idle, Thinking }

/**
 * Everything the match screen shows, derived from the game state; the screen only draws it.
 * Clocks are whole seconds; [runningSide] is null when no game is being played.
 */
data class MatchUiState(
    val floor: Int,
    val opponentName: String,
    val userColor: PlayerColor,
    val pose: MatchPose,
    val runningSide: PlayerColor?,
    val userClockSeconds: Int,
    val opponentClockSeconds: Int,
    val moves: List<String>,
    /** Key-moment review on screen: the board shows a past position, so live game chrome (clocks, move bar) is hidden. */
    val reviewing: Boolean = false,
    /** The face the reaction engine asks for (#622); null = the [pose] decides. */
    val expression: app.chesstier.coach.reaction.Expression? = null,
) {
    val showClocks: Boolean get() = !reviewing
    val showMoveBar: Boolean get() = !reviewing

    val yourTurn: Boolean get() = runningSide == userColor
    val userClockRunning: Boolean get() = runningSide == userColor
    val opponentClockRunning: Boolean get() = runningSide == userColor.opposite()

    companion object {
        /** The side to move at [fen], or null if the FEN is unusable. */
        fun sideToMove(fen: String?): PlayerColor? {
            val game = fen?.let { runCatching { ChessGame.fromFen(it) }.getOrNull() } ?: return null
            return if (game.sideToMove == 'w') PlayerColor.WHITE else PlayerColor.BLACK
        }

        /** Thinking exactly while a live game waits for the opponent's move. */
        fun poseOf(gameActive: Boolean, sideToMove: PlayerColor?, userColor: PlayerColor?): MatchPose =
            if (gameActive && sideToMove != null && userColor != null && sideToMove != userColor) MatchPose.Thinking
            else MatchPose.Idle

        fun of(
            floor: Int,
            opponentName: String,
            userColor: PlayerColor,
            gameActive: Boolean,
            fen: String?,
            whiteMs: Long,
            blackMs: Long,
            moves: List<String>,
            reviewing: Boolean = false,
        ): MatchUiState {
            val side = sideToMove(fen)
            val userMs = if (userColor == PlayerColor.WHITE) whiteMs else blackMs
            val opponentMs = if (userColor == PlayerColor.WHITE) blackMs else whiteMs
            return MatchUiState(
                floor = floor,
                opponentName = opponentName,
                userColor = userColor,
                pose = poseOf(gameActive, side, userColor),
                runningSide = side.takeIf { gameActive },
                userClockSeconds = secondsOf(userMs),
                opponentClockSeconds = secondsOf(opponentMs),
                moves = moves,
                reviewing = reviewing,
            )
        }

        private fun secondsOf(ms: Long): Int = (ms.coerceAtLeast(0) / 1000).toInt()
    }
}

/**
 * Read-only navigation over the move history. [viewed] is the ply on show (0 = start position),
 * or null while following the live game. The game itself is never touched.
 */
data class HistoryCursor(val moveCount: Int = 0, val viewed: Int? = null) {
    init {
        require(moveCount >= 0) { "moveCount must not be negative" }
        require(viewed == null || viewed in 0 until moveCount) { "viewed $viewed is not a past ply of $moveCount" }
    }

    val isLive: Boolean get() = viewed == null
    val shownPly: Int get() = viewed ?: moveCount

    /** Shows [ply]; the last ply (or beyond) means the live position again. */
    fun navigateTo(ply: Int): HistoryCursor =
        if (ply >= moveCount) copy(viewed = null) else copy(viewed = ply.coerceAtLeast(0))

    /** A move was played or taken back: back to the live position. */
    fun withMoveCount(count: Int): HistoryCursor = if (count == moveCount) this else HistoryCursor(count)
}

/** Board placement after the first [ply] moves of [sanMoves] from the start; null if a move does not parse. */
fun placementAtPly(sanMoves: List<String>, ply: Int): String? {
    val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
    for (san in sanMoves.take(ply)) {
        val move = game.parseMove(san) ?: return null
        if (!game.applyMove(move)) return null
    }
    return game.placement
}
