package app.chesstier.sim

import app.chesstier.coach.director.CoachFrequency
import app.chesstier.data.ActiveGameSession
import app.chesstier.insight.Concept
import kotlin.test.Test

/**
 * Detectores de estratégia da #68 numa partida posicional (Najdorf com ...e5, sem tática): posto avançado em d5,
 * troca do cavalo pelo bispo de e7 ficando com o par de bispos e torre na coluna d semiaberta.
 * Os mesmos lances são provados sem a UI em PositionalGameInsightTest (shared/commonTest).
 */
class CenariosEstrategiaTest {
    private val abertura = "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5 d4b3 f8e7".split(" ")
    private val plano = listOf("c3d5", "d5e7", "d1d2", "a1d1")
    private val respostas = listOf("b8d7", "d8e7", "e8g8")

    @Test
    fun partidaPosicionalComTresIdeias() = simular(
        "estrategia-partida-posicional",
        momentoDeEnsino = true,
        sessaoSalva = ActiveGameSession(movesUci = abertura),
        oponente = respostas,
    ) {
        abrirJogar()
        // Spec #561 (D2): uma fala a cada ~4 meios-lances em frequência Normal; o roteiro joga um lance a cada 2, então
        // pede a frequência Muito (janela de 2 meios-lances) para o diretor comentar uma ideia por lance.
        facade.setCoachFrequency(CoachFrequency.MANY)
        val sans = listOf("Nd5", "Nxe7", "Qd2", "Rd1")
        for ((n, uci) in plano.withIndex()) {
            val total = lances.size
            tocar(uci)
            esperar("lance $uci feito", timeoutMs = 10_000) { lances.size > total }
            if (uci != plano.last()) esperar("resposta ao lance $uci", timeoutMs = 10_000) { lances.size == total + 2 }
            // Espaça os lances: o diretor só fala do lance cuja análise chegou, e o cooldown da #50 segue valendo.
            esperar("análise de ${sans[n]}", timeoutMs = 15_000) { facade.insights.value.any { it.isPlayer && it.san == sans[n] } }
            pausa(500)
        }
        esperar("insights dos quatro lances", timeoutMs = 15_000) { facade.insights.value.filter { it.isPlayer }.map { it.san }.containsAll(listOf("Nd5", "Nxe7", "Qd2", "Rd1")) }
        val insights = facade.insights.value
        for (i in insights) nota("${i.san}: ${i.concepts.joinToString { it.concept.id }}")
        nota("falas: ${falas.joinToString { "${it.intent}/${it.focus?.concept}" }}")
        fun lance(san: String) = insights.first { it.isPlayer && it.san == san }
        val seus = listOf("Nd5", "Nxe7", "Qd2", "Rd1").map(::lance)
        conferir("Cd5 é posto avançado") { seus[0].concepts.any { it.concept == Concept.KNIGHT_OUTPOST && it.squares == listOf("d5") } }
        conferir("Cxe7 ganha o par de bispos") { seus[1].concepts.any { it.concept == Concept.BISHOP_PAIR_GAINED } }
        conferir("Td1 é coluna semiaberta") { seus[3].concepts.any { it.concept == Concept.SEMI_OPEN_FILE && it.detail == "coluna d" } }
        val positionais = setOf(Concept.KNIGHT_OUTPOST, Concept.BISHOP_PAIR_GAINED, Concept.SEMI_OPEN_FILE)
        val faladas = falas.mapNotNull { it.focus?.concept }.filter { it in positionais }
        nota("falas posicionais: $faladas")
        conferir("o diretor fala 3 ideias posicionais distintas, uma por lance") { faladas.toSet() == positionais && faladas.size == 3 }
        conferir("o limite da #50 segue valendo: nenhuma fala repetida em sequência") {
            falas.zipWithNext().none { (a, b) -> a.intent == b.intent && a.focus?.concept != null && a.focus?.concept == b.focus?.concept }
        }
        conferir("nenhum desses lances é tática") { seus.all { m -> m.concepts.none { it.concept.category == Concept.Category.TACTIC } } }
        print("fim")
    }
}
