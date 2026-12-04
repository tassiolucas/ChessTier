package app.chesstier.review

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.insight.Concept
import app.chesstier.insight.MoveInsight
import app.chesstier.coach.writer.SpokenMove
import app.chesstier.coach.writer.SpokenNumber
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
    /** A linha do motor do melhor lance (UCI, até 5 lances), para o porquê e a linha do card (#578). */
    val bestPv: List<String> = emptyList(),
    /** Mate em N do melhor lance, do ponto de vista de quem jogou; null se não há. */
    val bestMate: Int? = null,
    /** O que o tutor joga depois de um lance do jogador (UCI, até 3 lances). */
    val punishPv: List<String> = emptyList(),
) {
    val delta: Double get() = playerWinAfter - playerWinBefore
    val label: String get() = app.chesstier.chess.MoveNotation.label(ply, san)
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
     * negativa), sem dois lances seguidos, em ordem de jogo. Partida curta nunca fica de fora de
     * um lado: o lance de maior variação de cada lado (a partir de [minGuaranteedSwing]) entra
     * sempre, mesmo abaixo de [minSwing] ou ao lado de outro momento.
     */
    fun pick(
        analyses: List<MoveAnalysis>,
        insights: List<MoveInsight>,
        playerSide: Side,
        n: Int = 5,
        minSwing: Double = 8.0,
        minGuaranteedSwing: Double = 1.0,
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
                bestPv = a.before.best?.pvUci.orEmpty().take(ReviewExplainer.ENGINE_LINE_PLIES),
                bestMate = a.before.best?.eval?.forSide(a.mover)?.mate?.takeIf { it > 0 },
                punishPv = if (a.mover == playerSide && after < before) {
                    (ins?.refutation ?: a.after.best?.pvUci).orEmpty().take(ReviewExplainer.PUNISH_LINE_PLIES)
                } else {
                    emptyList()
                },
            )
        }.sortedByDescending { abs(it.delta) }
        // Os lances decisivos dos dois lados, mesmo em partida curta.
        val chosen = mutableListOf<KeyMoment>()
        for (byPlayer in listOf(true, false)) {
            candidates.firstOrNull { it.byPlayer == byPlayer && abs(it.delta) >= minGuaranteedSwing }?.let { chosen += it }
        }
        for (c in candidates) {
            if (chosen.size >= n) break
            if (abs(c.delta) < minSwing || chosen.any { abs(it.ply - c.ply) <= 1 }) continue
            chosen += c
        }
        return chosen.sortedBy { it.ply }
    }

    /** A fala do momento é intenção + fatos; quem escreve o texto é o redator (banco de frases da coach). */
    fun specFor(m: KeyMoment): UtteranceSpec {
        val concept = m.conceptIds.firstNotNullOfOrNull { Concept.byId(it) }
        val missed = m.missedIds.firstNotNullOfOrNull { Concept.byId(it) }
        val best = m.bestUci?.takeIf { it.take(4) != m.uci.take(4) }?.let { SpokenMove.parse(m.fenBefore, it) }
        val (key, slotConcept) = when {
            m.byPlayer && m.delta > 0 -> "player_gain" to concept
            m.byPlayer && missed != null && best != null -> "player_missed" to missed
            m.byPlayer && best != null -> "player_costly" to null
            m.byPlayer -> "player_worse" to null
            m.delta > 0 -> "opp_slip" to null
            else -> "opp_strong" to concept
        }
        val facts = buildMap {
            putAll(spokenFacts(m))
            best?.let { put("melhor", it.melhor()) }
            slotConcept?.let { put("conceito", it.displayName.lowercase()) }
        }
        return UtteranceSpec(Intent.REVIEW_SCENE, detail = key, facts = facts)
    }

    /** `{lance}`, `{no_lance}` and `{numero}` of the moment, said by piece and square (never SAN). */
    internal fun spokenFacts(m: KeyMoment): Map<String, String> = buildMap {
        SpokenMove.parse(m.fenBefore, m.uci)?.let {
            put("lance", it.lance())
            put("no_lance", it.noLance())
        }
        put("numero", SpokenNumber.of(m.ply, m.byPlayer))
    }

    /** O lance que mais derrubou a chance do jogador (o "lance que mudou a partida"). */
    fun turningPoint(moments: List<KeyMoment>): KeyMoment? = moments.minByOrNull { it.delta }?.takeIf { it.delta < 0 }

    /** O melhor momento do jogador: o lance dele que mais subiu a chance. */
    fun bestPlayerMoment(moments: List<KeyMoment>): KeyMoment? =
        moments.filter { it.byPlayer }.maxByOrNull { it.delta }?.takeIf { it.delta > 0 }

    private fun round1(x: Double) = (x * 10).roundToInt() / 10.0
}

object PostGameSummary {
    /** As frases do resumo (resultado, melhor momento, virada, foco), como intenções para o redator. */
    fun specs(playerScore: Double?, reason: String, moments: List<KeyMoment>, insights: List<MoveInsight>): List<UtteranceSpec> {
        val result = UtteranceSpec(
            Intent.REVIEW_RESULT,
            detail = when (playerScore) { 1.0 -> "vitoria"; 0.0 -> "derrota"; 0.5 -> "empate"; else -> "fim" },
            facts = reason.takeIf { it.isNotBlank() }?.let { mapOf("motivo" to "por $it") }.orEmpty(),
        )
        val best = KeyMomentPicker.bestPlayerMoment(moments)?.let {
            UtteranceSpec(Intent.REVIEW_BEST, facts = KeyMomentPicker.spokenFacts(it))
        }
        val turning = KeyMomentPicker.turningPoint(moments)?.let {
            UtteranceSpec(Intent.REVIEW_TURNING, detail = if (it.byPlayer) "player" else "opponent", facts = KeyMomentPicker.spokenFacts(it))
        }
        val focus = focusFor(insights)?.let { UtteranceSpec(Intent.REVIEW_FOCUS, facts = mapOf("conceito" to it.displayName.lowercase())) }
        return listOfNotNull(result, best, turning, focus)
    }

    /** Frase de texto da revisão quando a partida acabou por tempo (#177); null nos demais motivos. */
    fun timeNote(playerScore: Double?, reason: String): String? {
        if (!reason.startsWith(app.chesstier.game.GameLoop.TIME_REASON)) return null
        return when {
            reason.contains("material insuficiente") -> "O tempo acabou, mas o adversário não tinha material para dar mate: empate."
            playerScore == 0.0 -> "Você perdeu por tempo: o seu relógio zerou."
            playerScore == 1.0 -> "Você venceu por tempo: o relógio do adversário zerou."
            else -> "A partida acabou por tempo."
        }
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
