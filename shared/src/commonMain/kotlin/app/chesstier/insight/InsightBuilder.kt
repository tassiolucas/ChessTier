package app.chesstier.insight

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

object InsightBuilder {
    /** A ordem desempata conceitos de mesmo peso, então ela é estável. */
    val detectors: List<Detector> =
        OpeningDetectors.all + TacticDetectors.material + PinSkewerDetector.all + TacticDetectors.forcing + StructureDetectors.all + StrategyDetectors.all + EndgameDetectors.all

    /** A partir da análise do motor (#3). */
    fun build(
        analysis: MoveAnalysis,
        isPlayer: Boolean,
        movesUci: List<String>? = null,
        /** Chances de vitória do jogador nos lances anteriores (para a oscilação). */
        history: List<Double> = emptyList(),
        /** Ameaça do adversário na posição depois do lance (só depois do lance do tutor). */
        threat: app.chesstier.coach.threat.Threat? = null,
        startFen: String? = null,
    ): MoveInsight {
        val refutation = if (analysis.quality == MoveQuality.MISTAKE || analysis.quality == MoveQuality.BLUNDER) {
            analysis.after.best?.pvUci?.take(3)
        } else {
            null
        }
        val insight = build(
            fenBefore = analysis.fenBefore,
            uci = analysis.uci,
            isPlayer = isPlayer,
            quality = analysis.quality,
            bestUci = analysis.bestUci,
            movesUci = movesUci,
            ply = analysis.ply,
            refutation = refutation,
            startFen = startFen,
        )
        return insight.copy(
            explanations = app.chesstier.coach.explain.ExplanationBuilder.build(analysis, isPlayer),
            read = readOf(analysis, isPlayer, history, threat),
        )
    }

    /** A leitura da posição depois do lance, do ponto de vista do jogador (a análise vem do ponto de vista de quem jogou). */
    private fun readOf(
        a: MoveAnalysis,
        isPlayer: Boolean,
        history: List<Double>,
        threat: app.chesstier.coach.threat.Threat?,
    ): app.chesstier.coach.read.PositionRead? = runCatching {
        val player = if (isPlayer) a.mover else if (a.mover == app.chesstier.analysis.Side.WHITE) app.chesstier.analysis.Side.BLACK else app.chesstier.analysis.Side.WHITE
        fun mine(pct: Double) = if (isPlayer) pct else 100.0 - pct
        app.chesstier.coach.read.PositionRead.of(
            fen = a.fenAfter,
            ply = a.ply,
            player = player,
            winPctBefore = mine(a.winPctBefore),
            winPctAfter = mine(a.winPctAfter),
            history = history,
            lines = a.after.lines,
            threat = threat,
            played = app.chesstier.coach.read.PlayedMove(a.fenBefore, a.uci),
        )
    }.getOrNull()

    fun build(
        fenBefore: String,
        uci: String,
        isPlayer: Boolean = true,
        quality: MoveQuality = MoveQuality.GOOD,
        bestUci: String? = null,
        movesUci: List<String>? = null,
        ply: Int? = null,
        refutation: List<String>? = null,
        startFen: String? = null,
    ): MoveInsight {
        val before = ChessGame.fromFen(fenBefore)
        val move = Move.fromUci(uci) ?: error("Lance inválido: $uci")
        require(before.isLegal(move)) { "Lance ilegal na posição: $uci" }
        val ctx = MoveContext(before, move, movesUci, ply ?: plyOf(fenBefore), quality, bestUci, startFen)
        val concepts = detectors.flatMap { d -> runCatching { d.detect(ctx) }.getOrDefault(emptyList()) }
            .sortedByDescending { it.weight }
        return MoveInsight(
            ply = ctx.ply,
            mover = ctx.mover,
            isPlayer = isPlayer,
            piece = ctx.type,
            from = move.from,
            to = move.to,
            san = before.san(move),
            quality = quality,
            concepts = concepts,
            missed = missed(ctx),
            refutation = refutation,
            phase = ctx.phase,
        )
    }

    /** Número do meio-lance que está sendo jogado, a partir do FEN. */
    private fun plyOf(fen: String): Int {
        val parts = fen.trim().split(Regex("\\s+"))
        val full = parts.getOrNull(5)?.toIntOrNull() ?: 1
        return (full - 1) * 2 + if (parts.getOrNull(1) == "b") 2 else 1
    }

    // ---------- O que faltou ----------

    private fun missed(c: MoveContext): List<ConceptHit> {
        val best = c.bestUci?.let { Move.fromUci(it) } ?: return emptyList()
        if (best.from == c.move.from && best.to == c.move.to) return emptyList()
        if (c.quality !in setOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)) return emptyList()
        if (!c.before.isLegal(best)) return emptyList()
        val out = mutableListOf<ConceptHit>()
        val target = c.before.pieceAt(best.to)
        if (target != null && see(c.boardBefore, best) >= value(target)) {
            out += ConceptHit(Concept.MISSED_HANGING, listOf(best.from, best.to), listOf(PieceType.of(target)))
        }
        val alt = MoveContext(c.before, best, c.movesUci, c.ply, MoveQuality.BEST, null, c.startFen)
        out += TacticDetectors.fork(alt)
        return out
    }
}
