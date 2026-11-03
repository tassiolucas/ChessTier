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

    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        ditas += text
        val minha = ++atual
        relogio.schedule(duracaoMs) { if (atual == minha) onDone() }
    }

    override fun stop() {
        cortes++
        atual++
    }
}

/** Voz do coach da #8 sem o aparelho: o que é falado, prioridade do erro grave, marcadores e mudo persistente. */
class CenariosVozTest {

    @Test
    fun erroGraveInterrompeAFalaDeRotina() = VozSimulada().let { voz ->
        simular("voz-erro-grave-interrompe", oponente = listOf("e7e6", "a7a6", "h8h7"), voz = voz) {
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
            nota("faladas: ${voz.ditas.joinToString(" | ")}")
            conferir("nenhum marcador [[ ]] é pronunciado") { voz.ditas.none { "[[" in it || "]]" in it } }
            conferir("a coach falou em voz") { voz.ditas.size >= 3 }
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
            abrirJogar()
            novaPartida(PlayerColor.WHITE)
            tocar("e2e4")
            esperar("e5") { lances.size == 2 }
            pausa(800)
            conferir("reaberto, o app continua mudo: as falas vão para a tela, não para a voz") {
                facade.coachFeed.value.isNotEmpty() && voz.ditas.isEmpty()
            }
        }
    }
}
