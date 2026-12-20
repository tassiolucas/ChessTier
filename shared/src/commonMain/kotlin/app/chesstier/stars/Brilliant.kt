package app.chesstier.stars

/** A brilliant move (AC-TRE-27): the best move, found at the first try and without a hint, in a position that was hard for this player. */
object Brilliant {
    /** How many rating points the position must be above the player's. */
    const val MARGIN = 150

    fun isBrilliant(puzzleRating: Int, playerRating: Int, firstTry: Boolean, hintsOnMove: Int): Boolean =
        puzzleRating > 0 && firstTry && hintsOnMove == 0 && puzzleRating - playerRating >= MARGIN
}
