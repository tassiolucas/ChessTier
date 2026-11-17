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
        val english = toEnglish(clean)
        // Coach talk is about the side that just moved as often as about the side to move: try both.
        val move = fen?.let { listOf(it, withOtherSideToMove(it)) }.orEmpty()
            .firstNotNullOfOrNull { ChessGame.fromFen(it).parseMove(english) } ?: return null
        return NotationFocus.Move(move.from, move.to)
    }

    private fun withOtherSideToMove(fen: String): String {
        val parts = fen.trim().split(Regex("\\s+")).toMutableList()
        if (parts.size < 2) return fen
        parts[1] = if (parts[1] == "w") "b" else "w"
        if (parts.size > 3) parts[3] = "-"
        return parts.joinToString(" ")
    }

    /** Piece letters (and the promotion piece after `=`) back to English SAN; files and castling stay. */
    private fun toEnglish(san: String): String = buildString {
        for ((i, c) in san.withIndex()) append(if (i == 0 || san[i - 1] == '=') ENGLISH[c] ?: c else c)
    }
}
