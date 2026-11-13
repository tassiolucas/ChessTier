package app.chesstier.coach.explain

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.TacticalBoard
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.PieceType
import app.chesstier.insight.see

/**
 * Liga causa e consequência de um lance fraco: aplica os detectores à melhor resposta do adversário
 * (1º lance da linha principal de `after`) e ao melhor lance (`bestUci`). Sem LLM.
 *
 * Só explica imprecisão, erro e blunder; lance bom não tem o que explicar aqui.
 * Devolve a lista da mais importante para a menos.
 */
object ExplanationBuilder {
    private val WEAK = setOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)

    /** [isPlayer] só importa para lance bom: o conceito do detector é o mesmo, a fala é que muda. */
    fun build(analysis: MoveAnalysis, isPlayer: Boolean = true): List<MoveExplanation> {
        if (analysis.quality !in WEAK) return runCatching { positive(analysis, isPlayer) }.getOrDefault(emptyList())
        val out = listOfNotNull(
            runCatching { allowsReply(analysis) }.getOrNull(),
            runCatching { betterWas(analysis) }.getOrNull(),
        )
        return out.sortedByDescending { it.importance }
    }

    private fun allowsReply(a: MoveAnalysis): MoveExplanation? {
        val uci = a.after.best?.pvUci?.firstOrNull() ?: return null
        val game = ChessGame.fromFen(a.fenAfter)
        val move = Move.fromUci(uci)?.takeIf { game.isLegal(it) } ?: return null
        val piece = game.pieceAt(move.from)?.let(PieceType::of) ?: return null
        val captured = game.pieceAt(move.to)?.let(PieceType::of)
        val concepts = InsightBuilder.build(a.fenAfter, uci, isPlayer = false, quality = MoveQuality.BEST, ply = a.ply + 1)
            .concepts.map { it.concept }
        val reason = listOf(Concept.CHECKMATE, Concept.FORK).firstOrNull { it in concepts }
        if (captured == null && reason == null) return null
        // Captura só pune com ganho real: troca igual (ou pior) não é refutação.
        if (reason == null && see(game, move) <= 0) return null
        return MoveExplanation.AllowsReply(MoveRef(piece, move.from, move.to), captured.takeIf { reason != Concept.CHECKMATE }, reason)
    }

    private fun betterWas(a: MoveAnalysis): MoveExplanation? {
        val uci = a.bestUci?.takeIf { it != a.uci } ?: return null
        val game = ChessGame.fromFen(a.fenBefore)
        val move = Move.fromUci(uci)?.takeIf { game.isLegal(it) } ?: return null
        val piece = game.pieceAt(move.from)?.let(PieceType::of) ?: return null
        // O que o lance jogado já faz não distingue o melhor dele.
        val played = InsightBuilder.build(a.fenBefore, a.uci, isPlayer = true, quality = MoveQuality.GOOD, ply = a.ply)
            .concepts.map { it.concept }.toSet()
        val reason = InsightBuilder.build(a.fenBefore, uci, isPlayer = true, quality = MoveQuality.BEST, ply = a.ply)
            .concepts.firstOrNull { it.concept in MoveExplanation.BETTER_REASONS && it.concept !in played }?.concept ?: return null
        return MoveExplanation.BetterWas(MoveRef(piece, move.from, move.to), reason)
    }

    /** O que um lance bom (ou do adversário) faz de útil, da razão mais importante para a menos. */
    private fun positive(a: MoveAnalysis, isPlayer: Boolean): List<MoveExplanation> {
        val before = ChessGame.fromFen(a.fenBefore)
        val move = Move.fromUci(a.uci)?.takeIf { before.isLegal(it) } ?: return emptyList()
        val piece = before.pieceAt(move.from)?.let(PieceType::of) ?: return emptyList()
        val hits = InsightBuilder.build(a.fenBefore, a.uci, isPlayer = isPlayer, quality = a.quality, ply = a.ply).concepts
        val boardBefore = TacticalBoard(before)
        val boardAfter = TacticalBoard(ChessGame.fromFen(a.fenAfter))
        val out = listOfNotNull(
            threatens(piece, move, boardBefore, boardAfter),
            defends(piece, move, boardBefore, boardAfter),
            controls(piece, move, boardBefore, boardAfter),
        ) + hits.mapNotNull { fromConcept(piece, move, it) }
        return out.distinctBy { it::class }.sortedByDescending { it.importance }
    }

    private fun fromConcept(piece: PieceType, move: Move, hit: ConceptHit): MoveExplanation? = when (hit.concept) {
        Concept.DEVELOPS_MINOR, Concept.KING_ACTIVATION, Concept.KNIGHT_OUTPOST -> MoveExplanation.ImprovesPiece(piece, move.to, hit.concept)
        Concept.ROOK_OPEN_FILE, Concept.SEMI_OPEN_FILE ->
            hit.detail?.lastOrNull()?.takeIf { it in 'a'..'h' }
                ?.let { MoveExplanation.OpensLine(PieceType.ROOK, it.toString(), open = hit.concept == Concept.ROOK_OPEN_FILE) }
        in MoveExplanation.PLANS -> MoveExplanation.FollowsPlan(hit.concept)
        else -> null
    }

    /** A maior peça inimiga (ou peça sem defesa) que o lance passa a atacar com a peça que se moveu; o rei fica de fora (é xeque). */
    private fun threatens(piece: PieceType, move: Move, before: TacticalBoard, after: TacticalBoard): MoveExplanation? {
        val white = after.isWhite(move.to) ?: return null
        val old = before.attacksFrom(move.from).toSet()
        return after.attacksFrom(move.to)
            .filter { it !in old && after.isWhite(it) == !white && after[it]?.lowercaseChar() != 'k' }
            .filter { sq ->
                val target = PieceType.of(after[sq]!!)
                target.value > piece.value || (target != PieceType.PAWN && after.attackersOf(sq, !white).isEmpty())
            }
            .maxByOrNull { PieceType.of(after[it]!!).value }
            ?.let { MoveExplanation.Threatens(piece, PieceType.of(after[it]!!), it) }
    }

    /** Uma peça sua, atacada pelo adversário, que o lance passa a defender com a peça que se moveu. */
    private fun defends(piece: PieceType, move: Move, before: TacticalBoard, after: TacticalBoard): MoveExplanation? {
        val white = after.isWhite(move.to) ?: return null
        val old = before.attacksFrom(move.from).toSet()
        return after.attacksFrom(move.to)
            .filter { it !in old && after.isWhite(it) == white && after[it]?.lowercaseChar() != 'k' }
            .filter { after.attackersOf(it, !white).isNotEmpty() }
            .maxByOrNull { PieceType.of(after[it]!!).value }
            ?.let { MoveExplanation.Defends(piece, PieceType.of(after[it]!!), it) }
    }

    /** Casas do centro que a peça passa a atacar e antes não atacava (no máximo duas). */
    private fun controls(piece: PieceType, move: Move, before: TacticalBoard, after: TacticalBoard): MoveExplanation? {
        val old = before.attacksFrom(move.from).toSet()
        val fresh = after.attacksFrom(move.to).filter { it in CENTER && it !in old }.take(2)
        return fresh.takeIf { it.isNotEmpty() }?.let { MoveExplanation.ControlsSquare(piece, it) }
    }

    private val CENTER = setOf("d4", "e4", "d5", "e5")
}
