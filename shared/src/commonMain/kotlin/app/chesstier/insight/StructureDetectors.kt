package app.chesstier.insight

import app.chesstier.coach.CoachPhase
import kotlin.math.abs
import kotlin.math.max

/** Detectores de estrutura de peões, finais e trocas. */
internal object StructureDetectors {
    val all: List<Detector> = listOf(
        Detector(::doubledPawn), Detector(::passedPawnPush), Detector(::kingActivation),
        Detector(::rookOpenFile), Detector(::tradesWhenAhead),
    )

    private fun doubledFiles(b: TacticalBoard, white: Boolean): Set<Char> {
        val pawn = if (white) 'P' else 'p'
        return b.squares().filter { b[it] == pawn }.groupBy { it[0] }.filterValues { it.size >= 2 }.keys
    }

    private fun doubledPawn(c: MoveContext): List<ConceptHit> {
        val created = doubledFiles(c.boardAfter, c.white) - doubledFiles(c.boardBefore, c.white)
        if (created.isEmpty()) return emptyList()
        val file = created.first()
        val pawn = if (c.white) 'P' else 'p'
        val squares = c.boardAfter.squares().filter { it[0] == file && c.boardAfter[it] == pawn }.sorted()
        return listOf(ConceptHit(Concept.DOUBLED_PAWN_CREATED, squares, listOf(PieceType.PAWN)))
    }

    internal fun isPassed(b: TacticalBoard, square: String, white: Boolean): Boolean {
        val enemyPawn = if (white) 'p' else 'P'
        val f = square[0]
        val r = square[1].digitToInt()
        return b.squares().none { s ->
            b[s] == enemyPawn && abs(s[0] - f) <= 1 && (if (white) s[1].digitToInt() > r else s[1].digitToInt() < r)
        }
    }

    private fun passedPawnPush(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.PAWN || c.ply <= 16) return emptyList()
        if (!isPassed(c.boardAfter, c.move.to, c.white)) return emptyList()
        return listOf(ConceptHit(Concept.PASSED_PAWN_PUSH, listOf(c.move.to), listOf(PieceType.PAWN)))
    }

    private fun centerDistance(square: String): Double =
        max(abs(square[0] - 'a' - 3.5), abs(square[1] - '1' - 3.5))

    private fun kingActivation(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KING || c.phase != CoachPhase.ENDGAME) return emptyList()
        if (abs(c.move.from[0] - c.move.to[0]) == 2) return emptyList()
        if (centerDistance(c.move.to) >= centerDistance(c.move.from)) return emptyList()
        return listOf(ConceptHit(Concept.KING_ACTIVATION, listOf(c.move.to), listOf(PieceType.KING)))
    }

    private fun rookOpenFile(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.ROOK) return emptyList()
        val file = c.move.to[0]
        val pawnsOnFile = c.boardAfter.squares().any { it[0] == file && c.boardAfter[it]?.lowercaseChar() == 'p' }
        if (pawnsOnFile) return emptyList()
        if (c.move.from[0] == file) return emptyList()
        return listOf(ConceptHit(Concept.ROOK_OPEN_FILE, listOf(c.move.to), listOf(PieceType.ROOK), detail = "coluna $file"))
    }

    private fun material(b: TacticalBoard, white: Boolean): Int = b.squares().sumOf { s ->
        val p = b[s]
        when {
            p == null || p.lowercaseChar() == 'k' -> 0
            p.isUpperCase() == white -> value(p)
            else -> -value(p)
        }
    }

    private fun tradesWhenAhead(c: MoveContext): List<ConceptHit> {
        val target = c.captured ?: return emptyList()
        if (c.badMove || value(target) < 300 || c.type == PieceType.KING) return emptyList()
        if (abs(c.type.value - value(target)) > 50) return emptyList()
        if (material(c.boardBefore, c.white) < 200) return emptyList()
        // Troca de verdade: o adversário retoma e o saldo fica perto de zero.
        if (abs(see(c.boardBefore, c.move)) > 50) return emptyList()
        return listOf(ConceptHit(Concept.TRADES_WHEN_AHEAD, listOf(c.move.to), listOf(c.type, PieceType.of(target))))
    }
}
