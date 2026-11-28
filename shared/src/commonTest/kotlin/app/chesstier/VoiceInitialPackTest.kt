package app.chesstier

import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceCoverage
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.pack.AudioPlayer
import app.chesstier.speech.pack.AudioRef
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.SeededVoicePackStore
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSeed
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pacote inicial de voz dentro do APK, prioridade do prefetch e ids da fala (gate v1 de 27/11, main ef3d60a4).
 * Critérios: AC-REV-02 (cena, porquê e lição ouvidos em sequência), AC-VOZ-03 (balão com o áudio), AC-VOZ-05 (sem corte que a
 * pessoa não pediu), AC-VOZ-06 (pré-carga e app sem travar sem rede), AC-VOZ-08 (toda fala da Sarah com id do catálogo).
 */
class VoiceInitialPackTest {
    private val ids = listOf("MAPA.conhecer.2", "PARTIDA.inicio.1", "REV.cena.1", "REV.porque.geral.2", "REV.licao.4")
    private val texts = ids.associateWith { "fala $it" }
    private val bulk = (1..30).map { "ERRO.captura.$it" }
    private val allTexts = texts + bulk.associateWith { "fala $it" }

    private fun hash(id: String) = voiceLineHash("sarah", 1, allTexts.getValue(id))

    private fun manifest(onDemand: Set<String> = setOf("REV")): String {
        val lines = (bulk + ids).joinToString(",") { id ->
            val pack = if (id.substringBefore('.') in onDemand) "sob-demanda" else "base"
            """"${hash(id)}":{"id":"$id","pack":"$pack","durationMs":1000,"bytes":3}"""
        }
        return """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{$lines}}"""
    }

    private class MemStore : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = bytes.also { files[name] = it }.let { "/m/$name" }
        override fun pathOf(name: String) = if (name in files) "/m/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private class MemSeed(val files: Map<String, ByteArray>) : VoicePackSeed {
        override val names get() = files.keys
        override fun read(name: String) = files[name]
    }

    /** Sem rede: nenhuma resposta (o aparelho do QA sem conexão, ou a R2 fora do ar). */
    private object Offline : VoicePackSource {
        override suspend fun fetchText(url: String): String? = null
        override suspend fun fetchBytes(url: String): ByteArray? = null
    }

    private class SlowNet(val manifest: String, val latency: Long) : VoicePackSource {
        val order = mutableListOf<String>()
        override suspend fun fetchText(url: String): String? { delay(latency); return manifest }
        override suspend fun fetchBytes(url: String): ByteArray? {
            order += url.substringAfterLast('/')
            delay(latency)
            return byteArrayOf(1, 2, 3)
        }
    }

    private object Silent : SpeechEngine {
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
    }

    private class Player : AudioPlayer {
        val played = mutableListOf<String>()
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) { played += ref.path.substringAfterLast('/'); onFinished(true) }
        override fun stop() {}
    }

    private fun seed(): MemSeed = MemSeed(
        mapOf("sarah/1/manifest.json" to manifest().encodeToByteArray()) + ids.associate { "sarah/1/${hash(it)}.mp3" to byteArrayOf(1, 2, 3) },
    )

    // ---- 1. Pacote inicial no APK: nunca depende da rede ----

    @Test
    fun seededStoreCopiesABundledClipToDiskOnFirstUseAndNeverReseedsADiscardedOne() {
        val disk = MemStore()
        val store = SeededVoicePackStore(disk, seed())
        val name = "sarah/1/${hash("REV.cena.1")}.mp3"
        assertNull(disk.pathOf(name))
        assertEquals("/m/$name", store.pathOf(name), "o clipe do APK vira arquivo no disco quando alguém precisa dele")
        assertTrue(name in disk.files)
        store.delete(name)
        assertNull(store.pathOf(name), "clipe descartado (não tocou) não volta do APK na mesma execução")
        assertNull(store.pathOf("sarah/1/naoexiste.mp3"))
        assertTrue(store.read("sarah/1/manifest.json") != null, "o manifest do APK serve de cache no primeiro uso, sem rede")
    }

    @Test
    fun theFirstSessionLinesSpeakWithTheSarahPackOnADeviceWithNoNetworkAtAll() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), Offline, SeededVoicePackStore(MemStore(), seed()), scope)
        val player = Player()
        val log = mutableListOf<String>()
        val engine = PackSpeechEngine(Silent, repo, player, scope) { log += it }
        val queue = SpeechQueue(engine, scope, coverage = VoiceCoverage { log += it }, log = { log += it })
        repo.select("sarah")
        runCurrent()
        for (id in ids) { queue.speak(texts.getValue(id), listOf(id), "sarah") {}; runCurrent(); queue.awaitIdle() }
        advanceUntilIdle()
        val speeches = log.filter { it.startsWith("fala ") }
        assertEquals(ids.size, speeches.count { "motor=pack" in it }, log.toString())
        assertTrue(speeches.none { "motor=texto" in it }, "nenhuma fala da primeira sessão cai para texto: $speeches")
        assertEquals(ids.size, player.played.size)
    }

    /** O defeito do gate, para provar que o teste acima distingue: o mesmo aparelho sem rede, mas sem o pacote do APK, deixa tudo em texto. */
    @Test
    fun theSameOfflineSessionWithoutTheBundledPackIsAllMuteText() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), Offline, MemStore(), scope)
        val log = mutableListOf<String>()
        val queue = SpeechQueue(PackSpeechEngine(Silent, repo, Player(), scope) { log += it }, scope, coverage = VoiceCoverage { log += it }, log = { log += it })
        repo.select("sarah")
        runCurrent()
        for (id in ids) { queue.speak(texts.getValue(id), listOf(id), "sarah") {}; runCurrent(); queue.awaitIdle() }
        advanceUntilIdle()
        assertTrue(log.filter { it.startsWith("fala ") }.all { "motor=texto" in it }, log.toString())
    }

    // ---- 2. Prefetch: partida e revisão na prioridade 1, antes do lote base ----

    @Test
    fun matchAndReviewLinesDownloadBeforeTheBulkBatchWhenTheMatchOpens() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val net = SlowNet(manifest(), latency = 100)
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah"), maxParallelDownloads = 1), net, MemStore(), scope)
        repo.select("sarah")
        runCurrent()
        repo.warmUp("sarah")
        repo.preloadFamilies("sarah", setOf("REV"))
        advanceUntilIdle()
        val context = listOf("PARTIDA.inicio.1", "REV.cena.1", "REV.porque.geral.2", "REV.licao.4").map { hash(it) + ".mp3" }
        val firstFetched = net.order.take(context.size + 1).toSet() // 1 = o download do lote base que já estava a caminho
        assertTrue(firstFetched.containsAll(context), "partida e revisão vêm antes do lote base: ${net.order.take(8)}")
    }

    // ---- 3. Áudio atrasado não vira texto mudo ----

    private class LateEngine(private val arrivesAt: Long, private val arrives: Boolean, private val scope: kotlinx.coroutines.test.TestScope) : SpeechEngine {
        override val available = true
        val events = mutableListOf<String>()
        private var done: (() -> Unit)? = null
        override fun audioState(text: String, ids: List<String>, owner: String?) = app.chesstier.speech.AudioState.PENDING
        override suspend fun awaitAudio(text: String, ids: List<String>, owner: String?): Boolean {
            if (!arrives) return false
            delay((arrivesAt - scope.testScheduler.currentTime).coerceAtLeast(0))
            return true
        }
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { events += "play@${scope.testScheduler.currentTime}:$text"; done = onDone }
        override fun stop() { done = null }
        fun finish() = done?.also { done = null }?.invoke()
    }

    @Test
    fun aSlowOnDemandClipIsWaitedForAndPlaysWithItsBalloonInsteadOfFallingToMuteText() = runTest {
        val engine = LateEngine(arrivesAt = 6_000, arrives = true, scope = this)
        val log = mutableListOf<String>()
        val q = SpeechQueue(engine, backgroundScope, coverage = VoiceCoverage { log += it }, log = { log += it })
        val shown = mutableListOf<Long>()
        q.speak("REV porquê", listOf("REV.porque.geral.2"), "sarah", follow = true) { shown += testScheduler.currentTime }
        advanceTimeBy(5_900); runCurrent()
        assertTrue(shown.isEmpty(), "o balão espera o clipe (indicador de espera), não vira texto mudo aos 1,2 s")
        assertTrue(q.waiting.value)
        advanceTimeBy(100); runCurrent()
        assertEquals(listOf(6_000L), shown)
        assertEquals(listOf("play@6000:REV porquê"), engine.events)
        assertTrue(log.none { "motor=texto" in it }, log.toString())
    }

    @Test
    fun withNoNetworkAndNoClipOnDiskTheBalloonFallsToTextRightAwayWithAnExplicitReason() = runTest {
        val engine = LateEngine(arrivesAt = 0, arrives = false, scope = this)
        val log = mutableListOf<String>()
        val q = SpeechQueue(engine, backgroundScope, coverage = VoiceCoverage { log += it }, log = { log += it })
        val shown = mutableListOf<Long>()
        q.speak("REV lição", listOf("REV.licao.4"), "sarah") { shown += testScheduler.currentTime }
        runCurrent(); advanceTimeBy(10); runCurrent()
        assertEquals(listOf(0L), shown, "sem rede e sem clipe, o texto aparece na hora")
        val line = log.single { it.startsWith("fala ") }
        assertTrue("motor=texto" in line && "ids=REV.licao.4" in line && "sem rede e sem clipe em disco" in line, line)
        assertTrue(log.none { "não chegou em" in it }, "o motivo de rede não pode parecer atraso: $log")
    }

    @Test
    fun aClipThatArrivesAfterTheCeilingStillPlaysIfTheBalloonIsStillThere() = runTest {
        val engine = LateEngine(arrivesAt = SpeechQueue.READY_WAIT_MS + 3_000, arrives = true, scope = this)
        val q = SpeechQueue(engine, backgroundScope, log = {})
        q.speak("REV cena", listOf("REV.cena.1"), "sarah") {}
        advanceTimeBy(SpeechQueue.READY_WAIT_MS + 3_000); runCurrent()
        assertEquals(listOf("play@${SpeechQueue.READY_WAIT_MS + 3_000}:REV cena"), engine.events)
    }

    // ---- 4. Fala sem id: o id do catálogo é achado pelo texto ----

    @Test
    fun aSpeechCalledWithoutIdsLogsAndCountsTheCatalogIdItMatchesByText() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), Offline, SeededVoicePackStore(MemStore(), seed()), scope)
        val log = mutableListOf<String>()
        val engine = PackSpeechEngine(Silent, repo, Player(), scope) { log += it }
        val queue = SpeechQueue(engine, scope, coverage = VoiceCoverage { log += it }, log = { log += it })
        repo.select("sarah")
        runCurrent()
        queue.speak(texts.getValue("MAPA.conhecer.2"), owner = "sarah") {} // como a saudação da introdução: sem ids
        runCurrent(); queue.awaitIdle()
        val line = log.single { it.startsWith("fala ") }
        assertTrue("ids=MAPA.conhecer.2" in line && "motor=pack" in line, line)
    }

    // ---- 5. Fala cortada: o log diz quem cortou (AC-VOZ-05: só ação da pessoa pode cortar) ----

    @Test
    fun aCutSpeechLogsWhoCutItSoTheGateCanTellActionFromNoAction() = runTest {
        val engine = LateEngine(arrivesAt = 0, arrives = true, scope = this)
        val log = mutableListOf<String>()
        val q = SpeechQueue(engine, backgroundScope, coverage = VoiceCoverage { log += it }, log = { log += it })
        q.speak("MAPA conhecer", listOf("MAPA.conhecer.2"), "sarah", follow = true) {}
        runCurrent()
        q.discard(SpeechQueue.CAUSE_LEAVE) // a tela que a falava saiu da composição: nenhum toque
        runCurrent()
        assertTrue(log.any { "cortada [MAPA.conhecer.2]" in it && "por: ${SpeechQueue.CAUSE_LEAVE}" in it }, log.toString())
        q.speak("REV cena", listOf("REV.cena.1"), "sarah") {}
        runCurrent()
        q.discard() // avançar: ação da pessoa
        runCurrent()
        assertTrue(log.any { "cortada [REV.cena.1]" in it && "por: ${SpeechQueue.CAUSE_USER}" in it }, log.toString())
    }
}
