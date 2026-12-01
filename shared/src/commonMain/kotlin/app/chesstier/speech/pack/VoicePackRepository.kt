package app.chesstier.speech.pack

import app.chesstier.speech.AudioState
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/**
 * Pacote de voz do coach atual: manifest validado + MP3 em cache local.
 *
 * - [select] prepara o pacote em segundo plano: usa o manifest em cache na hora (funciona offline),
 *   tenta atualizá-lo pela rede e baixa os MP3 que faltam.
 * - [lookup] nunca toca a rede nem bloqueia: só responde com o que já está em disco.
 * - Qualquer falha (rede, JSON ruim, schema desconhecido) deixa o coach sem pacote: quem fala é o TTS. Toda falha
 *   vai para o log `ChessTier/Voice` (sem dados sensíveis); o prefetch registra início e fim com a contagem baixada.
 * - Os MP3 baixam em paralelo (até [VoicePackConfig.maxParallelDownloads]); cada arquivo é gravado de forma atômica
 *   pelo [VoicePackStore] (temporário + rename) e conferido contra o tamanho do manifest.
 */
class VoicePackRepository(
    private val config: VoicePackConfig,
    private val source: VoicePackSource,
    private val store: VoicePackStore,
    private val scope: CoroutineScope,
    /** AC-REL-11: false = só Wi-Fi e o aparelho está em dados móveis; os MP3 não baixam e a fala fica só em texto. O manifest (texto) segue. */
    private val heavyAllowed: () -> Boolean = { true },
) {
    private val _heldForWifi = MutableStateFlow(false)

    /** true quando um MP3 deixou de baixar por causa da regra "só Wi-Fi" (AC-REL-11): a UI pode avisar. */
    val heldForWifi: kotlinx.coroutines.flow.StateFlow<Boolean> = _heldForWifi

    // Um manifest por coach: a Sarah fala com o pacote dela mesmo quando o coach ativo é outro (#643).
    private val manifestsFlow = MutableStateFlow<Map<String, VoicePackManifest>>(emptyMap())
    private val manifests: Map<String, VoicePackManifest> get() = manifestsFlow.value

    // Coaches cujo manifest ainda está sendo carregado (cache + rede): a fala deles espera um pouco em vez de ir muda (#650).
    private val loading = MutableStateFlow<Map<String, Int>>(emptyMap())

    @Volatile
    private var selected: String? = null
    private var job: Job? = null
    private val extraJobs = mutableMapOf<String, Job>()
    private val limit = Semaphore(config.maxParallelDownloads.coerceAtLeast(1))

    // Prioridade dos downloads (#665): 0 = a fala que vai tocar agora, 1 = as do contexto (começo da partida, revisão), 2 = o lote `base`.
    // Cada nível só segue quando nenhum nível mais urgente tem download esperando; quem cede não segura permissão nem lock.
    private val waiting = MutableStateFlow(List(PRIORITIES) { 0 })

    private fun blocked(priority: Int, counts: List<Int> = waiting.value) = (0 until priority).any { counts[it] > 0 }

    // Um lock por fala: o prefetch e o pedido sob demanda ([ensure]) nunca baixam o mesmo MP3 ao mesmo tempo.
    private val guard = Mutex()
    private val locks = mutableMapOf<String, Mutex>()

    /** true se há pacote carregado para [coachId]; é a regra de renderizar as falas "para voz". */
    fun isActive(coachId: String): Boolean = manifests[coachId]?.lines?.isNotEmpty() == true

    /** true se a voz [owner] (nulo = o coach escolhido) tem pacote carregado: o TTS não deveria falar por ela. */
    fun hasPackFor(owner: String?): Boolean = packFor(owner)?.lines?.isNotEmpty() == true

    /** true se algum pacote está carregado (o motor de pacote pode falar mesmo sem TTS). */
    val hasPack: Boolean get() = manifests.values.any { it.lines.isNotEmpty() }

    /** true enquanto algum manifest ainda está carregando (cache + rede). */
    val loadingPack: Boolean get() = loading.value.isNotEmpty()

    /** true se o coach escolhido nunca usa o TTS do sistema: sem áudio, a fala fica só em texto. */
    val ttsFree: Boolean get() = isTtsFree(selected)

    /** true se [coachId] (a voz que fala; nulo = o coach escolhido) nunca usa o TTS do sistema, qualquer que seja o coach ativo. */
    fun isTtsFree(coachId: String?): Boolean = (coachId ?: selected)?.let { it in config.ttsFreeCoaches } == true

    /** Escolhe o coach atual e prepara o pacote dele em segundo plano (os coaches sem TTS também, para falarem em qualquer tela). */
    fun select(coachId: String) {
        job?.cancel()
        selected = coachId
        if (!config.enabled) return
        job = launchPrepare(coachId)
        config.ttsFreeCoaches.filter { it != coachId }.forEach(::prefetch)
    }

    /** Prepara em segundo plano o pacote de [coachId] (a voz de uma lição, por exemplo), sem mexer no coach escolhido. */
    fun prefetch(coachId: String) {
        if (!config.enabled || coachId == selected) return
        if (extraJobs[coachId]?.isActive == true) return
        extraJobs[coachId] = launchPrepare(coachId)
    }

    /** Refaz o prefetch do pacote base do coach escolhido (ao entrar no andar ou na partida): só baixa o que falta. */
    fun prefetch() {
        val coach = selected ?: return
        if (!config.enabled) return
        config.ttsFreeCoaches.forEach(::prefetch)
        if (job?.isActive == true) return
        job = launchPrepare(coach)
    }

    /** Baixa/valida o manifest e os MP3 base de [coachId]. Idempotente: o que já está em disco não é baixado de novo. */
    suspend fun prepare(coachId: String) {
        if (!config.enabled) return
        loadManifest(coachId)?.let { downloadBase(it) }
    }

    /** Prepara [coachId] em segundo plano, já marcado como carregando (antes de a corrotina começar) até acabar ou ser cancelado. */
    private fun launchPrepare(coachId: String): Job {
        loading.update { it + (coachId to (it[coachId] ?: 0) + 1) }
        return scope.launch(start = CoroutineStart.ATOMIC) {
            try {
                prepare(coachId)
            } finally {
                loading.update { m -> (m[coachId] ?: 1).let { n -> if (n <= 1) m - coachId else m + (coachId to n - 1) } }
            }
        }
    }

    /** Lê o manifest do cache, tenta atualizá-lo pela rede e o devolve (null = coach sem pacote). */
    private suspend fun loadManifest(coachId: String): VoicePackManifest? {
        val version = config.versionOf(coachId)
        val cached = store.read(manifestName(coachId))?.decodeToString()
            ?.let { VoicePackManifest.parse(it, coachId, version) }
        if (cached != null) setManifest(coachId, cached)
        val fresh = source.fetchText(urlOf(coachId, "manifest.json"))
        val parsed = fresh?.let { VoicePackManifest.parse(it, coachId, version) }
        if (parsed != null) {
            store.write(manifestName(coachId), fresh.encodeToByteArray())
            setManifest(coachId, parsed)
        } else if (fresh != null) {
            // A rede respondeu com algo inválido: não confiar no cache antigo também.
            logError("manifest de $coachId/$version inválido (JSON, schema, coach ou versão); coach fica sem pacote", tag = VOICE_TAG)
            setManifest(coachId, null)
            return null
        } else {
            logInfo("manifest de $coachId/$version indisponível na rede; ${if (cached != null) "usando o cache" else "sem cache, coach sem pacote"}", VOICE_TAG)
        }
        return manifests[coachId]
    }

    private fun setManifest(coachId: String, value: VoicePackManifest?) {
        // Atômico: o manifest do coach escolhido e o da Sarah carregam em paralelo, e ler-e-gravar o mapa perdia um deles (#768).
        manifestsFlow.update { m -> if (value == null) m - coachId else m + (coachId to value) }
    }

    /** O pacote que fala: o de [owner] (a voz dona da fala) ou, sem dono, o do coach escolhido. */
    private fun packFor(owner: String?): VoicePackManifest? {
        val who = owner ?: selected ?: return if (owner == null) manifests.values.singleOrNull() else null
        return manifests[who]
    }

    /** As falas do começo (boas-vindas, abertura, lição) baixam primeiro: a primeira fala da partida tem voz (#650). */
    private fun startPriority(id: String): Int = if (id.substringBefore('.') in START_INTENTS) 0 else 1

    /** Espera (quem chama limita o tempo) o manifest de [owner] carregar; volta já se ele está carregado ou não vai carregar. */
    suspend fun awaitPack(owner: String?) {
        val who = owner ?: selected ?: return
        manifestsFlow.combine(loading) { loaded, busy -> who in loaded || who !in busy.keys }.first { it }
    }

    /** O estado do áudio da fala: em disco; a caminho (no manifest sem arquivo, ou manifest ainda carregando); ou sem áudio. */
    fun audioState(ids: List<String>, text: String, owner: String? = null): AudioState = when {
        lookupClips(ids, text, owner) != null -> AudioState.READY
        packFor(owner) == null -> if ((owner ?: selected) in loading.value.keys) AudioState.PENDING else AudioState.NONE
        hasPendingClips(ids, text, owner) -> AudioState.PENDING
        else -> AudioState.NONE
    }

    /** Baixa em segundo plano as falas ([ids] e texto) de [owner], as que faltam em disco: a próxima fala enquanto a atual toca. */
    fun preload(lines: List<Pair<List<String>, String>>, owner: String? = null) {
        if (!config.enabled) return
        scope.launch {
            awaitPack(owner)
            for ((ids, text) in lines) runCatching { ensureClips(ids, text, owner, PRIO_CONTEXT) }
        }
    }

    /**
     * Baixa primeiro as falas do começo de [owner]: chamado ao entrar na partida ou na lição, todas na prioridade 1, antes do lote
     * base. Primeiro as de abertura, partida e bordão ([START_INTENTS], [MATCH_INTENTS]); depois as da revisão ([REVIEW_INTENTS],
     * sob demanda) — a revisão fica a uma partida de distância, mas é a que o gate de 27/11 achou muda.
     */
    fun warmUp(owner: String? = null) {
        if (!config.enabled) return
        scope.launch {
            awaitPack(owner)
            val pack = packFor(owner) ?: return@launch
            for (group in listOf(START_INTENTS + MATCH_INTENTS, REVIEW_INTENTS)) {
                pack.entries.filter { it.value.id.substringBefore('.') in group }
                    .map { (hash, entry) -> async { download(pack, hash, entry, priority = PRIO_CONTEXT) } }.awaitAll()
            }
        }
    }

    /** Os ids do catálogo da fala [text] de [owner], achados pelo hash do texto no manifest (vazio se o texto não está no pacote). */
    fun idsOf(text: String, owner: String? = null): List<String> {
        val pack = packFor(owner) ?: return emptyList()
        val entry = pack.entries[voiceLineHash(pack.coachId, pack.voiceVersion, text)] ?: return emptyList()
        return listOf(entry.id).filter { it.isNotBlank() }
    }

    /** Baixa as falas de [owner] cujo id começa por uma das [families] (as sob demanda de um contexto), as que faltam em disco. */
    fun preloadFamilies(owner: String?, families: Set<String>) {
        if (!config.enabled) return
        scope.launch {
            awaitPack(owner)
            val pack = packFor(owner) ?: return@launch
            pack.entries.filter { it.value.id.substringBefore('.') in families }
                .forEach { (hash, entry) -> launch { download(pack, hash, entry, priority = PRIO_CONTEXT) } }
        }
    }

    /**
     * Cache frio (#663): primeiro as falas de abertura ([OPENING_FAMILIES]: SAUDA, MAPA, MEMORIA, NOME; poucos KB, mesmo as sob
     * demanda), uma a uma e nessa ordem, para a rede lenta não ser dividida com as ~440 do lote; só depois o pacote `base`, em
     * paralelo. As demais sob demanda esperam o primeiro pedido ([ensure]).
     */
    private suspend fun downloadBase(pack: VoicePackManifest) {
        val opening = pack.entries.entries.filter { it.value.id.substringBefore('.') in OPENING_FAMILIES }
            .sortedBy { OPENING_FAMILIES.indexOf(it.value.id.substringBefore('.')) }.map { it.key to it.value }
        val openingHashes = opening.map { it.first }.toSet()
        val base = pack.entries.filter { it.value.isBase && it.key !in openingHashes }.entries
            .sortedBy { startPriority(it.value.id) }.map { it.key to it.value }
        logInfo("prefetch de ${pack.coachId}/${pack.voiceVersion}: início, ${opening.size} de abertura e ${base.size} falas base de ${pack.entries.size}", VOICE_TAG)
        val first = opening.map { (hash, entry) -> download(pack, hash, entry) }
        val results = first + coroutineScope {
            base.map { (hash, entry) -> async { download(pack, hash, entry) } }.awaitAll()
        }
        val downloaded = results.count { it == Download.FETCHED }
        val cached = results.count { it == Download.CACHED }
        val failed = results.count { it == Download.FAILED }
        logInfo(
            "prefetch de ${pack.coachId}/${pack.voiceVersion}: fim, baixadas=$downloaded já_em_disco=$cached falhas=$failed de ${results.size}",
            VOICE_TAG,
        )
    }

    private enum class Download { FETCHED, CACHED, FAILED, RETRY }

    /** Baixa o MP3 (e o alinhamento) de uma fala se faltarem em disco, respeitando o limite de downloads paralelos. */
    private suspend fun download(pack: VoicePackManifest, hash: String, entry: VoiceEntry, priority: Int = PRIO_BULK): Download {
        waiting.update { c -> c.mapIndexed { i, n -> if (i == priority) n + 1 else n } }
        try {
            return downloadNow(pack, hash, entry, priority)
        } finally {
            waiting.update { c -> c.mapIndexed { i, n -> if (i == priority) n - 1 else n } }
        }
    }

    /** Cede a vez (devolve a permissão e o lock com [Download.RETRY]) se um download mais urgente espera. */
    private suspend fun permit(priority: Int, block: suspend () -> Download): Download =
        limit.withPermit { if (blocked(priority)) Download.RETRY else block() }

    private suspend fun downloadNow(pack: VoicePackManifest, hash: String, entry: VoiceEntry, priority: Int): Download {
        while (true) {
            if (priority > PRIO_SPOKEN) waiting.first { !blocked(priority, it) }
            val result = downloadLocked(pack, hash, entry, priority)
            if (result != Download.RETRY) return result
        }
    }

    private suspend fun downloadLocked(pack: VoicePackManifest, hash: String, entry: VoiceEntry, priority: Int): Download {
        val lock = guard.withLock { locks.getOrPut(hash) { Mutex() } }
        return lock.withLock {
            val mp3 = lineName(pack.coachId, pack.voiceVersion, hash)
            val align = entry.alignment
            val needMp3 = store.pathOf(mp3) == null
            val needAlign = align != null && store.pathOf(alignName(pack, align)) == null
            if (!needMp3 && !needAlign) return@withLock Download.CACHED
            // Uma permissão só para o MP3 e o alinhamento da fala: com o lote inteiro na fila, pedir a segunda de novo deixava o
            // lock do hash preso (e quem espera a fala, parada) até o alinhamento chegar no fim da fila (#664).
            permit(priority) {
                if (!heavyAllowed()) {
                    _heldForWifi.value = true
                    return@permit Download.FAILED
                }
                _heldForWifi.value = false
                if (needMp3) {
                    val bytes = source.fetchBytes(urlOf(pack.coachId, "$hash.mp3"))
                    if (bytes == null || bytes.isEmpty()) return@permit Download.FAILED
                    if (entry.bytes > 0 && bytes.size.toLong() != entry.bytes) {
                        logError("MP3 ${hash.take(8)} de ${pack.coachId} com tamanho ${bytes.size}, esperado ${entry.bytes}; descartado", tag = VOICE_TAG)
                        return@permit Download.FAILED
                    }
                    if (store.write(mp3, bytes) == null) {
                        logError("não consegui gravar o MP3 ${hash.take(8)} de ${pack.coachId} no disco", tag = VOICE_TAG)
                        return@permit Download.FAILED
                    }
                }
                if (needAlign && align != null) {
                    source.fetchBytes(urlOf(pack.coachId, align))
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { store.write(alignName(pack, align), it) }
                }
                if (needMp3) Download.FETCHED else Download.CACHED
            }
        }
    }

    /**
     * Garante a fala [text] em disco, baixando-a se ela está no manifest mas ainda não veio (sob demanda).
     * Quem chama limita a espera; sem rede, devolve null e a fala fica só em texto.
     */
    suspend fun ensure(text: String, owner: String? = null): AudioRef? = ensureClips(emptyList(), text, owner)?.singleOrNull()?.audio

    /** Como [ensure], para a fala de [ids] (ou, sem id no manifest, do texto): devolve todas as entradas em disco, ou null. */
    suspend fun ensureClips(ids: List<String>, text: String, owner: String? = null, priority: Int = PRIO_SPOKEN): List<ResolvedClip>? {
        val pack = packFor(owner) ?: return null
        val hashes = hashesFor(pack, ids, text) ?: return null
        for (hash in hashes) if (download(pack, hash, pack.entries.getValue(hash), priority) == Download.FAILED) return null
        return resolve(pack, hashes)
    }

    /** true se [text] está no manifest do coach atual (ainda que o MP3 não esteja em disco). */
    fun hasPending(text: String, owner: String? = null): Boolean = hasPendingClips(emptyList(), text, owner)

    /** true se a fala de [ids] (ou o texto) está inteira no manifest do coach atual. */
    fun hasPendingClips(ids: List<String>, text: String, owner: String? = null): Boolean {
        val pack = packFor(owner) ?: return false
        return hashesFor(pack, ids, text) != null
    }

    /** MP3 da fala [text] (já limpa por `cleanForSpeech`) do coach selecionado, se estiver em disco. */
    fun lookup(text: String, owner: String? = null): AudioRef? = lookupClips(emptyList(), text, owner)?.singleOrNull()?.audio

    /**
     * As entradas da fala em disco, na ordem em que tocam. Procura pelos [ids] do catálogo (#612), que seguem valendo se o texto
     * mudou um pouco desde a geração do pacote; só se algum id não está no manifest cai para o hash do [text]. Tudo ou nada.
     */
    fun lookupClips(ids: List<String>, text: String, owner: String? = null): List<ResolvedClip>? {
        val pack = packFor(owner) ?: return null
        return resolve(pack, hashesFor(pack, ids, text) ?: return null)
    }

    /** Os hashes da fala: pelos [ids] se todos estão no manifest; senão pelo hash do [text]; null se nada casa. */
    private fun hashesFor(pack: VoicePackManifest, ids: List<String>, text: String): List<String>? {
        if (ids.isNotEmpty()) {
            val byId = ids.map { pack.hashById[it] }
            if (byId.all { it != null }) return byId.filterNotNull()
        }
        val hash = voiceLineHash(pack.coachId, pack.voiceVersion, text)
        return if (hash in pack.entries) listOf(hash) else null
    }

    private fun resolve(pack: VoicePackManifest, hashes: List<String>): List<ResolvedClip>? = hashes.map { hash ->
        val entry = pack.entries[hash] ?: return null
        val path = store.pathOf(lineName(pack.coachId, pack.voiceVersion, hash)) ?: return null
        val alignment = entry.alignment
            ?.let { store.read(alignName(pack, it)) }
            ?.let { VoiceAlignment.parse(it.decodeToString()) }
        ResolvedClip(entry.id, hash, AudioRef(path, entry.durationMs, alignment))
    }

    /** O MP3 de [text] não tocou: apaga do cache para ser baixado de novo na próxima preparação. */
    fun discard(text: String, owner: String? = null) = discardClips(emptyList(), text, owner)

    /** Como [discard], para todas as entradas da fala de [ids] (ou do texto). */
    fun discardClips(ids: List<String>, text: String, owner: String? = null) {
        val pack = packFor(owner) ?: return
        for (hash in hashesFor(pack, ids, text).orEmpty()) {
            store.delete(lineName(pack.coachId, pack.voiceVersion, hash))
            pack.entries[hash]?.alignment?.let { store.delete(alignName(pack, it)) }
        }
    }

    private fun urlOf(coachId: String, file: String) =
        "${config.baseUrl.trimEnd('/')}/$coachId/${config.versionOf(coachId)}/$file"

    private fun alignName(pack: VoicePackManifest, file: String) = "${pack.coachId}/${pack.voiceVersion}/$file"
    private fun manifestName(coachId: String) = "$coachId/${config.versionOf(coachId)}/manifest.json"
    private fun lineName(coachId: String, version: Int, hash: String) = "$coachId/$version/$hash.mp3"

    private companion object {
        const val PRIO_SPOKEN = 0
        const val PRIO_CONTEXT = 1
        const val PRIO_BULK = 2
        const val PRIORITIES = 3

        /** Intenções do catálogo da Sarah que abrem uma partida ou lição: boas-vindas, mapa, abertura, fase, lição, memória do aluno, nome e passos (prefixo do id). */
        /** As primeiras falas que a pessoa ouve, na ordem em que baixam. */
        val OPENING_FAMILIES = listOf("SAUDA", "MAPA", "MEMORIA", "NOME")
        val START_INTENTS = setOf("SAUDA", "MAPA", "ABERTURA", "FASE", "LICAO", "MEMORIA", "NOME", "PASSOS")

        /** A partida em si: as falas de início (PARTIDA) e o bordão do balão (BORDAO). */
        val MATCH_INTENTS = setOf("PARTIDA", "BORDAO")

        /** A revisão da partida: cena, porquê e lição (AC-REV-02); sob demanda no pacote. */
        val REVIEW_INTENTS = setOf("REV")
    }
}
