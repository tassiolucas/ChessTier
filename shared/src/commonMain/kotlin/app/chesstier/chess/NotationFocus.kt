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
    fun resolve(token: String, fen: String?): NotationFocus? = null
}
