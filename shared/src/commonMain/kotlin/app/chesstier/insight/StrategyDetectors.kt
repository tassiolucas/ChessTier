package app.chesstier.insight

import kotlin.math.abs

/**
 * Ideias posicionais de meio-jogo (Steinitz, Nimzowitsch, Capablanca): posto avançado, coluna semiaberta
 * e par de bispos. Cada detector só dispara no lance que cria a ideia, nunca enquanto ela apenas continua
 * no tabuleiro, para o coach não repetir o assunto a cada lance. Preferir não detectar a detectar errado.
 */
internal object StrategyDetectors {
    val all: List<Detector> = listOf(
        Detector(::knightOutpost), Detector(::semiOpenFile), Detector(::bishopPairGained),
        Detector(::rookOnSeventh), Detector(::passedPawnCreated), Detector(::isolatesEnemyPawn),
        Detector(::kingShieldBroken), Detector(::holeNearKing),
    )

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
        return supported && !pawnCanAttack(b, square, white)
    }

    /** Algum peão adversário, hoje ou avançando, consegue atacar [square] (visto de quem joga [white]). */
    private fun pawnCanAttack(b: TacticalBoard, square: String, white: Boolean): Boolean {
        val rank = relativeRank(square, white)
        val sideFiles = neighbourFiles(square[0])
        return b.squares().any { it[0] in sideFiles && b[it] == pawn(!white) && relativeRank(it, white) > rank }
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

    /**
     * Torre que chega à sétima fileira (vista de quem joga) onde há peão adversário em casa ou o rei encurralado
     * na última fileira. Já estar na sétima e só trocar de casa não é ideia nova.
     */
    private fun rookOnSeventh(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.ROOK || c.badMove) return emptyList()
        if (relativeRank(c.move.to, c.white) != 7 || relativeRank(c.move.from, c.white) == 7) return emptyList()
        val b = c.boardAfter
        val enemyPawnOnSeventh = b.squares().any { b[it] == pawn(!c.white) && relativeRank(it, c.white) == 7 }
        val enemyKingOnLastRank = b.squares().any { b[it] == king(!c.white) && relativeRank(it, c.white) == 8 }
        if (!enemyPawnOnSeventh && !enemyKingOnLastRank) return emptyList()
        if (hangingCapture(c.after, c.move.to) != null) return emptyList()
        return listOf(ConceptHit(Concept.ROOK_ON_SEVENTH, listOf(c.move.to), listOf(PieceType.ROOK)))
    }

    private fun king(white: Boolean) = if (white) 'K' else 'k'

    private fun passedPawns(b: TacticalBoard, white: Boolean): Set<String> =
        b.squares().filter { b[it] == pawn(white) && StructureDetectors.isPassed(b, it, white) }.toSet()

    /** Lance (avanço ou captura) depois do qual o jogador tem um peão passado que não tinha. */
    private fun passedPawnCreated(c: MoveContext): List<ConceptHit> {
        if (c.badMove) return emptyList()
        val before = passedPawns(c.boardBefore, c.white)
        val after = passedPawns(c.boardAfter, c.white)
        if (after.size <= before.size) return emptyList()
        val created = (after - before).sorted()
        return listOf(ConceptHit(Concept.PASSED_PAWN_CREATED, created, listOf(PieceType.PAWN)))
    }

    private fun isolatedPawns(b: TacticalBoard, white: Boolean): Set<String> {
        val files = b.squares().filter { b[it] == pawn(white) }.map { it[0] }.toSet()
        return b.squares().filter { b[it] == pawn(white) && neighbourFiles(it[0]).none { f -> f in files } }.toSet()
    }

    /** Captura que deixa um peão adversário sem peões amigos nas colunas vizinhas, com a peça capturadora segura. */
    private fun isolatesEnemyPawn(c: MoveContext): List<ConceptHit> {
        if (c.captured == null || c.badMove) return emptyList()
        val created = (isolatedPawns(c.boardAfter, !c.white) - isolatedPawns(c.boardBefore, !c.white)).sorted()
        if (created.isEmpty()) return emptyList()
        if (hangingCapture(c.after, c.move.to) != null) return emptyList()
        return listOf(ConceptHit(Concept.ISOLATES_ENEMY_PAWN, created, listOf(PieceType.PAWN)))
    }

    private fun kingSquare(b: TacticalBoard, white: Boolean): String? = b.squares().firstOrNull { b[it] == king(white) }

    /** Peões do escudo: na coluna do rei e nas vizinhas, na 2ª ou 3ª fileira vista do dono do rei. */
    private fun shieldPawns(b: TacticalBoard, kingSq: String, white: Boolean): Int {
        val files = neighbourFiles(kingSq[0]) + kingSq[0]
        return b.squares().count { b[it] == pawn(white) && it[0] in files && relativeRank(it, white) in 2..3 }
    }

    /**
     * Captura de peão que deixa o rei adversário, em casa e do lado do roque, com no máximo um peão de escudo
     * (tinha pelo menos dois). A peça capturadora precisa estar segura: sacrifício não é afirmado.
     */
    private fun kingShieldBroken(c: MoveContext): List<ConceptHit> {
        if (c.captured?.lowercaseChar() != 'p' || c.badMove) return emptyList()
        val kingSq = kingSquare(c.boardAfter, !c.white) ?: return emptyList()
        if (relativeRank(kingSq, !c.white) != 1 || kingSq[0] !in "bcgh") return emptyList()
        if (shieldPawns(c.boardBefore, kingSq, !c.white) < 2 || shieldPawns(c.boardAfter, kingSq, !c.white) > 1) return emptyList()
        if (hangingCapture(c.after, c.move.to) != null) return emptyList()
        return listOf(ConceptHit(Concept.KING_SHIELD_BROKEN, listOf(kingSq), listOf(PieceType.KING)))
    }

    private fun isHoleNearKing(b: TacticalBoard, square: String, white: Boolean): Boolean {
        val kingSq = kingSquare(b, !white) ?: return false
        if (relativeRank(kingSq, white) < 7 || abs(kingSq[0] - square[0]) > 2) return false
        if (relativeRank(square, white) !in 6..7) return false
        return !pawnCanAttack(b, square, white)
    }

    /**
     * Cavalo ou bispo que chega a casa perto do rei adversário que nenhum peão dele pode mais atacar, e que nenhuma
     * peça dele ataca. Mudar de uma casa fraca para outra não é ideia nova.
     */
    private fun holeNearKing(c: MoveContext): List<ConceptHit> {
        if ((c.type != PieceType.KNIGHT && c.type != PieceType.BISHOP) || c.badMove) return emptyList()
        val to = c.move.to
        if (!isHoleNearKing(c.boardAfter, to, c.white) || isHoleNearKing(c.boardBefore, c.move.from, c.white)) return emptyList()
        if (c.boardAfter.attackersOf(to, !c.white).isNotEmpty()) return emptyList()
        return listOf(ConceptHit(Concept.HOLE_NEAR_KING, listOf(to), listOf(c.type)))
    }
}
