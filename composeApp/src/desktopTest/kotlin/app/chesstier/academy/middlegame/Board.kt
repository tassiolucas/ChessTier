package app.chesstier.academy.middlegame

/** FEN reader for content tests: lets a test state mechanical claims about squares, files and pawns. */
internal class Board(fen: String) {
    val cells = Array(8) { CharArray(8) { ' ' } } // [rank 0..7 = 1..8][file]
    val parts = fen.split(" ")

    init {
        val rows = parts[0].split("/")
        require(rows.size == 8) { "8 ranks" }
        rows.forEachIndexed { i, row ->
            var f = 0
            for (c in row) if (c.isDigit()) f += c - '0' else { require(f < 8) { "rank too long" }; cells[7 - i][f++] = c }
            require(f == 8) { "rank $row must have 8 files" }
        }
    }

    fun at(sq: String): Char = cells[sq[1] - '1'][sq[0] - 'a']
    fun count(c: Char): Int = cells.sumOf { row -> row.count { it == c } }
    fun squaresOf(c: Char): List<String> =
        (0..7).flatMap { r -> (0..7).filter { cells[r][it] == c }.map { "${'a' + it}${r + 1}" } }
    fun pawnsOnFile(file: Int): Int = (0..7).count { cells[it][file] == 'P' || cells[it][file] == 'p' }
    /** Pawns of the side beyond its own 4th rank (white: ranks 5-7, black: ranks 4-2). */
    fun spacePawns(white: Boolean): Int =
        (0..7).sumOf { r -> (0..7).count { f -> if (white) cells[r][f] == 'P' && r >= 4 else cells[r][f] == 'p' && r <= 3 } }
}
