package app.chesstier.analysis

import kotlin.math.exp

enum class Side {
    WHITE, BLACK;

    val sign: Int get() = if (this == WHITE) 1 else -1

    companion object {
        fun ofSideToMove(c: Char): Side = if (c == 'w') WHITE else BLACK
    }
}

/** Avaliação do ponto de vista das brancas: [cp] em centipeões ou [mate] em lances (+ brancas dão mate). */
data class Eval(val cp: Int? = null, val mate: Int? = null) {
    /** Centipeões equivalentes (mate vira um número grande, mais perto = maior). */
    fun asCp(): Int = when {
        mate != null && mate > 0 -> MATE_CP - mate * 10
        mate != null && mate < 0 -> -MATE_CP - mate * 10
        mate == 0 -> 0
        else -> cp ?: 0
    }

    /** Mesma avaliação vista por [side]. */
    fun forSide(side: Side): Eval = if (side == Side.WHITE) this else Eval(cp?.let { -it }, mate?.let { -it })

    companion object {
        const val MATE_CP = 10_000
    }
}

data class Line(val eval: Eval, val pvUci: List<String>)

data class PositionAnalysis(val fen: String, val lines: List<Line>, val depth: Int) {
    val best: Line? get() = lines.firstOrNull()
}

enum class MoveQuality { BOOK, ONLY_MOVE, BEST, EXCELLENT, GOOD, INACCURACY, MISTAKE, BLUNDER }

data class MoveAnalysis(
    val ply: Int,
    val fenBefore: String,
    val fenAfter: String,
    val uci: String,
    val san: String,
    val mover: Side,
    val before: PositionAnalysis,
    val after: PositionAnalysis,
    /** Chance de vitória de quem jogou (0–100) antes e depois do lance. */
    val winPctBefore: Double,
    val winPctAfter: Double,
    val quality: MoveQuality,
    val bestUci: String?,
    val bestSan: String?,
) {
    /** Pontos percentuais de chance de vitória perdidos com o lance (≥ 0). */
    val winPctLoss: Double get() = (winPctBefore - winPctAfter).coerceAtLeast(0.0)

    /** Esta análise é do lance que [movesUci] tem nessa posição (takeback pode ter trocado o lance). */
    fun isFor(movesUci: List<String>): Boolean = movesUci.getOrNull(ply - 1) == uci

    /** Resumo de uma linha para log e para o histórico da partida. */
    fun summary(): String =
        "${app.chesstier.chess.MoveNotation.label(ply, san)} ${quality.name} eval=${after.best?.eval?.let { e -> e.mate?.let { "#$it" } ?: "${e.cp}" } ?: "?"}" +
            " melhor=${bestSan ?: "?"} perda=${(winPctLoss * 10).toInt() / 10.0}"
}

/** Fórmula de chance de vitória usada pelo Lichess (ponto de vista de quem tem [cp]). */
fun winPercent(cp: Int): Double {
    val clamped = cp.coerceIn(-Eval.MATE_CP, Eval.MATE_CP)
    return 50 + 50 * (2 / (1 + exp(-0.00368208 * clamped)) - 1)
}

/** Limiares em pontos percentuais de chance de vitória perdida. Dá para afrouxar para iniciantes. */
data class ClassifierThresholds(
    val excellent: Double = 2.0,
    val inaccuracy: Double = 10.0,
    val mistake: Double = 20.0,
    val blunder: Double = 30.0,
    /** A 2ª melhor linha perde pelo menos isto → o lance era único. */
    val onlyMove: Double = 30.0,
)
