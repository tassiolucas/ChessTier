package app.chesstier.insight

import kotlin.math.abs
import kotlin.math.max

/**
 * Reconhecedores puros de finais clássicos. Cada um olha só o tabuleiro e responde se a posição tem a forma
 * (sem decidir de quem é a vez de jogar); por isso só dizem coisas que valem na teoria. Fora das formas exatas
 * (material extra, peça em lugar atípico), preferem não reconhecer a reconhecer errado.
 */
internal object EndgamePatterns {
    /** Rei e um único peão contra rei. */
    data class KingPawn(val pawn: String, val pawnWhite: Boolean, val whiteKing: String, val blackKing: String) {
        val attackerKing: String get() = if (pawnWhite) whiteKing else blackKing
        val defenderKing: String get() = if (pawnWhite) blackKing else whiteKing
    }

    /** Torre e peão contra torre (peão de [attackerWhite]). */
    data class RookPawnRook(
        val pawn: String,
        val attackerWhite: Boolean,
        val attackerKing: String,
        val defenderKing: String,
        val attackerRook: String,
        val defenderRook: String,
    )

    /** Fileira vista de quem joga: 1 é a fileira de casa, 8 a de coroação. */
    fun relativeRank(square: String, white: Boolean): Int = square[1].digitToInt().let { if (white) it else 9 - it }

    fun distance(a: String, b: String): Int = max(abs(a[0] - b[0]), abs(a[1] - b[1]))

    private fun squaresOf(b: TacticalBoard, piece: Char): List<String> = b.squares().filter { b[it] == piece }

    fun kingAndPawn(b: TacticalBoard): KingPawn? {
        if (b.squares().size != 3) return null
        val pawn = b.squares().filter { b[it]?.lowercaseChar() == 'p' }.singleOrNull() ?: return null
        val whiteKing = squaresOf(b, 'K').singleOrNull() ?: return null
        val blackKing = squaresOf(b, 'k').singleOrNull() ?: return null
        return KingPawn(pawn, b[pawn] == 'P', whiteKing, blackKing)
    }

    fun rookPawnRook(b: TacticalBoard): RookPawnRook? {
        if (b.squares().size != 5) return null
        val pawn = b.squares().filter { b[it]?.lowercaseChar() == 'p' }.singleOrNull() ?: return null
        val white = b[pawn] == 'P'
        fun single(piece: Char) = squaresOf(b, piece).singleOrNull()
        return RookPawnRook(
            pawn, white,
            attackerKing = single(if (white) 'K' else 'k') ?: return null,
            defenderKing = single(if (white) 'k' else 'K') ?: return null,
            attackerRook = single(if (white) 'R' else 'r') ?: return null,
            defenderRook = single(if (white) 'r' else 'R') ?: return null,
        )
    }

    /** Só reis e peões, pelo menos um peão. */
    fun isPawnEnding(b: TacticalBoard): Boolean {
        val kinds = b.squares().mapNotNull { b[it]?.lowercaseChar() }
        return kinds.all { it == 'k' || it == 'p' } && kinds.count { it == 'k' } == 2 && 'p' in kinds
    }

    /** Reis na mesma coluna ou fileira com exatamente uma casa entre eles. */
    fun hasDirectOpposition(b: TacticalBoard): Boolean {
        val white = squaresOf(b, 'K').singleOrNull() ?: return false
        val black = squaresOf(b, 'k').singleOrNull() ?: return false
        val fileGap = abs(white[0] - black[0])
        val rankGap = abs(white[1] - black[1])
        return (fileGap == 0 && rankGap == 2) || (rankGap == 0 && fileGap == 2)
    }

    /**
     * Regra do quadrado com o rei de quem defende **na vez de jogar**: o quadrado tem lado igual ao número de
     * lances que faltam ao peão e vai do peão à última fileira; o rei só alcança o peão se consegue entrar nele
     * com o próximo lance (a distância dele ao quadrado é no máximo 1). O rei do próprio peão na frente dele
     * impede a corrida e não conta.
     */
    fun isOutsideSquare(kp: KingPawn): Boolean {
        val white = kp.pawnWhite
        val squareBottom = max(relativeRank(kp.pawn, white), 3) // da 2ª fileira o peão pode andar duas casas
        val side = 8 - squareBottom
        val king = kp.defenderKing
        val pawnFile = kp.pawn[0] - 'a'
        val kingFile = king[0] - 'a'
        val fileGap = max(0, max(pawnFile - side - kingFile, kingFile - (pawnFile + side)))
        val rankGap = max(0, squareBottom - relativeRank(king, white))
        val ownKingBlocks = kp.attackerKing[0] == kp.pawn[0] && relativeRank(kp.attackerKing, white) > relativeRank(kp.pawn, white)
        return !ownKingBlocks && max(fileGap, rankGap) >= 2 && distance(king, kp.pawn) > 1
    }

    fun isRookPawn(pawn: String): Boolean = pawn[0] == 'a' || pawn[0] == 'h'

    /** Rei do peão uma ou duas fileiras à frente dele, na coluna do peão ou numa vizinha (não vale para peão de torre). */
    fun isKingInFront(kp: KingPawn): Boolean {
        if (isRookPawn(kp.pawn)) return false
        val ahead = relativeRank(kp.attackerKing, kp.pawnWhite) - relativeRank(kp.pawn, kp.pawnWhite)
        return ahead in 1..2 && abs(kp.attackerKing[0] - kp.pawn[0]) <= 1
    }

    /** Peão de torre com o rei de quem defende na casa de coroação dele (a "quina"): empate. */
    fun isRookPawnCornerDraw(kp: KingPawn): Boolean =
        isRookPawn(kp.pawn) && kp.defenderKing == "${kp.pawn[0]}${if (kp.pawnWhite) 8 else 1}"

    /**
     * Forma da posição de Lucena: peão numa coluna central (c a f) na sétima, rei dele na casa de coroação,
     * à frente do peão, e o rei adversário afastado por pelo menos uma coluna inteira.
     */
    fun isLucena(r: RookPawnRook): Boolean {
        val white = r.attackerWhite
        return relativeRank(r.pawn, white) == 7 && r.pawn[0] in 'c'..'f' &&
            r.attackerKing == "${r.pawn[0]}${if (white) 8 else 1}" &&
            abs(r.defenderKing[0] - r.pawn[0]) >= 2
    }

    /**
     * Forma da defesa de Philidor: peão fora de coluna de torre ainda até a quinta fileira, rei de quem defende na
     * última fileira na frente do peão, torre dele na sexta fileira (a terceira dele) e sem ser atacada, e o rei
     * do peão ainda não passou da quinta fileira.
     */
    fun isPhilidor(b: TacticalBoard, r: RookPawnRook): Boolean {
        val white = r.attackerWhite
        return relativeRank(r.pawn, white) in 2..5 && r.pawn[0] in 'b'..'g' &&
            relativeRank(r.defenderKing, white) == 8 && abs(r.defenderKing[0] - r.pawn[0]) <= 1 &&
            relativeRank(r.defenderRook, white) == 6 && relativeRank(r.attackerKing, white) <= 5 &&
            b.attackersOf(r.defenderRook, white).isEmpty() && b.attackersOf(r.defenderKing, white).isEmpty()
    }
}

/** Detectores de lance: disparam no lance que cria a forma, nunca enquanto ela só continua no tabuleiro. */
internal object EndgameDetectors {
    val all: List<Detector> = listOf(
        Detector(::opposition), Detector(::squareRule), Detector(::kingInFrontOfPawn),
        Detector(::rookPawnDraw), Detector(::lucenaBridge), Detector(::philidorDefense),
    )

    private fun kingPawnAfter(c: MoveContext, ownPawn: Boolean): EndgamePatterns.KingPawn? =
        EndgamePatterns.kingAndPawn(c.boardAfter)?.takeIf { (it.pawnWhite == c.white) == ownPawn }

    private fun opposition(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KING || c.badMove) return emptyList()
        if (!EndgamePatterns.isPawnEnding(c.boardAfter) || !EndgamePatterns.hasDirectOpposition(c.boardAfter)) return emptyList()
        if (EndgamePatterns.hasDirectOpposition(c.boardBefore)) return emptyList()
        return listOf(ConceptHit(Concept.OPPOSITION, listOf(c.move.to), listOf(PieceType.KING)))
    }

    private fun squareRule(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.PAWN || c.captured != null || c.badMove) return emptyList()
        val kp = kingPawnAfter(c, ownPawn = true) ?: return emptyList()
        if (!EndgamePatterns.isOutsideSquare(kp)) return emptyList()
        return listOf(ConceptHit(Concept.SQUARE_RULE, listOf(c.move.to), listOf(PieceType.PAWN)))
    }

    private fun kingInFrontOfPawn(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KING || c.badMove) return emptyList()
        val kp = kingPawnAfter(c, ownPawn = true)?.takeIf(EndgamePatterns::isKingInFront) ?: return emptyList()
        if (EndgamePatterns.kingAndPawn(c.boardBefore)?.let(EndgamePatterns::isKingInFront) == true) return emptyList()
        return listOf(ConceptHit(Concept.KING_IN_FRONT_OF_PAWN, listOf(c.move.to, kp.pawn), listOf(PieceType.KING)))
    }

    /** Quem defende leva o rei à quina do peão de torre adversário. */
    private fun rookPawnDraw(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KING || c.badMove) return emptyList()
        val kp = kingPawnAfter(c, ownPawn = false)?.takeIf(EndgamePatterns::isRookPawnCornerDraw) ?: return emptyList()
        if (EndgamePatterns.kingAndPawn(c.boardBefore)?.let(EndgamePatterns::isRookPawnCornerDraw) == true) return emptyList()
        return listOf(ConceptHit(Concept.ROOK_PAWN_DRAW, listOf(c.move.to, kp.pawn), listOf(PieceType.KING)))
    }

    /** Torre de quem tem o peão que chega à quarta fileira numa posição de Lucena, em casa que nenhuma peça ataca. */
    private fun lucenaBridge(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.ROOK || c.captured != null || c.badMove) return emptyList()
        val to = c.move.to
        if (EndgamePatterns.relativeRank(to, c.white) != 4 || EndgamePatterns.relativeRank(c.move.from, c.white) == 4) return emptyList()
        val r = EndgamePatterns.rookPawnRook(c.boardAfter)?.takeIf { it.attackerWhite == c.white && it.attackerRook == to } ?: return emptyList()
        if (!EndgamePatterns.isLucena(r) || c.boardAfter.attackersOf(to, !c.white).isNotEmpty()) return emptyList()
        return listOf(ConceptHit(Concept.LUCENA_BRIDGE, listOf(to, r.pawn), listOf(PieceType.ROOK)))
    }

    /** Quem defende (rei ou torre) cria a forma da defesa de Philidor. */
    private fun philidorDefense(c: MoveContext): List<ConceptHit> {
        if ((c.type != PieceType.ROOK && c.type != PieceType.KING) || c.captured != null || c.badMove) return emptyList()
        val after = EndgamePatterns.rookPawnRook(c.boardAfter)?.takeIf { it.attackerWhite != c.white } ?: return emptyList()
        if (!EndgamePatterns.isPhilidor(c.boardAfter, after)) return emptyList()
        val before = EndgamePatterns.rookPawnRook(c.boardBefore)
        if (before != null && EndgamePatterns.isPhilidor(c.boardBefore, before)) return emptyList()
        return listOf(ConceptHit(Concept.PHILIDOR_DEFENSE, listOf(after.defenderRook, after.defenderKing), listOf(PieceType.ROOK)))
    }
}
