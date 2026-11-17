package app.chesstier.sim

import app.chesstier.game.PlayerColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #62: "o que o adversário ameaça?" e o alerta de momento crítico, que não se repete a cada lance. */
class CenariosAmeacaTest {

    /** 1.e4 d5 2.Cc3 d4: o peão de d4 ameaça o cavalo de c3. */
    @Test
    fun alertaDeAmeacaUmaVezEPerguntaDeAmeaca() = simular(
        "ameaca-alerta-e-pergunta",
        oponente = listOf("d7d5", "d5d4", "a7a6", "a6a5"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e4")
        esperar("d5") { lances.size == 2 }
        tocar("b1c3")
        esperar("d4") { lances.size == 4 }
        esperar("o coach alerta da ameaça em c3", timeoutMs = 15_000) { disse("Cuidado") && disse("c3") }
        print("alerta-de-ameaca")

        tocar("h2h3")
        esperar("a6") { lances.size == 6 }
        esperar("análise do lance 6", timeoutMs = 15_000) { analises.size == 6 }
        pausa(500)
        conferir("a ameaça continua, mas o alerta não se repete") {
            facade.coachFeed.value.count { "Cuidado" in it } == 1
        }

        esperar("a resposta da pergunta de ameaça", timeoutMs = 15_000) {
            kotlinx.coroutines.runBlocking { facade.askThreat() }?.target == "c3"
        }
        conferir("o coach diz onde está a ameaça") { facade.coachFeed.value.first().contains("c3") }
        assertTrue(kotlinx.coroutines.runBlocking { facade.guessThreat("c3") })
        assertEquals(false, kotlinx.coroutines.runBlocking { facade.guessThreat("h3") })
        print("pergunta-de-ameaca")
    }
}
