package app.chesstier

import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import app.chesstier.speech.pack.voiceLineHash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #658: as falas sob demanda (REV, PLANO, NOME, MEMORIA) baixam por contexto, antes de o balão precisar delas. */
class VoicePackFamilyPreloadTest {
    private val ids = listOf("MEMORIA.novo.1", "NOME.chama.1", "REV.abertura.1", "PLANO.coroa.1", "ERRO.captura.1")

    private fun text(id: String) = "fala $id"

    private fun manifest(): String {
        val lines = ids.joinToString(",") { id ->
            """"${voiceLineHash("sarah", 1, text(id))}":{"id":"$id","text":"${text(id)}","pack":"sob-demanda","durationMs":1000,"bytes":3}"""
        }
        return """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{$lines}}"""
    }

    private class Source(private val manifest: String) : VoicePackSource {
        override suspend fun fetchText(url: String): String? = manifest
        override suspend fun fetchBytes(url: String): ByteArray? = byteArrayOf(1, 2, 3)
    }

    private class Store : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = bytes.also { files[name] = it }.let { "/m/$name" }
        override fun pathOf(name: String) = if (name in files) "/m/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    @Test
    fun preloadingAFamilyDownloadsOnlyItsOnDemandLines() = runTest {
        val store = Store()
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), Source(manifest()), store, CoroutineScope(StandardTestDispatcher(testScheduler)))
        repo.prepare("sarah")
        // #663: MEMORIA e NOME são abertura e baixam já no prefetch, mesmo sob demanda; o resto espera o contexto.
        assertTrue(repo.lookup(text("MEMORIA.novo.1")) != null && repo.lookup(text("NOME.chama.1")) != null)
        assertEquals(2, store.files.keys.count { it.endsWith(".mp3") }, "only the opening lines came")
        assertTrue(repo.lookup(text("MEMORIA.novo.1")) != null && repo.lookup(text("NOME.chama.1")) != null)
        assertEquals(null, repo.lookup(text("REV.abertura.1")), "other contexts wait for their own moment")
        repo.preloadFamilies("sarah", setOf("REV"))
        advanceUntilIdle()
        assertTrue(repo.lookup(text("REV.abertura.1")) != null)
        assertEquals(null, repo.lookup(text("PLANO.coroa.1")))
        assertEquals(null, repo.lookup(text("ERRO.captura.1")))
    }

    @Test
    fun startFamiliesFromTheAppOpeningAreDownloadedFirstInTheBase() = runTest {
        val startIds = listOf("SAUDA.oi.1", "MAPA.volta.1", "PASSOS.tabuleiro.1", "ERRO.captura.1")
        val lines = startIds.joinToString(",") { id ->
            """"${voiceLineHash("sarah", 1, text(id))}":{"id":"$id","text":"${text(id)}","pack":"base","durationMs":1000,"bytes":3}"""
        }
        val json = """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{$lines}}"""
        val fetched = mutableListOf<String>()
        val source = object : VoicePackSource {
            override suspend fun fetchText(url: String): String? = json
            override suspend fun fetchBytes(url: String): ByteArray? = byteArrayOf(1, 2, 3).also { fetched += url }
        }
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah"), maxParallelDownloads = 1), source, Store(), CoroutineScope(StandardTestDispatcher(testScheduler)))
        repo.select("sarah")
        advanceUntilIdle()
        val order = fetched.map { url -> startIds.first { voiceLineHash("sarah", 1, text(it)) in url } }
        assertEquals("ERRO.captura.1", order.last(), "SAUDA, MAPA and PASSOS come before the rest of the base")
    }
}
