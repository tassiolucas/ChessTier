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
    fun partidaComentada() = simular("porque-partida-comentada", oponente = listOf("e7e6", "a7a6", "h8h7")) {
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
        conferir("a fala cita a peça e a casa da resposta") {
            facade.coachFeed.value.any { "h7" in it && ("torre" in it || "dama" in it) }
        }
        conferir("nenhuma fala usa notação de lance") { facade.coachFeed.value.none { Regex("""\bQxh7\b|\bRxh7\b""").containsMatchIn(it) } }
        print("porque-do-lance")
    }
}
