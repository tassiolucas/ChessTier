package app.chesstier.sim

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.game.PlayerColor
import app.chesstier.sim.Posicoes.INICIAL
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test

/**
 * Motor de análise da #3 de ponta a ponta: cada lance analisado (separado do oponente), o oponente não espera
 * a análise, voltar lance descarta análise velha e o fim de partida grava as análises.
 * O oponente roteirizado não sabe analisar (devolve análise vazia): análise com 3 linhas prova que veio do analista.
 */
class CenariosAnalistaTest {

    /** Analista de material que demora [atrasoMs] por posição e conta as chamadas. */
    private class AnalistaLento(private val atrasoMs: Long) : AnalysisEngine {
        private val material = MaterialAnalysisEngine()
        val chamadas = AtomicInteger()
        override val name = "lento"
        override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
            chamadas.incrementAndGet()
            delay(atrasoMs)
            return material.analyse(fen, multiPv, movetimeMs)
        }
    }

    @Test
    fun cadaLanceAnalisadoEBlunderReconhecido() = simular(
        "analista-cada-lance-e-blunder",
        oponente = listOf("e7e6", "a7a6", "h8h7"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e3")
        esperar("e6") { lances.size == 2 }
        tocar("d1h5")
        esperar("a6") { lances.size == 4 }
        tocar("h5h7")
        esperar("Txh7") { lances == listOf("e3", "e6", "Qh5", "a6", "Qxh7", "Rxh7") }
        esperar("uma análise por lance, na ordem", timeoutMs = 15_000) { analises.map { it.san } == lances }
        conferir("cada análise tem as 3 melhores linhas (do analista, não do oponente)") {
            analises.all { it.before.lines.size == 3 }
        }
        conferir("Dxh7 é BLUNDER") { analises[4].quality == MoveQuality.BLUNDER }
        conferir("Txh7 é o melhor lance") { analises[5].quality in setOf(MoveQuality.BEST, MoveQuality.ONLY_MOVE) }
        conferir("o melhor lance sugerido para as brancas não era Dxh7") { analises[4].bestUci != "h5h7" }
        print("depois-do-blunder")
    }

    @Test
    fun oponenteNaoEsperaAAnalise() = AnalistaLento(atrasoMs = 1_500).let { lento ->
        simular(
            "analista-oponente-nao-espera",
            oponente = listOf("e7e5", "b8c6"),
            analista = lento,
        ) {
            abrirJogar()
            novaPartida(PlayerColor.WHITE)
            tocar("e2e4")
            esperar("o oponente responde antes de a análise (1,5 s por posição) terminar", timeoutMs = 1_000) {
                lances == listOf("e4", "e5")
            }
            tocar("g1f3")
            esperar("de novo rápido", timeoutMs = 1_000) { lances.size == 4 }
            esperar("as análises chegam depois", timeoutMs = 30_000) { analises.map { it.san } == lances }
            nota("análises pedidas ao motor lento: ${lento.chamadas.get()}")
        }
    }

    @Test
    fun voltarLanceDescartaAnaliseVelha() = simular(
        "analista-voltar-lance",
        oponente = listOf("e7e5", "b8c6", "d7d6"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e4")
        esperar("e5") { lances.size == 2 }
        tocar("g1f3")
        esperar("Cc6") { lances.size == 4 }
        esperar("4 análises", timeoutMs = 15_000) { analises.size == 4 }
        voltarLance()
        esperar("lances voltam") { lances == listOf("e4", "e5") }
        esperar("análises do lance desfeito somem") { analises.map { it.san } == lances }
        tocar("d2d4")
        esperar("d6") { lances == listOf("e4", "e5", "d4", "d6") }
        esperar("análises batem com os lances novos", timeoutMs = 15_000) { analises.map { it.san } == lances }
        conferir("nenhuma análise de Cf3 sobrou") { analises.none { it.san == "Nf3" || it.san == "Nc6" } }
    }

    @Test
    fun analiseNoChessnut() = simular(
        "analista-no-chessnut",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("e7e5")
        jogar("g1f3")
        executarOponente("b8c6")
        esperar("uma análise por lance confirmado no tabuleiro", timeoutMs = 15_000) { analises.map { it.san } == lances }
    }

    @Test
    fun fimDePartidaGravaAsAnalises() = simular(
        "analista-fim-de-partida-grava",
        oponente = listOf("e7e5", "d8h4"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("f2f3")
        esperar("e5") { lances.size == 2 }
        tocar("g2g4")
        esperar("mate do louco") { facade.gameOver.value?.result == "0-1" }
        esperar("a partida gravada tem uma análise por lance", timeoutMs = 15_000) {
            facade.recentGames.value.firstOrNull()?.analysisJson?.let { Regex("\"ply\":").findAll(it).count() } == 4
        }
        val gravada = facade.recentGames.value.first().analysisJson
        nota("análise gravada:\n$gravada")
        conferir("g4 aparece como BLUNDER") { Regex("\"san\":\"g4\",\"quality\":\"BLUNDER\"").containsMatchIn(gravada) }
        print("fim-com-revisao")
    }
}
