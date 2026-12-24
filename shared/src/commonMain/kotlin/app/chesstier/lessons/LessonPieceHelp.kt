package app.chesstier.lessons

import app.chesstier.insight.PieceType

/**
 * Lessons whose positions mix pieces (Sarah 1: rook, bishop, queen; Sarah 2: knight, king, pawn) cannot have one error
 * help for the whole lesson: it has to be about the piece of the position (AC-AUL-47, #968).
 */
object LessonPieceHelp {
    private val pieceThemes = setOf(LessonTheme.PIECE_LINES, LessonTheme.KNIGHT_MOVES)

    /** The piece the error help must speak of; null = the lesson's own help line (the theme is not about pieces). */
    fun forPiece(theme: LessonTheme, piece: Char?): PieceType? =
        if (theme in pieceThemes && piece != null) PieceType.entries.firstOrNull { it.letter == piece.lowercaseChar() } else null

    /**
     * True when the move [uci] goes further than one square in any direction (AC-AUL-48, #994). The king's "too far"
     * line must only follow such a move; a one-square step that is merely not the answer gets its own line.
     */
    fun isFarMove(uci: String): Boolean {
        if (uci.length < 4) return false
        val dx = kotlin.math.abs(uci[0] - uci[2])
        val dy = kotlin.math.abs(uci[1] - uci[3])
        return maxOf(dx, dy) > 1
    }
}
