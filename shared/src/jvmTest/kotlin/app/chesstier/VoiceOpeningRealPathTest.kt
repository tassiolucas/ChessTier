package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.game.PlayerColor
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * #664 (QA): mesmo caminho do app, sem atalhos: o facade abre o mapa de um tutor ainda não apresentado (cache frio, rede lenta, manifest real
 * da Sarah) e fala o "Prazer em te conhecer" (MAPA.conhecer.1 ou .2, sorteado); a partida começa logo depois. A fala tem de tocar.
 */
class VoiceOpeningRealPathTest {
    private val manifest = this::class.java.getResource("/fixtures/sarah-manifest-1.json")!!.readText()
    private val catalog = EventCatalog.parse(File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText())

    private inner class SlowNet(val latency: Long) : VoicePackSource {
        val order = mutableListOf<String>()
        private val sizes = Json.parseToJsonElement(manifest).jsonObject.getValue("lines").jsonObject
            .mapValues { it.value.jsonObject["bytes"]?.jsonPrimitive?.content?.toIntOrNull() ?: 10 }
        override suspend fun fetchText(url: String): String? { delay(latency); return if (url.endsWith("manifest.json")) manifest else null }
        override suspend fun fetchBytes(url: String): ByteArray? {
            order += url.substringAfterLast('/'); delay(latency)
            return when {
                url.endsWith(".mp3") -> ByteArray(sizes[url.substringAfterLast('/').removeSuffix(".mp3")] ?: 10) { 1 }
                else -> ByteArray(10) { 1 }
            }
        }
    }

    private class Disk : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = "/cache/$name".also { files[name] = bytes }
        override fun pathOf(name: String) = if (name in files) "/cache/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private class Player(val played: MutableList<String>) : AudioPlayer {
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) { played += ref.path; onFinished(true) }
        override fun stop() {}
    }

    private object NoTts : SpeechEngine {
        override val available = false
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
    }

    private fun round(seed: Int, beforeMatchMs: Long = 1_000) = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val net = SlowNet(latency = 300)
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, ttsFreeCoaches = setOf("sarah")), net, Disk(), scope)
        val logs = mutableListOf<String>()
        val played = mutableListOf<String>()
        val engine = PackSpeechEngine(NoTts, repo, Player(played), scope) { logs += "@${testScheduler.currentTime} $it" }
        val summaries = mutableListOf<String>()
        val queue = SpeechQueue(engine, scope, coverage = VoiceCoverage { summaries += "@${testScheduler.currentTime} $it" })
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        progress.saveProfile(PlayerProfile().copy(coachId = "sarah"))
        progress.markIntroVideoSeen("sarah") // AC-VOZ-15: ela só fala depois de apresentada nas Lições
        val facade = TrainingFacade(
            random = Random(seed), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1), progress = progress,
            speech = queue, voicePack = repo, writer = BankLoadingWriter(Random(seed), loadCatalog = { catalog }, loadBank = { null }, warn = {}),
        )
        facade.initialize() // abre o app/mapa: tutor ainda não apresentado, fala "conhecer" (cache frio)
        runCurrent()
        advanceTimeBy(beforeMatchMs)
        facade.startGame(PlayerColor.WHITE) // toca em jogar logo em seguida
        runCurrent()
        advanceTimeBy(7_500)
        runCurrent()
        queue.endSession("antes da partida") // o "ready" da partida fecha a sessão de antes
        runCurrent()
        val summary = summaries.firstOrNull { "cobertura da sessão (antes da partida)" in it }.orEmpty()
        assertTrue(summary.contains("sarah 1/1"), "seed $seed: a sessão antes da partida devia contar 1/1: $summaries")
        assertTrue(logs.any { " play MAPA.conhecer" in it }, "seed $seed: MAPA.conhecer não tocou. $summary | ordem dos downloads: ${net.order.take(8)} | $logs")
    }

    @Test fun conhecerOne() = round(1)
    @Test fun conhecerTwo() = round(2)
    @Test fun conhecerThree() = round(3)
    @Test fun conhecerWhenThePlayerTakesLongerToStartTheMatch() = round(1, beforeMatchMs = 5_000)
}
