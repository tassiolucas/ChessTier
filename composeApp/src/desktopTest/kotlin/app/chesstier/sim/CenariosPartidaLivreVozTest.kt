package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.game.PlayerColor
import app.chesstier.sim.Posicoes.INICIAL
import app.chesstier.speech.ReadPacing
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test

/**
 * AC-VOZ-13.2 (#754, QA 30/11): a partida livre fala. Com a fila real do app (ritmo de legenda ligado), a Sarah comenta o lance
 * da pessoa e a narração do adversário entra depois, inteira, sem corte; e na tela (sem tabuleiro físico) a Sarah também fala.
 */
class CenariosPartidaLivreVozTest {

    @Test
    fun acVoz13_aNarracaoDoAdversarioEntraDepoisDaFalaDaTreinadoraSemCortar() {
        val voz = VozSimulada(duracaoMs = 2_000) // longa de propósito: o lance da pessoa cai no meio da fala, como num runner lento
        val log = CopyOnWriteArrayList<String>()
        simular(
            "voz-partida-livre-chessnut",
            chessnut = SimulatedChessnutBoard(placement = INICIAL),
            oponente = listOf("e7e5", "a7a6"),
            voz = voz, ritmo = ReadPacing.READING, logVoz = { log += it }, apresentados = setOf("sarah"),
        ) {
            comecarNoChessnut(livreContra = "sarah") // AC-JOG-13: a Sarah escolhida na sheet de adversário
            // AC-VOZ-05/13: o lance da pessoa É o toque que corta a fala (só ele, fora o erro grave). Para provar "uma fala não corta a outra",
            // a pessoa joga depois da boas-vindas terminar; sem isto o teste dependia de a fala acabar antes do lance (flaky em runner lento).
            esperar("a fala de boas-vindas terminou", timeoutMs = 15_000) { !voz.falando }
            jogar("e2e4")
            esperar("o adversário joga e5", timeoutMs = 15_000) { lances.size >= 2 }
            gestos("executa e7→e5 no tabuleiro", "e7" to "", "e5" to "p")
            esperar("a narração do e5 foi falada até o fim", timeoutMs = 30_000) { voz.ditas.any { "Joguei" in it } && !voz.falando }
            jogar("d1h5")
            esperar("o adversário joga a6", timeoutMs = 15_000) { lances.size >= 4 }
            esperar("a narração do lance do adversário foi falada", timeoutMs = 30_000) { voz.ditas.any { "Joguei" in it } }
            pausa(500)
            nota("faladas: ${voz.ditas.joinToString(" | ")}")
            nota("log: ${log.joinToString(" | ")}")
            conferir("a partida livre falou (não ficou muda)") { voz.ditas.size >= 2 }
            conferir("nenhuma fala foi cortada por outra fala") { voz.cortes == 0 && log.none { it.contains("cortada") } }
        }
    }

    @Test
    fun acVoz13_naTelaAPartidaLivreTambemFala() {
        val voz = VozSimulada(duracaoMs = 600)
        val log = CopyOnWriteArrayList<String>()
        simular(
            "voz-partida-livre-tela",
            oponente = listOf("e7e6", "a7a6", "h8h7"),
            voz = voz, ritmo = ReadPacing.READING, logVoz = { log += it }, apresentados = setOf("sarah"),
        ) {
            abrirJogar()
            novaPartidaLivreContra("sarah", PlayerColor.WHITE)
            tocar("e2e3")
            esperar("e6") { lances.size == 2 }
            tocar("d1h5")
            esperar("a6") { lances.size == 4 }
            tocar("h5h7")
            esperar("a Sarah avisa do erro grave", timeoutMs = 30_000) { voz.ditas.any { "peça sua de graça" in it } }
            pausa(500)
            nota("faladas: ${voz.ditas.joinToString(" | ")}")
            nota("log: ${log.joinToString(" | ")}")
            conferir("o log de voz registra o balão com áudio ou sem áudio da partida") { log.any { it.startsWith("balão") } }
            conferir("só o erro grave corta fala (a exceção do AC-VOZ-13)") { log.filter { it.contains("cortada") }.all { it.contains("erro grave") } }
        }
    }

    /** AC-VOZ-13 (atalho `free-match?fala=sequencia`, o mesmo do roteiro Maestro): fala de rotina, depois a narração do adversário, nessa ordem e sem corte. */
    @Test
    fun acVoz13_oAtalhoSequenciaFalaARotinaEDepoisANarracaoSemCortar() {
        val voz = VozSimulada(duracaoMs = 600)
        val log = CopyOnWriteArrayList<String>()
        simular("voz-atalho-sequencia", coach = "sarah", voz = voz, ritmo = ReadPacing.READING, logVoz = { log += it }, apresentados = setOf("sarah")) {
            abrirJogar()
            novaPartidaLivreContra("sarah", PlayerColor.WHITE)
            facade.playDebugSpeech(app.chesstier.qa.DebugFreeSpeech.SEQUENCE)
            esperar("a narração do adversário foi falada", timeoutMs = 30_000) { voz.ditas.any { "Joguei" in it || "Meu lance" in it } }
            pausa(300)
            nota("log: ${log.joinToString(" | ")}")
            val balao = log.filter { it.startsWith("balão") && "cortada" !in it }.mapNotNull { Regex("\\[([^\\]]*)\\]").find(it)?.groupValues?.get(1) }
            conferir("a fala de rotina vem antes da narração: $balao") {
                val a = balao.indexOfFirst { it.startsWith("OPINIAO.queen_early_poor") }
                val b = balao.indexOfFirst { it.startsWith("PARTIDA.mova") }
                a >= 0 && b > a
            }
            conferir("nenhuma fala foi cortada") { voz.cortes == 0 && log.none { it.contains("cortada") } }
        }
    }

    /** AC-VOZ-13 (atalho `free-match?fala=erro-grave`): o alerta chega no meio da fala de rotina e a corta (`por: erro grave`); nenhum outro corte. */
    @Test
    fun acVoz13_oAtalhoErroGraveCortaAFalaDeRotinaNaHora() {
        val voz = VozSimulada(duracaoMs = 8_000)
        val log = CopyOnWriteArrayList<String>()
        simular("voz-atalho-erro-grave", coach = "sarah", voz = voz, ritmo = ReadPacing.READING, logVoz = { log += it }, apresentados = setOf("sarah")) {
            abrirJogar()
            novaPartidaLivreContra("sarah", PlayerColor.WHITE)
            facade.playDebugSpeech(app.chesstier.qa.DebugFreeSpeech.SEVERE_MISTAKE)
            esperar("o alerta foi falado", timeoutMs = 30_000) { voz.ditas.any { "peça sua de graça" in it } }
            pausa(300)
            nota("log: ${log.joinToString(" | ")}")
            // O simulador fala por TTS (sem clipe do pacote): o corte aparece como parada do motor; a linha `cortada ... por: erro grave` só existe com clipe e é conferida no roteiro Maestro.
            conferir("a fala de rotina foi cortada pelo erro grave (o motor parou uma vez)") { voz.cortes == 1 }
            conferir("só o erro grave cortou") { log.filter { it.contains("cortada") }.all { it.endsWith("por: erro grave") } }
        }
    }

    /**
     * AC-JOG-12 (#790 fase 1): o Jogo livre contra o motor (nenhum tutor escolhido na sheet) é mudo, mesmo com a Sarah apresentada:
     * nem voz, nem balão, nem narração do adversário. É o contraponto dos cenários acima, que escolhem a Sarah (AC-JOG-13).
     */
    @Test
    fun acJog12_jogoLivreContraOMotorNaoFalaNemComASarahApresentada() {
        val voz = VozSimulada(duracaoMs = 600)
        simular(
            "voz-partida-livre-sem-tutor",
            oponente = listOf("e7e6", "a7a6", "h8h7"),
            voz = voz, ritmo = ReadPacing.READING, apresentados = setOf("sarah"),
        ) {
            abrirJogar()
            pausa(300)
            val antesDaPartida = voz.ditas.toList() // a saudação da abertura (Sarah apresentada) vem antes da partida e não conta
            facade.beginFreeMatch(
                app.chesstier.game.FreeMatchSetup(
                    app.chesstier.engine.EngineKind.HUMAN_MAIA, 1500, app.chesstier.game.FreeMatchColor.WHITE, facade.boardPreference.selected,
                ),
            )
            novaPartida(PlayerColor.WHITE)
            tocar("e2e3")
            esperar("e6") { lances.size == 2 }
            tocar("d1h5")
            esperar("a6") { lances.size == 4 }
            tocar("h5h7") // o erro grave que a Sarah avisaria numa partida com tutor
            esperar("o motor responde Txh7") { lances.size == 6 }
            pausa(1_500)
            val daPartida = voz.ditas.toList().drop(antesDaPartida.size)
            nota("faladas na partida: ${daPartida.joinToString(" | ")}")
            conferir("a partida livre sem tutor não falou nada") { daPartida.isEmpty() }
            conferir("nem escreveu balão de tutor") { facade.coachFeed.value.none { "peça sua de graça" in it } }
        }
    }
}
