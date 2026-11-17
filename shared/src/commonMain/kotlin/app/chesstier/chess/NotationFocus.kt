package app.chesstier.chess

/** What a tapped notation token points at on the board. */
sealed interface NotationFocus {
    /** A bare square ("pelo f7"): the board flashes it. */
    data class Square(val square: String) : NotationFocus

    /** A move that is legal in the position shown: the board draws an arrow. */
    data class Move(val from: String, val to: String) : NotationFocus
}

/** Turns a notation token written in Portuguese (Cf3, exd5, O-O, f7) into a [NotationFocus]. */
object NotationTarget {
    private val SQUARE = Regex("[a-h][1-8]")
    private val ENGLISH = mapOf('C' to 'N', 'T' to 'R', 'D' to 'Q', 'R' to 'K')

    /** A bare square is always a square flash; anything else must be a legal move in [fen] to get an arrow. */
    fun resolve(token: String, fen: String?): NotationFocus? {
        val clean = token.trimEnd('+', '#')
        if (SQUARE.matches(clean)) return NotationFocus.Square(clean)
        val game = fen?.let { ChessGame.fromFen(it) } ?: return null
        val move = game.parseMove(toEnglish(clean)) ?: return null
        return NotationFocus.Move(move.from, move.to)
    }

    /** Piece letters (and the promotion piece after `=`) back to English SAN; files and castling stay. */
    private fun toEnglish(san: String): String = buildString {
        for ((i, c) in san.withIndex()) append(if (i == 0 || san[i - 1] == '=') ENGLISH[c] ?: c else c)
    }
}
