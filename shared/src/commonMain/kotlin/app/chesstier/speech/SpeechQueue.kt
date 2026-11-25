package app.chesstier.speech

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Prioridades de fala. Maior interrompe menor. */
object SpeechPriority {
    /** Comentário de rotina. */
    const val LOW = 0
    const val NORMAL = 1

    /** Momento importante (fim de partida, erro grave). */
    const val HIGH = 2
}

/**
 * Fila de falas do coach, comum às plataformas.
 *
 * - Fala de prioridade maior interrompe a atual; a menor espera a vez.
 * - A fila é curta ([MAX_PENDING]): falas antigas de rotina são descartadas quando o jogo andou.
 * - O texto é limpo antes de falar (marcadores de termo, markdown simples, emojis).
 *
 * Todos os comandos entram num canal e são processados por uma única corrotina,
 * então pode ser chamada de qualquer thread (inclusive dos callbacks do motor).
 */
class SpeechQueue(
    private val engine: SpeechEngine = NoopSpeechEngine,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private sealed interface Command {
        class Speak(val text: String, val priority: Int, val ids: List<String>, val owner: String?) : Command
        class Done(val token: Int) : Command
        class Mute(val muted: Boolean) : Command
        class Voice(val spec: VoiceSpec) : Command
        class Foreground(val foreground: Boolean) : Command
        class Volume(val volume: Float) : Command
        class Barrier(val reached: CompletableDeferred<Unit>) : Command
        object Stop : Command
    }

    private class Pending(val text: String, val priority: Int, val ids: List<String>, val owner: String?)

    private val commands = Channel<Command>(Channel.UNLIMITED)

    private val _muted = MutableStateFlow(false)

    /** true = sem voz. */
    val muted: StateFlow<Boolean> = _muted

    /** false se a plataforma não consegue falar em pt-BR (sem voz instalada). */
    val available: Boolean get() = engine.available

    private val _speaking = MutableStateFlow(false)

    private val _cue = MutableStateFlow<SpeechCue?>(null)

    /** A fala gravada que está tocando (texto e alinhamento), para o balão acompanhar; null se não há. */
    val cue: StateFlow<SpeechCue?> = _cue

    /** true enquanto uma fala está sendo dita. */
    val speaking: StateFlow<Boolean> = _speaking

    // Estado interno: só a corrotina do canal mexe aqui.
    private var voice = VoiceSpec()
    private var mutedNow = false
    private var foreground = true
    private var currentPriority = -1
    private var currentToken = 0
    private val pending = mutableListOf<Pending>()
    private val barriers = mutableListOf<CompletableDeferred<Unit>>()

    init {
        engine.setCueListener { _cue.value = it }
        scope.launch {
            for (command in commands) {
                runCatching { handle(command) }
                releaseBarriers()
            }
        }
    }

    /** Enfileira [text] para ser falado. [ids] são as entradas do catálogo da fala (#612), para achar o áudio mesmo se o texto mudou. Não bloqueia. */
    fun speak(text: String, priority: Int = SpeechPriority.NORMAL, ids: List<String> = emptyList(), owner: String? = null) {
        val clean = cleanForSpeech(text)
        if (clean.isEmpty()) return
        commands.trySend(Command.Speak(clean, priority, ids, owner))
    }

    /**
     * Espera a fila esvaziar: tudo que foi pedido antes desta chamada já falou (ou foi cortado/descartado). Sem voz, volta já.
     * Serve para uma fala nova não trocar o balão por cima de uma que ainda toca (abertura da lição de partida, #625).
     */
    suspend fun awaitIdle() {
        val reached = CompletableDeferred<Unit>()
        commands.trySend(Command.Barrier(reached))
        reached.await()
    }

    /** Liga/desliga a voz. Ao silenciar, corta a fala atual e esvazia a fila. */
    fun setMuted(muted: Boolean) {
        _muted.value = muted
        commands.trySend(Command.Mute(muted))
    }

    /** Muda o jeito de falar das próximas falas. */
    fun setVoice(spec: VoiceSpec) {
        commands.trySend(Command.Voice(spec))
    }

    /** Volume da voz gravada (0 a 1) nas próximas falas. */
    fun setVolume(volume: Float) {
        commands.trySend(Command.Volume(volume.coerceIn(0f, 1f)))
    }

    /** Com o app em segundo plano ([foreground] false) a fala atual é cortada e nenhuma nova toca. */
    fun setForeground(foreground: Boolean) {
        commands.trySend(Command.Foreground(foreground))
    }

    /** Corta a fala atual e descarta o que estava esperando. */
    fun stop() {
        commands.trySend(Command.Stop)
    }

    private fun handle(command: Command) {
        when (command) {
            is Command.Speak -> onSpeak(command)
            is Command.Done -> if (command.token == currentToken && _speaking.value) {
                _speaking.value = false
                currentPriority = -1
                playNext()
            }
            is Command.Mute -> {
                mutedNow = command.muted
                if (command.muted) silence()
            }
            is Command.Voice -> voice = command.spec.copy(volume = voice.volume)
            is Command.Volume -> voice = voice.copy(volume = command.volume)
            is Command.Foreground -> {
                foreground = command.foreground
                if (!foreground) silence()
            }
            is Command.Barrier -> barriers += command.reached
            Command.Stop -> silence()
        }
    }

    private fun releaseBarriers() {
        if (_speaking.value || pending.isNotEmpty()) return
        barriers.forEach { it.complete(Unit) }
        barriers.clear()
    }

    private fun onSpeak(command: Command.Speak) {
        if (mutedNow || !foreground || !engine.available) return
        // O jogo andou: o que esperava com prioridade menor ficou obsoleto.
        pending.removeAll { it.priority < command.priority }
        val interrupts = _speaking.value && command.priority > currentPriority
        if (interrupts || (!_speaking.value && pending.isEmpty())) {
            startNow(command.text, command.priority, command.ids, command.owner)
            return
        }
        pending += Pending(command.text, command.priority, command.ids, command.owner)
        // Fila curta: descarta a mais antiga entre as de menor prioridade.
        while (pending.size > MAX_PENDING) {
            val lowest = pending.minOf { it.priority }
            pending.remove(pending.first { it.priority == lowest })
        }
    }

    private fun playNext() {
        // Maior prioridade primeiro; empate = a mais antiga.
        val top = pending.maxOfOrNull { it.priority } ?: return
        val next = pending.first { it.priority == top }
        pending.remove(next)
        startNow(next.text, next.priority, next.ids, next.owner)
    }

    private fun startNow(text: String, priority: Int, ids: List<String>, owner: String?) {
        val token = ++currentToken
        currentPriority = priority
        _speaking.value = true
        engine.speak(text, voice, ids, owner) { commands.trySend(Command.Done(token)) }
    }

    private fun silence() {
        pending.clear()
        currentToken++ // o aviso de fim da fala cortada fica obsoleto
        currentPriority = -1
        if (_speaking.value) {
            _speaking.value = false
            engine.stop()
        }
    }

    companion object {
        /** Máximo de falas esperando a vez. */
        const val MAX_PENDING = 2
    }
}

private val TERM_MARKER = Regex("""\[\[([^\]|]*)(?:\|[^\]]*)?]]""")
private val MARKDOWN = Regex("""[*_`#~]+""")
private val SPACES = Regex("""\s+""")

/**
 * Prepara o texto do balão para ser lido:
 * `[[centro]]` vira "centro"; tira `**`, `_`, emojis simples; mantém acentos e pontuação.
 */
fun cleanForSpeech(text: String): String {
    val unmarked = MARKDOWN.replace(TERM_MARKER.replace(text) { it.groupValues[1] }, "")
    val out = StringBuilder()
    var i = 0
    while (i < unmarked.length) {
        val c = unmarked[i]
        when {
            // Par substituto = plano suplementar (emojis); descarta.
            c.isHighSurrogate() -> i++
            !isDecorative(c) -> out.append(c)
        }
        i++
    }
    return SPACES.replace(out, " ").trim()
}

/** Símbolos BMP que os leitores falariam por extenso ("estrela preta"): setas, dingbats, símbolos diversos. */
private fun isDecorative(c: Char): Boolean = c.code in 0x2190..0x21FF ||
    c.code in 0x2600..0x27BF ||
    c.code in 0x2B00..0x2BFF ||
    c.code in 0xFE00..0xFE0F ||
    c.code == 0x200D
