package app.chesstier.speech

import java.util.concurrent.Executor

/**
 * Escolhe a voz do TTS fora da thread que chamou (#607).
 *
 * `TextToSpeech.getVoices()` é uma chamada binder síncrona: na Main, logo depois de `onInit`, causou ANR na abertura a frio.
 * Aqui [load] roda numa thread própria; quem chamou [start] volta na hora e segue falando com a voz padrão até [onPicked] chegar.
 * [onPicked] recebe a voz escolhida, ou null se [load] não achou voz ou falhou (a voz padrão continua valendo). Roda na thread de fundo.
 */
class BackgroundVoicePicker<V : Any>(
    private val load: () -> V?,
    private val onPicked: (V?) -> Unit,
    private val executor: Executor = backgroundExecutor,
) {
    fun start() {
        executor.execute { onPicked(runCatching(load).getOrNull()) }
    }

    private companion object {
        val backgroundExecutor = Executor { task ->
            Thread(task, "tts-voice-picker").apply { isDaemon = true }.start()
        }
    }
}
