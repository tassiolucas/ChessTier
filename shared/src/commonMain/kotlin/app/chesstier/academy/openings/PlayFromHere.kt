package app.chesstier.academy.openings

import app.chesstier.chess.ChessGame

/** The main line of a ficha replayed move by move: [sans] are English SAN, [fens] has one more entry (ply 0 = start). */
class LineReplay(val sans: List<String>, val fens: List<String>)

/** A side line replayed from the start; [divergesAt] is the first ply (1-based) where it leaves the main line. */
class VariantView(val replay: LineReplay, val divergesAt: Int)

/** "Jogar a partir daqui" and the move bar: the positions of a ficha's main line. */
object PlayFromHere {
    private val MOVE_NUMBER = Regex("""\d+\.+""")

    /** Null when a move is illegal. */
    fun replay(ficha: Ficha): LineReplay? = replayPgn(ficha.pgn)

    private fun replayPgn(pgn: String): LineReplay? {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val sans = pgn.replace(MOVE_NUMBER, " ").split(' ').filter { it.isNotEmpty() }
        val fens = mutableListOf(game.fen())
        for (san in sans) {
            val move = game.parseMove(san) ?: return null
            if (!game.applyMove(move)) return null
            fens += game.fen()
        }
        return LineReplay(sans, fens)
    }

    /** FEN after [plies] half-moves of the main line; null when [plies] is outside 0..line length or a move is illegal. */
    fun fen(ficha: Ficha, plies: Int): String? = replay(ficha)?.fens?.getOrNull(plies)

    /** The side line [line] of [ficha] as a replay from the start; null when a move is illegal. */
    fun variant(ficha: Ficha, line: FichaLine): VariantView? {
        val main = replay(ficha) ?: return null
        val side = replayPgn(line.pgn) ?: return null
        val same = side.sans.zip(main.sans).takeWhile { (a, b) -> a == b }.size
        return VariantView(side, same + 1)
    }
}
