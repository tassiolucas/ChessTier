package app.chesstier.lessons.firststeps

import app.chesstier.chess.ChessGame

/** "Capture the most valuable piece within reach": the position, its answer and the two-step hint ladder. */
class CapturePuzzle(val fen: String) {
    private val game = ChessGame.fromFen(fen)

    /** Legal captures with the value of the captured piece. */
    private val captures: Map<String, Int> = game.legalMoves()
        .mapNotNull { m -> game.pieceAt(m.to)?.let { m.from + m.to to pointsOf(it) } }
        .toMap()

    /** The answer (UCI "d4d8"): the capture of the most valuable piece. */
    val best: String = captures.maxBy { it.value }.key

    val from: String get() = best.take(2)
    val target: String get() = best.drop(2)

    /** Hint 1: the value of every piece the answer's piece can capture, by square. */
    val values: Map<String, Int> = captures.filterKeys { it.startsWith(from) }.mapKeys { it.key.drop(2) }

    /** Hint 2: the squares between the piece and the target. */
    val path: List<String> = FirstPiece.entries.first { it.symbol == game.pieceAt(from)!!.uppercaseChar() }
        .pathTo(from, target).dropLast(1)

    val placement: String get() = fen.substringBefore(' ')

    fun isBest(uci: String) = uci == best

    /** Whether the moves of [from] can be played by the player (white pieces, since white moves). */
    fun legalTargets(square: String): Set<String> = game.legalMoves().filter { it.from == square }.map { it.to }.toSet()

    fun canPick(square: String): Boolean = game.pieceAt(square)?.isUpperCase() == true

    companion object {
        fun pointsOf(piece: Char): Int = FirstPiece.entries.first { it.symbol == piece.uppercaseChar() }.points ?: 0

        /** The two-step hint ladder; [CapturePuzzle.values] then [CapturePuzzle.path]. */
        const val HINTS = 2

        val LESSON = CapturePuzzle("3q4/p6k/8/8/1n1R2p1/8/PP6/6K1 w - - 0 1")

        /** The three positions of the "Já sei jogar" test. */
        val TEST = listOf(
            CapturePuzzle("6k1/pp6/3p1q2/6b1/4N3/8/PP6/4K3 w - - 0 1"),
            CapturePuzzle("4k3/8/2n3r1/8/4B3/8/8/4K3 w - - 0 1"),
            CapturePuzzle("4k3/8/8/3q3b/8/8/1n1R4/4K3 w - - 0 1"),
        )
    }
}
