package app.chesstier.academy.openings

import app.chesstier.chess.ChessGame

/** Why a move of an opening line is played, in the few ideas a beginner can follow. */
enum class IntentKind { CASTLE_SHORT, CASTLE_LONG, PROMOTION, CHECK, CAPTURE, CENTER_PAWN, PAWN_PUSH, DEVELOP_KNIGHT, DEVELOP_BISHOP, QUEEN, ROOK, KING, PIECE }

/** [white] is the side that plays; [square] is where the piece lands (castling uses the king's square). */
data class MoveIntent(val kind: IntentKind, val white: Boolean, val square: String)

object MoveIntents {
    /** The intent of [san] played in [fenBefore]; null when the move is not legal there. */
    fun of(fenBefore: String, san: String): MoveIntent? {
        val game = ChessGame.fromFen(fenBefore)
        val move = game.parseMove(san) ?: return null
        val piece = game.pieceAt(move.from) ?: return null
        val white = piece.isUpperCase()
        val kind = kindOf(game, move.from, move.to, piece.lowercaseChar(), white, game.san(move))
        return MoveIntent(kind, white, move.to)
    }

    /** The conversation up to [ply] (1-based): the reply's intent after the move it answers, oldest first; empty at the start. */
    fun dialogue(replay: LineReplay, ply: Int): List<MoveIntent> =
        (maxOf(1, ply - 1)..minOf(ply, replay.sans.size)).mapNotNull { of(replay.fens[it - 1], replay.sans[it - 1]) }

    private fun kindOf(game: ChessGame, from: String, to: String, piece: Char, white: Boolean, san: String): IntentKind {
        val backRank = if (white) '1' else '8'
        return when {
            san.startsWith("O-O-O") -> IntentKind.CASTLE_LONG
            san.startsWith("O-O") -> IntentKind.CASTLE_SHORT
            san.contains('=') -> IntentKind.PROMOTION
            san.endsWith("+") || san.endsWith("#") -> IntentKind.CHECK
            game.pieceAt(to) != null || (piece == 'p' && from[0] != to[0]) -> IntentKind.CAPTURE
            piece == 'p' -> if (to[0] in "de" && to[1] in "45") IntentKind.CENTER_PAWN else IntentKind.PAWN_PUSH
            piece == 'n' && from[1] == backRank -> IntentKind.DEVELOP_KNIGHT
            piece == 'b' && from[1] == backRank -> IntentKind.DEVELOP_BISHOP
            piece == 'q' -> IntentKind.QUEEN
            piece == 'r' -> IntentKind.ROOK
            piece == 'k' -> IntentKind.KING
            else -> IntentKind.PIECE
        }
    }
}
