package app.chesstier.speech

import app.chesstier.platform.logInfo
import app.chesstier.speech.pack.VOICE_TAG
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.launch

/**
 * Fila única de fala do coach por tela (#650), comum às plataformas.
 *
 * - Fala disparada por EVENTO do jogo ou do app ([speak] com `follow = true`: cena → porquê → lição, ameaça → sua vez, abertura
 *   → primeira pergunta) entra atrás da que toca e vai uma depois da outra, sem cortar (#674).
 * - Só uma AÇÃO da pessoa (avançar, próxima posição, novo lance, sair) corta: [speak] sem `follow` ou [discard] cortam a fala
 *   atual na hora e descartam o que esperava.
 * - Única exceção (AC-VOZ-13, decisão de 30/11): [speak] com `alert` (erro grave) entra na hora e corta a fala de rotina que toca
 *   (log `cortada ... por: erro grave`). O que esperava na fila segue depois dele, sem corte; um alerta nunca corta outro alerta.
 * - A fila não cresce sem fim: com mais de [MAX_PENDING] falas esperando, as mais antigas de baixa prioridade são descartadas;
 *   as marcadas `keep` (fim de partida, xeque-mate, erro) ficam.
 * - A cobertura separa "com áudio" (tocou até o fim) de "cortada" (começou e foi cortada); fala descartada da fila sem tocar
 *   não entra no total, mas aparece como "descartada".
 * - O balão só aparece com o áudio dele pronto: [speak] chama [onPresent] no instante em que a fala começa. Se o áudio
 *   está a caminho (pacote carregando, fala sob demanda), espera até [waitMs]; passado o teto o texto aparece sem voz e o clipe
 *   ainda toca se chegar em [lateMs]. Sem rede e sem clipe em disco o texto sai na hora, com o motivo no log.
 * - O texto é limpo antes de falar (marcadores de termo, markdown simples, emojis).
 * - Cada balão entra na [coverage] da sessão.
 *
 * Todos os comandos entram num canal e são processados por uma única corrotina,
 * então pode ser chamada de qualquer thread (inclusive dos callbacks do motor).
 */
class SpeechQueue(
    private val engine: SpeechEngine = NoopSpeechEngine,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    /** Quanto o balão espera pelo áudio a caminho antes de aparecer sem voz. */
    private val waitMs: Long = READY_WAIT_MS,
    /** Cobertura de voz da sessão; por padrão vai para o log `ChessTier/Voice`. */
    val coverage: VoiceCoverage = VoiceCoverage { logInfo(it, VOICE_TAG) },
    /** Depois do prazo, até quando ainda vale tocar o áudio que chega com o balão na tela (o texto já está lá, sem voz). */
    private val lateMs: Long = LATE_WAIT_MS,
    /** Espera do balão pela primeira fala da partida ou lição: o pacote ainda pode estar baixando (cache frio). */
    private val firstWaitMs: Long = FIRST_WAIT_MS,
    /** Log `ChessTier/Voice`; injetável para os testes lerem. */
    private val log: (String) -> Unit = { logInfo(it, VOICE_TAG) },
    /** Tempo mínimo de legenda e pausa entre falas (AC-VOZ-14). Desligado por padrão; o app liga com [ReadPacing.READING]. */
    private val pacing: ReadPacing = ReadPacing.OFF,
) {
    private sealed interface Command {
        /** Uma fala nova. [shown] = o balão já foi apresentado por quem chamou (áudio pronto ou sem espera). */
        class Say(
            val text: String,
            val ids: List<String>,
            val owner: String?,
            val shown: Boolean,
            val onPresent: () -> Unit,
            /** Balão de texto (estado da tela, dica): não tem voz, mas passa pela fila e entra na cobertura como "sem áudio". */
            val textOnly: Boolean = false,
            /** Continuação do balão atual (cena → porquê → lição): espera a fala em curso acabar em vez de cortá-la. */
            val follow: Boolean = false,
            /** Fim de partida, xeque-mate ou erro: nunca é descartada para a fila não passar de [MAX_PENDING]. */
            val keep: Boolean = false,
            /** Entrou na contagem de falas com voz a caminho ([inflightVoiced]): sai dela quando a fila a processa. */
            val counted: Boolean = false,
            /** Motivo do balão sem voz, no log `fala` (só [textOnly]). */
            val reason: String = TEXT_ONLY,
            /** Descrição do lance do adversário (AC-VOZ-13): nunca corta, tem menos prioridade que a ideia e sai da fila se ficar velha. */
            val narration: Boolean = false,
            /** Erro grave (AC-VOZ-13, exceção): entra na hora e corta a fala de rotina em curso; o resto da fila segue sem corte. */
            val alert: Boolean = false,
            /** Opinião sem clipe pode sair pelo TTS (AC-VOZ-15). */
            val ttsFallback: Boolean = false,
        ) : Command

        /** O áudio de uma fala que esperava ficou pronto (ou o prazo acabou): só vale se ela ainda é a última. */
        class Present(val ticket: Int, val say: Say, val ready: Boolean, val why: String? = null, val failed: Boolean = false) : Command

        /** O áudio de um balão que já estava na tela sem voz chegou (ou o prazo longo acabou). */
        class Late(val say: Say, val ready: Boolean) : Command
        class Done(val token: Int) : Command
        class Mute(val muted: Boolean) : Command
        class Voice(val spec: VoiceSpec) : Command
        class Foreground(val foreground: Boolean) : Command
        class Volume(val volume: Float) : Command
        /** O tempo mínimo de leitura da legenda ([ReadPacing]) acabou. */
        class ReadElapsed(val token: Int) : Command

        /** A pausa entre falas acabou: a próxima da fila pode começar. */
        class PauseElapsed(val token: Int) : Command
        class Barrier(val reached: CompletableDeferred<Unit>) : Command
        class EndSession(val session: String) : Command
        object Begin : Command
        class Stop(val cause: String) : Command
        class Discard(val cause: String) : Command
    }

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

    @Volatile private var foregroundNow = true

    // Estado interno: só a corrotina do canal mexe aqui.
    private var voice = VoiceSpec()
    private var mutedNow = false
    private var currentToken = 0
    private var ticket = 0
    private var gate: Job? = null

    /** A sequência (cena → porquê → lição) que espera a fala em curso acabar. */
    private val backlog = ArrayDeque<Command.Say>()

    /** A fala que toca (ou espera o áudio) é um alerta de erro grave: outro alerta não a corta. */
    private var alertNow = false

    /** A fala com áudio gravado que toca agora e ainda não entrou na cobertura. */
    private var playing: Command.Say? = null

    /** A próxima fala com voz é a primeira da partida ou lição: espera até [firstWaitMs] pelo pacote. */
    private var firstOfSession = false

    /** Legenda no tempo mínimo de leitura ou pausa entre falas (AC-VOZ-14): a fila ainda não solta a próxima. */
    private var holding = false
    private var audioDone = true
    private var readDone = true
    private var pausing = false
    private var holdToken = 0
    private var holdJob: Job? = null

    private val _waiting = MutableStateFlow(false)

    /** true enquanto o balão espera o áudio a caminho (a tela mostra "pensando" ou reticências no lugar do texto). */
    val waiting: StateFlow<Boolean> = _waiting

    /** Balão já na tela, sem voz, esperando o áudio atrasado: ainda não entrou na cobertura. */
    private var late: Command.Say? = null

    /** O balão que ainda não apareceu porque espera o áudio. */
    private var pendingPresent: Command.Say? = null
    private val barriers = mutableListOf<CompletableDeferred<Unit>>()

    // Quem chama de fora precisa saber, sem esperar a corrotina, se a fila está parada: uma fala de evento com a fila parada aparece
    // na hora (como antes), em vez de só quando a corrotina a pegar. Só fala com voz a caminho ([inflightVoiced]) ou a fila ocupada
    // ([busyHint]) seguram a seguinte; texto sem voz passa direto. Ficam sob [lock].
    private val lock = Mutex()
    private var inflightVoiced = 0
    private var busyHint = false

    private inline fun <T> locked(block: () -> T): T {
        while (!lock.tryLock()) { /* seção crítica de poucas linhas: gira */ }
        try { return block() } finally { lock.unlock() }
    }

    /** Diz se a fila estava parada (nada tocando, esperando áudio, na fila ou com voz a caminho) e, sendo [voiced], conta a fala nova. */
    private fun claimIdle(voiced: Boolean): Boolean = locked { (inflightVoiced == 0 && !busyHint).also { if (voiced) inflightVoiced++ } }

    private fun willBeVoiced() = !_muted.value && foregroundNow && engine.available

    init {
        engine.setCueListener { _cue.value = it }
        scope.launch {
            for (command in commands) {
                runCatching { handle(command) }
                releaseBarriers()
                locked {
                    if (command is Command.Say && command.counted) inflightVoiced--
                    busyHint = busy() || backlog.isNotEmpty()
                }
            }
        }
    }

    /**
     * Fala [text] cortando a fala atual. [ids] são as entradas do catálogo da fala (#612), para achar o áudio mesmo se o texto mudou.
     * [onPresent] mostra o balão e é chamado quando a fala começa: já, se o áudio está pronto ou não vai existir; depois do
     * áudio chegar (até [waitMs]), se está a caminho. Sem voz (mudo, segundo plano) ou sem áudio, o balão aparece na hora. Não bloqueia.
     */
    fun speak(text: String, ids: List<String> = emptyList(), owner: String? = null, follow: Boolean = false, keep: Boolean = false, narration: Boolean = false, alert: Boolean = false, ttsFallback: Boolean = false, onPresent: () -> Unit = {}) {
        val clean = cleanForSpeech(text)
        if (clean.isEmpty()) {
            onPresent()
            return
        }
        // Fila parada: a fala de evento age como balão novo (aparece já, nada a cortar). Ocupada: espera a vez e a fila a apresenta.
        val voiced = willBeVoiced()
        val idle = claimIdle(voiced)
        val ids = ids.ifEmpty { if (voiced) engine.resolveIds(clean, owner) else emptyList() } // fala sem id: o do catálogo vem pelo texto (log e cobertura)
        // A descrição do lance nunca corta quem fala (AC-VOZ-13). O alerta de erro grave decide na fila (onSay) se corta ou espera:
        // só a corrotina sabe se o que toca é rotina, então ele chega como continuação e o balão só aparece na vez dele.
        val follow = follow || narration || alert
        if (follow && !idle) {
            commands.trySend(Command.Say(clean, ids, owner, shown = false, onPresent = onPresent, follow = true, keep = keep, counted = voiced, narration = narration, alert = alert, ttsFallback = ttsFallback))
            return
        }
        val waits = voiced && engine.audioState(clean, ids, owner) == AudioState.PENDING
        if (!waits) onPresent()
        commands.trySend(Command.Say(clean, ids, owner, shown = !waits, onPresent = onPresent, follow = narration, keep = keep, counted = voiced, narration = narration, alert = alert, ttsFallback = ttsFallback))
    }

    /**
     * Balão só de texto (estado da tela, dica, aviso): corta a fala atual como qualquer balão novo, aparece já e entra na
     * [coverage] como "sem áudio" (miss). Todo balão de tutor passa pela fila, com voz ([speak]) ou por aqui (#650).
     */
    fun showText(text: String, owner: String? = null, follow: Boolean = false, keep: Boolean = false, reason: String = TEXT_ONLY, onPresent: () -> Unit = {}) {
        val clean = cleanForSpeech(text)
        if (clean.isEmpty()) {
            onPresent()
            commands.trySend(Command.Stop(CAUSE_NEW_BALLOON))
            return
        }
        val idle = claimIdle(voiced = false) // texto sem voz nunca segura a seguinte
        val queued = follow && !idle
        if (!queued) onPresent()
        commands.trySend(Command.Say(clean, emptyList(), owner, shown = !queued, onPresent = onPresent, textOnly = true, follow = queued, keep = keep, reason = reason))
    }

    /** Pré-carrega o áudio de [lines] de [owner] (a próxima fala, enquanto a atual toca). */
    fun preload(lines: List<SpeechLine>, owner: String? = null) {
        if (!_muted.value) engine.preload(lines.map { SpeechLine(cleanForSpeech(it.text), it.ids) }, owner)
    }

    /** Pré-carrega as falas prováveis do começo da partida ou da lição de [owner]. */
    fun warmUp(owner: String? = null) {
        if (!_muted.value) engine.warmUp(owner)
    }

    /** Baixa, sem esperar, as falas sob demanda das [families] (prefixo do id) de [owner]: pré-carga por contexto (partida, revisão, meio-jogo). */
    fun preloadFamilies(owner: String?, families: Set<String>) {
        if (!_muted.value) engine.preloadFamilies(owner, families)
    }

    /** Entrou numa partida ou lição: a primeira fala dela pode esperar mais pelo pacote de voz. */
    fun beginSession() {
        commands.trySend(Command.Begin)
    }

    /** Fecha a sessão [session] (partida, lição): loga a cobertura de voz dela e zera a contagem. */
    fun endSession(session: String) {
        commands.trySend(Command.EndSession(session))
    }

    /**
     * Espera a fala em curso acabar (ou ser cortada). Sem voz, volta já.
     * Serve para uma fala nova não trocar o balão por cima de uma que ainda toca (abertura da lição de partida, #625).
     */
    suspend fun awaitIdle() {
        val reached = CompletableDeferred<Unit>()
        commands.trySend(Command.Barrier(reached))
        reached.await()
    }

    /** Liga/desliga a voz. Ao silenciar, corta a fala atual. */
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
        foregroundNow = foreground
        commands.trySend(Command.Foreground(foreground))
    }

    /** Corta a fala atual e cancela a que esperava o áudio. */
    fun stop(cause: String = CAUSE_STOP) {
        commands.trySend(Command.Stop(cause))
    }

    /**
     * Ação da pessoa (avançar, próxima posição, novo lance, sair): corta a fala atual e descarta a sequência pendente sem mostrar
     * o texto dela (a tela que a pedia já fechou ou o balão ficou velho). Falas de evento que chegam depois entram normalmente.
     */
    fun discard(cause: String = CAUSE_USER) {
        commands.trySend(Command.Discard(cause))
    }

    private fun handle(command: Command) {
        when (command) {
            is Command.Say -> onSay(command)
            is Command.Present -> if (command.ticket == ticket) {
                present(command.say, speak = command.ready, withAudio = command.ready, why = command.why, failed = command.failed)
                if (!command.ready) { startHold(command.say, hasAudio = false); playNext() } // sem voz: o texto já está na tela, a próxima da sequência segue (depois do tempo de leitura)
            }
            is Command.Late -> onLate(command)
            is Command.Done -> if (command.token == currentToken && _speaking.value) {
                _speaking.value = false
                finishPlaying()
                audioDone = true
                if (holding) releaseIfRead() else playNext()
            }
            is Command.ReadElapsed -> if (command.token == holdToken && holding) {
                readDone = true
                releaseIfRead()
            }
            is Command.PauseElapsed -> if (command.token == holdToken && pausing) {
                pausing = false
                playNext()
            }
            is Command.Mute -> {
                mutedNow = command.muted
                if (command.muted) silence(flush = true, cause = CAUSE_MUTE)
            }
            is Command.Voice -> voice = command.spec.copy(volume = voice.volume)
            is Command.Volume -> voice = voice.copy(volume = command.volume)
            is Command.Foreground -> if (!command.foreground) silence(flush = true, cause = CAUSE_BACKGROUND)
            is Command.Barrier -> barriers += command.reached
            is Command.EndSession -> {
                finishPlaying()
                closeLate()
                coverage.endSession(command.session)
                engine.endSession(command.session)
            }
            Command.Begin -> firstOfSession = true
            is Command.Stop -> silence(flush = true, cause = command.cause)
            is Command.Discard -> { dropBacklog(flush = false); silence(flush = false, cause = command.cause); VoiceTrace.stage(VoiceTrace.CORTE) }
        }
    }

    private fun releaseBarriers() {
        if (_speaking.value || gate?.isActive == true || holding || pausing) return
        barriers.forEach { it.complete(Unit) }
        barriers.clear()
    }

    /** Tem fala tocando ou esperando o áudio: uma continuação ([Command.Say.follow]) entra atrás dela. */
    private fun busy() = _speaking.value || gate != null || holding || pausing

    /** A legenda de [say] entra no tempo mínimo de leitura (AC-VOZ-14); [hasAudio] false = só texto, sem fim de áudio a esperar. */
    private fun startHold(say: Command.Say, hasAudio: Boolean) {
        endHold()
        if (pacing == ReadPacing.OFF) return
        val token = ++holdToken
        holding = true
        readDone = false
        audioDone = !hasAudio
        val words = say.text.split(' ').count { it.isNotBlank() }
        val readMs = maxOf(pacing.minMs, words * pacing.msPerWord)
        holdJob = scope.launch {
            delay(readMs)
            commands.trySend(Command.ReadElapsed(token))
        }
    }

    /** Leitura e áudio acabaram: espera a pausa curta e solta a próxima fala. */
    private fun releaseIfRead() {
        if (!holding || !readDone || !audioDone) return
        holding = false
        pausing = true
        val token = holdToken
        holdJob = scope.launch {
            delay(pacing.pauseMs)
            commands.trySend(Command.PauseElapsed(token))
        }
    }

    /** O toque da pessoa (ou um balão novo) encerra a espera na hora. */
    private fun endHold() {
        holdJob?.cancel()
        holdJob = null
        holding = false
        pausing = false
        holdToken++
    }

    private fun onSay(say: Command.Say) {
        // Exceção do AC-VOZ-13: o erro grave corta a fala de rotina que toca, mas nunca outro erro grave (esse espera a vez).
        val cutsRoutine = say.alert && busy() && !alertNow
        if (say.follow && busy() && !cutsRoutine) {
            // Ideia tem prioridade sobre a descrição do lance: a descrição que esperava ficou velha e sai da fila (AC-VOZ-13).
            // Uma descrição nova também substitui a anterior que ainda esperava.
            dropStaleNarration()
            if (say.narration) backlog += say else backlog.add(backlog.indexOfFirst { it.narration }.let { if (it < 0) backlog.size else it }, say)
            trimBacklog()
            return
        }
        alertNow = say.alert
        if (cutsRoutine) dropStaleNarration() // a ideia tem prioridade sobre a descrição velha; o resto da fila fica e toca depois do alerta
        if (!say.follow) dropBacklog(flush = false) // balão novo: o que esperava na sequência nunca toca
        silence(flush = false, cause = if (cutsRoutine) CAUSE_ALERT else if (say.follow) CAUSE_SEQUENCE else CAUSE_NEW_BALLOON) // o balão mudou: o áudio velho para agora e nenhum outro dele toca depois
        val mine = ++ticket
        if (say.textOnly || mutedNow || !foregroundNow || !engine.available) {
            if (!say.shown) say.onPresent()
            // Sem voz (texto, mudo, segundo plano, motor ausente): o balão continua contado, como "sem áudio".
            val why = when {
                say.textOnly -> say.reason
                mutedNow -> "mudo"
                !foregroundNow -> "segundo plano"
                else -> "motor indisponível"
            }
            if (!say.textOnly || !engine.noteTextOnly(say.text, say.ids, say.owner, why)) logSay(say, "texto", why)
            coverage.record(say.owner, label(say), withAudio = false)
            startHold(say, hasAudio = false)
            playNext() // sem voz não há fala para esperar: a sequência segue (depois do tempo de leitura)
            return
        }
        val first = firstOfSession
        firstOfSession = false
        val state = engine.audioState(say.text, say.ids, say.owner)
        if (say.shown || (say.follow && state != AudioState.PENDING)) {
            // Sem espera: o motor fala o que tiver (áudio, TTS) ou deixa só o texto.
            present(say, speak = true, withAudio = state == AudioState.READY, alreadyShown = say.shown)
            return
        }
        // O download vive fora do gate: se o balão já está na tela e o áudio chega depois, ainda toca (não se descarta).
        val audio = scope.async { runCatching { engine.awaitAudio(say.text, say.ids, say.owner) }.getOrDefault(false) }
        pendingPresent = say
        _waiting.value = true
        val patience = if (first) maxOf(firstWaitMs, waitMs) else waitMs
        gate = scope.launch {
            // null = estourou o teto; false = o download acabou sem clipe (sem rede e nada em disco): não adianta esperar mais.
            val got = withTimeoutOrNull(patience) { audio.await() }
            val why = "áudio sob demanda não chegou em ${patience}ms; o balão fica sem voz e o clipe ainda toca se chegar em até ${lateMs}ms"
            commands.trySend(Command.Present(mine, say, got == true, why = why, failed = got == false))
            if (got == null) {
                val arrived = withTimeoutOrNull(lateMs) { audio.await() } == true
                commands.trySend(Command.Late(say, arrived))
            }
        }
    }

    /** O áudio atrasado chegou: se o balão ainda é o da tela, toca a partir daqui e o balão acompanha a voz. */
    private fun onLate(command: Command.Late) {
        if (late !== command.say) return
        late = null
        val plays = command.ready && !mutedNow && foregroundNow
        if (!plays) coverage.record(command.say.owner, label(command.say), command.ready)
        if (command.ready && !mutedNow && foregroundNow) startNow(command.say, countWhenDone = true)
        else if (!command.ready) logSay(command.say, "texto", "áudio não chegou em ${lateMs}ms; fica só o texto")
    }

    /** Fecha o balão sem voz que esperava o áudio atrasado: conta como "sem áudio". */
    private fun closeLate() {
        val pending = late ?: return
        late = null
        coverage.record(pending.owner, label(pending), withAudio = false)
    }

    /** Apresenta o balão (se ainda não) e toca a fala; [speak] false = texto sem voz (o áudio não chegou a tempo). */
    private fun present(say: Command.Say, speak: Boolean, withAudio: Boolean, alreadyShown: Boolean = false, why: String? = null, failed: Boolean = false) {
        _waiting.value = false
        gate = null
        pendingPresent = null
        if (!alreadyShown) say.onPresent()
        if (!alreadyShown && !withAudio && !speak) {
            if (failed) {
                // Sem rede e sem clipe em disco: o texto fica, com o motivo claro, e a fala conta como "sem áudio" já.
                logSay(say, "texto", NO_CLIP_NO_NETWORK)
                coverage.record(say.owner, label(say), withAudio = false)
                return
            }
            late = say // o texto já está na tela; o registro sai quando o áudio chegar ou o balão for trocado
            logSay(say, "texto", why ?: "áudio sob demanda não chegou em ${waitMs}ms; espera mais ${lateMs}ms")
            return
        }
        val counted = speak && withAudio // com áudio gravado só conta quando ele acaba ou é cortado
        if (!counted) coverage.record(say.owner, label(say), withAudio)
        if (speak) startNow(say, countWhenDone = counted)
    }

    /** A fala com áudio que tocava entra na cobertura: "com áudio" se tocou até o fim, "cortada" se foi cortada ([cut]). */
    private fun finishPlaying(cut: Boolean = false, cause: String = "") {
        val done = playing ?: return
        playing = null
        if (cut) coverage.cut(done.owner, label(done), cause) else coverage.record(done.owner, label(done), withAudio = true)
    }

    /** A fala acabou: toca a próxima da sequência, se houver. */
    private fun playNext() {
        if (busy()) return
        val next = backlog.removeFirstOrNull() ?: return
        onSay(next)
    }

    /** Fila com mais de [MAX_PENDING] falas esperando: descarta as mais antigas de baixa prioridade; `keep` nunca sai. */
    private fun trimBacklog() {
        while (backlog.size > MAX_PENDING) {
            val victim = backlog.firstOrNull { !it.keep } ?: return
            backlog.remove(victim)
            logSay(victim, "texto", "fila com mais de $MAX_PENDING falas: a mais antiga de baixa prioridade foi descartada")
            coverage.skipped(victim.owner, label(victim))
        }
    }

    /** Descrições de lance que esperavam na fila ficam velhas quando chega outra fala: saem sem tocar (descartadas, nunca cortadas). */
    private fun dropStaleNarration() {
        val stale = backlog.filter { it.narration }
        if (stale.isEmpty()) return
        backlog.removeAll(stale.toSet())
        stale.forEach {
            logSay(it, "texto", "descrição de lance velha: outra fala chegou antes da vez dela")
            coverage.skipped(it.owner, label(it))
        }
    }

    /** Descarta a sequência que esperava. [flush] (mudo, parada): o texto aparece, sem áudio; senão (balão novo) só vai para o log. */
    private fun dropBacklog(flush: Boolean) {
        val dropped = backlog.toList()
        backlog.clear()
        dropped.forEach {
            if (flush) {
                it.onPresent()
                coverage.record(it.owner, label(it), withAudio = false)
            } else coverage.skipped(it.owner, label(it))
        }
    }

    /** Uma linha por fala que a fila decide sem chegar ao motor (mudo, texto, motor ausente, áudio que não veio). */
    private fun logSay(say: Command.Say, motor: String, why: String) {
        VoiceTrace.stage(VoiceTrace.FALA)
        log("fala owner=${say.owner ?: "-"} ids=${say.ids.joinToString("+").ifEmpty { "-" }} motor=$motor available=${engine.available} motivo=$why")
    }

    private fun label(say: Command.Say) = say.ids.joinToString("+").ifEmpty { say.text.take(LABEL_CHARS) }

    private fun startNow(say: Command.Say, countWhenDone: Boolean = false) {
        playing = if (countWhenDone) say else null
        val token = ++currentToken
        _speaking.value = true
        startHold(say, hasAudio = true)
        engine.speak(say.text, voice, say.ids, say.owner, say.ttsFallback) { commands.trySend(Command.Done(token)) }
    }

    /** Corta o que toca e cancela o que esperava áudio. */
    private fun silence(flush: Boolean, cause: String) {
        if (flush) dropBacklog(flush = true)
        if (holding || pausing) VoiceTrace.stage(VoiceTrace.ESPERA) // AC-VOZ-14: o fim da espera da legenda é o que o PR controla (300 ms); clipe e rede vêm depois
        endHold()
        closeLate()
        // Mudo, segundo plano ou parada: o balão que esperava o áudio aparece como texto em vez de sumir.
        _waiting.value = false
        val waiting = gate != null && flush
        val pendingSay = pendingPresent
        gate?.cancel()
        gate = null
        if (waiting && pendingSay != null) {
            pendingPresent = null
            pendingSay.onPresent()
            coverage.record(pendingSay.owner, label(pendingSay), withAudio = false)
        } else if (pendingSay != null && !flush) {
            pendingPresent = null
            coverage.skipped(pendingSay.owner, label(pendingSay))
        }
        currentToken++ // o aviso de fim da fala cortada fica obsoleto
        if (_speaking.value) {
            _speaking.value = false
            finishPlaying(cut = true, cause = cause) // cortada pela pessoa ou por um balão novo: conta como "cortada", não como "com áudio"
            engine.stop()
        }
    }

    companion object {
        /** Motivos de `motivo=` no log de um balão sem voz. */
        const val TEXT_ONLY = "so-texto"

        /**
         * Teto da espera do balão pelo áudio a caminho. O balão espera o clipe (a tela mostra o indicador de espera) em vez de
         * virar texto mudo aos 1,2 s, como no gate de 27/11 (AC-REV-02, AC-VOZ-03); sem rede e sem clipe em disco o texto sai na hora.
         */
        const val READY_WAIT_MS = 8_000L

        /** Quem cortou a fala, no log `cortada … por:` (AC-VOZ-05: só ação da pessoa pode cortar). */
        const val CAUSE_USER = "ação da pessoa"
        const val CAUSE_LEAVE = "saiu da tela"
        const val CAUSE_STOP = "parada"
        const val CAUSE_MUTE = "mudo"
        const val CAUSE_BACKGROUND = "segundo plano"
        const val CAUSE_NEW_BALLOON = "balão novo"
        const val CAUSE_SEQUENCE = "fala em sequência sem espera"

        /** Única exceção de corte por evento do jogo (AC-VOZ-13): o erro grave corta a fala de rotina. */
        const val CAUSE_ALERT = "erro grave"

        /** Motivo do balão sem voz quando o download falhou e não há clipe em disco. */
        const val NO_CLIP_NO_NETWORK = "sem rede e sem clipe em disco"

        /** Quantas falas podem esperar atrás da que toca; passando disso, as mais antigas de baixa prioridade saem (#674). */
        const val MAX_PENDING = 3
        const val FIRST_WAIT_MS = 12_000L
        const val LATE_WAIT_MS = 30_000L
        private const val LABEL_CHARS = 40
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

/** Tempo mínimo da legenda: [msPerWord] por palavra, no mínimo [minMs]; depois [pauseMs] de pausa antes da fala seguinte. */
data class ReadPacing(val msPerWord: Long, val minMs: Long, val pauseMs: Long) {
    companion object {
        val OFF = ReadPacing(0, 0, 0)
        val READING = ReadPacing(msPerWord = 180, minMs = 2_000, pauseMs = 400)
    }
}
