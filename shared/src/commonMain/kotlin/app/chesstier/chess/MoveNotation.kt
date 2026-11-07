package app.chesstier.chess

/**
 * The one place that turns a half-move (ply, 1-based: 1 = White's first move) into the
 * chess move number and its label: "2. g4" for White, "2...g5" for Black.
 */
object MoveNotation {
    /** Full-move number shown in notation: (ply + 1) / 2. */
    fun fullMoveNumber(ply: Int): Int {
        require(ply >= 1) { "ply is 1-based, got $ply" }
        return (ply + 1) / 2
    }

    /** Odd plies are played by White. */
    fun isWhite(ply: Int): Boolean = fullMoveNumber(ply) * 2 - 1 == ply

    /** "2. " for White, "2..." for Black. */
    fun prefix(ply: Int): String {
        val n = fullMoveNumber(ply)
        return if (isWhite(ply)) "$n. " else "$n..."
    }

    /** "2. g4" or "2...g5". */
    fun label(ply: Int, san: String): String = prefix(ply) + san
}
