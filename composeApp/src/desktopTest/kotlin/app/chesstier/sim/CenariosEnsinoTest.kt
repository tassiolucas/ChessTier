package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.game.PlayerColor
import app.chesstier.sim.Posicoes.INICIAL
import kotlin.test.Test

/**
 * Momento de ensino da #7: depois de Dxh7?? (1.e3 e6 2.Dh5 a6 3.Dxh7?? Txh7) o oponente espera, aparecem a seta
 * e os botões; "Voltar meu lance" desfaz só o erro, "Seguir jogando" segue, no Chessnut os LEDs guiam e "Nunca" desliga.
 */
class CenariosEnsinoTest {
    private val ateOErro = listOf("e7e6", "a7a6")

    private suspend fun Simulacao.jogarAteOErroNaTela() {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e3")
        esperar("e6") { lances.size == 2 }
        tocar("d1h5")
        esperar("a6") { lances.size == 4 }
        tocar("h5h7")
    }

    @Test
    fun voltarMeuLance() = simular("ensino-voltar-meu-lance", momentoDeEnsino = true, oponente = ateOErro + listOf("b7b6")) {
        jogarAteOErroNaTela()
        esperar("abre o momento de ensino", timeoutMs = 10_000) { facade.teaching.value != null }
        val momento = facade.teaching.value!!
        nota("pergunta: ${momento.question} | explicação: ${momento.explanation} | setas: ${momento.arrows}")
        conferir("tem seta e os três botões") { momento.arrows.isNotEmpty() && momento.options.size == 3 }
        pausa(1_000)
        conferir("o oponente espera enquanto o momento está aberto") { lances.size == 5 }
        print("momento-de-ensino")
        facade.resolveTeaching(TeachingChoice.TAKEBACK)
        esperar("desfaz exatamente Dxh7") { lances == listOf("e3", "e6", "Qh5", "a6") && facade.teaching.value == null }
        tocar("d2d4")
        esperar("o jogo segue do ponto anterior ao erro") { lances == listOf("e3", "e6", "Qh5", "a6", "d4", "b6") }
        print("depois-de-voltar")
    }

    @Test
    fun seguirJogando() = simular("ensino-seguir-jogando", momentoDeEnsino = true, oponente = ateOErro + listOf("h8h7")) {
        jogarAteOErroNaTela()
        esperar("abre o momento de ensino", timeoutMs = 10_000) { facade.teaching.value != null }
        facade.resolveTeaching(TeachingChoice.CONTINUE)
        esperar("o oponente pune com Txh7") { lances.lastOrNull() == "Rxh7" && facade.teaching.value == null }
    }

    @Test
    fun voltarMeuLanceNoChessnut() = simular(
        "ensino-voltar-no-chessnut",
        momentoDeEnsino = true,
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = ateOErro + listOf("b7b6"),
    ) {
        comecarNoChessnut()
        jogar("e2e3")
        executarOponente("e7e6")
        jogar("d1h5")
        executarOponente("a7a6")
        jogar("h5h7", "Dxh7??")
        esperar("abre o momento de ensino", timeoutMs = 10_000) { facade.teaching.value != null }
        esperar("LEDs mostram a seta da punição") { leds.isNotEmpty() }
        print("momento-no-chessnut")
        facade.resolveTeaching(TeachingChoice.TAKEBACK)
        esperar("LEDs pedem para desfazer Dxh7") { leds == setOf("h5", "h7") }
        print("voltando-no-chessnut")
        gestos("devolve a dama e o peão", "h7" to "", "h5" to "Q", "h7" to "p")
        esperar("posição restaurada") { leds.isEmpty() && lances.size == 4 }
        jogar("d2d4")
        esperar("o jogo segue") { lances == listOf("e3", "e6", "Qh5", "a6", "d4", "b6") }
    }

    @Test
    fun tentarDeNovoNoChessnut() = simular(
        "ensino-tentar-de-novo-no-chessnut",
        momentoDeEnsino = true,
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = ateOErro + listOf("b7b6"),
    ) {
        comecarNoChessnut()
        jogar("e2e3")
        executarOponente("e7e6")
        jogar("d1h5")
        executarOponente("a7a6")
        jogar("h5h7", "Dxh7??")
        esperar("abre o momento de ensino", timeoutMs = 10_000) { facade.teaching.value != null }
        conferir("oferece tentar de novo") { facade.teaching.value!!.options.any { it.first == TeachingChoice.RETRY } }
        facade.resolveTeaching(TeachingChoice.RETRY)
        esperar("LEDs pedem para desfazer Dxh7") { leds == setOf("h5", "h7") }
        gestos("devolve a dama e o peão", "h7" to "", "h5" to "Q", "h7" to "p")
        esperar("posição restaurada") { leds.isEmpty() && lances.size == 4 }
        jogar("d2d4")
        esperar("o jogo segue com a nova tentativa") { lances == listOf("e3", "e6", "Qh5", "a6", "d4", "b6") }
    }

    @Test
    fun modoNuncaDesliga() = simular("ensino-modo-nunca", momentoDeEnsino = true, oponente = ateOErro + listOf("h8h7")) {
        facade.setTeachMode(TeachMode.NEVER)
        jogarAteOErroNaTela()
        esperar("o oponente responde direto") { lances.lastOrNull() == "Rxh7" }
        conferir("nenhum momento de ensino") { facade.teaching.value == null }
    }
}
