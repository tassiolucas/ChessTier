package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.game.PlayerColor
import app.chesstier.sim.Posicoes.INICIAL
import kotlin.test.Test

/** Executar o lance do oponente no Chessnut: errado, pela metade, adiantando o seu lance e jogando de pretas. */
class CenariosOponenteTest {

    @Test
    fun executaOLanceErrado() = simular(
        "oponente-executa-errado",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        esperar("LEDs pedem e7→e5") { leds == setOf("e7", "e5") }
        gestos("move o peão para e6 em vez de e5", "e7" to "", "e6" to "p")
        esperar("LEDs mostram o que corrigir") { leds == setOf("e6", "e5") }
        conferir("a coach avisa a posição diferente") { eventos("engine_move_mismatch") == 1 }
        print("oponente-errado")
        gestos("corrige para e5", "e6" to "", "e5" to "p")
        esperar("LEDs apagam") { leds.isEmpty() }
        jogar("g1f3")
        esperar("segue normal") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
    }

    @Test
    fun executaPelaMetade() = simular(
        "oponente-executa-pela-metade",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        esperar("LEDs pedem e7→e5") { leds == setOf("e7", "e5") }
        gestos("levanta o peão de e7 e segura", "e7" to "")
        pausa(1_000)
        conferir("LEDs continuam pedindo o lance, sem aviso") {
            leds == setOf("e7", "e5") && eventos("engine_move_mismatch") == 0
        }
        gestos("coloca em e5", "e5" to "p")
        esperar("LEDs apagam") { leds.isEmpty() }
    }

    @Test
    fun jogaOSeuAntesDeExecutarODele() = simular(
        "oponente-joga-o-seu-antes",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        esperar("LEDs pedem e7→e5") { leds == setOf("e7", "e5") }
        gestos("joga Cf3 sem executar e5", "g1" to "", "f3" to "N")
        esperar("LEDs mostram tudo o que difere") { leds == setOf("g1", "f3", "e7", "e5") }
        print("adiantou-o-lance")
        gestos("devolve o cavalo", "f3" to "", "g1" to "N")
        esperar("LEDs voltam a pedir só e7→e5") { leds == setOf("e7", "e5") }
        gestos("executa e5", "e7" to "", "e5" to "p")
        esperar("LEDs apagam") { leds.isEmpty() }
        jogar("g1f3")
        esperar("segue normal") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
    }

    @Test
    fun deBrancasNoTabuleiroNormalJogandoDePretas() = simular(
        "oponente-voce-de-pretas",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e2e4", "g1f3"),
    ) {
        comecarNoChessnut(PlayerColor.BLACK)
        executarOponente("e2e4")
        jogar("e7e5")
        esperar("o lance entra e o oponente responde") { lances == listOf("e4", "e5", "Nf3") }
        executarOponente("g1f3")
        print("de-pretas")
    }
}
