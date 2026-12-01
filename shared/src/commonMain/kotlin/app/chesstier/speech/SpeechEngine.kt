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

/** Uma fala que se sabe que vem por aí, para o motor ir buscando o áudio dela (#650). */
class SpeechLine(val text: String, val ids: List<String> = emptyList())

/** Estado do áudio gravado de uma fala (#650): pronto em disco, a caminho (pacote ainda carregando ou sob demanda) ou sem áudio. */
enum class AudioState { READY, PENDING, NONE }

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

    /**
     * Como [speak], dizendo também de quem é a fala ([owner], o id do coach; nulo = o coach ativo). A Sarah fala sempre com o
     * pacote dela e nunca pelo TTS, qualquer que seja o coach ativo (#643); só o motor de pacote usa o [owner].
     */
    fun speak(text: String, voice: VoiceSpec, ids: List<String>, owner: String?, onDone: () -> Unit) = speak(text, voice, ids, onDone)

    /** Como [speak] com [owner]; [ttsFallback] deixa uma fala sem clipe de um coach "sem TTS" (a Sarah) sair pelo TTS (AC-VOZ-15). */
    fun speak(text: String, voice: VoiceSpec, ids: List<String>, owner: String?, ttsFallback: Boolean, onDone: () -> Unit) = speak(text, voice, ids, owner, onDone)

    /** Corta a fala atual, se houver. */
    fun stop()

    /** Se a fala tem áudio gravado agora (sem rede, sem bloquear). Motor sem pacote: [AudioState.NONE], o balão não espera. */
    fun audioState(text: String, ids: List<String>, owner: String?): AudioState = AudioState.NONE

    /** Espera (quem chama limita o tempo) o áudio de uma fala [AudioState.PENDING]; true = em disco, pronto para tocar. */
    suspend fun awaitAudio(text: String, ids: List<String>, owner: String?): Boolean = false

    /** Pré-carrega em segundo plano o áudio de [lines] de [owner] (a próxima fala enquanto a atual toca). */
    fun preload(lines: List<SpeechLine>, owner: String?) {}

    /** Pré-carrega as falas prováveis do começo de uma partida ou lição de [owner] (abertura, boas-vindas, primeiras falas). */
    fun warmUp(owner: String?) {}

    /** Os ids do catálogo da fala [text] quando quem chamou não os deu (saudação, abertura de lição); vazio se o texto não é do catálogo. */
    fun resolveIds(text: String, owner: String?): List<String> = emptyList()

    /** Pré-carrega as falas sob demanda das [families] (prefixo do id no catálogo) de [owner]; só o motor de pacote usa. */
    fun preloadFamilies(owner: String?, families: Set<String>) {}

    /**
     * Um balão que aparece sem voz por decisão do app (opinião #259, dica, aviso) e nunca chega ao [speak]: o motor de pacote o loga
     * como `motor=texto` com o [why] e o conta no resumo. Devolve true se logou (a fila então não repete a linha).
     */
    fun noteTextOnly(text: String, ids: List<String>, owner: String?, why: String): Boolean = false

    /** Fecha a sessão [session] (partida, lição): o motor de pacote loga a contagem de falas por motor. */
    fun endSession(session: String) {}

    /** Quem quer saber quando uma fala gravada começa e termina (só o motor de pacote avisa). */
    fun setCueListener(listener: (SpeechCue?) -> Unit) {}
}

/** Motor mudo: desktop e testes. */
object NoopSpeechEngine : SpeechEngine {
    override val available: Boolean = false
    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
    override fun stop() {}
}
