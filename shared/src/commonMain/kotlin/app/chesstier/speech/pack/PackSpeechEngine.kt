package app.chesstier.speech.pack

import app.chesstier.speech.SpeechCue
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Fala com o MP3 do pacote quando a frase está nele; senão (ou se o MP3 não tocar) delega ao [delegate],
 * o TTS da plataforma, exceto para os coaches que nunca usam TTS (a Sarah): para eles, sem áudio a fala
 * fica só em texto. O `SpeechQueue` não sabe a diferença: a interface é a mesma.
 *
 * Fala sob demanda (no manifest, mas ainda não baixada) espera até [ON_DEMAND_WAIT_MS] pela rede,
 * se houver [scope]; passado o prazo ou sem rede, cai para texto (ou TTS, nos outros coaches).
 */
class PackSpeechEngine(
    private val delegate: SpeechEngine,
    private val repository: VoicePackRepository,
    private val player: AudioPlayer,
    private val scope: CoroutineScope? = null,
) : SpeechEngine {
    @Volatile
    private var generation = 0

    @Volatile
    private var cueListener: (SpeechCue?) -> Unit = {}

    override val available: Boolean
        get() = if (repository.ttsFree) repository.hasPack else delegate.available || repository.hasPack

    override fun setCueListener(listener: (SpeechCue?) -> Unit) {
        cueListener = listener
    }

    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        val mine = ++generation
        player.stop()
        cueListener(null)
        player.setVolume(voice.volume)
        val ref = repository.lookup(text)
        when {
            ref != null -> play(mine, ref, text, voice, onDone)
            scope != null && repository.hasPending(text) -> scope.launch {
                val fetched = withTimeoutOrNull(ON_DEMAND_WAIT_MS) { repository.ensure(text) }
                when {
                    mine != generation -> onDone() // cortada enquanto baixava; o SpeechQueue ignora o aviso
                    fetched != null -> play(mine, fetched, text, voice, onDone)
                    else -> fallback(text, voice, onDone)
                }
            }
            else -> fallback(text, voice, onDone)
        }
    }

    private fun play(mine: Int, ref: AudioRef, text: String, voice: VoiceSpec, onDone: () -> Unit) {
        delegate.stop()
        cueListener(SpeechCue(text, ref.alignment))
        player.play(ref) { played ->
            if (mine == generation) cueListener(null)
            when {
                mine != generation -> onDone() // cortada por outra fala; o SpeechQueue ignora o aviso
                played -> onDone()
                else -> {
                    repository.discard(text)
                    fallback(text, voice, onDone)
                }
            }
        }
    }

    /** Sem áudio: TTS da plataforma, ou só o texto do balão para quem nunca usa TTS. */
    private fun fallback(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        if (repository.ttsFree) onDone() else delegate.speak(text, voice, onDone)
    }

    override fun stop() {
        generation++
        player.stop()
        delegate.stop()
        cueListener(null)
    }

    companion object {
        const val ON_DEMAND_WAIT_MS = 1_500L
    }
}
