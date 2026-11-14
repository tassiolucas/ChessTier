package app.chesstier.puzzle

/** Training rating (simple Glicko-1), separate from the match Elo. */
data class PuzzleRating(val rating: Double = 1500.0, val deviation: Double = 350.0) {
    fun after(puzzleRating: Int, solvedClean: Boolean): PuzzleRating = this
}
