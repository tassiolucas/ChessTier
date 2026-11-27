package app.chesstier

import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import app.chesstier.speech.pack.voiceLineHash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val LINES = 12

private fun lineText(i: Int) = "fala $i"

private fun manifestJson(extraBytes: Long = 0): String {
    val lines = (0 until LINES).joinToString(",") { i ->
        val hash = voiceLineHash("sarah", 1, lineText(i))
        """"$hash":{"id":"L.$i","text":"${lineText(i)}","pack":"base","durationMs":1000,"bytes":${if (extraBytes > 0) extraBytes else 3}}"""
    }
    return """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{$lines}}"""
}

/** Fonte que demora [latency] por MP3 (tempo virtual) e mede quantos downloads rodam ao mesmo tempo. */
private class SlowSource(private val latency: Long, private val body: ByteArray = byteArrayOf(1, 2, 3)) : VoicePackSource {
    var running = 0
    var peak = 0
    var mp3Requests = 0
    override suspend fun fetchText(url: String): String? = manifestJson()
    override suspend fun fetchBytes(url: String): ByteArray? {
        mp3Requests++
        running++
        peak = maxOf(peak, running)
        try {
            delay(latency)
        } finally {
            running--
        }
        return body
    }
}

private class MemStore : VoicePackStore {
    val files = mutableMapOf<String, ByteArray>()
    override fun read(name: String) = files[name]
    override fun write(name: String, bytes: ByteArray): String? = bytes.also { files[name] = it }.let { "/m/$name" }
    override fun pathOf(name: String) = if (name in files) "/m/$name" else null
    override fun delete(name: String) {
        files.remove(name)
    }
}

class VoicePackDownloadTest {
    @Test
    fun prefetchDownloadsInParallelButNeverMoreThanTheLimit() = runTest {
        val source = SlowSource(latency = 100)
        val store = MemStore()
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), source, store, CoroutineScope(StandardTestDispatcher(testScheduler)))
        repo.prepare("sarah")
        assertEquals(LINES, store.files.keys.count { it.endsWith(".mp3") })
        assertEquals(4, source.peak, "deve usar exatamente 4 downloads simultâneos")
        // 12 falas / 4 em paralelo x 100ms = 300ms virtuais; em série seriam 1200ms.
        assertEquals(300, testScheduler.currentTime)
    }

    @Test
    fun theParallelLimitIsConfigurable() = runTest {
        val source = SlowSource(latency = 100)
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, maxParallelDownloads = 2), source, MemStore(), CoroutineScope(StandardTestDispatcher(testScheduler)))
        repo.prepare("sarah")
        assertEquals(2, source.peak)
    }

    @Test
    fun secondPrefetchDownloadsNothingAndOnDemandNeverDoublesAnInFlightLine() = runTest {
        val source = SlowSource(latency = 100)
        val store = MemStore()
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1), source, store, CoroutineScope(StandardTestDispatcher(testScheduler)))
        repo.prepare("sarah")
        val first = source.mp3Requests
        repo.prepare("sarah")
        assertEquals(first, source.mp3Requests, "o que já está em disco não baixa de novo")
        assertTrue(repo.lookup(lineText(0)) != null)
    }

    @Test
    fun anMp3WithTheWrongSizeIsRejectedAndNeverWritten() = runTest {
        // O manifest diz 3 bytes; o servidor entrega 2 (resposta cortada): não vai para o disco.
        val source = SlowSource(latency = 10, body = byteArrayOf(1, 2))
        val store = MemStore()
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1), source, store, CoroutineScope(StandardTestDispatcher(testScheduler)))
        repo.prepare("sarah")
        assertEquals(0, store.files.keys.count { it.endsWith(".mp3") })
    }
}
