package app.chesstier.coach.threat

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.Side
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** What the opponent would do if it were his turn again: [move] wins [gainCp] (or mates in [mateIn]) on [target]. */
data class Threat(val target: String, val move: Move, val gainCp: Int, val mate: Boolean, val mateIn: Int? = null)

/**
 * Threat = null-move analysis: same position with the turn handed to the opponent.
 * The gain is his best line's eval minus the static material he has now.
 */
class ThreatFinder(private val engine: AnalysisEngine, private val minGainCp: Int = ALERT_MIN_GAIN_CP) {
    /** [fen] is the position after the opponent's move (player to move). Null when there is no real threat or it takes no piece of the player's. */
    suspend fun threatAfter(fen: String): Threat? {
        val game = ChessGame.fromFen(fen)
        if (game.inCheck()) return null // the player cannot "pass" while in check
        val player = Side.ofSideToMove(game.sideToMove)
        val opponent = if (player == Side.WHITE) Side.BLACK else Side.WHITE
        val passed = ChessGame.fromFen(passTurn(fen))
        val line = engine.analyse(passed.fen(), multiPv = 1).best ?: return null
        val move = line.pvUci.firstOrNull()?.let(Move::fromUci) ?: return null
        val eval = line.eval.forSide(opponent)
        val mateIn = eval.mate?.takeIf { it > 0 }
        val mate = mateIn != null
        val gain = eval.asCp() - material(game, opponent)
        if (!mate && gain < minGainCp) return null
        val target = if (mate) kingSquare(game, player) else attackedPieceSquare(passed, move, player)
        return target?.let { Threat(it, move, gain, mate, mateIn) }
    }

    private fun passTurn(fen: String): String {
        val f = fen.split(" ").toMutableList()
        f[1] = if (f[1] == "w") "b" else "w"
        f[3] = "-"
        return f.joinToString(" ")
    }

    private fun squares(game: ChessGame) = game.boardMatrix().flatMapIndexed { r, row ->
        row.mapIndexed { f, cell -> "${'a' + f}${8 - r}" to cell }
    }.filter { it.second.isNotEmpty() }

    /**
     * #604: the alert says "he takes the piece on <square>", so the square must hold a piece of the player's. The best line's
     * destination is that piece when the move captures; when it is quiet (a pawn push, a rook lift) the destination is empty,
     * so name the most valuable player piece the moved piece attacks from there, or null when it attacks none.
     */
    private fun attackedPieceSquare(passed: ChessGame, move: Move, player: Side): String? {
        if (holdsPieceOf(passed, move.to, player)) return move.to
        val moved = passed.copy()
        if (!moved.applyMove(move)) return null
        val again = ChessGame.fromFen(passTurn(moved.fen())) // the opponent's turn again: what can that piece take next?
        return again.legalMoves()
            .filter { it.from == move.to && holdsPieceOf(again, it.to, player) }
            .maxByOrNull { VALUES[again.pieceAt(it.to)!!.lowercaseChar()] ?: 0 }?.to
    }

    private fun holdsPieceOf(game: ChessGame, square: String, side: Side): Boolean =
        game.pieceAt(square)?.let { it.isUpperCase() == (side == Side.WHITE) } == true

    private fun kingSquare(game: ChessGame, side: Side): String? =
        squares(game).firstOrNull { it.second[0] == if (side == Side.WHITE) 'K' else 'k' }?.first

    private fun material(game: ChessGame, side: Side): Int =
        squares(game).sumOf { (_, p) ->
            (VALUES[p[0].lowercaseChar()] ?: 0) * if (p[0].isUpperCase() == (side == Side.WHITE)) 1 else -1
        }

    companion object {
        /** Corte de ganho para o alerta falado do comentarista (spec #561); é o padrão do [ThreatFinder] desde a I2. */
        const val ALERT_MIN_GAIN_CP = 300
        private val VALUES = mapOf('p' to 100, 'n' to 300, 'b' to 320, 'r' to 500, 'q' to 900)
    }
}
