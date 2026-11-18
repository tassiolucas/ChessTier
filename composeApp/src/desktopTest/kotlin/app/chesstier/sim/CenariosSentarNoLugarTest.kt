package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.coach.swap.SwapAttempt
import app.chesstier.sim.Posicoes.INICIAL
import app.chesstier.ui.boardInput
import app.chesstier.ui.swapInteraction
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * #64: "sente no meu lugar" com o Chessnut. Depois de 1.e3 e6 2.Dh5 a6 3.Dxh7?? o jogador abre o desafio:
 * o lance é feito na tela, os LEDs ficam apagados e o tabuleiro físico não muda; ao sair, o fluxo normal guia as peças.
 */
class CenariosSentarNoLugarTest {
    private suspend fun Simulacao.ateOMomentoDeEnsino() {
        comecarNoChessnut()
        jogar("e2e3")
        executarOponente("e7e6")
        jogar("d1h5")
        executarOponente("a7a6")
        jogar("h5h7", "Dxh7??")
        esperar("abre o momento de ensino", timeoutMs = 10_000) { facade.teaching.value != null }
        esperar("os LEDs mostram a seta da punição antes do desafio") { leds.isNotEmpty() }
    }

    /**
     * Faz o lance pela mesma entrada que a tela dá ao tabuleiro (#64): com o momento de ensino ainda aberto,
     * só o desafio libera o toque. Sem a ligação na tela, [boardInput] devolve null e o lance não acontece.
     */
    private fun Simulacao.lanceNaTela(de: String, para: String) {
        val swap = facade.swap.value ?: error("desafio fechado")
        val entrada = boardInput(
            play = null,
            swap = swapInteraction(swap.challenge.fen, onMove = { facade.swapMove(it) }, onPromotion = { _, _, _ -> }),
            swapOpen = true,
            teaching = facade.teaching.value != null,
            reviewing = facade.review.value != null,
            askingThreat = false,
        ) ?: error("o tabuleiro da tela está inerte durante o desafio")
        conferir("a peça pode ser pega na tela") { entrada.canPick(de) && para in entrada.targetsFrom(de) }
        entrada.onMove(de, para)
    }

    /** Abre o desafio, joga a punição na tela e confere que nada mexeu na mesa. */
    private suspend fun Simulacao.desafioNaTela() {
        val mesa = posicaoNoChessnut
        val historico = lances
        conferir("abre o desafio") { kotlinx.coroutines.runBlocking { facade.beginSwap() } }
        esperar("LEDs apagados durante o desafio") { leds.isEmpty() }
        print("desafio-aberto")
        lanceNaTela("h8", "h7")
        conferir("o lance feito na tela é julgado como o melhor") { facade.swap.value?.last == SwapAttempt.Best }
        pausa(800)
        conferir("LEDs seguem apagados depois do lance na tela") { leds.isEmpty() }
        conferir("o tabuleiro físico está intacto") { posicaoNoChessnut == mesa }
        conferir("o histórico da partida não ganhou o lance do desafio") { lances == historico }
        assertEquals(historico, lances)
    }

    @Test
    fun voltarOLanceDepoisDoDesafio() = simular(
        "sentar-no-lugar-voltar-no-chessnut",
        momentoDeEnsino = true,
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e6", "a7a6", "b7b6"),
    ) {
        ateOMomentoDeEnsino()
        desafioNaTela()
        facade.leaveSwap(TeachingChoice.TAKEBACK)
        esperar("LEDs pedem para desfazer Dxh7") { leds == setOf("h5", "h7") }
        gestos("devolve a dama e o peão", "h7" to "", "h5" to "Q", "h7" to "p")
        esperar("posição restaurada") { leds.isEmpty() && lances.size == 4 }
        jogar("d2d4")
        esperar("o jogo segue do ponto anterior ao erro") { lances == listOf("e3", "e6", "Qh5", "a6", "d4", "b6") }
    }

    @Test
    fun seguirDepoisDoDesafio() = simular(
        "sentar-no-lugar-seguir-no-chessnut",
        momentoDeEnsino = true,
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e6", "a7a6", "h8h7"),
    ) {
        ateOMomentoDeEnsino()
        desafioNaTela()
        facade.leaveSwap(TeachingChoice.CONTINUE)
        executarOponente("h8h7")
        esperar("o oponente puniu com Txh7") { lances.lastOrNull() == "Rxh7" && facade.teaching.value == null }
    }
}
