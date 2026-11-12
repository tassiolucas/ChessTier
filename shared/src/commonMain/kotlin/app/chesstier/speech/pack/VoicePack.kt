package app.chesstier.speech.pack

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Onde o pacote de voz mora. [baseUrl] vazio = sem pacote (só TTS da plataforma).
 * Arquivos: `<baseUrl>/<coachId>/<voiceVersion>/manifest.json` e `.../<hash>.mp3`.
 */
data class VoicePackConfig(val baseUrl: String = "", val voiceVersion: Int = 1) {
    val enabled: Boolean get() = baseUrl.isNotBlank()
}

/** Áudio pronto para tocar: caminho de um arquivo local. */
data class AudioRef(val path: String, val durationMs: Long = 0)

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
}

/** Chave do MP3 de uma fala: sha256 hex de `"$coachId|$voiceVersion|$text"`, com [text] já passado por `cleanForSpeech`. */
fun voiceLineHash(coachId: String, voiceVersion: Int, text: String): String =
    sha256Hex("$coachId|$voiceVersion|$text".encodeToByteArray())

@Serializable
internal class ManifestLine(val durationMs: Long = 0)

@Serializable
internal class ManifestDto(
    val schema: Int = 0,
    val coachId: String = "",
    val voiceVersion: Int = 0,
    val lines: Map<String, ManifestLine> = emptyMap(),
)

/** Manifest validado: só existe se o schema, o coach e a versão batem. */
class VoicePackManifest internal constructor(
    val coachId: String,
    val voiceVersion: Int,
    /** hash -> duração em ms. */
    val lines: Map<String, Long>,
) {
    companion object {
        const val SCHEMA = 1
        private val json = Json { ignoreUnknownKeys = true }

        /** Fronteira: JSON inválido, schema desconhecido, coach ou versão diferentes = null. */
        fun parse(text: String, coachId: String, voiceVersion: Int): VoicePackManifest? {
            val dto = runCatching { json.decodeFromString<ManifestDto>(text) }.getOrNull() ?: return null
            if (dto.schema != SCHEMA || dto.coachId != coachId || dto.voiceVersion != voiceVersion) return null
            return VoicePackManifest(coachId, voiceVersion, dto.lines.mapValues { it.value.durationMs })
        }
    }
}
