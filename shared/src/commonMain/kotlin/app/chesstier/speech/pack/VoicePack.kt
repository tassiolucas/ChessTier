package app.chesstier.speech.pack

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Onde o pacote de voz mora. [baseUrl] vazio = sem pacote (só TTS da plataforma).
 * Arquivos: `<baseUrl>/<coachId>/<voiceVersion>/manifest.json` e `.../<hash>.mp3`.
 */
data class VoicePackConfig(
    val baseUrl: String = "",
    val voiceVersion: Int = 1,
    /** Coaches que nunca usam o TTS da plataforma: sem áudio (ou sem rede), a fala fica só em texto. */
    val ttsFreeCoaches: Set<String> = emptySet(),
    /** Downloads simultâneos do prefetch/sob demanda. */
    val maxParallelDownloads: Int = 4,
) {
    val enabled: Boolean get() = baseUrl.isNotBlank()
}

/** Áudio pronto para tocar: caminho de um arquivo local e, se houver, o alinhamento palavra a palavra. */
data class AudioRef(val path: String, val durationMs: Long = 0, val alignment: VoiceAlignment? = null)

/** Uma entrada do pacote pronta para tocar: o [id] do catálogo (vazio em manifest antigo), o [hash] do MP3 e o [audio]. */
class ResolvedClip(val id: String, val hash: String, val audio: AudioRef)

/** Rede (porta): devolve null em qualquer falha. */
interface VoicePackSource {
    suspend fun fetchText(url: String): String?
    suspend fun fetchBytes(url: String): ByteArray?
}

/** Cache em disco (porta). `name` é um nome relativo simples, ex. `phael/1/manifest.json`. */
interface VoicePackStore {
    fun read(name: String): ByteArray?

    /** Grava e devolve o caminho absoluto, ou null se falhar. */
    fun write(name: String, bytes: ByteArray): String?

    /** Caminho absoluto se o arquivo existe. */
    fun pathOf(name: String): String?
    fun delete(name: String)
}

/** Toca um arquivo de áudio local. */
interface AudioPlayer {
    /** [onFinished] recebe true se tocou até o fim, false se falhou (arquivo ruim). Pode vir de outra thread. */
    fun play(ref: AudioRef, onFinished: (Boolean) -> Unit)
    fun stop()

    /** Volume da voz, de 0 a 1, para as próximas falas (e a atual, se o player suportar). */
    fun setVolume(volume: Float) {}
}

/** Chave do MP3 de uma fala: sha256 hex de `"$coachId|$voiceVersion|$text"`, com [text] já passado por `cleanForSpeech`. */
fun voiceLineHash(coachId: String, voiceVersion: Int, text: String): String =
    sha256Hex("$coachId|$voiceVersion|$text".encodeToByteArray())

@Serializable
internal class ManifestLine(
    val durationMs: Long = 0,
    /** Id do catálogo (ex.: `ALERTA.mate1.1`); só informativo. */
    val id: String = "",
    /** `base` (pré-baixado) ou `sob-demanda`. Manifest antigo, sem o campo, é todo base. */
    val pack: String = PACK_BASE,
    /** Nome do JSON de alinhamento, ao lado do MP3. */
    val alignment: String? = null,
    /** Tamanho do MP3 em bytes; 0 (manifest antigo) = sem conferência. */
    val bytes: Long = 0,
)

@Serializable
internal class ManifestDto(
    val schema: Int = 0,
    val coachId: String = "",
    val voiceVersion: Int = 0,
    val lines: Map<String, ManifestLine> = emptyMap(),
)

const val PACK_BASE = "base"

/** Uma fala do manifest. [alignment] é o nome do JSON de alinhamento, já validado como nome simples. */
class VoiceEntry(val id: String, val pack: String, val durationMs: Long, val alignment: String?, val bytes: Long = 0) {
    val isBase: Boolean get() = pack == PACK_BASE
}

/** Manifest validado: só existe se o schema, o coach e a versão batem. */
class VoicePackManifest internal constructor(
    val coachId: String,
    val voiceVersion: Int,
    val entries: Map<String, VoiceEntry>,
) {
    /** hash -> duração em ms. */
    val lines: Map<String, Long> get() = entries.mapValues { it.value.durationMs }

    /** id do catálogo (`TATICA.garfo.2`) -> hash do MP3 (#612). Id vazio fica de fora; id repetido vale o primeiro. */
    val hashById: Map<String, String> by lazy(LazyThreadSafetyMode.NONE) {
        val out = LinkedHashMap<String, String>()
        for ((hash, entry) in entries) if (entry.id.isNotBlank()) out.getOrPut(entry.id) { hash }
        out
    }

    companion object {
        const val SCHEMA = 1
        private val json = Json { ignoreUnknownKeys = true }
        private val SAFE_NAME = Regex("""[A-Za-z0-9._-]+\.json""")

        /** Fronteira: JSON inválido, schema desconhecido, coach ou versão diferentes = null. */
        fun parse(text: String, coachId: String, voiceVersion: Int): VoicePackManifest? {
            val dto = runCatching { json.decodeFromString<ManifestDto>(text) }.getOrNull() ?: return null
            if (dto.schema != SCHEMA || dto.coachId != coachId || dto.voiceVersion != voiceVersion) return null
            val entries = dto.lines.mapValues { (_, l) ->
                VoiceEntry(l.id, l.pack, l.durationMs, l.alignment?.takeIf { SAFE_NAME.matches(it) }, l.bytes)
            }
            return VoicePackManifest(coachId, voiceVersion, entries)
        }
    }
}
