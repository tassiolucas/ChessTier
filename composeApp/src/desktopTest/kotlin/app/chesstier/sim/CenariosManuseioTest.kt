package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.sim.Posicoes.INICIAL
import kotlin.test.Test

/** A mão no tabuleiro: levantar e devolver, arrastar por casas, derrubar peça, mexer na peça do oponente. */
class CenariosManuseioTest {

    @Test
    fun levantaPensaEDevolve() = simular(
        "manuseio-levanta-pensa-e-devolve",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5"),
    ) {
        comecarNoChessnut()
        gestos("levanta o cavalo g1, pensa e devolve", "g1" to "", "g1" to "N", intervaloMs = 1_500)
        conferir("nenhum lance, nenhum aviso, nenhum LED") {
            lances.isEmpty() && eventos("placement_unrecognized") == 0 && leds.isEmpty()
        }
        jogar("e2e4")
        esperar("o próximo lance entra normal") { lances == listOf("e4", "e5") }
    }

    @Test
    fun arrastaPorCasasIntermediarias() = simular(
        "manuseio-arrasta-por-casas",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("e7e5")
        // O bispo desliza f1→e2→d3→c4 encostando em cada casa, sem parar.
        gestos(
            "arrasta o bispo f1→e2→d3→c4",
            "f1" to "", "e2" to "B", "e2" to "", "d3" to "B", "d3" to "", "c4" to "B",
            intervaloMs = 100,
        )
        esperar("entra Bc4, não Be2 nem Bd3") { lances.getOrNull(2) == "Bc4" }
        executarOponente("b8c6")
    }

    @Test
    fun derrubaPecaSemQuerer() = simular(
        "manuseio-derruba-peca",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("e7e5")
        gestos("esbarra no peão h2, que cai em g3", "h2" to "", "g3" to "P")
        esperar("LEDs na casa errada e na de origem") { leds == setOf("h2", "g3") }
        print("peca-derrubada")
        gestos("devolve o peão para h2", "g3" to "", "h2" to "P")
        esperar("LEDs apagam") { leds.isEmpty() }
        conferir("nenhum lance contou") { lances == listOf("e4", "e5") }
        jogar("g1f3")
        esperar("segue normal") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
    }

    @Test
    fun mexeNaPecaDoOponenteNaSuaVez() = simular(
        "manuseio-mexe-peca-do-oponente",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("e7e5")
        gestos("joga d7→d6 com a peça preta", "d7" to "", "d6" to "p")
        esperar("LEDs na casa errada e na de origem") { leds == setOf("d7", "d6") }
        conferir("a coach avisa") { eventos("placement_unrecognized") == 1 }
        gestos("devolve o peão preto", "d6" to "", "d7" to "p")
        esperar("LEDs apagam") { leds.isEmpty() }
        jogar("g1f3")
        esperar("segue normal") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
    }
}
