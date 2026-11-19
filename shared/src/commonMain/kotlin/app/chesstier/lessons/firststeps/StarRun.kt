package app.chesstier.lessons.firststeps

/** One piece alone on the board collecting stars (the try-out and the mini challenge). Immutable. */
data class StarRun(
    val piece: FirstPiece,
    val at: String,
    val remaining: Set<String>,
    val total: Int,
    val moves: Int = 0,
) {
    val collected: Int get() = total - remaining.size
    val done: Boolean get() = remaining.isEmpty()

    /** Lit squares (where the piece may go now). */
    val reach: Set<String> get() = piece.reach(at)

    /** Moves to [square] collecting every star on the way; null when the piece cannot go there. */
    fun moveTo(square: String): StarRun? {
        if (square !in reach) return null
        val crossed = piece.pathTo(at, square).toSet()
        return copy(at = square, remaining = remaining - crossed, moves = moves + 1)
    }

    companion object {
        fun demo(piece: FirstPiece) = StarRun(piece, piece.demoStart, piece.demoStars.toSet(), piece.demoStars.size)
        fun challenge(piece: FirstPiece) = StarRun(piece, piece.challengeStart, piece.challengeStars.toSet(), piece.challengeStars.size)
    }
}
