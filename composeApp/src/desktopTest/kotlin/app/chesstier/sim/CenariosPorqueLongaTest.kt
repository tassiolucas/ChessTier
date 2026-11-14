package app.chesstier.sim

import app.chesstier.coach.director.Intent
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.game.PlayerColor
import kotlin.test.Test

/**
 * O porquê dos lances bons e do adversário (#83) numa partida longa (Giuoco Piano, 10 lances de cada lado):
 * toda fala sobre um lance que tem razão diz a razão (nunca só o conceito ou "de X para Y") e o adversário
 * que ameaça algo tem a ameaça na fala.
 */
class CenariosPorqueLongaTest {
    private val meus = "e2e4 g1f3 f1c4 c2c3 d2d4 c3d4 b1c3 e1g1 b2c3 c1a3".split(" ")
    private val respostas = "e7e5 b8c6 f8c5 g8f6 e5d4 c5b4 f6e4 e4c3 b4c3 d7d6".split(" ")

    @Test
    fun partidaLongaComPorques() = simular("porque-partida-longa", oponente = respostas) {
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
        val comRazao = facade.insights.value.filter { i -> i.explanations.any { it is MoveExplanation.Positive } }
        for (i in facade.insights.value) nota("${i.ply} ${i.san} (${if (i.isPlayer) "eu" else "ele"}): ${i.explanations}")
        for (f in falas) nota("${f.insight?.san}: ${f.intent}/${f.why?.key}")
        nota("feed: ${facade.coachFeed.value.joinToString(" | ")}")
        conferir("a partida oferece razões nos dois lados") {
            comRazao.any { it.isPlayer } && comRazao.any { !it.isPlayer }
        }
        conferir("fala sobre lance com razão nunca é só o conceito") {
            falas.none { f ->
                f.intent in setOf(Intent.EXPLAIN_CONCEPT, Intent.OPPONENT_INTENT) &&
                    f.insight?.explanations?.any { it is MoveExplanation.Positive } == true
            }
        }
        conferir("o diretor fala o porquê de lances dos dois lados") {
            val dizem = falas.filter { it.intent == Intent.EXPLAIN_WHY && it.why is MoveExplanation.Positive }
            dizem.any { it.insight?.isPlayer == true } && dizem.any { it.insight?.isPlayer == false }
        }
        conferir("nenhuma fala do porquê usa 'para <casa>' como descrição") {
            facade.coachFeed.value.none { Regex("""\blance d[oa]s? \w+ para [a-h][1-8]\b""").containsMatchIn(it) }
        }
        conferir("teto de falas do porquê: no máximo 1 a cada 3 lances do jogador (#183)") {
            falas.count { it.intent == Intent.EXPLAIN_WHY && it.insight?.isPlayer == true } <= meus.size / 3 + 1
        }
        conferir("a mesma razão não se repete em falas seguidas do porquê (#183)") {
            falas.filter { it.intent == Intent.EXPLAIN_WHY && it.insight?.isPlayer == true }
                .map { it.why?.let { w -> w::class } }.zipWithNext().none { (a, b) -> a != null && a == b }
        }
        print("porque-partida-longa")
    }
}
