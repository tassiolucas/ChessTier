package app.chesstier.lessons.firststeps

/**
 * The six pieces of "Primeiros passos", in teaching order. [points] is null for the king (priceless).
 * [demoStart]/[demoStars] are the free try-out, [challengeStart]/[challengeStars] the mini challenge.
 * Every star can always be reached: sliders and the pawn also collect the stars they pass over.
 */
enum class FirstPiece(
    val symbol: Char,
    val points: Int?,
    val demoStart: String,
    val demoStars: List<String>,
    val challengeStart: String,
    val challengeStars: List<String>,
) {
    ROOK('R', 5, "d4", listOf("a4", "d8"), "a6", listOf("f6", "f2", "a2")),
    BISHOP('B', 3, "d4", listOf("a1", "g7"), "c1", listOf("f4", "h6", "f8")),
    QUEEN('Q', 9, "d4", listOf("h8", "a4"), "a1", listOf("a8", "h8", "h1")),
    KNIGHT('N', 3, "d4", listOf("b3", "f5"), "b1", listOf("c3", "e4", "f6")),
    KING('K', null, "e4", listOf("e5", "f3"), "e1", listOf("e2", "e3", "f4")),
    PAWN('P', 1, "d2", listOf("d3", "d4"), "a2", listOf("a3", "a4", "a5")),
    ;

    /** Squares the piece can go to from [from], alone on an empty board (white pawn). */
    fun reach(from: String): Set<String> {
        val file = from[0] - 'a'
        val rank = from[1].digitToInt() - 1
        fun at(f: Int, r: Int) = if (f in 0..7 && r in 0..7) "${'a' + f}${r + 1}" else null
        fun rays(dirs: List<Pair<Int, Int>>) = dirs.flatMap { (df, dr) ->
            generateSequence(1) { it + 1 }.map { at(file + df * it, rank + dr * it) }.takeWhile { it != null }.filterNotNull().toList()
        }
        val straight = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        val diagonal = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
        return when (this) {
            ROOK -> rays(straight)
            BISHOP -> rays(diagonal)
            QUEEN -> rays(straight + diagonal)
            KING -> (straight + diagonal).mapNotNull { (df, dr) -> at(file + df, rank + dr) }
            KNIGHT -> listOf(1 to 2, 2 to 1, -1 to 2, -2 to 1, 1 to -2, 2 to -1, -1 to -2, -2 to -1).mapNotNull { (df, dr) -> at(file + df, rank + dr) }
            PAWN -> listOfNotNull(at(file, rank + 1), if (rank == 1) at(file, rank + 2) else null)
        }.toSet()
    }

    /** Squares crossed going from [from] to [to], [to] included (a knight only lands). */
    fun pathTo(from: String, to: String): List<String> {
        if (this == KNIGHT || this == KING) return listOf(to)
        val df = (to[0] - from[0]).coerceIn(-1, 1)
        val dr = (to[1] - from[1]).coerceIn(-1, 1)
        val steps = maxOf(kotlin.math.abs(to[0] - from[0]), kotlin.math.abs(to[1] - from[1]))
        return (1..steps).map { "${from[0] + df * it}${from[1] + dr * it}" }
    }
}
