package app.chesstier.endgame.syzygy

/**
 * Minimal pawnless board for Syzygy probing. Squares are 0..63 (a1 = 0, h1 = 7, a2 = 8); a piece is
 * `type` (2 knight, 3 bishop, 4 rook, 5 queen, 6 king, the codes the table files use) plus 8 for black.
 */
internal class SyzygyBoard(val squares: IntArray, val whiteToMove: Boolean) {
    private val kingSquare = IntArray(2) { color -> squares.indexOf(KING + color * 8) }

    fun count(code: Int) = squares.count { it == code }

    /** Material name in table-file style (`KRvKR`), white side first. */
    fun name(whiteFirst: Boolean): String {
        fun side(color: Int) = LETTERS.joinToString("") { (type, letter) ->
            letter.toString().repeat(count(type + color * 8))
        }
        val white = side(0)
        val black = side(1)
        return if (whiteFirst) "${white}v$black" else "${black}v$white"
    }

    /** Legal captures of the side to move, each as the board after the capture. */
    fun captures(): List<SyzygyBoard> {
        val us = if (whiteToMove) 0 else 1
        val result = ArrayList<SyzygyBoard>()
        for (from in 0 until 64) {
            val piece = squares[from]
            if (piece == 0 || piece / 8 != us) continue
            for (to in targets(from, piece)) {
                val victim = squares[to]
                if (victim == 0 || victim / 8 == us || victim % 8 == KING) continue
                val next = squares.copyOf()
                next[to] = piece
                next[from] = 0
                val board = SyzygyBoard(next, !whiteToMove)
                if (!board.attacked(board.kingSquare[us], 1 - us)) result += board
            }
        }
        return result
    }

    fun kingsAdjacent(): Boolean = chebyshev(kingSquare[0], kingSquare[1]) <= 1

    private fun targets(from: Int, piece: Int): List<Int> = when (piece % 8) {
        KNIGHT -> step(from, KNIGHT_STEPS)
        KING -> step(from, KING_STEPS)
        BISHOP -> slide(from, DIAGONALS)
        ROOK -> slide(from, STRAIGHTS)
        QUEEN -> slide(from, DIAGONALS + STRAIGHTS)
        else -> emptyList()
    }

    private fun step(from: Int, deltas: List<Pair<Int, Int>>): List<Int> =
        deltas.mapNotNull { (df, dr) -> square(from % 8 + df, from / 8 + dr) }

    private fun slide(from: Int, directions: List<Pair<Int, Int>>): List<Int> {
        val result = ArrayList<Int>()
        for ((df, dr) in directions) {
            var f = from % 8 + df
            var r = from / 8 + dr
            while (true) {
                val to = square(f, r) ?: break
                result += to
                if (squares[to] != 0) break
                f += df
                r += dr
            }
        }
        return result
    }

    private fun attacked(target: Int, by: Int): Boolean {
        val tf = target % 8
        val tr = target / 8
        fun has(type: Int, to: Int?) = to != null && squares[to] == type + by * 8
        if (KNIGHT_STEPS.any { (df, dr) -> has(KNIGHT, square(tf + df, tr + dr)) }) return true
        if (KING_STEPS.any { (df, dr) -> has(KING, square(tf + df, tr + dr)) }) return true
        for ((directions, slider) in listOf(DIAGONALS to BISHOP, STRAIGHTS to ROOK)) {
            for ((df, dr) in directions) {
                var f = tf + df
                var r = tr + dr
                while (true) {
                    val at = square(f, r) ?: break
                    val piece = squares[at]
                    if (piece != 0) {
                        if (piece / 8 == by && (piece % 8 == slider || piece % 8 == QUEEN)) return true
                        break
                    }
                    f += df
                    r += dr
                }
            }
        }
        return false
    }

    companion object {
        const val KNIGHT = 2
        const val BISHOP = 3
        const val ROOK = 4
        const val QUEEN = 5
        const val KING = 6
        private val LETTERS = listOf(KING to 'K', QUEEN to 'Q', ROOK to 'R', BISHOP to 'B', KNIGHT to 'N')
        private val KNIGHT_STEPS = listOf(1 to 2, 2 to 1, 2 to -1, 1 to -2, -1 to -2, -2 to -1, -2 to 1, -1 to 2)
        private val KING_STEPS = listOf(1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)
        private val DIAGONALS = listOf(1 to 1, -1 to 1, -1 to -1, 1 to -1)
        private val STRAIGHTS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

        private fun square(file: Int, rank: Int): Int? = if (file in 0..7 && rank in 0..7) rank * 8 + file else null
        private fun chebyshev(a: Int, b: Int) = maxOf(kotlin.math.abs(a % 8 - b % 8), kotlin.math.abs(a / 8 - b / 8))

        /** Parses a FEN with no pawns and no castling rights; null for anything else (the boundary). */
        fun fromFen(fen: String): SyzygyBoard? {
            val parts = fen.trim().split(' ')
            if (parts.size < 2) return null
            val rows = parts[0].split('/')
            if (rows.size != 8) return null
            val squares = IntArray(64)
            for ((i, row) in rows.withIndex()) {
                var file = 0
                for (c in row) {
                    if (c.isDigit()) { file += c.digitToInt(); continue }
                    val type = LETTERS.firstOrNull { it.second == c.uppercaseChar() }?.first ?: return null
                    if (file > 7) return null
                    squares[(7 - i) * 8 + file] = type + if (c.isLowerCase()) 8 else 0
                    file++
                }
                if (file != 8) return null
            }
            val white = when (parts[1]) { "w" -> true; "b" -> false; else -> return null }
            if (parts.getOrNull(2).let { it != null && it != "-" }) return null
            val board = SyzygyBoard(squares, white)
            if (board.count(KING) != 1 || board.count(KING + 8) != 1) return null
            if (board.kingsAdjacent()) return null
            val them = if (white) 1 else 0
            if (board.attacked(board.kingSquare[them], if (white) 0 else 1)) return null
            return board
        }
    }
}
