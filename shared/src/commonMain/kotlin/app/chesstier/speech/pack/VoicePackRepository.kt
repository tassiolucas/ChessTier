package app.chesstier.speech.pack

import app.chesstier.platform.logInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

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
    private var job: Job? = null

    /** true se há pacote carregado para [coachId]; é a regra de renderizar as falas "para voz". */
    fun isActive(coachId: String): Boolean {
        val current = manifest ?: return false
        return current.coachId == coachId && current.lines.isNotEmpty()
    }

    /** true se algum pacote está carregado (o motor de pacote pode falar mesmo sem TTS). */
    val hasPack: Boolean get() = manifest?.lines?.isNotEmpty() == true

    /** Escolhe o coach atual e prepara o pacote dele em segundo plano. */
    fun select(coachId: String) {
        job?.cancel()
        if (manifest?.coachId != coachId) manifest = null
        if (!config.enabled) return
        job = scope.launch { prepare(coachId) }
    }

    /** Baixa/valida o manifest e os MP3 de [coachId]. Idempotente: o que já está em disco não é baixado de novo. */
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
        downloadMissing(active)
    }

    private suspend fun downloadMissing(pack: VoicePackManifest) {
        for (hash in pack.lines.keys) {
            val name = lineName(pack.coachId, pack.voiceVersion, hash)
            if (store.pathOf(name) != null) continue
            val bytes = source.fetchBytes(urlOf(pack.coachId, "$hash.mp3")) ?: continue
            if (bytes.isNotEmpty()) store.write(name, bytes)
        }
        logInfo("Pacote de voz ${pack.coachId}: ${pack.lines.size} falas")
    }

    /** MP3 da fala [text] (já limpa por `cleanForSpeech`) do coach selecionado, se estiver em disco. */
    fun lookup(text: String): AudioRef? {
        val pack = manifest ?: return null
        val hash = voiceLineHash(pack.coachId, pack.voiceVersion, text)
        val duration = pack.lines[hash] ?: return null
        val path = store.pathOf(lineName(pack.coachId, pack.voiceVersion, hash)) ?: return null
        return AudioRef(path, duration)
    }

    /** O MP3 de [text] não tocou: apaga do cache para ser baixado de novo na próxima preparação. */
    fun discard(text: String) {
        val pack = manifest ?: return
        val hash = voiceLineHash(pack.coachId, pack.voiceVersion, text)
        store.delete(lineName(pack.coachId, pack.voiceVersion, hash))
    }

    private fun urlOf(coachId: String, file: String) =
        "${config.baseUrl.trimEnd('/')}/$coachId/${config.voiceVersion}/$file"

    private fun manifestName(coachId: String) = "$coachId/${config.voiceVersion}/manifest.json"
    private fun lineName(coachId: String, version: Int, hash: String) = "$coachId/$version/$hash.mp3"
}
