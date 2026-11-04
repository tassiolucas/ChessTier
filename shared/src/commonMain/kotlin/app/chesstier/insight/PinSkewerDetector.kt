package app.chesstier.insight

import app.chesstier.chess.Move

/**
 * Cravada e espeto: peça de linha (bispo, torre, dama) alinhada com duas peças inimigas.
 * Preferir não detectar a detectar errado: alinhamento sozinho (Bc4 contra f7, Dh5 com e4/e5) não é cravada.
 */
internal object PinSkewerDetector {
    val all: List<Detector> = listOf(Detector(::pinOrSkewer))

    private fun pinOrSkewer(c: MoveContext): List<ConceptHit> {
        if (c.badMove) return emptyList()
        val dirs = when (c.type) {
            PieceType.BISHOP -> TacticalBoard.DIRECTIONS_DIAGONAL
            PieceType.ROOK -> TacticalBoard.DIRECTIONS_STRAIGHT
            PieceType.QUEEN -> TacticalBoard.DIRECTIONS_DIAGONAL + TacticalBoard.DIRECTIONS_STRAIGHT
            else -> return emptyList()
        }
        val b = c.boardAfter
        if (hangingCapture(c.after, c.move.to) != null) return emptyList()
        val hits = mutableListOf<ConceptHit>()
        for ((df, dr) in dirs) {
            val line = b.piecesAlong(c.move.to, df, dr)
            val first = line.getOrNull(0) ?: continue
            val second = line.getOrNull(1) ?: continue
            val p1 = b[first] ?: continue
            val p2 = b[second] ?: continue
            if (!c.isEnemy(p1) || !c.isEnemy(p2)) continue
            val v1 = value(p1); val v2 = value(p2)
            val squares = listOf(c.move.to, first, second)
            val pieces = listOf(c.type, PieceType.of(p1), PieceType.of(p2))
            when {
                // Cravada: a peça da frente vale menos que a de trás (ou a de trás é o rei).
                p1.lowercaseChar() != 'k' && v2 > v1 && isRealPin(c, first, second) ->
                    hits += ConceptHit(Concept.PIN, squares, pieces, detail = if (p2.lowercaseChar() == 'k') "absoluta" else "relativa")
                // Espeto: a da frente vale mais (ou é o rei) e a de trás é uma peça.
                v1 > v2 && v2 >= 300 && (p1.lowercaseChar() == 'k' || v1 > c.type.value) ->
                    hits += ConceptHit(Concept.SKEWER, squares, pieces)
            }
        }
        return hits
    }

    /**
     * Cravada que vale a pena apontar. A peça da frente ([first]) já vale menos que a de trás ([second]);
     * falta haver ganho de verdade:
     * - absoluta (rei atrás): a peça não pode sair, e ela está sob pressão real, isto é, atacada mais
     *   vezes do que defendida ou vale mais que o atacante;
     * - relativa: se a peça da frente sair, o atacante captura a de trás com saldo positivo e, quando a da
     *   frente é um peão (Dh5 contra h7 com a torre atrás), ele precisa estar de fato ganho (atacado mais
     *   vezes do que defendido); peça menor ou maior cravada já basta.
     */
    private fun isRealPin(c: MoveContext, first: String, second: String): Boolean {
        val b = c.boardAfter
        val front = b[first] ?: return false
        val back = b[second] ?: return false
        val underPressure = b.attackersOf(first, c.white).size > b.attackersOf(first, !c.white).size
        if (back.lowercaseChar() == 'k') return underPressure || value(front) > c.type.value
        val losesBackPiece = see(b.without(first), Move(c.move.to, second)) > 0
        return losesBackPiece && (underPressure || value(front) >= 300)
    }
}
