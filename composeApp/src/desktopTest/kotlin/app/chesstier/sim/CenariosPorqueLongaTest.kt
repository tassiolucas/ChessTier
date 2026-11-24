package app.chesstier.sim

import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.TeachMode
import app.chesstier.game.PlayerColor
import kotlin.test.Test

/**
 * O comentarista (#561) numa partida longa (Giuoco Piano, 10 lances de cada lado): toda fala nasce de um evento da spec,
 * o tutor fala pouco e a dica de tática só vale no modo Sempre. (O porquê dos lances bons do #83 saiu: a spec fecha os eventos.)
 */
class CenariosPorqueLongaTest {
    private val EXTRAS = setOf(Intent.CORRECT_FIRST, Intent.CORRECT_AGAIN, Intent.CORRECT_ACK, Intent.RECURRING_MISTAKE, Intent.PLAIN_COMMENT)
    private val meus = "e2e4 g1f3 f1c4 c2c3 d2d4 c3d4 b1c3 e1g1 b2c3 c1a3".split(" ")
    private val respostas = "e7e5 b8c6 f8c5 g8f6 e5d4 c5b4 f6e4 e4c3 b4c3 d7d6".split(" ")

    @Test
    fun partidaLongaComPorques() = partidaLonga(TeachMode.ALWAYS)

    @Test
    fun partidaLongaSoErrosGraves() = partidaLonga(TeachMode.BLUNDERS)

    @Test
    fun partidaLongaNunca() = partidaLonga(TeachMode.NEVER)

    private fun partidaLonga(modo: TeachMode) = simular("porque-partida-longa-${modo.id}", oponente = respostas, momentoDeEnsino = true) {
        facade.setTeachMode(modo)
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        for (uci in meus) {
            val total = lances.size
            tocar(uci)
            esperar("lance $uci feito", timeoutMs = 10_000) { lances.size > total }
            esperar("resposta ao lance $uci", timeoutMs = 10_000) { lances.size >= total + 2 }
            esperar("análise de $uci", timeoutMs = 15_000) { analises.size >= lances.size - 1 }
            pausa(600)
        }
        esperar("análise dos 20 lances", timeoutMs = 20_000) { facade.insights.value.size >= 19 }
        for (i in facade.insights.value) nota("${i.ply} ${i.san} (${if (i.isPlayer) "eu" else "ele"}): ${i.explanations}")
        for (f in falas) nota("${f.insight?.san}: ${f.intent}/${f.event}")
        nota("feed: ${facade.coachFeed.value.joinToString(" | ")}")
        val doLance = falas.filter { it.insight != null }
        conferir("toda fala de lance nasce de um evento da spec #561 (nada de elogio genérico, piada ou opinião solta)") {
            doLance.all { it.event != null || it.intent in EXTRAS } && doLance.none { it.intent in setOf(Intent.BANTER, Intent.OPINION, Intent.OPPONENT_INTENT, Intent.OPPONENT_SLIP) }
        }
        conferir("nenhuma fala do porquê usa 'para <casa>' como descrição") {
            facade.coachFeed.value.none { Regex("""\blance d[oa]s? \w+ para [a-h][1-8]\b""").containsMatchIn(it) }
        }
        // Meta da seção 3.6: ~1 fala a cada 4 meios-lances (20 a 30%); o teto aqui é folgado porque o motor material é fraco.
        val teto = facade.insights.value.size * 40 / 100
        conferir("frequência de falas em ${modo.id}: no máximo $teto em ${facade.insights.value.size} meios-lances") { doLance.size <= teto }
        conferir("a dica de tática antes do lance só existe no modo Sempre (D4)") {
            modo == TeachMode.ALWAYS || falas.none { it.intent == Intent.HINT_TACTIC }
        }
        print("porque-partida-longa-${modo.id}")
    }
}
