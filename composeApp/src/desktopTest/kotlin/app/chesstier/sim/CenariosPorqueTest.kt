package app.chesstier.sim

import app.chesstier.coach.director.Intent
import app.chesstier.game.PlayerColor
import kotlin.test.Test

/**
 * O tutor explica o porquê do lance (#61): depois de 1.e3 e6 2.Dh5 a6 3.Dxh7?? Txh7 a coach cita a resposta que pune
 * (a torre leva a dama), com peça e casa, e não o "de X para Y".
 */
class CenariosPorqueTest {
    @Test
    fun partidaComentada() = simular("porque-partida-comentada", oponente = listOf("e7e6", "a7a6", "h8h7"), apresentados = setOf("sarah")) { // AC-VOZ-16: só a Sarah apresentada comenta
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e3")
        esperar("e6") { lances.size == 2 }
        tocar("d1h5")
        esperar("a6") { lances.size == 4 }
        tocar("h5h7")
        esperar("Txh7") { lances.size == 6 }
        esperar("análise do erro", timeoutMs = 15_000) { analises.size >= 5 }
        esperar("a fala do porquê", timeoutMs = 10_000) { falas.any { it.intent == Intent.EXPLAIN_WHY && it.why?.key == "REPLY_CAPTURE" } }
        val fala = falas.first { it.intent == Intent.EXPLAIN_WHY && it.why?.key == "REPLY_CAPTURE" }
        nota("razão: ${fala.why} | fala: ${facade.coachFeed.value.firstOrNull { "h7" in it }}")
        conferir("a razão é a captura que pune") { fala.why?.key == "REPLY_CAPTURE" }
        // AC-VOZ-07/08 (#690): a Sarah (tutor em cena no andar 1) só fala o catálogo; a fala dela explica a razão ("peça de graça")
        // sem citar peça e casa (frases compostas seguem abertas na #637). A razão REPLY_CAPTURE acima é o dado que o porquê usa.
        conferir("a fala explica que a peça fica de graça") {
            facade.coachFeed.value.any { "peça sua de graça" in it }
        }
        conferir("nenhuma fala usa notação de lance") { facade.coachFeed.value.none { Regex("""\bQxh7\b|\bRxh7\b""").containsMatchIn(it) } }
        print("porque-do-lance")
    }
}
