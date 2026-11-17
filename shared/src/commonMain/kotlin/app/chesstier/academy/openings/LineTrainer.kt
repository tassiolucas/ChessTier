package app.chesstier.academy.openings

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** What happened to a move offered to [LineTrainer]. */
sealed interface TrainStep {
    /** The move is on the line (or a known transposition); [reply] is the app's answer in English SAN, null when none. */
    data class Accepted(val reply: String?, val finished: Boolean) : TrainStep
    /** The move is not on the line; [expectedSan] is what the line plays here (English SAN). */
    data class Rejected(val expectedSan: String) : TrainStep
}

/**
 * "Treinar a linha": the player plays one side of a ficha's lines against the app.
 * A move is accepted when it lands on a position that the main line or a variation has at that same ply, so other
 * move orders that the ficha knows (transpositions) are fine. Traps are not trained: they hold the losing side's errors.
 */
class LineTrainer private constructor(
    private val player: FichaSide,
    /** Per ply index: every position key some line reaches at that ply. */
    private val known: List<Set<String>>,
    /** Per ply index: position key -> the move the lines play from it (main line first). */
    private val next: List<Map<String, Move>>,
    private val mainLength: Int,
) {
    private var game = ChessGame.fromFen(ChessGame.STARTING_FEN)
    private var ply = 0

    val fen: String get() = game.fen()
    val finished: Boolean get() = ply >= mainLength || next[ply][game.positionKey()] == null

    /** The move the lines play now, when it is the player's turn. */
    fun expectedMove(): Move? = if (finished || !playerToMove()) null else next[ply].getValue(game.positionKey())

    /** The app's move (English SAN) when it is the app's turn, e.g. the first move when the player has the Black pieces. */
    fun appMove(): String? {
        if (finished || playerToMove()) return null
        val move = next[ply].getValue(game.positionKey())
        val san = game.san(move)
        game.applyMove(move)
        ply++
        return san
    }

    fun play(move: Move): TrainStep {
        if (finished) return TrainStep.Rejected("")
        val expected = next[ply].getValue(game.positionKey())
        val trial = game.copy()
        if (!trial.applyMove(move) || trial.positionKey() !in known[ply + 1]) return TrainStep.Rejected(game.san(expected))
        game = trial
        ply++
        val reply = appMove()
        return TrainStep.Accepted(reply, finished)
    }

    private fun playerToMove() = (game.sideToMove == 'w') == (player == FichaSide.WHITE)

    companion object {
        private val MOVE_NUMBER = Regex("""\d+\.+""")

        /** Null when the main line or a variation has an illegal move: such a ficha cannot be trained. */
        fun of(ficha: Ficha, player: FichaSide): LineTrainer? {
            val lines = (listOf(ficha.pgn) + ficha.variations.map { it.pgn }).map { movesOf(it) ?: return null }
            val depth = lines.maxOf { it.size }
            val known = List(depth + 1) { mutableSetOf<String>() }
            val next = List(depth + 1) { mutableMapOf<String, Move>() }
            for (line in lines) {
                val g = ChessGame.fromFen(ChessGame.STARTING_FEN)
                line.forEachIndexed { p, move ->
                    known[p] += g.positionKey()
                    next[p].putIfAbsent(g.positionKey(), move)
                    g.applyMove(move)
                }
                known[line.size] += g.positionKey()
            }
            return LineTrainer(player, known, next, lines.first().size)
        }

        internal fun movesOf(pgn: String): List<Move>? {
            val g = ChessGame.fromFen(ChessGame.STARTING_FEN)
            val tokens = pgn.replace(MOVE_NUMBER, " ").split(' ').filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return null
            return tokens.map { san -> g.parseMove(san)?.takeIf { g.applyMove(it) } ?: return null }
        }
    }
}
