package app.chesstier.speech.pack

import app.chesstier.platform.logInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Pacote de voz do coach atual: manifest validado + MP3 em cache local.
 *
 * - [select] prepara o pacote em segundo plano: usa o manifest em cache na hora (funciona offline),
 *   tenta atualizá-lo pela rede e baixa os MP3 que faltam.
 * - [lookup] nunca toca a rede nem bloqueia: só responde com o que já está em disco.
 * - Qualquer falha (rede, JSON ruim, schema desconhecido) deixa o coach sem pacote: quem fala é o TTS.
 */
class VoicePackRepository(
    private val config: VoicePackConfig,
    private val source: VoicePackSource,
    private val store: VoicePackStore,
    private val scope: CoroutineScope,
) {
    @Volatile
    private var manifest: VoicePackManifest? = null

    @Volatile
    private var selected: String? = null
    private var job: Job? = null
    private val mutex = Mutex()

    /** true se há pacote carregado para [coachId]; é a regra de renderizar as falas "para voz". */
    fun isActive(coachId: String): Boolean {
        val current = manifest ?: return false
        return current.coachId == coachId && current.lines.isNotEmpty()
    }

    /** true se algum pacote está carregado (o motor de pacote pode falar mesmo sem TTS). */
    val hasPack: Boolean get() = manifest?.lines?.isNotEmpty() == true

    /** true se o coach escolhido nunca usa o TTS do sistema: sem áudio, a fala fica só em texto. */
    val ttsFree: Boolean get() = selected?.let { it in config.ttsFreeCoaches } == true

    /** Escolhe o coach atual e prepara o pacote dele em segundo plano. */
    fun select(coachId: String) {
        job?.cancel()
        selected = coachId
        if (manifest?.coachId != coachId) manifest = null
        if (!config.enabled) return
        job = scope.launch { prepare(coachId) }
    }

    /** Refaz o prefetch do pacote base do coach escolhido (ao entrar no andar ou na partida): só baixa o que falta. */
    fun prefetch() {
        val coach = selected ?: return
        if (!config.enabled) return
        if (job?.isActive == true) return
        job = scope.launch { prepare(coach) }
    }

    /** Baixa/valida o manifest e os MP3 base de [coachId]. Idempotente: o que já está em disco não é baixado de novo. */
    suspend fun prepare(coachId: String) {
        if (!config.enabled) return
        val version = config.voiceVersion
        val cached = store.read(manifestName(coachId))?.decodeToString()
            ?.let { VoicePackManifest.parse(it, coachId, version) }
        if (cached != null) manifest = cached
        val fresh = source.fetchText(urlOf(coachId, "manifest.json"))
        val parsed = fresh?.let { VoicePackManifest.parse(it, coachId, version) }
        if (parsed != null) {
            store.write(manifestName(coachId), fresh.encodeToByteArray())
            manifest = parsed
        } else if (fresh != null) {
            // A rede respondeu com algo inválido: não confiar no cache antigo também.
            manifest = null
            return
        }
        val active = manifest ?: return
        downloadBase(active)
    }

    /** Pré-baixa só o pacote `base`; as falas sob demanda esperam o primeiro pedido ([ensure]). */
    private suspend fun downloadBase(pack: VoicePackManifest) {
        var base = 0
        for ((hash, entry) in pack.entries) {
            if (!entry.isBase) continue
            base++
            download(pack, hash, entry)
        }
        logInfo("Pacote de voz ${pack.coachId}: $base falas base de ${pack.entries.size}")
    }

    /** Baixa o MP3 (e o alinhamento) de uma fala se faltarem em disco. true = o MP3 está em disco. */
    private suspend fun download(pack: VoicePackManifest, hash: String, entry: VoiceEntry): Boolean = mutex.withLock {
        val mp3 = lineName(pack.coachId, pack.voiceVersion, hash)
        if (store.pathOf(mp3) == null) {
            val bytes = source.fetchBytes(urlOf(pack.coachId, "$hash.mp3"))
            if (bytes == null || bytes.isEmpty()) return@withLock false
            store.write(mp3, bytes)
        }
        val align = entry.alignment
        if (align != null && store.pathOf(alignName(pack, align)) == null) {
            source.fetchBytes(urlOf(pack.coachId, align))?.takeIf { it.isNotEmpty() }?.let { store.write(alignName(pack, align), it) }
        }
        true
    }

    /**
     * Garante a fala [text] em disco, baixando-a se ela está no manifest mas ainda não veio (sob demanda).
     * Quem chama limita a espera; sem rede, devolve null e a fala fica só em texto.
     */
    suspend fun ensure(text: String): AudioRef? {
        lookup(text)?.let { return it }
        val pack = manifest ?: return null
        val hash = voiceLineHash(pack.coachId, pack.voiceVersion, text)
        val entry = pack.entries[hash] ?: return null
        if (!download(pack, hash, entry)) return null
        return lookup(text)
    }

    /** true se [text] está no manifest do coach atual (ainda que o MP3 não esteja em disco). */
    fun hasPending(text: String): Boolean {
        val pack = manifest ?: return false
        return voiceLineHash(pack.coachId, pack.voiceVersion, text) in pack.entries
    }

    /** MP3 da fala [text] (já limpa por `cleanForSpeech`) do coach selecionado, se estiver em disco. */
    // TODO(#612): buscar a fala por id do catálogo (VoiceLine) em vez do hash do texto, depois que o PR #615 (CatalogWriter/VoiceLine) for mesclado.
    fun lookup(text: String): AudioRef? {
        val pack = manifest ?: return null
        val hash = voiceLineHash(pack.coachId, pack.voiceVersion, text)
        val entry = pack.entries[hash] ?: return null
        val path = store.pathOf(lineName(pack.coachId, pack.voiceVersion, hash)) ?: return null
        val alignment = entry.alignment
            ?.let { store.read(alignName(pack, it)) }
            ?.let { VoiceAlignment.parse(it.decodeToString()) }
        return AudioRef(path, entry.durationMs, alignment)
    }

    /** O MP3 de [text] não tocou: apaga do cache para ser baixado de novo na próxima preparação. */
    fun discard(text: String) {
        val pack = manifest ?: return
        val hash = voiceLineHash(pack.coachId, pack.voiceVersion, text)
        store.delete(lineName(pack.coachId, pack.voiceVersion, hash))
        pack.entries[hash]?.alignment?.let { store.delete(alignName(pack, it)) }
    }

    private fun urlOf(coachId: String, file: String) =
        "${config.baseUrl.trimEnd('/')}/$coachId/${config.voiceVersion}/$file"

    private fun alignName(pack: VoicePackManifest, file: String) = "${pack.coachId}/${pack.voiceVersion}/$file"
    private fun manifestName(coachId: String) = "$coachId/${config.voiceVersion}/manifest.json"
    private fun lineName(coachId: String, version: Int, hash: String) = "$coachId/$version/$hash.mp3"
}
