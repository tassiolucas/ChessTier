package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.data.ActiveGameSession
import app.chesstier.game.PlayerColor
import app.chesstier.sim.Posicoes.INICIAL
import kotlin.test.Test

/** Voltar lance com o Chessnut conectado, mate e afogamento no tabuleiro e nova partida a partir da posição final. */
class CenariosFimEVoltarTest {

    @Test
    fun voltaLanceNoChessnut() = simular(
        "voltar-lance-no-chessnut",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6", "d7d6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("e7e5")
        jogar("g1f3")
        executarOponente("b8c6")
        voltarLance()
        esperar("LEDs nas casas a desfazer") { leds == setOf("g1", "f3", "b8", "c6") }
        conferir("lances voltam") { lances == listOf("e4", "e5") }
        print("voltando-o-lance")
        gestos("volta o cavalo branco", "f3" to "", "g1" to "N")
        esperar("falta o cavalo preto") { leds == setOf("b8", "c6") }
        gestos("volta o cavalo preto", "c6" to "", "b8" to "n")
        esperar("posição restaurada") { leds.isEmpty() }
        jogar("d2d4")
        esperar("segue do ponto restaurado") { lances == listOf("e4", "e5", "d4", "d6") }
    }

    @Test
    fun mateNoChessnutENovaPartida() = simular(
        "fim-mate-no-chessnut-e-nova-partida",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6", "g8f6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("e7e5")
        jogar("f1c4")
        executarOponente("b8c6")
        jogar("d1h5")
        executarOponente("g8f6")
        jogar("h5f7", "Dxf7#")
        esperar("mate: a partida termina 1-0") { facade.gameOver.value?.result == "1-0" && !partidaAtiva }
        print("mate")
        val final = posicaoNoChessnut!!
        novaPartida(PlayerColor.WHITE)
        esperar("pede para arrumar a posição inicial") { leds == Posicoes.diferencas(final, Posicoes.INICIAL) }
        conferir("não começa com o tabuleiro na posição final") { !partidaAtiva }
        print("arrumar-depois-do-mate")
        arrumar("arruma a posição inicial", INICIAL)
        esperar("tudo pronto") { leds.isEmpty() && disse("Tudo pronto") }
        novaPartida(PlayerColor.WHITE)
        esperar("nova partida no Chessnut") { partidaAtiva && !naTela && lances.isEmpty() }
    }

    /** Afogamento mais curto conhecido (Sam Loyd): 10.De6 afoga. */
    private val antesDoAfogamento = listOf(
        "e2e3", "a7a5", "d1h5", "a8a6", "h5a5", "h7h5", "h2h4", "a6h6", "a5c7", "f7f6",
        "c7d7", "e8f7", "d7b7", "d8d3", "b7b8", "d3h7", "b8c8", "f7g6",
    )

    @Test
    fun afogamentoNoChessnut() = simular(
        "fim-afogamento-no-chessnut",
        chessnut = SimulatedChessnutBoard(placement = Posicoes.apos(antesDoAfogamento)),
        sessaoSalva = ActiveGameSession(movesUci = antesDoAfogamento),
    ) {
        abrirJogar()
        esperar("retoma no Chessnut") { !naTela && partidaAtiva && leds.isEmpty() }
        jogar("c8e6", "De6, afogando o rei preto")
        esperar("empate por afogamento") { facade.gameOver.value?.result == "1/2-1/2" && !partidaAtiva }
        print("afogamento")
    }
}
