package app.chesstier.history

import app.chesstier.chess.ChessGame
import app.chesstier.data.GameRecord
import app.chesstier.match.PgnMoves

/**
 * A saved game ply by ply, for stepping through it from the history (AC-PAR-07). Ply 0 is the start position and
 * [plies] the final one. Built once from the saved moves; every position is legal by construction.
 */
class MatchReplay private constructor(
    /** The moves in English SAN, in play order (the screen shows them in Portuguese). */
    val sans: List<String>,
    private val fens: List<String>,
    private val squares: List<Pair<String, String>>,
) {
    val plies: Int get() = sans.size

    /** Position after [ply] moves; out-of-range plies clamp to the nearest end. */
    fun fenAt(ply: Int): String = fens[ply.coerceIn(0, plies)]

    /** From and to squares of the move that led to [ply]; null at the start position. */
    fun lastMoveAt(ply: Int): Pair<String, String>? = squares.getOrNull(ply.coerceIn(0, plies) - 1)

    /** True when white is to move at the start position (lesson games may start with black). */
    val whiteStarts: Boolean get() = fens.first().split(' ').getOrNull(1) != "b"

    companion object {
        /**
         * Null when the game cannot be replayed: no moves, or moves that are not legal from the saved start. That is the case
         * of lesson games saved before [GameRecord.startFen] existed (they began mid-game and the PGN does not say where).
         */
        fun of(record: GameRecord): MatchReplay? {
            val sans = PgnMoves.sans(record.pgn)
            if (sans.isEmpty()) return null
            val game = runCatching { ChessGame.fromFen(record.startFen ?: ChessGame.STARTING_FEN) }.getOrNull() ?: return null
            val fens = ArrayList<String>(sans.size + 1).apply { add(game.fen()) }
            val squares = ArrayList<Pair<String, String>>(sans.size)
            for (san in sans) {
                val move = game.parseMove(san) ?: return null
                if (!game.applyMove(move)) return null
                squares += move.from to move.to
                fens += game.fen()
            }
            return MatchReplay(sans, fens, squares)
        }
    }
}
