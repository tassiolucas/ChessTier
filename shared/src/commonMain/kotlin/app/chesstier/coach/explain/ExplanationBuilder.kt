package app.chesstier.coach.explain

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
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

    fun build(analysis: MoveAnalysis): List<MoveExplanation> {
        if (analysis.quality !in WEAK) return emptyList()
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
}
