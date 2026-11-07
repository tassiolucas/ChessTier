package app.chesstier.speech.pack

import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.VoiceSpec

/**
 * Fala com o MP3 do pacote quando a frase está nele; senão (ou se o MP3 não tocar) delega ao [delegate],
 * o TTS da plataforma. O `SpeechQueue` não sabe a diferença: a interface é a mesma.
 */
class PackSpeechEngine(
    private val delegate: SpeechEngine,
    private val repository: VoicePackRepository,
    private val player: AudioPlayer,
) : SpeechEngine {
    @Volatile
    private var generation = 0

    override val available: Boolean get() = delegate.available || repository.hasPack

    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        val mine = ++generation
        player.stop()
        val ref = repository.lookup(text)
        if (ref == null) {
            delegate.speak(text, voice, onDone)
            return
        }
        delegate.stop()
        player.play(ref) { played ->
            when {
                mine != generation -> onDone() // cortada por outra fala; o SpeechQueue ignora o aviso
                played -> onDone()
                else -> {
                    repository.discard(text)
                    delegate.speak(text, voice, onDone)
                }
            }
        }
    }

    override fun stop() {
        generation++
        player.stop()
        delegate.stop()
    }
}
