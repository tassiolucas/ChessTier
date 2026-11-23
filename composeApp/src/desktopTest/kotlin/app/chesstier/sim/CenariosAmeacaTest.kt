package app.chesstier.sim

import app.chesstier.game.PlayerColor
import kotlin.test.Test

/** #62/#559: o alerta de momento crítico, que não se repete a cada lance. */
class CenariosAmeacaTest {

    /** 1.e4 d5 2.Cc3 d4: o peão de d4 ameaça o cavalo de c3. */
    @Test
    fun alertaDeAmeacaUmaVezESemPergunta() = simular(
        "ameaca-alerta-sem-pergunta",
        oponente = listOf("d7d5", "d5d4", "a7a6", "a6a5", "e7e6"),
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

        // #559: o alerta é a fala do tutor; não há mais botão nem pergunta. O tabuleiro segue aceitando lance.
        tocar("g1f3")
        esperar("e7e6... o oponente responde", timeoutMs = 15_000) { lances.size == 8 }
        print("depois-do-alerta")
    }

    /** #559: depois de cada fala do tutor o lance seguinte entra; nada além de ensino/revisão silencia o tabuleiro. */
    @Test
    fun tabuleiroAceitaLanceDepoisDeCadaFalaDoTutor() = simular(
        "ameaca-tabuleiro-aceita-lance",
        oponente = listOf("d7d5", "d5d4", "a7a6", "a6a5", "b7b6"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        var falas = facade.coachFeed.value.size
        for ((i, lance) in listOf("e2e4", "b1c3", "h2h3", "a2a3").withIndex()) {
            val antes = lances.size
            conferir("sem ensino/revisão a tela entrega o tabuleiro jogável") {
                app.chesstier.ui.boardInput(PLAY, null, swapOpen = false, teaching = facade.teaching.value != null, reviewing = facade.review.value != null) === PLAY
            }
            tocar(lance)
            esperar("lance ${i + 1} e resposta do oponente", timeoutMs = 15_000) { lances.size == antes + 2 }
            esperar("a fala do tutor", timeoutMs = 15_000) { facade.coachFeed.value.size > falas }
            falas = facade.coachFeed.value.size
        }
        print("tabuleiro-jogavel")
    }

    private companion object {
        val PLAY = app.chesstier.ui.BoardInteraction({ true }, { emptySet() }, { _, _ -> })
    }
}
