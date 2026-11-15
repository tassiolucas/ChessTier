package app.chesstier.academy.openings

/** English SAN to the Portuguese piece letters shown in the app (C, B, T, D, R). */
object PortugueseNotation {
    private val letters = mapOf('N' to 'C', 'R' to 'T', 'Q' to 'D', 'K' to 'R')

    /** Swaps piece letters (and promotion pieces after `=`); bishops, files and castling stay as they are. */
    fun fromSan(san: String): String = buildString {
        var afterEquals = false
        var tokenStart = true
        for (c in san) {
            val isPiece = tokenStart || afterEquals
            append(if (isPiece) letters[c] ?: c else c)
            afterEquals = c == '='
            tokenStart = c == ' ' || c == '.'
        }
    }
}
