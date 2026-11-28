package app.chesstier

import app.chesstier.speech.AudioState
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceCoverage
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.pack.AudioPlayer
import app.chesstier.speech.pack.AudioRef
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import app.chesstier.speech.pack.voiceLineHash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #650: a primeira fala da partida tem voz mesmo com o pacote ainda carregando, e as falas do começo baixam primeiro. */
class VoiceFirstLineTest {
    private val ids = listOf("SAUDA.1", "ABERTURA.1", "LICAO.1", "TATICA.garfo.1", "ERRO.1", "REV.1", "PLANO.1")
    private val texts = ids.associateWith { "fala $it" }

    private fun manifest(): String {
        val lines = ids.joinToString(",") { id ->
            val pack = if (id.startsWith("REV") || id.startsWith("PLANO")) "sob-demanda" else "base"
            """"${voiceLineHash("sarah", 1, texts.getValue(id))}":{"id":"$id","pack":"$pack","durationMs":1000,"bytes":3}"""
        }
        return """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{$lines}}"""
    }

    /** Rede lenta: o manifest e cada MP3 demoram [latency] ms virtuais; guarda a ordem dos downloads. */
    private class SlowNet(val manifest: String, val latency: Long) : VoicePackSource {
        val order = mutableListOf<String>()
        override suspend fun fetchText(url: String): String? { delay(latency); return manifest }
        override suspend fun fetchBytes(url: String): ByteArray? { order += url.substringAfterLast('/'); delay(latency); return byteArrayOf(1, 2, 3) }
    }

    private class MemStore : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = bytes.also { files[name] = it }.let { "/m/$name" }
        override fun pathOf(name: String) = if (name in files) "/m/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private class Player(val played: MutableList<String>, val now: () -> Long) : AudioPlayer {
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) { played += "${now()}:${ref.path}" }
        override fun stop() {}
    }

    private object Silent : SpeechEngine {
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
    }

    @Test
    fun theFirstLineOfTheMatchHasVoiceEvenWhileThePackIsStillLoading() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val net = SlowNet(manifest(), latency = 200)
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), net, MemStore(), scope)
        val played = mutableListOf<String>()
        val engine = PackSpeechEngine(Silent, repo, Player(played) { testScheduler.currentTime }, scope)
        val log = mutableListOf<String>()
        val queue = SpeechQueue(engine, scope, coverage = VoiceCoverage { log += it })
        val greeting = texts.getValue("SAUDA.1")

        repo.select("sarah") // abrir o app / a partida: o pacote começa a carregar
        runCurrent()
        assertEquals(AudioState.PENDING, engine.audioState(greeting, listOf("SAUDA.1"), "sarah"), "the manifest is still on its way")

        val shownAt = mutableListOf<Long>()
        queue.speak(greeting, listOf("SAUDA.1"), "sarah") { shownAt += testScheduler.currentTime }
        runCurrent()
        assertTrue(shownAt.isEmpty(), "the balloon waits for its audio")
        advanceUntilIdle()
        assertEquals(1, shownAt.size)
        assertTrue(shownAt.single() <= 1_200, "short wait: ${shownAt.single()} ms")
        assertEquals(1, played.size, "the greeting played with voice")
        assertTrue(played.single().startsWith("${shownAt.single()}:"), "voice and balloon start at the same instant: $played vs $shownAt")
        queue.endSession("partida"); advanceUntilIdle()
        assertTrue(log.any { it.contains("sarah 1/1 balões com áudio (100%)") }, log.toString())
    }

    @Test
    fun startLinesDownloadBeforeTheRest() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val net = SlowNet(manifest(), latency = 10)
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, maxParallelDownloads = 1), net, MemStore(), scope)
        repo.prepare("sarah")
        val start = ids.filter { it.substringBefore('.') in setOf("SAUDA", "ABERTURA", "LICAO") }.map { voiceLineHash("sarah", 1, texts.getValue(it)) + ".mp3" }
        assertEquals(start.toSet(), net.order.take(start.size).toSet(), "boas-vindas, abertura e lição primeiro: ${net.order}")
    }

    @Test
    fun preloadBringsTheNextOnDemandLineWhileTheCurrentOnePlays() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val net = SlowNet(manifest(), latency = 100)
        val store = MemStore()
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), net, store, scope)
        repo.prepare("sarah")
        val next = texts.getValue("REV.1")
        assertEquals(AudioState.PENDING, repo.audioState(listOf("REV.1"), next, "sarah"), "on-demand lines are not prefetched")
        repo.preload(listOf(listOf("REV.1") to next), "sarah")
        advanceTimeBy(150); runCurrent()
        assertEquals(AudioState.READY, repo.audioState(listOf("REV.1"), next, "sarah"), "it is ready by the time it is needed")
    }
}
