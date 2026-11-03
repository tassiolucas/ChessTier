package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.game.PlayerColor
import app.chesstier.insight.Concept
import app.chesstier.sim.Posicoes.INICIAL
import kotlin.test.Test

/** Detectores de conceito da #4 na partida real: peça solta capturada, peça solta ignorada, um insight por lance. */
class CenariosConceitosTest {

    @Test
    fun capturaADamaSolta() = simular(
        "conceitos-captura-peca-solta",
        oponente = listOf("e7e5", "d8g5", "a7a6"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e4")
        esperar("e5") { lances.size == 2 }
        tocar("g1f3")
        esperar("Dg5?? deixa a dama solta") { lances.size == 4 }
        tocar("f3g5")
        esperar("Cxg5 e a6") { lances.size == 6 }
        esperar("um insight por lance", timeoutMs = 15_000) { facade.insights.value.map { it.san } == lances }
        val cxg5 = facade.insights.value[4]
        nota("Cxg5: ${cxg5.concepts.joinToString { it.concept.id }}")
        conferir("Cxg5 é captura de peça solta") { cxg5.concepts.any { it.concept == Concept.CAPTURES_HANGING } }
        conferir("Dg5 do oponente é deixar peça solta") {
            facade.insights.value[3].concepts.any { it.concept == Concept.HANGS_PIECE }
        }
    }

    @Test
    fun ignoraADamaSoltaNoChessnut() = simular(
        "conceitos-peca-solta-ignorada-no-chessnut",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "d8g5", "a7a6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("e7e5")
        jogar("g1f3")
        executarOponente("d8g5")
        jogar("d2d3", "joga d3 sem ver a dama solta em g5")
        esperar("insight de d3", timeoutMs = 15_000) { facade.insights.value.any { it.san == "d3" } }
        val d3 = facade.insights.value.first { it.san == "d3" }
        nota("d3: conceitos=${d3.concepts.joinToString { it.concept.id }} faltou=${d3.missed.joinToString { it.concept.id }}")
        conferir("d3 deixou de capturar a peça solta") { d3.missed.any { it.concept == Concept.MISSED_HANGING } }
        conferir("e não é captura de peça solta") { d3.concepts.none { it.concept == Concept.CAPTURES_HANGING } }
    }
}
