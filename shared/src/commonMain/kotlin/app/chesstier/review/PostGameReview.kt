package app.chesstier.review

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.insight.Concept
import app.chesstier.insight.MoveInsight
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

/** Um lance que mudou a partida, com o necessário para revê-lo sem reanalisar. */
@Serializable
data class KeyMoment(
    val ply: Int,
    val san: String,
    val uci: String,
    val byPlayer: Boolean,
    /** Posição antes do lance (para mostrar no tabuleiro). */
    val fenBefore: String,
    val bestUci: String? = null,
    val bestSan: String? = null,
    val quality: String,
    /** Chance de vitória do jogador antes e depois do lance (0–100). */
    val playerWinBefore: Double,
    val playerWinAfter: Double,
    val conceptIds: List<String> = emptyList(),
    val missedIds: List<String> = emptyList(),
    /** Fala do coach para este momento. */
    val line: String = "",
) {
    val delta: Double get() = playerWinAfter - playerWinBefore
    val moveNumber: String get() = "${(ply + 1) / 2}${if (ply % 2 == 1) "." else "…"}"
}

/** Resumo salvo da análise de cada lance (vai para GameRecord.analysisJson). */
@Serializable
data class MoveSummary(val ply: Int, val san: String, val quality: String, val evalCp: Int?, val bestSan: String?, val loss: Double)

@Serializable
data class GameReview(
    val summary: String,
    val moments: List<KeyMoment>,
)

object KeyMomentPicker {
    /** Chance de vitória do jogador antes/depois de cada lance. */
    fun playerWin(a: MoveAnalysis, playerSide: Side): Pair<Double, Double> =
        if (a.mover == playerSide) a.winPctBefore to a.winPctAfter else (100 - a.winPctBefore) to (100 - a.winPctAfter)

    /**
     * Os [n] lances com maior variação da chance de vitória do jogador (positiva ou
     * negativa), sem dois lances seguidos, em ordem de jogo.
     */
    fun pick(
        analyses: List<MoveAnalysis>,
        insights: List<MoveInsight>,
        playerSide: Side,
        n: Int = 5,
        minSwing: Double = 8.0,
    ): List<KeyMoment> {
        val byPly = insights.associateBy { it.ply }
        val candidates = analyses.map { a ->
            val (before, after) = playerWin(a, playerSide)
            val ins = byPly[a.ply]
            KeyMoment(
                ply = a.ply,
                san = a.san,
                uci = a.uci,
                byPlayer = a.mover == playerSide,
                fenBefore = a.fenBefore,
                bestUci = a.bestUci,
                bestSan = a.bestSan,
                quality = a.quality.name,
                playerWinBefore = round1(before),
                playerWinAfter = round1(after),
                conceptIds = ins?.concepts?.map { it.concept.id }.orEmpty(),
                missedIds = ins?.missed?.map { it.concept.id }.orEmpty(),
            )
        }.filter { abs(it.delta) >= minSwing }
            .sortedByDescending { abs(it.delta) }
        val chosen = mutableListOf<KeyMoment>()
        for (c in candidates) {
            if (chosen.size >= n) break
            if (chosen.any { abs(it.ply - c.ply) <= 1 }) continue
            chosen += c
        }
        return chosen.sortedBy { it.ply }.map { it.copy(line = lineFor(it)) }
    }

    /** O lance que mais derrubou a chance do jogador (o "lance que mudou a partida"). */
    fun turningPoint(moments: List<KeyMoment>): KeyMoment? = moments.minByOrNull { it.delta }?.takeIf { it.delta < 0 }

    /** O melhor momento do jogador: o lance dele que mais subiu a chance. */
    fun bestPlayerMoment(moments: List<KeyMoment>): KeyMoment? =
        moments.filter { it.byPlayer }.maxByOrNull { it.delta }?.takeIf { it.delta > 0 }

    fun lineFor(m: KeyMoment): String {
        val move = "${m.moveNumber} ${m.san}"
        val concept = m.conceptIds.firstNotNullOfOrNull { Concept.byId(it) }
        val missed = m.missedIds.firstNotNullOfOrNull { Concept.byId(it) }
        val best = m.bestSan?.takeIf { it != m.san }
        return when {
            m.byPlayer && m.delta > 0 -> "Em $move você ${concept?.let { "achou: ${it.displayName.lowercase()}" } ?: "acertou o lance"}. Aí a partida virou a seu favor."
            m.byPlayer && missed != null && best != null -> "Em $move faltou ver: ${missed.displayName.lowercase()}. O certo era $best."
            m.byPlayer && best != null -> "Em $move o lance custou caro. Melhor era $best."
            m.byPlayer -> "Em $move a posição piorou bastante."
            m.delta > 0 -> "Em $move eu errei e você ganhou terreno${best?.let { " (eu devia ter jogado $it)" } ?: ""}."
            else -> "Em $move eu achei ${concept?.displayName?.lowercase() ?: "um lance forte"}."
        }
    }

    private fun round1(x: Double) = (x * 10).roundToInt() / 10.0
}

object PostGameSummary {
    /**
     * 2–4 frases: resultado, o melhor momento do jogador, o lance que mudou a partida e o
     * foco para a próxima.
     */
    fun write(playerScore: Double?, reason: String, moments: List<KeyMoment>, insights: List<MoveInsight>): String {
        val result = when (playerScore) {
            1.0 -> "Vitória sua${reason.takeIf { it.isNotBlank() }?.let { " por $it" } ?: ""}."
            0.0 -> "Dessa vez a partida foi minha${reason.takeIf { it.isNotBlank() }?.let { " por $it" } ?: ""}."
            0.5 -> "Empate${reason.takeIf { it.isNotBlank() }?.let { " por $it" } ?: ""}."
            else -> "Partida encerrada."
        }
        val best = KeyMomentPicker.bestPlayerMoment(moments)?.let { "Seu melhor momento foi ${it.moveNumber} ${it.san}." }
        val turning = KeyMomentPicker.turningPoint(moments)?.let { m ->
            if (m.byPlayer) "O lance que mudou a partida foi ${m.moveNumber} ${m.san}${m.bestSan?.takeIf { it != m.san }?.let { "; $it era melhor" } ?: ""}."
            else "A partida mudou com o meu ${m.moveNumber} ${m.san}."
        }
        val focus = focusFor(insights)?.let { "Para a próxima, foco em ${it.displayName.lowercase()}." }
        return listOfNotNull(result, best, turning, focus).take(4).joinToString(" ")
    }

    /** Conceito negativo mais frequente nos lances ruins do jogador. */
    fun focusFor(insights: List<MoveInsight>): Concept? {
        val bad = insights.filter {
            it.isPlayer && it.quality in setOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)
        }
        val negatives = setOf(Concept.HANGS_PIECE, Concept.MISSED_HANGING, Concept.EARLY_QUEEN, Concept.SAME_PIECE_TWICE, Concept.FORK, Concept.DOUBLED_PAWN_CREATED)
        return bad.flatMap { i -> (i.concepts + i.missed).map { it.concept } }
            .filter { it in negatives }
            .groupingBy { it }.eachCount()
            .maxByOrNull { it.value }?.key
    }
}
