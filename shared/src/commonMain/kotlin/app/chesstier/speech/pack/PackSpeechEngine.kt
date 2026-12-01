package app.chesstier.speech.pack

import app.chesstier.platform.logInfo
import app.chesstier.speech.AudioState
import app.chesstier.speech.SpeechCue
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechLine
import app.chesstier.speech.VoiceTrace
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
 * se houver [scope]; só sem rede (o download falhou) ou passado o teto cai para texto (ou TTS, nos outros coaches), com o motivo no log.
 */
class PackSpeechEngine(
    private val delegate: SpeechEngine,
    private val repository: VoicePackRepository,
    private val player: AudioPlayer,
    private val scope: CoroutineScope? = null,
    /** Log `ChessTier/Voice`; injetável para os testes lerem. */
    private val log: (String) -> Unit = { logInfo(it, VOICE_TAG) },
) : SpeechEngine {
    @Volatile
    private var generation = 0

    @Volatile
    private var cueListener: (SpeechCue?) -> Unit = {}

    // Contagem de gate da sessão (partida ou lição): quantas falas saíram por cada motor e quantas foram para o TTS de um coach que tinha pacote.
    private var byPack = 0
    private var byTts = 0
    private var byText = 0
    private var ttsWithPack = 0

    // Pacote ainda carregando conta como voz disponível, qualquer que seja o coach escolhido: a Sarah fala nas lições com o
    // pacote dela mesmo quando o coach é outro, e a fala que chega antes do manifest espera por ele em vez de ir muda (#650).
    override val available: Boolean
        get() = repository.hasPack || repository.loadingPack || (!repository.ttsFree && delegate.available)

    override fun setCueListener(listener: (SpeechCue?) -> Unit) {
        cueListener = listener
    }

    override fun audioState(text: String, ids: List<String>, owner: String?): AudioState = repository.audioState(ids, text, owner)

    override suspend fun awaitAudio(text: String, ids: List<String>, owner: String?): Boolean {
        repository.awaitPack(owner)
        return repository.lookupClips(ids, text, owner) != null || repository.ensureClips(ids, text, owner) != null
    }

    override fun resolveIds(text: String, owner: String?): List<String> = repository.idsOf(text, owner)

    override fun preload(lines: List<SpeechLine>, owner: String?) = repository.preload(lines.map { it.ids to it.text }, owner)

    override fun warmUp(owner: String?) = repository.warmUp(owner)

    override fun preloadFamilies(owner: String?, families: Set<String>) = repository.preloadFamilies(owner, families)

    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = speak(text, voice, emptyList(), onDone)

    override fun speak(text: String, voice: VoiceSpec, ids: List<String>, onDone: () -> Unit) = speak(text, voice, ids, null, onDone)

    override fun speak(text: String, voice: VoiceSpec, ids: List<String>, owner: String?, onDone: () -> Unit) =
        speak(text, voice, ids, owner, false, onDone)

    override fun speak(text: String, voice: VoiceSpec, ids: List<String>, owner: String?, ttsFallback: Boolean, onDone: () -> Unit) {
        val mine = ++generation
        val clipIds = ids.ifEmpty { repository.idsOf(text, owner) } // a fala sem id (saudação, abertura de lição) acha o do catálogo pelo texto
        player.stop()
        cueListener(null)
        player.setVolume(voice.volume)
        val clips = repository.lookupClips(clipIds, text, owner)
        when {
            clips != null -> {
                logChoice(owner, clipIds, MOTOR_PACK, "ok")
                play(mine, clips, text, clipIds, owner, voice, ttsFallback, onDone)
            }
            scope != null && repository.hasPendingClips(clipIds, text, owner) -> scope.launch {
                var timedOut = true
                val fetched = withTimeoutOrNull(ON_DEMAND_WAIT_MS) { repository.ensureClips(clipIds, text, owner).also { timedOut = false } }
                when {
                    mine != generation -> onDone() // cortada enquanto baixava; o SpeechQueue ignora o aviso
                    fetched != null -> {
                        logChoice(owner, clipIds, MOTOR_PACK, "baixou sob demanda")
                        play(mine, fetched, text, clipIds, owner, voice, ttsFallback, onDone)
                    }
                    else -> {
                        logChoice(owner, clipIds, fallbackEngine(owner, ttsFallback), if (timedOut) "sob demanda não chegou em ${ON_DEMAND_WAIT_MS}ms" else NO_CLIP_NO_NETWORK)
                        fallback(text, voice, owner, ttsFallback, onDone)
                    }
                }
            }
            else -> {
                val why = if (repository.hasPack || repository.loadingPack) "sem clipe no pacote do owner" else "sem pacote"
                logChoice(owner, clipIds, fallbackEngine(owner, ttsFallback), if (ttsFallback && repository.isTtsFree(owner)) OPINION_NO_CLIP else why)
                fallback(text, voice, owner, ttsFallback, onDone)
            }
        }
    }

    override fun noteTextOnly(text: String, ids: List<String>, owner: String?, why: String): Boolean {
        logChoice(owner, ids, MOTOR_TEXT, why)
        return true
    }

    private fun fallbackEngine(owner: String?, ttsFallback: Boolean) = if (repository.isTtsFree(owner) && !ttsFallback) MOTOR_TEXT else MOTOR_TTS

    /** Uma linha por fala: quem fala, os ids, o motor escolhido e o estado que decidiu (permanente, `ChessTier/Voice`). */
    private fun logChoice(owner: String?, ids: List<String>, engine: String, why: String) {
        val withPack = repository.hasPackFor(owner)
        VoiceTrace.stage(VoiceTrace.FALA)
        when (engine) {
            MOTOR_PACK -> byPack++
            MOTOR_TTS -> { byTts++; if (withPack) ttsWithPack++ }
            else -> byText++
        }
        log("fala owner=${owner ?: "-"} ids=${ids.joinToString("+").ifEmpty { "-" }} motor=$engine pacote=$withPack available=$available hasPack=${repository.hasPack} loadingPack=${repository.loadingPack} motivo=$why")
    }

    /** Toca as [clips] da fala em sequência (bordão e frase); o balão acompanha o alinhamento das duas juntas. */
    private fun play(mine: Int, clips: List<ResolvedClip>, text: String, ids: List<String>, owner: String?, voice: VoiceSpec, ttsFallback: Boolean, onDone: () -> Unit) {
        delegate.stop()
        cueListener(SpeechCue(text, joinedAlignment(clips)))
        playFrom(mine, clips, 0, text, ids, owner, voice, ttsFallback, onDone)
    }

    private fun playFrom(mine: Int, clips: List<ResolvedClip>, index: Int, text: String, ids: List<String>, owner: String?, voice: VoiceSpec, ttsFallback: Boolean, onDone: () -> Unit) {
        val clip = clips[index]
        VoiceTrace.stage(VoiceTrace.PLAY, fim = true)
        log("play ${clip.id.ifBlank { "-" }} ${clip.hash.take(HASH_IN_LOG)}")
        player.play(clip.audio) { played ->
            when {
                mine != generation -> onDone() // cortada por outra fala; o SpeechQueue ignora o aviso
                played && index < clips.lastIndex -> playFrom(mine, clips, index + 1, text, ids, owner, voice, ttsFallback, onDone)
                played -> {
                    cueListener(null)
                    onDone()
                }
                else -> {
                    cueListener(null)
                    repository.discardClips(ids, text, owner)
                    fallback(text, voice, owner, ttsFallback, onDone)
                }
            }
        }
    }

    /** O alinhamento da fala inteira: o de cada entrada, uma depois da outra; sem o de alguma, null (o balão digita normal). */
    private fun joinedAlignment(clips: List<ResolvedClip>): VoiceAlignment? {
        var joined: VoiceAlignment? = null
        var offset = 0L
        for (clip in clips) {
            val next = clip.audio.alignment ?: return null
            joined = joined?.followedBy(next, offset) ?: next
            offset += clip.audio.durationMs.takeIf { it > 0 } ?: next.words.last().endMs
        }
        return joined
    }

    /** Sem áudio: TTS da plataforma, ou só o texto do balão para quem nunca usa TTS. */
    private fun fallback(text: String, voice: VoiceSpec, owner: String?, ttsFallback: Boolean, onDone: () -> Unit) {
        if (repository.isTtsFree(owner) && !ttsFallback) {
            log("miss ${text.take(MISS_IN_LOG)}")
            onDone()
        } else {
            delegate.speak(text, voice, onDone)
        }
    }

    /**
     * Fecha a sessão [session]: uma linha com as falas por motor e, a que importa no gate, `tts_com_pacote` (falas que foram para o TTS
     * embora o coach tivesse pacote; tem de ser 0 para a Sarah). Zera a contagem; sem falas na sessão, não loga.
     */
    override fun endSession(session: String) {
        if (byPack + byTts + byText == 0) return
        log("motores da sessão ($session): pack=$byPack tts=$byTts texto=$byText tts_com_pacote=$ttsWithPack")
        byPack = 0; byTts = 0; byText = 0; ttsWithPack = 0
    }

    override fun stop() {
        generation++
        player.stop()
        delegate.stop()
        cueListener(null)
    }

    companion object {
        /** Teto da espera pelo clipe sob demanda: o mesmo do balão ([app.chesstier.speech.SpeechQueue.READY_WAIT_MS]); só sem rede e sem clipe cai antes. */
        const val ON_DEMAND_WAIT_MS = 8_000L

        /** Motivo do texto sem voz quando o download falhou (sem rede) e o clipe não está em disco. */
        const val NO_CLIP_NO_NETWORK = app.chesstier.speech.SpeechQueue.NO_CLIP_NO_NETWORK

        /** Valores de `motor=` no log de cada fala (`ChessTier/Voice`): MP3 do pacote, TTS da plataforma ou só o texto do balão. */
        const val MOTOR_PACK = "pack"
        const val MOTOR_TTS = "tts"
        const val MOTOR_TEXT = "texto"

        /** Motivo no log da opinião da Sarah que foi para o TTS por não ter clipe (AC-VOZ-15): `grep` disso lista o que falta gravar. */
        const val OPINION_NO_CLIP = "opiniao-sem-clipe"
        private const val HASH_IN_LOG = 8
        private const val MISS_IN_LOG = 40
    }
}
