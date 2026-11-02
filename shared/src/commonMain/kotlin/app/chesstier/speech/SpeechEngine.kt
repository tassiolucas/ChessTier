package app.chesstier.speech

/**
 * Jeito de falar de uma personagem.
 *
 * @param rate velocidade relativa (1.0 = normal; faixa útil 0.7 a 1.3).
 * @param pitch tom relativo (1.0 = normal; faixa útil 0.8 a 1.2).
 */
data class VoiceSpec(
    val rate: Float = 1f,
    val pitch: Float = 1f,
)

/** Motor de fala da plataforma (TextToSpeech, AVSpeechSynthesizer…). Quem decide o que falar é o [SpeechQueue]. */
interface SpeechEngine {
    /** false se a plataforma não consegue falar em pt-BR (sem voz instalada, sem suporte). */
    val available: Boolean

    /**
     * Fala [text] já limpo. Se algo estiver falando, o motor interrompe.
     * [onDone] é chamado quando a fala termina ou falha; pode vir de outra thread.
     * Chamar [stop] pode (ou não) disparar [onDone] da fala cortada; o [SpeechQueue] ignora esse aviso.
     */
    fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit)

    /** Corta a fala atual, se houver. */
    fun stop()
}

/** Motor mudo: desktop e testes. */
object NoopSpeechEngine : SpeechEngine {
    override val available: Boolean = false
    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
    override fun stop() {}
}
