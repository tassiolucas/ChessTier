package app.chesstier.analysis

import app.chesstier.chess.ChessGame

/**
 * Cheap, deterministic positional score used only to order moves whose material
 * score is equal (centre, development, king safety). It never changes an evaluation.
 */
internal object PositionalTiebreak {
    private val PAWN_FILE = intArrayOf(0, 2, 8, 16, 16, 8, 2, 0)

    /** Positional value of [game] for [white] (positive = better for that side). */
    fun score(game: ChessGame, white: Boolean): Int {
        var total = 0
        val matrix = game.boardMatrix()
        for (row in 0 until 8) for (file in 0 until 8) {
            val cell = matrix[row][file]
            if (cell.isEmpty()) continue
            val piece = cell[0]
            val isWhite = piece.isUpperCase()
            val rank = if (isWhite) 7 - row else row // 0 = own back rank
            val value = pieceValue(piece.lowercaseChar(), file, rank)
            total += if (isWhite == white) value else -value
        }
        return total
    }

    private fun pieceValue(kind: Char, file: Int, rank: Int): Int = when (kind) {
        'p' -> PAWN_FILE[file] * (1 + rank.coerceAtMost(4)) / 2
        'n' -> centrality(file, rank) * 6 + developed(rank) * 12
        'b' -> centrality(file, rank) * 3 + developed(rank) * 12
        'r' -> 0
        'q' -> developed(rank) * -4
        else -> kingSafety(file, rank)
    }

    /** 0 on the rim, up to 3 on the four centre squares. */
    private fun centrality(file: Int, rank: Int): Int = minOf(edgeDistance(file), edgeDistance(rank))

    private fun edgeDistance(i: Int): Int = minOf(i, 7 - i)

    private fun developed(rank: Int): Int = if (rank > 0) 1 else 0

    /** Castled-looking king (g/c file) on the back rank beats a king that wandered off. */
    private fun kingSafety(file: Int, rank: Int): Int = when {
        rank > 0 -> -20 * rank
        file == 6 || file == 2 -> 20
        else -> 0
    }
}
