package app.chesstier.academy.openings

import app.chesstier.chess.ChessGame

/** "Jogar a partir daqui": the position of a ficha's main line after some plies, to open a free match on it. */
object PlayFromHere {
    private val MOVE_NUMBER = Regex("""\d+\.+""")

    /** FEN after [plies] half-moves of the main line; null when [plies] is outside 0..line length or a move is illegal. */
    fun fen(ficha: Ficha, plies: Int): String? {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val sans = ficha.pgn.replace(MOVE_NUMBER, " ").split(' ').filter { it.isNotEmpty() }
        if (plies !in 0..sans.size) return null
        for (san in sans.take(plies)) {
            val move = game.parseMove(san) ?: return null
            if (!game.applyMove(move)) return null
        }
        return game.fen()
    }
}
