package app.chesstier.analysis

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** Classifica um lance pela perda de chance de vitória de quem jogou. Puro, sem motor. */
class MoveClassifier(private val thresholds: ClassifierThresholds = ClassifierThresholds()) {

    fun classify(
        ply: Int,
        fenBefore: String,
        uci: String,
        before: PositionAnalysis,
        after: PositionAnalysis,
        isBook: Boolean = false,
    ): MoveAnalysis {
        val game = ChessGame.fromFen(fenBefore)
        val mover = Side.ofSideToMove(game.sideToMove)
        val move = Move.fromUci(uci) ?: error("Lance inválido: $uci")
        val san = game.san(move)
        val legalCount = game.legalMoves().size
        val fenAfter = game.copy().also { it.applyMove(move) }.fen()

        val bestLine = before.best
        val bestUci = bestLine?.pvUci?.firstOrNull()
        val bestSan = bestUci?.let { Move.fromUci(it) }?.let { m -> runCatching { game.san(m) }.getOrNull() }

        val winBefore = bestLine?.let { winPercent(it.eval.forSide(mover).asCp()) } ?: 50.0
        val afterEval = afterEval(after, ChessGame.fromFen(fenAfter))
        val winAfter = winPercent(afterEval.forSide(mover).asCp())
        // Se o lance jogado é o melhor, a perda é zero por definição (evita ruído entre as duas buscas).
        val playedBest = bestUci != null && sameMove(bestUci, uci)
        val loss = if (playedBest) 0.0 else (winBefore - winAfter).coerceAtLeast(0.0)

        val second = before.lines.getOrNull(1)
        val onlyMove = playedBest && legalCount > 1 && second != null && bestLine != null &&
            winPercent(bestLine.eval.forSide(mover).asCp()) - winPercent(second.eval.forSide(mover).asCp()) >= thresholds.onlyMove

        val quality = when {
            isBook && loss < thresholds.inaccuracy -> MoveQuality.BOOK
            onlyMove -> MoveQuality.ONLY_MOVE
            playedBest -> MoveQuality.BEST
            loss >= thresholds.blunder -> MoveQuality.BLUNDER
            loss >= thresholds.mistake -> MoveQuality.MISTAKE
            loss >= thresholds.inaccuracy -> MoveQuality.INACCURACY
            loss < thresholds.excellent -> MoveQuality.EXCELLENT
            else -> MoveQuality.GOOD
        }
        return MoveAnalysis(
            ply = ply,
            fenBefore = fenBefore,
            fenAfter = fenAfter,
            uci = uci,
            san = san,
            mover = mover,
            before = before,
            after = after,
            winPctBefore = if (playedBest) winAfter else winBefore,
            winPctAfter = winAfter,
            quality = quality,
            bestUci = bestUci,
            bestSan = bestSan,
        )
    }

    /** Depois do mate ou do afogamento não há linhas: a avaliação vem da regra. */
    private fun afterEval(after: PositionAnalysis, game: ChessGame): Eval = when {
        game.isCheckmate() -> Eval(cp = if (game.sideToMove == 'w') -Eval.MATE_CP else Eval.MATE_CP)
        game.isStalemate() || game.isInsufficientMaterial() -> Eval(cp = 0)
        else -> after.best?.eval ?: Eval(cp = 0)
    }

    private fun sameMove(a: String, b: String): Boolean =
        a.take(4) == b.take(4) && (a.getOrNull(4) ?: 'q') == (b.getOrNull(4) ?: 'q')
}
