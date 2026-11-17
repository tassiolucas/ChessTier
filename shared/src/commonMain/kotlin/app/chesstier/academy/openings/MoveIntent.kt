package app.chesstier.academy.openings

/** Why a move of an opening line is played, in the few ideas a beginner can follow. */
enum class IntentKind { CASTLE_SHORT, CASTLE_LONG, PROMOTION, CHECK, CAPTURE, CENTER_PAWN, PAWN_PUSH, DEVELOP_KNIGHT, DEVELOP_BISHOP, QUEEN, ROOK, KING, PIECE }

/** [white] is the side that plays; [square] is where the piece lands (castling uses the king's square). */
data class MoveIntent(val kind: IntentKind, val white: Boolean, val square: String)

object MoveIntents {
    /** The intent of [san] played in [fenBefore]; null when the move is not legal there. */
    fun of(fenBefore: String, san: String): MoveIntent? = null
}
