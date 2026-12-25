package app.chesstier.sim

import app.chesstier.game.PlayerColor
import kotlin.test.Test

/** #62/#559: o alerta de momento crítico, que não se repete a cada lance. */
class CenariosAmeacaTest {

    /**
     * 1.Cf3 d5 2.Ce5 f6: o peão de f6 ameaça o cavalo de e5, que ninguém defende (ganho de 300 cp). A spec do comentarista
     * (#561, A2) só alerta ameaça de ganho ≥ 300 cp; "1.e4 d5 2.Cc3 d4" ameaça um cavalo defendido pelo peão b2, troca de
     * peão por cavalo de 200 cp, e fica em silêncio de propósito.
     */
    @Test
    fun alertaDeAmeacaUmaVezESemPergunta() = simular(
        "ameaca-alerta-sem-pergunta",
        oponente = listOf("d7d5", "f7f6", "a7a6", "a6a5", "e7e6"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("g1f3")
        esperar("d5") { lances.size == 2 }
        tocar("f3e5")
        esperar("f6") { lances.size == 4 }
        // AC-VOZ-07/08 (#690): quem fala é o tutor em cena, a Sarah no andar 1, só com falas do catálogo; o alerta dela
        // ("Estou ameaçando ganhar material...") não nomeia a casa. O sim não tem pacote de voz, então antes valia o texto do banco.
        esperar("o coach alerta da ameaça", timeoutMs = 15_000) { disse("ameaçando ganhar material") }
        print("alerta-de-ameaca")

        tocar("h2h3")
        esperar("a6") { lances.size == 6 }
        esperar("análise do lance 6", timeoutMs = 15_000) { analises.size == 6 }
        pausa(500)
        conferir("a ameaça continua, mas o alerta não se repete") {
            facade.coachFeed.value.count { "ameaçando ganhar material" in it } == 1
        }

        // #559: o alerta é a fala do tutor; não há mais botão nem pergunta. O tabuleiro segue aceitando lance.
        tocar("d2d3")
        esperar("e7e6... o oponente responde", timeoutMs = 15_000) { lances.size == 8 }
        print("depois-do-alerta")
    }

    // #559: "o toque entra depois de cada fala do tutor" é testado na tela real: ui/PlayBoardAcceptsTapTest (roda no PR).
}
