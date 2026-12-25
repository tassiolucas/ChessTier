package app.chesstier.sim

import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.game.PlayerColor
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.VoiceSpec
import java.util.Timer
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.schedule
import kotlin.test.Test

/**
 * Motor de voz falso: cada fala "dura" [duracaoMs] e termina sozinha; guarda o que foi dito e o que foi cortado.
 * O áudio de verdade (pt-BR, ducking, volume) só o aparelho prova.
 */
class VozSimulada(private val duracaoMs: Long = 1_200) : SpeechEngine {
    override val available = true
    val ditas = ConcurrentLinkedQueue<String>()
    @Volatile var cortes = 0
    @Volatile private var atual: Int = 0
    private val relogio = Timer(true)

    @Volatile var falando = false
        private set

    /** Como o TTS de verdade: falar com outra fala em andamento corta a anterior. */
    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        if (falando) cortes++
        ditas += text
        falando = true
        val minha = ++atual
        relogio.schedule(duracaoMs) { if (atual == minha) { falando = false; onDone() } }
    }

    override fun stop() {
        if (falando) cortes++
        falando = false
        atual++
    }
}

/** Voz do coach da #8 sem o aparelho: o que é falado, prioridade do erro grave, marcadores e mudo persistente. */
class CenariosVozTest {

    @Test
    fun erroGraveInterrompeAFalaDeRotina() = VozSimulada().let { voz ->
        simular("voz-erro-grave-interrompe", coach = "raffi", oponente = listOf("e7e6", "a7a6", "h8h7"), voz = voz, apresentados = setOf("sarah")) { // AC-VOZ-16: só a Sarah apresentada fala; coach sem banco de opinião, como a Lia era aqui (com o banco de opinião da Sarah a fala do erro grave é outra)
            abrirJogar()
            novaPartida(PlayerColor.WHITE)
            tocar("e2e3")
            esperar("e6") { lances.size == 2 }
            tocar("d1h5")
            esperar("a6") { lances.size == 4 }
            tocar("h5h7")
            esperar("o diretor avisa do blunder", timeoutMs = 15_000) { falas.any { it.insight?.ply == 5 && it.priority >= 90 } }
            esperar("a fala de rotina em andamento é cortada pela do erro grave") { voz.cortes >= 1 }
            pausa(500)
            nota("faladas: ${voz.ditas.joinToString(" | ")} · perfil mudo=${facade.profile.value.voiceMuted} · fila muda=${facade.voiceMuted.value}")
            conferir("nenhum marcador [[ ]] é pronunciado") { voz.ditas.none { "[[" in it || "]]" in it } }
            // AC-VOZ-07 (#690): o tutor em cena é a Sarah (catálogo); a fala do erro grave dela é "peça sua de graça", não a do banco ("dama").
            conferir("a fala do erro grave foi dita") { voz.ditas.any { "peça sua de graça" in it } }
        }
    }

    @Test
    fun mudoPersisteAoReabrirOApp() {
        val progresso = InMemoryProgressRepository()
        simular("voz-mudo-liga", voz = VozSimulada(), progresso = progresso) {
            abrirJogar()
            facade.setMuted(true)
            conferir("o perfil guarda o mudo") { facade.profile.value.voiceMuted }
        }
        val voz = VozSimulada()
        simular("voz-mudo-persiste", oponente = listOf("e7e5"), voz = voz, progresso = progresso) {
            nota("perfil salvo antes de abrir: mudo=${progresso.getProfile().voiceMuted}")
            abrirJogar()
            nota("depois de abrir: mudo=${facade.profile.value.voiceMuted}")
            novaPartida(PlayerColor.WHITE)
            tocar("e2e4")
            esperar("e5") { lances.size == 2 }
            pausa(800)
            nota("faladas: ${voz.ditas.joinToString(" | ")} · perfil mudo=${facade.profile.value.voiceMuted} · fila muda=${facade.voiceMuted.value}")
            conferir("reaberto, o app continua mudo: as falas vão para a tela, não para a voz") {
                facade.coachFeed.value.isNotEmpty() && voz.ditas.isEmpty()
            }
        }
    }
}
