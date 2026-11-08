package app.chesstier.coach.writer

import app.chesstier.chess.ChessGame
import app.chesstier.chess.MoveNotation
import app.chesstier.chess.Move
import app.chesstier.insight.PieceType

/**
 * The one renderer that says a move out loud: piece name and square, never SAN, move numbers or
 * symbols (`+ # ? x O-O`), so text and voice read the same. Built from the position before the
 * move and its UCI; feeds `{lance}`, `{no_lance}` and `{melhor}`.
 */
class SpokenMove private constructor(private val piece: PieceType, private val to: String, private val kind: Kind) {
    enum class Kind { PLAIN, CAPTURE, CASTLE_SHORT, CASTLE_LONG, PROMOTION }

    /** "o lance do cavalo para e5", "o cavalo capturando em e5", "o roque pequeno", "o peão promovendo em e8". */
    fun lance(): String = when (kind) {
        Kind.PLAIN -> "o lance d${Pecas.artigo(piece)} para $to"
        else -> "o " + melhor()
    }

    /** "no lance do cavalo para e5", "na captura do cavalo em e5", "no roque pequeno", "na promoção do peão em e8". */
    fun noLance(): String = when (kind) {
        Kind.PLAIN -> "no lance d${Pecas.artigo(piece)} para $to"
        Kind.CAPTURE -> "na captura d${Pecas.artigo(piece)} em $to"
        Kind.PROMOTION -> "na promoção d${Pecas.artigo(piece)} em $to"
        Kind.CASTLE_SHORT, Kind.CASTLE_LONG -> "no " + melhor()
    }

    /** Without article, for "o certo era …": "cavalo para c3". */
    fun melhor(): String = when (kind) {
        Kind.PLAIN -> "${Pecas.nome(piece)} para $to"
        Kind.CAPTURE -> "${Pecas.nome(piece)} capturando em $to"
        Kind.PROMOTION -> "${Pecas.nome(piece)} promovendo em $to"
        Kind.CASTLE_SHORT -> "roque pequeno"
        Kind.CASTLE_LONG -> "roque grande"
    }

    companion object {
        /** Null when the position or the move is not valid (the caller then leaves the slot out). */
        fun parse(fenBefore: String, uci: String): SpokenMove? {
            val move = Move.fromUci(uci) ?: return null
            val game = runCatching { ChessGame.fromFen(fenBefore) }.getOrNull() ?: return null
            if (!game.isLegal(move)) return null
            val piece = game.pieceAt(move.from)?.let(PieceType::of) ?: return null
            val fileShift = move.to[0] - move.from[0]
            val kind = when {
                piece == PieceType.KING && fileShift == 2 -> Kind.CASTLE_SHORT
                piece == PieceType.KING && fileShift == -2 -> Kind.CASTLE_LONG
                move.promotion != null -> Kind.PROMOTION
                game.pieceAt(move.to) != null -> Kind.CAPTURE
                piece == PieceType.PAWN && fileShift != 0 -> Kind.CAPTURE // en passant
                else -> Kind.PLAIN
            }
            return SpokenMove(piece, move.to, kind)
        }
    }
}

/** "no seu décimo segundo lance": the move number said as an ordinal (`{numero}`). */
object SpokenNumber {
    private val UNITS = listOf("", "primeiro", "segundo", "terceiro", "quarto", "quinto", "sexto", "sétimo", "oitavo", "nono")
    private val TENS = listOf(
        "", "décimo", "vigésimo", "trigésimo", "quadragésimo", "quinquagésimo",
        "sexagésimo", "septuagésimo", "octogésimo", "nonagésimo",
    )
    private const val FAR_AWAY = "num lance bem avançado da partida"

    /** [ply] is 1-based; the number said is the full-move number, as in [MoveNotation.fullMoveNumber]. */
    fun of(ply: Int, byPlayer: Boolean): String {
        val n = MoveNotation.fullMoveNumber(ply)
        if (n > 199) return FAR_AWAY
        val words = listOfNotNull(
            "centésimo".takeIf { n >= 100 },
            TENS[n % 100 / 10].takeIf { it.isNotEmpty() },
            UNITS[n % 10].takeIf { it.isNotEmpty() },
        ).joinToString(" ")
        return "no ${if (byPlayer) "seu" else "meu"} $words lance"
    }
}
