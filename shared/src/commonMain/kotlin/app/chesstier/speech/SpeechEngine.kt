package app.chesstier.speech

import app.chesstier.speech.pack.VoiceAlignment

/**
 * Jeito de falar de uma personagem.
 *
 * @param rate velocidade relativa (1.0 = normal; faixa útil 0.7 a 1.3).
 * @param pitch tom relativo (1.0 = normal; faixa útil 0.8 a 1.2).
 * @param volume volume da voz gravada, de 0 a 1 (o TTS do sistema usa o volume do aparelho).
 */
data class VoiceSpec(
    val rate: Float = 1f,
    val pitch: Float = 1f,
    val volume: Float = 1f,
)

/** Fala gravada que começou a tocar: o balão a segue pelo [alignment]. Some (null) quando a fala termina ou é cortada. */
data class SpeechCue(val text: String, val alignment: VoiceAlignment?)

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

    /** Como [speak], dizendo também os [ids] do catálogo da fala (#612); só o motor de pacote os usa. */
    fun speak(text: String, voice: VoiceSpec, ids: List<String>, onDone: () -> Unit) = speak(text, voice, onDone)

    /** Corta a fala atual, se houver. */
    fun stop()

    /** Quem quer saber quando uma fala gravada começa e termina (só o motor de pacote avisa). */
    fun setCueListener(listener: (SpeechCue?) -> Unit) {}
}

/** Motor mudo: desktop e testes. */
object NoopSpeechEngine : SpeechEngine {
    override val available: Boolean = false
    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
    override fun stop() {}
}
