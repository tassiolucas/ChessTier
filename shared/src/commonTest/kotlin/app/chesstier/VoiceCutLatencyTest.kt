package app.chesstier

import app.chesstier.speech.ReadPacing
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceCoverage
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.VoiceTrace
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-VOZ-05 (docs/aceite/voz.md), critério 1: tocar em "Próxima posição" corta o áudio atual e a fala seguinte começa em até 300 ms.
 * Roteiro do gate: .maestro/ac-voz-05.yaml (`cortada-play-ms=300`). Relógio virtual; o pacote inicial está em disco e o prefetch do
 * lote base segue baixando na rede lenta, como no aparelho (gate v3, main cafb2d28: 467 ms; gate v2, fb68d29c: 188 ms).
 */
class VoiceCutLatencyTest {
    private val ids = listOf("LICAO.l01_abertura.1", "PUZZLE.adversario.1")
    private val bulk = (1..40).map { "ERRO.captura.$it" }
    private val texts = (ids + bulk).associateWith { "fala $it" }
    private fun hash(id: String) = voiceLineHash("sarah", 1, texts.getValue(id))

    private val manifest: String
        get() {
            val lines = (bulk + ids).joinToString(",") { id ->
                val pack = if (id in ids) "base" else "sob-demanda"
                """"${hash(id)}":{"id":"$id","pack":"$pack","durationMs":3000,"bytes":3}"""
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

    /** Rede lenta: o prefetch do lote base fica baixando enquanto a pessoa usa o app. */
    private class SlowNet(val manifest: String, val latency: Long) : VoicePackSource {
        override suspend fun fetchText(url: String): String? { delay(latency); return manifest }
        override suspend fun fetchBytes(url: String): ByteArray? { delay(latency); return byteArrayOf(1, 2, 3) }
    }

    private object Silent : SpeechEngine {
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
    }

    /** Toca [clipMs] de verdade no relógio virtual: parar corta, como o player do aparelho. */
    private class TimedPlayer(private val test: TestScope, private val clipMs: Long) : AudioPlayer {
        val started = mutableListOf<Pair<String, Long>>()
        private var job: Job? = null
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) {
            started += ref.path.substringAfterLast('/') to test.testScheduler.currentTime
            job = test.backgroundScope.launch { delay(clipMs); onFinished(true) }
        }
        override fun stop() { job?.cancel() }
    }

    @Test
    fun acVoz05NextPositionCutsTheSpeechAndTheNextOneStartsWithin300ms() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val seed = MemSeed(mapOf("sarah/1/manifest.json" to manifest.encodeToByteArray()) + ids.associate { "sarah/1/${hash(it)}.mp3" to byteArrayOf(1, 2, 3) })
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah"), maxParallelDownloads = 1), SlowNet(manifest, latency = 200), SeededVoicePackStore(MemStore(), seed), scope)
        val player = TimedPlayer(this, clipMs = 3_000)
        val log = mutableListOf<String>()
        val queue = SpeechQueue(PackSpeechEngine(Silent, repo, player, scope) { log += it }, scope, coverage = VoiceCoverage { log += it }, log = { log += it })
        repo.select("sarah")
        runCurrent()
        repo.warmUp("sarah") // o lote base segue baixando durante toda a lição
        repo.prefetch()
        runCurrent()

        queue.speak(texts.getValue("LICAO.l01_abertura.1"), listOf("LICAO.l01_abertura.1"), "sarah", follow = true) {}
        runCurrent(); advanceTimeBy(1_000); runCurrent()
        assertEquals(1, player.started.size, "a fala da lição toca: $log")

        val cutAt = testScheduler.currentTime
        queue.discard() // Próxima posição: ação da pessoa
        queue.speak(texts.getValue("PUZZLE.adversario.1"), listOf("PUZZLE.adversario.1"), "sarah", follow = true) {} // o balão da posição nova
        runCurrent(); advanceTimeBy(300); runCurrent()

        assertTrue(log.any { "cortada [LICAO.l01_abertura.1]" in it && "por: ${SpeechQueue.CAUSE_USER}" in it }, "o toque corta a fala: $log")
        assertEquals(2, player.started.size, "a próxima fala já começou em 300 ms: ${player.started} $log")
        val latency = player.started[1].second - cutAt
        assertTrue(latency <= 300, "a próxima fala começou $latency ms depois do corte (limite 300 ms): $log")
    }

    /**
     * AC-VOZ-05, instrumentação: do toque ao `play` o log traz uma linha `tempo` por etapa (toque → corte → fala → play), em ordem e com os
     * ms desde o toque, para o check-voz-log.sh mostrar onde os ms entram. Sem os carimbos a lista fica vazia e o teste reprova.
     */
    @Test
    fun acVoz05LogStampsEachStageBetweenTheTapAndThePlay() = runTest {
        val stamps = mutableListOf<String>()
        VoiceTrace.clock = { testScheduler.currentTime }
        VoiceTrace.sink = { stamps += it }
        try {
            val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
            val seed = MemSeed(mapOf("sarah/1/manifest.json" to manifest.encodeToByteArray()) + ids.associate { "sarah/1/${hash(it)}.mp3" to byteArrayOf(1, 2, 3) })
            val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah"), maxParallelDownloads = 1), SlowNet(manifest, latency = 200), SeededVoicePackStore(MemStore(), seed), scope)
            val player = TimedPlayer(this, clipMs = 3_000)
            val queue = SpeechQueue(PackSpeechEngine(Silent, repo, player, scope) {}, scope, coverage = VoiceCoverage {}, log = {})
            repo.select("sarah")
            runCurrent()
            queue.speak(texts.getValue("LICAO.l01_abertura.1"), listOf("LICAO.l01_abertura.1"), "sarah", follow = true) {}
            runCurrent(); advanceTimeBy(1_000); runCurrent()
            assertTrue(stamps.isEmpty(), "sem toque não há carimbo: $stamps")

            VoiceTrace.tap("proxima-posicao")
            queue.discard()
            advanceTimeBy(40) // a nova posição sendo montada
            queue.speak(texts.getValue("PUZZLE.adversario.1"), listOf("PUZZLE.adversario.1"), "sarah", follow = true) {}
            runCurrent(); advanceTimeBy(300); runCurrent()

            val stages = stamps.map { it.substringAfter("tempo ").substringBefore(' ') }
            assertEquals(listOf("toque", "corte", "fala", "play"), stages, "uma linha por etapa, em ordem: $stamps")
            assertTrue(stamps.all { "acao=proxima-posicao" in it }, "cada linha diz qual toque a abriu: $stamps")
            val dt = stamps.map { it.substringAfter("dt=").toLong() }
            assertEquals(0L, dt[0], "o toque abre o relógio em 0: $stamps")
            assertEquals(0L, dt[1], "o corte é imediato no relógio virtual: $stamps")
            assertEquals(40L, dt[2], "a fala sai depois da recomposição de 40 ms: $stamps")
            assertTrue(dt[3] in 40L..300L, "o play começa em até 300 ms do toque (AC-VOZ-05): $stamps")
        } finally {
            VoiceTrace.reset()
        }
    }

    /**
     * AC-VOZ-14: com a espera de leitura ligada, o toque que a encerra deixa uma linha `tempo espera` (fim da espera da legenda, o que o
     * PR controla: limite 300 ms), separada de `play` (carregar e tocar o clipe). Sem a linha `espera` o QA mede as duas coisas juntas.
     */
    @Test
    fun acVoz14LogSeparatesTheEndOfTheCaptionWaitFromTheClipPlay() = runTest {
        val stamps = mutableListOf<String>()
        VoiceTrace.clock = { testScheduler.currentTime }
        VoiceTrace.sink = { stamps += it }
        try {
            val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
            val seed = MemSeed(mapOf("sarah/1/manifest.json" to manifest.encodeToByteArray()) + ids.associate { "sarah/1/${hash(it)}.mp3" to byteArrayOf(1, 2, 3) })
            val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah"), maxParallelDownloads = 1), SlowNet(manifest, latency = 200), SeededVoicePackStore(MemStore(), seed), scope)
            val player = TimedPlayer(this, clipMs = 500)
            val queue = SpeechQueue(PackSpeechEngine(Silent, repo, player, scope) {}, scope, pacing = ReadPacing.READING, coverage = VoiceCoverage {}, log = {})
            repo.select("sarah")
            runCurrent()
            queue.speak(texts.getValue("LICAO.l01_abertura.1"), listOf("LICAO.l01_abertura.1"), "sarah", follow = true) {}
            runCurrent(); advanceTimeBy(1_000); runCurrent() // o clipe (0,5 s) acabou, a legenda ainda está no mínimo de 2 s

            VoiceTrace.tap("proxima-posicao")
            queue.discard()
            advanceTimeBy(40)
            queue.speak(texts.getValue("PUZZLE.adversario.1"), listOf("PUZZLE.adversario.1"), "sarah", follow = true) {}
            runCurrent(); advanceTimeBy(300); runCurrent()

            val stages = stamps.map { it.substringAfter("tempo ").substringBefore(' ') }
            assertEquals(listOf("toque", "espera", "corte", "fala", "play"), stages, "o fim da espera tem a própria linha: $stamps")
            val dt = stamps.map { it.substringAfter("dt=").toLong() }
            assertTrue(dt[1] <= 300, "a espera da legenda acaba em até 300 ms do toque (AC-VOZ-14): $stamps")
        } finally {
            VoiceTrace.reset()
        }
    }
}
