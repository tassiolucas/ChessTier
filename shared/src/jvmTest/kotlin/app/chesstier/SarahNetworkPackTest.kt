package app.chesstier

import app.chesstier.assets.KtorAssetSource
import app.chesstier.speech.SpeechCue
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.pack.AudioPlayer
import app.chesstier.speech.pack.AudioRef
import app.chesstier.speech.pack.KtorVoicePackSource
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackManifest
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** O endereço padrão do build é o do pacote publicado, sem `-P` (o mesmo host do `KtorAssetSource.MANIFEST_URL`). */
class VoiceBaseUrlDefaultTest {
    @Test
    fun theBuildDefaultIsTheSameHostAsTheAssetManifest() {
        val host = KtorAssetSource.MANIFEST_URL.substringBefore("/assets.json")
        val gradle = File("../composeApp/build.gradle.kts").readText()
        val line = gradle.lines().single { it.contains("val voiceBaseUrl =") }
        assertTrue(line.contains("?: \"$host\""), "o padrão de voiceBaseUrl deve ser $host: $line")
    }
}

/**
 * Integração com a rede, fora do CI: baixa o manifest REAL da Sarah do R2 e 3 falas (MP3 + alinhamento) e as toca no
 * motor de teste (`PackSpeechEngine` com um player falso). Só roda com `VOICE_NETWORK_TEST=1`:
 * `VOICE_NETWORK_TEST=1 ./gradlew :shared:jvmTest --tests '*SarahNetworkPackTest*'`.
 */
class SarahNetworkPackTest {
    private val enabled = System.getenv("VOICE_NETWORK_TEST") == "1"

    // O mesmo host do app: o padrão de BuildConfig.VOICE_BASE_URL (testado acima).
    private val baseUrl = KtorAssetSource.MANIFEST_URL.substringBefore("/assets.json")

    @Test
    fun manifestAndThreeLinesDownloadAndPlayInTheTestEngine() = runBlocking {
        assumeTrue(enabled, "defina VOICE_NETWORK_TEST=1 para rodar com rede")
        val http = HttpClient()
        try {
            val net = KtorVoicePackSource(http)
            val manifestUrl = "$baseUrl/sarah/1/manifest.json"
            val raw = assertNotNull(net.fetchText(manifestUrl), "manifest não baixou de $manifestUrl")
            val manifest = assertNotNull(VoicePackManifest.parse(raw, "sarah", 1))
            assertTrue(manifest.entries.size > 300, "manifest pequeno: ${manifest.entries.size}")
            val textByHash = Json.parseToJsonElement(raw).jsonObject["lines"]!!.jsonObject
                .mapValues { it.value.jsonObject.getValue("text").jsonPrimitive.content }

            // Só estas 3 falas base saem para a rede; o resto do prefetch recebe null (sem baixar o pacote todo).
            val chosen = manifest.entries.entries.filter { it.value.isBase && it.value.alignment != null }.take(3)
            assertEquals(3, chosen.size)
            val allowed = chosen.flatMap { listOf("${it.key}.mp3", it.value.alignment!!) }.toSet()
            val downloaded = mutableListOf<String>()
            val limited = object : VoicePackSource {
                override suspend fun fetchText(url: String) = net.fetchText(url).also { if (!url.endsWith("manifest.json")) downloaded += url }
                override suspend fun fetchBytes(url: String): ByteArray? {
                    if (url.substringAfterLast('/') !in allowed) return null
                    return net.fetchBytes(url).also { downloaded += url }
                }
            }
            val disk = mutableMapOf<String, ByteArray>()
            val store = object : VoicePackStore {
                override fun read(name: String) = disk[name]
                override fun write(name: String, bytes: ByteArray): String? = bytes.also { disk[name] = it }.let { "/mem/$name" }
                override fun pathOf(name: String) = if (name in disk) "/mem/$name" else null
                override fun delete(name: String) {
                    disk.remove(name)
                }
            }
            val repo = VoicePackRepository(VoicePackConfig(baseUrl, 1, setOf("sarah")), limited, store, CoroutineScope(Dispatchers.Unconfined))
            repo.select("sarah")
            repo.prepare("sarah")

            val played = mutableListOf<AudioRef>()
            val mp3Heads = mutableListOf<ByteArray>()
            val cues = mutableListOf<SpeechCue?>()
            val player = object : AudioPlayer {
                override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) {
                    played += ref
                    mp3Heads += disk.getValue(ref.path.removePrefix("/mem/")).copyOf(3)
                    onFinished(true)
                }

                override fun stop() {}
            }
            val noTts = object : SpeechEngine {
                override val available = false
                override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = error("a Sarah nunca cai no TTS")
                override fun stop() {}
            }
            val engine = PackSpeechEngine(noTts, repo, player, CoroutineScope(Dispatchers.Unconfined))
            engine.setCueListener { cues += it }
            var done = 0
            for ((hash, _) in chosen) engine.speak(textByHash.getValue(hash), VoiceSpec()) { done++ }

            assertEquals(3, done)
            assertEquals(3, played.size)
            for ((i, head) in mp3Heads.withIndex()) {
                val id3 = head.decodeToString(0, 3) == "ID3"
                val frame = (head[0].toInt() and 0xFF) == 0xFF && (head[1].toInt() and 0xE0) == 0xE0
                assertTrue(id3 || frame, "fala $i não é MP3")
            }
            assertTrue(played.all { it.alignment != null && it.durationMs > 0 })
            assertEquals(3, cues.count { it != null })
            assertEquals(allowed, downloaded.map { it.substringAfterLast('/') }.toSet())
        } finally {
            http.close()
        }
    }
}
