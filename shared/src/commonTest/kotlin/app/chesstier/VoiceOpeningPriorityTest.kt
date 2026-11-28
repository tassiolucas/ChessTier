package app.chesstier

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
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #663: com cache frio e rede lenta, SAUDA, MAPA, MEMORIA e NOME baixam primeiro, uma a uma; só depois o lote base. */
class VoiceOpeningPriorityTest {
    private val opening = listOf("SAUDA.oi.1", "MAPA.volta.1", "MEMORIA.novo.1", "NOME.chama.1")
    private val bulk = (1..40).map { "ERRO.captura.$it" }
    private val texts = (opening + bulk).associateWith { "fala $it" }

    private fun manifest(): String {
        val lines = (bulk + opening).joinToString(",") { id -> // o lote base vem antes no JSON de propósito
            val pack = if (id.startsWith("MEMORIA") || id.startsWith("NOME")) "sob-demanda" else "base"
            """"${voiceLineHash("sarah", 1, texts.getValue(id))}":{"id":"$id","pack":"$pack","durationMs":1000,"bytes":3}"""
        }
        return """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{$lines}}"""
    }

    private class SlowNet(val manifest: String, val latency: Long) : VoicePackSource {
        val order = mutableListOf<String>()
        var inFlight = 0
        var maxInFlightWhileOpening = 0
        var openingLeft = 4
        override suspend fun fetchText(url: String): String? { delay(latency); return manifest }
        override suspend fun fetchBytes(url: String): ByteArray? {
            order += url.substringAfterLast('/')
            inFlight++
            if (openingLeft > 0) maxInFlightWhileOpening = maxOf(maxInFlightWhileOpening, inFlight)
            delay(latency)
            inFlight--
            if (openingLeft > 0) openingLeft--
            return byteArrayOf(1, 2, 3)
        }
    }

    private class MemStore : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = bytes.also { files[name] = it }.let { "/m/$name" }
        override fun pathOf(name: String) = if (name in files) "/m/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private object Silent : SpeechEngine {
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
    }

    private class Player : AudioPlayer {
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) = onFinished(true)
        override fun stop() {}
    }

    @Test
    fun openingLinesComeFirstOneByOneEvenWhenOnDemand() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val net = SlowNet(manifest(), latency = 300)
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), net, MemStore(), scope)
        repo.select("sarah")
        advanceUntilIdle()
        val hashes = opening.map { voiceLineHash("sarah", 1, texts.getValue(it)) + ".mp3" }
        assertEquals(hashes.toSet(), net.order.take(4).toSet(), "opening first: ${net.order.take(6)}")
        assertEquals(1, net.maxInFlightWhileOpening, "one by one while the opening downloads")
        assertEquals(44, net.order.size, "the base batch still comes afterwards")
    }

    @Test
    fun theBeforeMatchSessionCountsNoSilentLineOnASlowNetwork() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val net = SlowNet(manifest(), latency = 300)
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), net, MemStore(), scope)
        val engine = PackSpeechEngine(Silent, repo, Player(), scope)
        val log = mutableListOf<String>()
        val queue = SpeechQueue(engine, scope, coverage = VoiceCoverage { log += it })

        repo.select("sarah") // instalou e foi direto para a partida
        runCurrent()
        for (id in opening) { queue.speak(texts.getValue(id), listOf(id), "sarah") {}; runCurrent(); queue.awaitIdle() }
        queue.endSession("antes da partida")
        advanceUntilIdle()
        val summary = log.singleOrNull { it.contains("cobertura da sessão (antes da partida)") } ?: error(log.toString())
        assertTrue(summary.contains("sarah 4/4 balões com áudio (100%)"), summary)
    }
}
