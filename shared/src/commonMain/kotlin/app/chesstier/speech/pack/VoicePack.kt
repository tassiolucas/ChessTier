package app.chesstier.speech.pack

import kotlin.concurrent.Volatile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Onde o pacote de voz mora. [baseUrl] vazio = sem pacote (as falas ficam só em texto).
 * Arquivos: `<baseUrl>/<coachId>/<voiceVersion>/manifest.json` e `.../<hash>.mp3`.
 */
data class VoicePackConfig(
    val baseUrl: String = "",
    val voiceVersion: Int = 1,
    /** Coaches com voz gravada própria: o pacote deles é baixado sempre (fala em qualquer tela). Sem clipe ou sem rede, a fala fica só em texto. */
    val packCoaches: Set<String> = emptySet(),
    /** Downloads simultâneos do prefetch/sob demanda. */
    val maxParallelDownloads: Int = 4,
    /** Versão do pacote por coach, quando difere de [voiceVersion] (a Sarah está em [SARAH_VOICE_VERSION]: tratamento B, #652). */
    val voiceVersions: Map<String, Int> = emptyMap(),
) {
    val enabled: Boolean get() = baseUrl.isNotBlank()

    fun versionOf(coachId: String): Int = voiceVersions[coachId] ?: voiceVersion
}

/**
 * Versão do pacote de voz da Sarah (`sarah/<versão>` na R2). A 2 é o mesmo áudio da 1 com o tratamento de som B (AC-VOZ-09, #652);
 * trocar o tratamento muda os hashes (o hash leva a versão), então é sempre uma versão nova. `voiceSeedVersion` do
 * `composeApp/build.gradle.kts` (pacote inicial no APK) tem de ser igual: `SarahVoiceVersionTest` confere.
 */
const val SARAH_VOICE_VERSION = 2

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

/**
 * Arquivos que já vêm dentro do app (assets do APK): o pacote inicial de voz. Os nomes são os do cache (`sarah/1/<hash>.mp3`,
 * `sarah/1/manifest.json`), para o clipe do APK e o baixado serem o mesmo arquivo.
 */
interface VoicePackSeed {
    /** Nomes dos arquivos embutidos; consultado a cada pedido, então tem de ser barato (lista lida uma vez). */
    val names: Set<String>
    fun read(name: String): ByteArray?
}

/**
 * Cache em disco com o pacote inicial do APK por baixo: o que o disco não tem e o APK tem é copiado para o disco no primeiro
 * uso (o player toca arquivo) e segue como qualquer clipe baixado. As primeiras falas nunca dependem de rede.
 * Clipe apagado ([delete], porque não tocou) não volta do APK na mesma execução: não entra em laço com um MP3 ruim.
 */
class SeededVoicePackStore(private val disk: VoicePackStore, private val seed: VoicePackSeed) : VoicePackStore {
    @Volatile
    private var discarded: Set<String> = emptySet()

    private fun seeded(name: String) = name in seed.names && name !in discarded

    override fun read(name: String): ByteArray? = disk.read(name) ?: if (seeded(name)) seed.read(name) else null

    override fun write(name: String, bytes: ByteArray): String? {
        discarded = discarded - name
        return disk.write(name, bytes)
    }

    override fun pathOf(name: String): String? {
        disk.pathOf(name)?.let { return it }
        if (!seeded(name)) return null
        val bytes = seed.read(name) ?: return null
        return disk.write(name, bytes)
    }

    override fun delete(name: String) {
        disk.delete(name)
        discarded = discarded + name
    }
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
