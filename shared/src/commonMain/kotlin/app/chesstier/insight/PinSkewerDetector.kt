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
                p1.lowercaseChar() != 'k' && v2 > v1 ->
                    pinKind(c, first, second)?.let { hits += ConceptHit(Concept.PIN, squares, pieces, detail = it) }
                // Espeto: a da frente vale mais (ou é o rei) e a de trás é uma peça.
                v1 > v2 && v2 >= 300 && (p1.lowercaseChar() == 'k' || v1 > c.type.value) ->
                    hits += ConceptHit(Concept.SKEWER, squares, pieces)
            }
        }
        return hits
    }

    /**
     * Tipo da cravada, ou null quando não vale apontar. A peça da frente ([first]) já vale menos que a de
     * trás ([second]):
     * - absoluta (rei atrás) de peça que não é peão: sempre reconhecida, pois a peça não sai da linha. Com
     *   ganho (atacada mais vezes do que defendida, ou vale mais que o atacante) é [PIN_ABSOLUTE]; sem
     *   ganho é [PIN_RECOGNITION], que o coach só nomeia (sem elogio, sem selo);
     * - absoluta de peão: só com ganho, como a relativa de peão;
     * - relativa: se a peça da frente sair, o atacante captura a de trás com saldo positivo e, quando a da
     *   frente é um peão (Dh5 contra h7 com a torre atrás), ele precisa estar de fato ganho (atacado mais
     *   vezes do que defendido); peça menor ou maior cravada já basta.
     */
    private fun pinKind(c: MoveContext, first: String, second: String): String? {
        val b = c.boardAfter
        val front = b[first] ?: return null
        val back = b[second] ?: return null
        val underPressure = b.attackersOf(first, c.white).size > b.attackersOf(first, !c.white).size
        if (back.lowercaseChar() == 'k') {
            val gains = underPressure || value(front) > c.type.value
            return when {
                gains -> PIN_ABSOLUTE
                front.lowercaseChar() != 'p' -> PIN_RECOGNITION
                else -> null
            }
        }
        val losesBackPiece = see(b.without(first), Move(c.move.to, second)) > 0
        return if (losesBackPiece && (underPressure || value(front) >= 300)) PIN_RELATIVE else null
    }
}
