package app.chesstier.insight

import app.chesstier.analysis.MoveQuality
import app.chesstier.chess.ChessGame

/** Detectores táticos: peça solta, garfo, ataque descoberto, xeque, mate e ameaça de mate. */
internal object TacticDetectors {
    /** Material solto e garfo. */
    val material: List<Detector> = listOf(Detector(::capturesHanging), Detector(::hangsPiece), Detector(::fork))

    /** Ataque descoberto, xeque, mate e ameaça de mate. */
    val forcing: List<Detector> = listOf(Detector(::discoveredAttack), Detector(::checkOrMate), Detector(::mateThreat))

    private fun capturesHanging(c: MoveContext): List<ConceptHit> {
        val target = c.captured ?: return emptyList()
        if (!winsPieceFree(see(c.boardBefore, c.move), value(target), c.priorBalanceAt(c.move.to))) return emptyList()
        return listOf(ConceptHit(Concept.CAPTURES_HANGING, listOf(c.move.to), listOf(PieceType.of(target))))
    }

    private fun hangsPiece(c: MoveContext): List<ConceptHit> {
        if (c.quality !in setOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)) return emptyList()
        if (c.after.isCheckmate()) return emptyList()
        val board = c.boardAfter
        val (square, piece) = board.squares()
            .mapNotNull { sq -> board[sq]?.let { sq to it } }
            .filter { (sq, p) -> c.isMine(p) && p.lowercaseChar() != 'k' && (sq == c.move.to || value(p) >= 300) }
            .filter { (sq, p) -> hangsFree(c, sq, p) }
            .maxByOrNull { (_, p) -> value(p) }
            ?: return emptyList()
        return listOf(ConceptHit(Concept.HANGS_PIECE, listOf(square), listOf(PieceType.of(piece))))
    }

    /** [piece] em [square] pode ser tomada de graça pelo adversário, contando as capturas seguidas na casa. */
    private fun hangsFree(c: MoveContext, square: String, piece: Char): Boolean {
        val capture = hangingCapture(c.after, square) ?: return false
        return winsPieceFree(see(c.boardAfter, capture), value(piece), c.priorBalanceAfterAt(square))
    }

    /** Peças inimigas atacadas por quem acabou de jogar que valem o garfo (rei, mais valiosas ou soltas). */
    private fun forkTargets(c: MoveContext): List<Pair<String, Char>> {
        val b = c.boardAfter
        val attackerValue = c.type.value
        return b.attacksFrom(c.move.to).mapNotNull { sq ->
            val p = b[sq]?.takeIf { c.isEnemy(it) } ?: return@mapNotNull null
            val v = value(p)
            val worthIt = p.lowercaseChar() == 'k' || v > attackerValue || (v >= 300 && b.attackersOf(sq, !c.white).isEmpty())
            if (worthIt) sq to p else null
        }
    }

    /** Também é usado por `InsightBuilder` para o que faltou no lance sugerido pelo motor. */
    fun fork(c: MoveContext): List<ConceptHit> {
        if (c.badMove || c.type == PieceType.KING) return emptyList()
        val targets = forkTargets(c)
        if (targets.size < 2) return emptyList()
        // O garfo não vale se a peça que garfa pode ser simplesmente capturada com lucro.
        if (hangingCapture(c.after, c.move.to) != null) return emptyList()
        return listOf(
            ConceptHit(Concept.FORK, listOf(c.move.to) + targets.map { it.first }, listOf(c.type) + targets.map { PieceType.of(it.second) }),
        )
    }

    private fun discoveredAttack(c: MoveContext): List<ConceptHit> {
        if (c.badMove) return emptyList()
        val after = c.boardAfter
        val before = c.boardBefore
        val hits = mutableListOf<ConceptHit>()
        for (s in after.squares()) {
            val p = after[s] ?: continue
            if (!c.isMine(p) || s == c.move.to || p.lowercaseChar() !in setOf('b', 'r', 'q')) continue
            val newTargets = after.attacksFrom(s).toSet() - before.attacksFrom(s).toSet()
            for (t in newTargets) {
                val target = after[t] ?: continue
                if (!c.isEnemy(target)) continue
                if (target.lowercaseChar() != 'k' && value(target) < 300) continue
                if (!between(s, t, c.move.from)) continue
                hits += ConceptHit(Concept.DISCOVERED_ATTACK, listOf(s, t), listOf(PieceType.of(p), PieceType.of(target)))
            }
        }
        return hits.take(1)
    }

    private fun checkOrMate(c: MoveContext): List<ConceptHit> = when {
        c.after.isCheckmate() -> listOf(ConceptHit(Concept.CHECKMATE, listOf(c.move.to), listOf(c.type)))
        c.after.inCheck() -> listOf(ConceptHit(Concept.CHECK, listOf(c.move.to), listOf(c.type)))
        else -> emptyList()
    }

    /** Se fosse a vez de quem jogou de novo, haveria mate em 1? */
    private fun mateThreat(c: MoveContext): List<ConceptHit> {
        if (c.after.inCheck() || c.after.isCheckmate() || c.after.isStalemate()) return emptyList()
        val parts = c.after.fen().split(' ').toMutableList()
        parts[1] = if (c.white) "w" else "b"
        parts[3] = "-"
        val nullMove = runCatching { ChessGame.fromFen(parts.joinToString(" ")) }.getOrNull() ?: return emptyList()
        val mate = nullMove.legalMoves().firstOrNull { m -> nullMove.copy().also { it.applyMove(m) }.isCheckmate() }
            ?: return emptyList()
        val matingPiece = nullMove.pieceAt(mate.from)?.let(PieceType::of) ?: return emptyList()
        return listOf(ConceptHit(Concept.MATE_THREAT, listOf(mate.from, mate.to), listOf(matingPiece)))
    }

    /** [mid] está no segmento entre [a] e [b] (exclusive), em linha reta ou diagonal. */
    private fun between(a: String, b: String, mid: String): Boolean {
        val (af, ar) = TacticalBoard.coords(a)
        val (bf, br) = TacticalBoard.coords(b)
        val sf = (bf - af).coerceIn(-1, 1)
        val sr = (br - ar).coerceIn(-1, 1)
        var f = af + sf
        var r = ar + sr
        while (f != bf || r != br) {
            if (TacticalBoard.sq(f, r) == mid) return true
            f += sf; r += sr
            if (f !in 0..7 || r !in 0..7) return false
        }
        return false
    }
}
