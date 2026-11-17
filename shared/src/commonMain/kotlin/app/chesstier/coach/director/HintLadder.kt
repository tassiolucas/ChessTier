package app.chesstier.coach.director

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.writer.BetterReasons
import app.chesstier.insight.Concept
import app.chesstier.insight.PieceType

/** One rung of the hint ladder (#63). [arrow] is only set on the last rung. */
data class Hint(val level: Int, val text: String, val squares: Set<String>, val arrow: BoardArrow?)

/**
 * Graded hints for the best move, so the player thinks before seeing the answer:
 * 1) which piece, 2) which idea, 3) the arrow. Pure: no state, no I/O.
 * Texts are short, in Sarah's tone; the UX Writer owns the final wording (see PR).
 */
object HintLadder {
    /** null = no usable best move (bad FEN, bad or illegal UCI). */
    fun from(fenBefore: String, bestUci: String, reason: Concept?): List<Hint>? {
        val game = runCatching { ChessGame.fromFen(fenBefore) }.getOrNull() ?: return null
        val move = Move.fromUci(bestUci)?.takeIf { game.isLegal(it) } ?: return null
        val piece = game.pieceAt(move.from)?.let(PieceType::of) ?: return null
        val idea = reason?.let { BetterReasons.text(it) }
            ?.let { "Pense num lance que $it." }
            ?: "Procure um lance que ajude mais as suas peças."
        return listOf(
            Hint(1, "Olhe para ${article(piece)} de ${move.from}.", setOf(move.from), null),
            Hint(2, idea, setOf(move.from), null),
            Hint(3, "Veja a seta: é este lance.", setOf(move.from, move.to), BoardArrow(move.from, move.to, ArrowStyle.HINT)),
        )
    }

    private fun article(p: PieceType): String = when (p) {
        PieceType.PAWN -> "o seu peão"
        PieceType.KNIGHT -> "o seu cavalo"
        PieceType.BISHOP -> "o seu bispo"
        PieceType.ROOK -> "a sua torre"
        PieceType.QUEEN -> "a sua dama"
        PieceType.KING -> "o seu rei"
    }
}
