package app.chesstier.insight

/** Cravada e espeto: peça de linha (bispo, torre, dama) alinhada com duas peças inimigas. */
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
                    hits += ConceptHit(Concept.PIN, squares, pieces, detail = if (p2.lowercaseChar() == 'k') "absoluta" else "relativa")
                // Espeto: a da frente vale mais (ou é o rei) e a de trás é uma peça.
                v1 > v2 && v2 >= 300 && (p1.lowercaseChar() == 'k' || v1 > c.type.value) ->
                    hits += ConceptHit(Concept.SKEWER, squares, pieces)
            }
        }
        return hits
    }
}
