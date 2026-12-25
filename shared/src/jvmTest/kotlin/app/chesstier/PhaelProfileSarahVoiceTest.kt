package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.data.GameRecord
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.game.PlayerColor
import app.chesstier.review.KeyMoment
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.pack.AudioPlayer
import app.chesstier.speech.pack.AudioRef
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
 * Regressão de voz do perfil antigo (coachId phael, cancelado em 25/12/2026: abre com a Sarah, AC-TUT-14) depois da fila nova (#657/#664): o Jogo livre mostra a Sarah no cabeçalho,
 * então tudo o que o facade fala (abertura, fim de partida, revisão) tem de tocar o MP3 DELA, com id do catálogo dela.
 * Rede real do app: o manifest do phael dá 404, só o da Sarah existe. Manifest e catálogo reais da Sarah.
 */
class PhaelProfileSarahVoiceTest {
    private val manifest = this::class.java.getResource("/fixtures/sarah-manifest-1.json")!!.readText()
    private val catalog = EventCatalog.parse(File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText())
    private val sizes = Json.parseToJsonElement(manifest).jsonObject.getValue("lines").jsonObject
        .mapValues { it.value.jsonObject["bytes"]?.jsonPrimitive?.content?.toIntOrNull() ?: 10 }

    private inner class Net : VoicePackSource {
        val fetched = mutableSetOf<String>()
        override suspend fun fetchText(url: String): String? = if (url.endsWith("/sarah/1/manifest.json")) manifest else null // phael/1: 404
        override suspend fun fetchBytes(url: String): ByteArray? = when {
            true.also { fetched += url.substringAfterLast('/') } && "/phael/" in url -> null
            url.endsWith(".mp3") -> ByteArray(sizes[url.substringAfterLast('/').removeSuffix(".mp3")] ?: 10) { 1 }
            else -> ByteArray(10) { 1 }
        }
    }

    private class Disk : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = "/cache/$name".also { files[name] = bytes }
        override fun pathOf(name: String) = if (name in files) "/cache/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private class Player : AudioPlayer {
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) = onFinished(true)
        override fun stop() {}
    }

    private object NoTts : SpeechEngine {
        override val available = false
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
    }

    private inner class Rig(val facade: TrainingFacade, val logs: List<String>, val scope: TestScope, val net: Net)

    /** O perfil antigo no phael; [greeted] = já conheceu o tutor (abre com "Bom te ver de volta"). */
    private fun TestScope.rig(greeted: Boolean = true): Rig {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val net = Net()
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, packCoaches = setOf("sarah")), net, Disk(), scope)
        val logs = mutableListOf<String>()
        val engine = PackSpeechEngine(repo, Player(), scope) { logs += it }
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1), progress = progress,
            speech = SpeechQueue(engine, scope), voicePack = repo,
            writer = BankLoadingWriter(Random(1), loadCatalog = { if (it == "sarah") catalog else null }, loadBank = { null }, warn = {}),
        )
        return Rig(facade, logs, this, net).also {
            kotlinx.coroutines.runBlocking {
                progress.saveProfile(PlayerProfile().copy(coachId = "phael", gamesPlayed = if (greeted) 3 else 0))
                if (greeted) progress.markTutorGreeted("phael")
                progress.markIntroVideoSeen("sarah") // AC-VOZ-16: apresentada nas Lições
            }
        }
    }

    private fun Rig.settle() { scope.runCurrent(); scope.advanceTimeBy(8_000); scope.runCurrent() }

    @Test
    fun openingTheAppWithTheOldProfilePlaysSarahWelcomeBackById() = runTest {
        val r = rig()
        r.facade.initialize()
        r.settle()
        assertTrue(r.logs.any { it.startsWith("play MAPA.volta") }, "o 'Bom te ver de volta' não tocou com o id da Sarah: ${r.logs}")
    }

    @Test
    fun freePlayWithTheOldProfilePlaysSarahOpeningLine() = runTest {
        val r = rig()
        r.facade.initialize()
        r.facade.startGame(PlayerColor.WHITE) // Jogo livre: o cabeçalho mostra a Sarah
        r.settle()
        assertTrue(r.logs.any { it.startsWith("play PARTIDA.inicio") }, "a abertura do Jogo livre não tocou PARTIDA.inicio da Sarah: ${r.logs}")
    }

    @Test
    fun reviewWithTheOldProfilePlaysSarahRevLines() = runTest {
        val r = rig()
        r.facade.initialize()
        val moment = KeyMoment(
            ply = 9, san = "Qg4", uci = "d1g4", byPlayer = true, fenBefore = ChessGame.STARTING_FEN, bestUci = "g1f3", bestSan = "Nf3",
            quality = "BLUNDER", playerWinBefore = 80.0, playerWinAfter = 30.0,
        )
        assertTrue(r.facade.openReview(GameRecord(summary = "", keyMoments = listOf(moment))), "a revisão não abriu")
        r.scope.runCurrent()
        // Abrir a revisão baixa as falas REV da Sarah (dona da voz no Jogo livre), não só as do coach do perfil.
        val rev = Json.parseToJsonElement(manifest).jsonObject.getValue("lines").jsonObject
            .filter { it.value.jsonObject["id"]?.jsonPrimitive?.content?.startsWith("REV.") == true }.keys
        assertTrue(rev.isNotEmpty() && rev.all { "$it.mp3" in r.net.fetched }, "as falas REV da Sarah não foram pré-carregadas ao abrir a revisão")
        r.settle()
        assertTrue(r.logs.any { it.startsWith("play REV.") }, "as falas da revisão ficaram mudas com o perfil antigo: ${r.logs}")
    }
}
