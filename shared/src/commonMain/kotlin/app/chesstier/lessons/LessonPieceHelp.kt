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
}
