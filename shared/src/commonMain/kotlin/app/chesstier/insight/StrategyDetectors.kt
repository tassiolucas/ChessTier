package app.chesstier.insight

/**
 * Ideias posicionais de meio-jogo (Steinitz, Nimzowitsch, Capablanca): posto avançado, coluna semiaberta
 * e par de bispos. Cada detector só dispara no lance que cria a ideia, nunca enquanto ela apenas continua
 * no tabuleiro, para o coach não repetir o assunto a cada lance. Preferir não detectar a detectar errado.
 */
internal object StrategyDetectors {
    val all: List<Detector> = listOf(Detector(::knightOutpost), Detector(::semiOpenFile), Detector(::bishopPairGained))

    /** Fileira vista de quem joga: 1 é a fileira de casa, 8 a do adversário. */
    private fun relativeRank(square: String, white: Boolean): Int {
        val r = square[1].digitToInt()
        return if (white) r else 9 - r
    }

    private fun pawn(white: Boolean) = if (white) 'P' else 'p'

    private fun neighbourFiles(file: Char) = listOf(file - 1, file + 1).filter { it in 'a'..'h' }

    /**
     * Casa de posto avançado: no campo adversário (5ª ou 6ª fileira), apoiada por peão próprio e que nenhum
     * peão adversário, hoje ou avançando, consegue atacar.
     */
    private fun isOutpost(b: TacticalBoard, square: String, white: Boolean): Boolean {
        val rank = relativeRank(square, white)
        if (rank !in 5..6) return false
        val sideFiles = neighbourFiles(square[0])
        val supported = b.squares().any { it[0] in sideFiles && relativeRank(it, white) == rank - 1 && b[it] == pawn(white) }
        val attackable = b.squares().any { it[0] in sideFiles && b[it] == pawn(!white) && relativeRank(it, white) > rank }
        return supported && !attackable
    }

    private fun knightOutpost(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KNIGHT || c.badMove) return emptyList()
        val to = c.move.to
        if (to[0] == 'a' || to[0] == 'h') return emptyList()
        if (!isOutpost(c.boardAfter, to, c.white)) return emptyList()
        // Já estava num posto avançado: mudar de um para outro não é ideia nova.
        if (isOutpost(c.boardBefore, c.move.from, c.white)) return emptyList()
        if (hangingCapture(c.after, to) != null) return emptyList()
        return listOf(ConceptHit(Concept.KNIGHT_OUTPOST, listOf(to), listOf(PieceType.KNIGHT)))
    }

    private fun pawnsOnFile(b: TacticalBoard, file: Char, white: Boolean): Int =
        b.squares().count { it[0] == file && b[it] == pawn(white) }

    /** Torre que chega a uma coluna sem peão seu e com peão adversário (sem peão nenhum é [Concept.ROOK_OPEN_FILE]). */
    private fun semiOpenFile(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.ROOK || c.badMove) return emptyList()
        val file = c.move.to[0]
        if (c.move.from[0] == file) return emptyList()
        if (pawnsOnFile(c.boardAfter, file, c.white) > 0 || pawnsOnFile(c.boardAfter, file, !c.white) == 0) return emptyList()
        return listOf(ConceptHit(Concept.SEMI_OPEN_FILE, listOf(c.move.to), listOf(PieceType.ROOK), detail = "coluna $file"))
    }

    private fun hasBishopPair(b: TacticalBoard, white: Boolean): Boolean {
        val bishop = if (white) 'B' else 'b'
        val colors = b.squares().filter { b[it] == bishop }.map { (it[0] - 'a' + it[1].digitToInt()) % 2 }.toSet()
        return colors.size == 2
    }

    /**
     * Captura de bispo que desfaz o par do adversário e deixa o par do jogador intacto. Se o capturador é um
     * bispo atacado, a troca pode custar o par de quem jogou: nesse caso, não afirma.
     */
    private fun bishopPairGained(c: MoveContext): List<ConceptHit> {
        if (c.badMove || c.captured?.lowercaseChar() != 'b') return emptyList()
        if (!hasBishopPair(c.boardBefore, !c.white) || hasBishopPair(c.boardAfter, !c.white)) return emptyList()
        if (!hasBishopPair(c.boardAfter, c.white)) return emptyList()
        if (c.type == PieceType.BISHOP && c.boardAfter.attackersOf(c.move.to, !c.white).isNotEmpty()) return emptyList()
        return listOf(ConceptHit(Concept.BISHOP_PAIR_GAINED, listOf(c.move.to), listOf(c.type, PieceType.BISHOP)))
    }
}
