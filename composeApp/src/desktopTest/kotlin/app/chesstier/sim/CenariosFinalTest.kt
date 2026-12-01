package app.chesstier.sim

import app.chesstier.coach.director.CoachFrequency
import app.chesstier.coach.director.Intent
import app.chesstier.data.ActiveGameSession
import app.chesstier.insight.Concept
import kotlin.test.Test

/**
 * Detectores de final da #69 numa partida que chega a um final de rei e peão contra rei: com o rei adversário
 * fora do quadrado, o lance f7 é detectado como regra do quadrado e o diretor fala primeiro a regra do quadrado (P1),
 * e não o aviso do peão passado (P2) (AC-TUT-11, #758). A partida é uma sequência de capturas
 * legais até sobrar o peão f das brancas (o simulador retoma partidas a partir da posição inicial). As três
 * ideias de final (quadrado, rei na frente do peão, oposição) são provadas sem a UI em KingPawnGameInsightTest
 * (shared/commonTest), com posições clássicas em EndgameDetectorsTest.
 */
class CenariosFinalTest {
    private val partida = (
        "b1c3 d7d5 c3d5 d8d5 a1b1 d5g2 f1g2 c7c6 g2c6 b7c6 g1f3 f7f5 a2a4 h7h6 c2c3 h8h7 h2h4 e8d8 b2b4 a7a6 "
        + "d2d3 g7g5 h4g5 h6g5 f3g5 h7h1 e1d2 h1d1 d2d1 f5f4 c1f4 a6a5 b4a5 a8a5 f4b8 a5g5 e2e4 e7e6 d1e2 d8e7 "
        + "b8h2 e6e5 h2e5 g5e5 e2e1 e5e4 d3e4 e7e6 e1d1 e6e7 d1e1 e7d6 b1b5 c6b5 a4b5 c8f5 e4f5 g8f6 e1d1 d6c5 "
        + "f2f3 c5b6 c3c4 f6g4 f3g4 f8e7 d1c2 e7f6 c2c1 b6c5 g4g5 c5c4 g5f6 c4b5 c1c2 b5c4 c2d2 c4d4 d2e2 d4e4 "
        + "e2d2 e4f5"
    ).split(" ")

    @Test
    fun finalDeReiEPeaoComentado() = simular(
        "final-rei-e-peao",
        momentoDeEnsino = true,
        sessaoSalva = ActiveGameSession(movesUci = partida),
        oponente = listOf("f5g6"),
    ) {
        abrirJogar()
        // Spec #561 (D2): em frequência Normal a classe C espera 4 meios-lances desde a última fala; o roteiro joga o
        // lance 2 meios-lances depois da dica de fase, então pede a frequência Muito.
        facade.setCoachFrequency(CoachFrequency.MANY)
        val total = lances.size
        tocar("f6f7")
        esperar("lance f6f7 feito", timeoutMs = 10_000) { lances.size > total }
        esperar("análise de f7", timeoutMs = 15_000) { facade.insights.value.any { it.isPlayer && it.san == "f7" } }
        // AC-TUT-11 (#758, decisão do Tássio 30/11): no mesmo lance P2 (peão passado chega à 7ª, 60) e P1 (regra do
        // quadrado, 55) disputam a única fala e o quadrado vem primeiro; o aviso do peão fica para um lance seguinte.
        esperar("fala sobre a regra do quadrado", timeoutMs = 15_000) {
            falas.any { it.focus?.concept == Concept.SQUARE_RULE }
        }
        val insights = facade.insights.value
        for (i in insights) nota("${i.san}: ${i.concepts.joinToString { it.concept.id }}")
        nota("falas: ${falas.joinToString { "${it.intent}/${it.focus?.concept}" }}")
        conferir("f7 é regra do quadrado") { insights.first { it.isPlayer && it.san == "f7" }.concepts.any { it.concept == Concept.SQUARE_RULE } }
        conferir("AC-TUT-11: o diretor fala o quadrado em f7, uma fala só e sem o aviso do peão passado nesse lance") {
            val emF7 = falas.filter { it.insight?.san == "f7" }
            emF7.size == 1 && emF7.single().focus?.concept == Concept.SQUARE_RULE && falas.none { it.intent == Intent.PASSED_PAWN && it.insight?.san == "f7" }
        }
        print("fim")
    }
}
