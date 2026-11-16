package app.chesstier.sim

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.game.PlayerColor
import kotlin.test.Test

/** Diretor de fala da #5 na partida real: blunder sempre fala, sem repetir intenção+conceito, nome com moderação. */
class CenariosDiretorTest {

    @Test
    fun blunderDoJogadorSempreFala() = simular(
        "diretor-blunder-sempre-fala",
        momentoDeEnsino = true,
        oponente = listOf("e7e6", "a7a6", "h8h7"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e3")
        esperar("e6") { lances.size == 2 }
        tocar("d1h5")
        esperar("a6") { lances.size == 4 }
        tocar("h5h7")
        esperar("o diretor fala do blunder Dxh7", timeoutMs = 15_000) {
            falas.any { it.insight?.ply == 5 && it.intent in setOf(Intent.WARN, Intent.TEACH, Intent.MISSED) }
        }
        print("fala-do-blunder")
    }

    private class AnalistaQuebrado : AnalysisEngine {
        override val name = "quebrado"
        override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis = error("motor fora do ar")
    }

    @Test
    fun comMotorQuebradoOCoachAindaComentaOLance() = simular(
        "diretor-motor-quebrado-comenta",
        oponente = listOf("e7e5"),
        analista = AnalistaQuebrado(),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e4")
        esperar("comentário simples do lance 1 sem análise", timeoutMs = 15_000) {
            falas.any { it.insight?.ply == 1 && it.intent == Intent.PLAIN_COMMENT }
        }
        conferir("nenhuma análise saiu, e mesmo assim o coach falou") { analises.isEmpty() }
        print("motor-quebrado-comenta")
    }

    /** Møller (Giuoco Piano), 13 lances de cada lado. */
    private val brancas = listOf("e2e4", "g1f3", "f1c4", "c2c3", "d2d4", "c3d4", "b1c3", "e1g1", "d4d5", "f1e1", "e1e4", "c1g5", "f3g5")
    private val pretas = listOf("e7e5", "b8c6", "f8c5", "g8f6", "e5d4", "c5b4", "f6e4", "b4c3", "c3f6", "c6e7", "d7d6", "f6g5", "h7h6")

    @Test
    fun partidaInteiraSemRepeticao() = partidaSemRepeticao(semente = 1, nome = "diretor-partida-sem-repeticao")

    /** O sorteio do diretor e do redator não pode furar a regra: 20 sementes, a mesma partida (#55). */
    @Test
    fun partidaInteiraSemRepeticaoComVariasSementes() {
        (1..20).forEach { semente -> partidaSemRepeticao(semente, "diretor-partida-sem-repeticao-semente-$semente") }
    }

    private fun partidaSemRepeticao(semente: Int, nome: String) = simular(
        nome,
        oponente = pretas,
        semente = semente,
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        brancas.forEachIndexed { i, uci ->
            tocar(uci)
            esperar("lance ${i + 1} e a resposta") { lances.size == 2 * (i + 1) }
            // Deixa o analista e o diretor acompanharem, como numa partida de verdade.
            esperar("análise do lance ${i + 1}", timeoutMs = 15_000) { analises.size >= 2 * i + 1 }
        }
        esperar("todas as análises", timeoutMs = 20_000) { analises.size == lances.size }
        pausa(500)
        val deLance = falas.filter { it.insight != null }
        nota("falas de lance: ${deLance.size} de ${lances.size} lances")
        // Uma família nova de abertura (Rei Cavalo -> Italiana) é nome novo, não repetição; o refinamento da mesma família é.
        fun outraFamilia(a: UtteranceSpec, b: UtteranceSpec): Boolean {
            val familia = { s: UtteranceSpec -> s.focus?.detail?.substringBefore(',')?.substringBefore(':') }
            return a.intent == Intent.NAME_OPENING && b.intent == Intent.NAME_OPENING && familia(a) != familia(b)
        }
        conferir("nenhuma intenção+conceito repetida em falas seguidas") {
            deLance.zipWithNext().none { (a, b) -> a.intent == b.intent && a.focus?.concept == b.focus?.concept && a.focus != null && !outraFamilia(a, b) }
        }
        conferir("o mesmo conceito não é comentado em dois lances seguidos") {
            deLance.zipWithNext().none { (a, b) ->
                a.focus != null && a.focus?.concept == b.focus?.concept && b.insight!!.ply - a.insight!!.ply <= 1 && !outraFamilia(a, b)
            }
        }
        conferir("nome do jogador em no máximo ~1 de cada 5 falas") {
            falas.count { it.addressByName } * 5 <= falas.size + 2
        }
        print("fim-da-partida-longa")
    }
}
