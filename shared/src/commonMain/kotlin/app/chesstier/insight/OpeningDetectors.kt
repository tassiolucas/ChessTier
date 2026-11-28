package app.chesstier.insight

import app.chesstier.analysis.OpeningBook
import app.chesstier.chess.ChessGame
import kotlin.math.abs

/** Detectores da abertura: desenvolvimento, centro, roque, dama cedo, tempo e teoria. */
internal object OpeningDetectors {
    private val CENTER = setOf("d4", "e4", "d5", "e5")

    val all: List<Detector> = listOf(
        Detector(fromStart(::developsMinor)), Detector(fromStart(::controlsCenter)), Detector(fromStart(::castles)),
        Detector(fromStart(::earlyQueen)), Detector(fromStart(::samePieceTwice)), Detector(fromStart(::bookOpening)),
    )

    /**
     * Conceito de abertura só vale em partida que começa da posição inicial (AC-AUL-35): de um FEN de meio-jogo as peças podem
     * estar nas casas de origem e o "ply" não é da abertura, então o lance só parece de abertura.
     */
    private fun fromStart(detect: (MoveContext) -> List<ConceptHit>): (MoveContext) -> List<ConceptHit> = { c ->
        if (c.startFen == null || c.startFen == ChessGame.STARTING_FEN) detect(c) else emptyList()
    }

    private fun developsMinor(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KNIGHT && c.type != PieceType.BISHOP) return emptyList()
        val home = if (c.white) setOf("b1", "g1", "c1", "f1") else setOf("b8", "g8", "c8", "f8")
        if (c.move.from !in home) return emptyList()
        return listOf(ConceptHit(Concept.DEVELOPS_MINOR, listOf(c.move.to), listOf(c.type)))
    }

    private fun controlsCenter(c: MoveContext): List<ConceptHit> {
        if (c.ply > 20) return emptyList()
        if (c.type !in setOf(PieceType.PAWN, PieceType.KNIGHT, PieceType.BISHOP)) return emptyList()
        val beforeControl = c.boardBefore.attacksFrom(c.move.from).filter { it in CENTER }.toSet()
        val afterControl = c.boardAfter.attacksFrom(c.move.to).filter { it in CENTER }.toSet()
        val occupies = c.move.to in CENTER
        val gained = afterControl - beforeControl
        if (!occupies && gained.isEmpty()) return emptyList()
        val squares = (if (occupies) listOf(c.move.to) else emptyList()) + gained.sorted()
        return listOf(ConceptHit(Concept.CONTROLS_CENTER, squares, listOf(c.type)))
    }

    private fun castles(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KING || abs(c.move.from[0] - c.move.to[0]) != 2) return emptyList()
        val side = if (c.move.to[0] == 'g') "curto" else "longo"
        return listOf(ConceptHit(Concept.CASTLES, listOf(c.move.to), listOf(PieceType.KING), detail = side))
    }

    private fun earlyQueen(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.QUEEN || c.ply > 12) return emptyList()
        if (c.move.from != (if (c.white) "d1" else "d8")) return emptyList()
        if (c.captured != null && see(c.boardBefore, c.move) >= value(c.captured)) return emptyList()
        return listOf(ConceptHit(Concept.EARLY_QUEEN, listOf(c.move.to), listOf(PieceType.QUEEN)))
    }

    private fun samePieceTwice(c: MoveContext): List<ConceptHit> {
        val moves = c.movesUci ?: return emptyList()
        if (c.ply > 16 || moves.size < 3 || c.captured != null) return emptyList()
        if (c.type == PieceType.PAWN || c.type == PieceType.KING) return emptyList()
        val previousOwn = moves[moves.size - 3]
        if (previousOwn.substring(2, 4) != c.move.from) return emptyList()
        // Fugir de um ataque de peça menor não é perda de tempo.
        val attackedByLess = c.boardBefore.attackersOf(c.move.from, !c.white).any { value(c.boardBefore[it]) < c.type.value }
        if (attackedByLess) return emptyList()
        return listOf(ConceptHit(Concept.SAME_PIECE_TWICE, listOf(c.move.from, c.move.to), listOf(c.type)))
    }

    private fun bookOpening(c: MoveContext): List<ConceptHit> {
        val moves = c.movesUci ?: return emptyList()
        if (!OpeningBook.isBook(moves)) return emptyList()
        // Nome genérico ("Aberta") não é anunciado: sem detalhe o coach espera a linha se definir.
        val name = OpeningBook.mostSpecificName(moves)?.takeUnless { it.isGeneric }?.name
        return listOf(ConceptHit(Concept.BOOK_OPENING, listOf(c.move.to), detail = name))
    }
}
