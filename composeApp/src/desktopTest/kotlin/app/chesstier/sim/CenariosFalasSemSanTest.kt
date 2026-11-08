package app.chesstier.sim

import app.chesstier.coach.writer.SpokenMove
import app.chesstier.game.PlayerColor
import app.chesstier.review.KeyMomentPicker
import kotlin.test.Test

/**
 * #84: nenhuma fala emitida (diretor durante a partida, tutor do porquê e revisão) traz SAN cru,
 * número de lance ("5.") ou símbolos de lance (+ # ?). O lance sai por peça e casa.
 */
class CenariosFalasSemSanTest {
    private companion object {
        val SAN_PECA = Regex("""\b[KQRBN][a-h]?[1-8]?x?[a-h][1-8]\b""")
        val ROQUE = Regex("""\bO-O(-O)?\b""")
        val CAPTURA = Regex("""[a-h]x[a-h][1-8]""")
        val NUMERO = Regex("""\b\d+\s*\.(\.\.)?(\s|$)""")
        val SIMBOLO = Regex("""[+#]|\?\?|\?!|!\?""")

        fun problema(fala: String): String? = listOf(
            "SAN de peça" to SAN_PECA, "roque em SAN" to ROQUE, "captura em SAN" to CAPTURA,
            "número de lance" to NUMERO, "símbolo de lance" to SIMBOLO,
        ).firstOrNull { (_, r) -> r.containsMatchIn(fala) }?.first
    }

    private fun Simulacao.varrer() {
        val falasTexto = facade.coachFeed.value + listOfNotNull(facade.lastReview.value?.summary)
        nota("falas varridas: ${falasTexto.size}")
        falasTexto.forEach { nota("fala: $it") }
        val ruins = falasTexto.mapNotNull { f -> problema(f)?.let { "$it: \"$f\"" } }
        conferir("nenhuma fala tem SAN, número de lance ou símbolos (${ruins.joinToString(" | ")})") { ruins.isEmpty() }
        conferir("nenhuma fala tem buraco (espaço antes de pontuação, vírgula solta)") {
            falasTexto.none { Regex("""\s[,.!?;:]|,\s*[,.]|\{|\}""").containsMatchIn(it) }
        }
        facade.lastReview.value?.moments?.forEach { m ->
            val falado = SpokenMove.parse(m.fenBefore, m.uci)
            val fatos = listOfNotNull(
                falado?.lance(), falado?.noLance(),
                m.bestUci?.let { SpokenMove.parse(m.fenBefore, it)?.melhor() },
                KeyMomentPicker.specFor(m).facts["numero"],
            )
            fatos.forEach { f ->
                conferir("fato falado do momento ${m.label} sem SAN: \"$f\"") { problema(f) == null }
            }
        }
    }

    @Test
    fun mateDoLouco() = simular("falas-sem-san-mate-do-louco", oponente = listOf("e7e5", "d8h4")) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("f2f3")
        esperar("e5") { lances.size == 2 }
        tocar("g2g4")
        esperar("mate") { facade.gameOver.value?.result == "0-1" }
        esperar("revisão pronta", timeoutMs = 15_000) { facade.lastReview.value != null }
        varrer()
    }

    @Test
    fun partidaComRoqueECapturas() = simular(
        "falas-sem-san-roque-e-capturas",
        oponente = listOf("e7e5", "b8c6", "g8f6", "f6e4", "d7d5", "d8d5", "e4c3", "c8e6"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        val jogadas = listOf("e2e4", "g1f3", "f1c4", "e1g1", "f1e1", "c4d5", "b1c3", "d2c3")
        jogadas.forEachIndexed { i, uci ->
            tocar(uci)
            esperar("resposta ${i + 1}") { lances.size >= 2 * (i + 1) || facade.gameOver.value != null }
        }
        esperar("análises", timeoutMs = 20_000) { analises.size >= 8 }
        varrer()
    }

    @Test
    fun porqueDoLance() = simular("falas-sem-san-porque", oponente = listOf("e7e6", "a7a6", "h8h7")) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e3")
        esperar("e6") { lances.size == 2 }
        tocar("d1h5")
        esperar("a6") { lances.size == 4 }
        tocar("h5h7")
        esperar("Txh7") { lances.size == 6 }
        esperar("análise do erro", timeoutMs = 15_000) { analises.size >= 5 }
        varrer()
    }
}
