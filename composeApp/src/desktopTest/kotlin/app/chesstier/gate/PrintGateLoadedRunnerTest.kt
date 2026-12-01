package app.chesstier.gate

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-REL-09 (gate de regressão estável, shard 1): sob carga, o print "free-play/com-partida" saiu com o tabuleiro na posição inicial
 * e o balão "Assunto novo para hoje", com a lista já em Nf6 (captura antes de a UI aplicar os lances). Aqui os lances só chegam
 * 10 s depois (além do teto de 6 s do settle) de a tela subir, fora da thread principal; o print tem de esperar o estado final e bater com a golden.
 */
class PrintGateLoadedRunnerTest {
    @Test
    fun gamePrintWaitsForTheFinalStateWhenTheMovesArriveLate() {
        val screen = GateScreens.lateScholarOpening(lateMs = 10_000)
        val result = PrintGate.run(screen, "Jogo livre", Viewport.PORTRAIT)
        assertTrue(!result.failed, "print capturado antes do estado final: ${result.problems} golden=${result.golden?.message}")
    }
}
