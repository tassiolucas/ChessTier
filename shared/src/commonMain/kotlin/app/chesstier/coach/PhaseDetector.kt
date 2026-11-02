package app.chesstier.coach

import app.chesstier.chess.ChessGame

object PhaseDetector {
    fun detect(game: ChessGame, moveCount: Int): CoachPhase {
        val pieces = game.placement.count { it.isLetter() }
        return when {
            moveCount < 16 -> CoachPhase.OPENING
            pieces <= 12 -> CoachPhase.ENDGAME
            else -> CoachPhase.MIDDLEGAME
        }
    }
}
